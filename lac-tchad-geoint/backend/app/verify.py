"""Module de verification : chaque controle indique ce qui a ete fait, le resultat, et ce qui reste incertain."""
import asyncio
import re
from datetime import datetime, timezone

import numpy as np
from rasterio.enums import Resampling
from shapely.geometry import shape

from . import render
from .models import Acquisition, iso, utc
from .sources import cdse, eumetsat, registry

SCL_CLOUD = (3, 8, 9, 10)


def chk(key, label, state, detail):
    return {"key": key, "label": label, "state": state, "detail": detail}


def id_time(pid: str) -> datetime | None:
    m = re.search(r"(\d{8}T\d{6})", pid)
    return datetime.strptime(m[1], "%Y%m%dT%H%M%S").replace(tzinfo=timezone.utc) if m else None


async def scl_stats(href: str, bb) -> tuple[float, float]:
    v = await asyncio.to_thread(render.read, href, bb, 500, 500, "EPSG:3857", Resampling.nearest, 0)
    d = v[0].filled(0)
    ok = d > 0
    return (round(100 * float(np.isin(d, SCL_CLOUD)[ok].mean()), 1) if ok.any() else float("nan")), round(100 * float(ok.mean()), 1)


async def verify(ident: str, aoi: dict) -> dict:
    now, out = datetime.now(timezone.utc), []
    a: Acquisition = await registry.get(ident)
    bb = eumetsat.merc(shape(aoi))
    # 1. authenticite
    if a.source == "cdse":
        c = await cdse.checksum(a)
        ok = bool(c) and c.get("nom", "").removesuffix(".SEN3").removesuffix(".SAFE").removesuffix(".zip") == a.product_id.removesuffix(".SEN3").removesuffix(".SAFE")
        algo = next((k for k in ("BLAKE3", "MD5") if c and k in c), None)
        out.append(chk("source", "Authenticité de la source", "ok" if ok else "attention",
                       f"Produit retrouvé dans deux catalogues officiels de Copernicus (STAC et OData). Empreinte {algo} publiée : {c[algo]}. Elle permet de contrôler le fichier original après téléchargement." if ok and algo else "Produit présent au catalogue STAC officiel. Le second catalogue ne confirme pas le même nom."))
    elif a.source == "eumetsat":
        out.append(chk("source", "Authenticité de la source", "ok", f"Image servie par EUMETSAT. Le créneau diffère de ses voisins à 10 minutes, ce qui exclut une image de remplacement. Empreinte de contrôle : {a.extra['probe_sha256'][:24]}"))
    else:
        out.append(chk("source", "Authenticité de la source", "ok", f"Entrée relue à l'instant dans le catalogue officiel : {a.catalog_url}"))
    # 2. date de capture
    t = id_time(a.product_id)
    if a.source == "eumetsat":
        out.append(chk("date", "Date réelle d'acquisition", "attention", a.time_note))
    elif t and abs((t - a.start).total_seconds()) <= 2:
        out.append(chk("date", "Date réelle d'acquisition", "ok", f"L'heure inscrite dans l'identifiant du produit concorde avec les métadonnées : {iso(a.start)}. {a.time_note}".strip()))
    else:
        out.append(chk("date", "Date réelle d'acquisition", "ok" if a.source in ("usgs", "nasa") else "attention", f"Heure du catalogue officiel : {iso(a.start)}. {a.time_note}".strip()))
    if a.published:
        h = (a.published - a.start).total_seconds() / 3600
        out.append(chk("publication", "Date de publication", "info", f"Mis en ligne le {a.published:%d/%m/%Y à %H:%M} UTC, soit {h:.1f} heures après la capture.".replace(f"{h:.1f}", f"{h:.1f}".replace(".", ",")) + " Ce n'est pas la date de l'image."))
    else:
        out.append(chk("publication", "Date de publication", "info", "Non fournie par ce catalogue. Seule la date de capture est affichée."))
    # 3. raster
    cloud_local, crs, res = None, a.crs, None
    if a.display == "cog":
        try:
            r = await render.assets(a)
            d = await asyncio.to_thread(render.describe, next(iter(r["href"].values())))
            crs, res = d["crs"], d["resolution"]
            out.append(chk("scr", "Système de coordonnées", "ok", f"{crs}, lu dans le fichier image. Carte affichée en EPSG:3857, coordonnées en WGS 84 (EPSG:4326)."))
            out.append(chk("resolution", "Résolution", "ok" if abs(res - a.resolution_m) < 1 else "attention", f"{res:g} m par pixel, lue dans le fichier. Valeur annoncée : {a.resolution_m:g} m. {a.resolution_note}".strip()))
            out.append(chk("copie", "Copie affichée", "ok" if r["exact"] else "attention", (f"Rendu tiré de la copie {r['host']}, produit {r['item']}. " + ("Rattachée au produit officiel par son identifiant." if r["exact"] else f"Même prise de vue, mais retraitée sous un autre nom : {r['uri']}."))))
            if r.get("tile_time"):
                a.extra["tile_time"] = iso(utc(r["tile_time"]))
                out.append(chk("tuile", "Heure de survol de la tuile", "info", f"{a.extra['tile_time']}, d'après les métadonnées de la tuile."))
            if "scl" in r["href"]:
                cloud_local, cov = await scl_stats(r["href"]["scl"], bb)
                if np.isnan(cloud_local):
                    cloud_local = None
        except render.RenduIndisponible as e:
            out.append(chk("copie", "Copie affichée", "attention", str(e)))
    else:
        out.append(chk("scr", "Système de coordonnées", "ok" if crs else "info", f"{crs}." if crs else "Trame en géométrie de prise de vue (grille latitude et longitude par pixel). Le rendu est reprojeté par le fournisseur."))
        out.append(chk("resolution", "Résolution", "info", f"{a.resolution_m:g} m annoncés par le fournisseur. {a.resolution_note}. Non mesurée dans le fichier.".replace("..", ".")))
    if a.instrument == "OLCI":
        same = await render.olci_authentic(a, bb)
        out.append(chk("copie", "Image affichée", "ok" if same else "echec", "Le rendu EUMETView diffère de ceux des orbites voisines : il s'agit bien de ce passage." if same else "Le service de rendu a pu substituer un autre passage. Ne pas exploiter l'image affichée."))
    if a.source == "nasa" and a.display == "gibs":
        out.append(chk("copie", "Image affichée", "attention", a.display_note))
    # 4. nuages et meteo
    if a.sensor == "radar":
        out.append(chk("nuages", "Couverture nuageuse", "ok", "Sans objet : le radar traverse les nuages et fonctionne de nuit."))
        out.append(chk("meteo", "Limites météorologiques", "info", "Le vent ride la surface de l'eau et modifie le signal. La végétation flottante peut masquer l'eau."))
    else:
        if a.cloud_cover is not None or cloud_local is not None:
            v = cloud_local if cloud_local is not None else a.cloud_cover
            s = []
            if a.cloud_cover is not None:
                s.append(f"{a.cloud_cover:.0f} % sur l'image entière, selon le fournisseur.")
            if cloud_local is not None:
                s.append(f"{cloud_local:.0f} % sur la partie observée de la zone d'étude, ombres et cirrus compris (classification de scène de l'ESA).")
            out.append(chk("nuages", "Couverture nuageuse", "ok" if v < 20 else "attention", " ".join(s)))
        else:
            out.append(chk("nuages", "Couverture nuageuse", "inconnu", "Aucun pourcentage publié pour ce produit. À apprécier visuellement."))
        out.append(chk("meteo", "Limites météorologiques", "info", "En décembre, la brume de poussière (harmattan) et les cirrus réduisent le contraste. Une fumée, une poussière et un nuage fin peuvent se ressembler."))
    out.append(chk("modifications", "Modifications apportées", "info", ". ".join(a.processing) + ". Aucune retouche, aucun contenu ajouté par la plateforme." if a.processing else "Aucune connue."))
    a.crs = crs
    return {"acquisition": a, "checked_at": now, "checks": out, "cloud_aoi": cloud_local}
