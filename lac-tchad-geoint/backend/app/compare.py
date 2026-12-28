"""Comparaison de deux dates. Decrit des ecarts de surface, jamais leur cause."""
import asyncio
import base64

import numpy as np
from rasterio.enums import Resampling

from . import render
from .models import Acquisition, iso
from .verify import SCL_CLOUD

AVERT = "Une différence visuelle ou statistique ne prouve ni une cause, ni une activité humaine, ni une activité militaire."


def family(a: Acquisition) -> str:
    return "s2" if "sentinel-2-l2a" in a.id else "s1" if a.sensor == "radar" else "l8" if a.source == "usgs" else a.instrument


async def stack(items: list[Acquisition], bb, w, h) -> dict:
    """Mosaique des tuiles d'un meme passage sur une grille commune."""
    async def one(a):
        r = await render.assets(a)
        fam = family(a)
        names = {"s2": ["red", "green", "nir", "scl"], "l8": ["red", "green", "nir08", "qa_pixel"], "s1": ["vv"]}[fam]
        rs = [asyncio.to_thread(render.read, r["href"][n], bb, w, h, "EPSG:3857", Resampling.nearest if n in ("scl", "qa_pixel") else Resampling.average, -32768 if fam == "s1" else 0) for n in names]
        img = asyncio.to_thread(render.compose, r, a, "vv" if fam == "s1" else "visual", bb, w, h)
        *b, (rgb, m) = await asyncio.gather(*rs, img)
        return r, names, [x[0] for x in b], rgb, m
    res = await asyncio.gather(*map(one, items))
    rgb, mk = np.zeros((h, w, 3), "uint8"), np.zeros((h, w), bool)
    bands = {("nir" if n == "nir08" else "q" if n in ("scl", "qa_pixel") else n): np.full((h, w), np.nan, "float32") for n in res[0][1]}
    for r, names, bs, im, m in res:
        new = m & ~mk
        for b in bs:
            new &= ~np.ma.getmaskarray(b)
        rgb[new] = im[new]
        for n, b in zip(names, bs):
            k = "nir" if n == "nir08" else "q" if n in ("scl", "qa_pixel") else n
            v = b.data.astype("float32")
            bands[k][new] = (v if k in ("q", "vv") else v * r["scale"] + r["offset"])[new]
        mk |= new
    return {"rgb": rgb, "mask": mk, **bands}


def uri(b: bytes) -> str:
    return "data:image/png;base64," + base64.b64encode(b).decode()


def clear(d: dict, fam: str) -> np.ndarray:
    if fam == "s1":
        return d["mask"] & (np.nan_to_num(d["vv"]) > 0)
    q = np.nan_to_num(d["q"]).astype("int64")
    bad = np.isin(q, SCL_CLOUD) if fam == "s2" else (q & 0b11110) != 0
    return d["mask"] & ~bad


async def compare(A: list[Acquisition], B: list[Acquisition], bbox4326: tuple, bb: tuple) -> dict:
    fa, fb = {family(a) for a in A}, {family(b) for b in B}
    base = {"avertissement": AVERT, "a": {"debut": iso(min(x.start for x in A)), "plateformes": sorted({x.platform for x in A})}, "b": {"debut": iso(min(x.start for x in B)), "plateformes": sorted({x.platform for x in B})},
            "bbox": bbox4326, "limites": []}
    ratio = (bb[3] - bb[1]) / (bb[2] - bb[0])
    w, h = (820, max(1, int(820 * ratio))) if ratio <= 1 else (max(1, int(820 / ratio)), 820)
    if fa != fb or len(fa) != 1 or next(iter(fa)) not in ("s2", "s1", "l8"):
        ims = []
        for g in (A, B):
            if g[0].display not in ("cog", "wms"):
                raise render.RenduIndisponible("L'une des deux images n'a pas de rendu comparable.")
            ims.append(uri(await render.image(g[0], g[0].variants[0]["key"], bb, w, h)))
        return {**base, "mode": "visuel", "image_a": ims[0], "image_b": ims[1], "limites": ["Capteurs ou produits différents : comparaison à l'œil seulement, sans calcul d'écart. Les couleurs et la finesse ne sont pas comparables."]}
    fam = next(iter(fa))
    a, b = await asyncio.gather(stack(A, bb, w, h), stack(B, bb, w, h))
    ok = clear(a, fam) & clear(b, fam)
    lat = (bbox4326[1] + bbox4326[3]) / 2
    px = (bb[2] - bb[0]) / w * np.cos(np.radians(lat))
    km2 = px * px / 1e6
    n = int(ok.sum())
    r = {**base, "mode": "calcul", "image_a": uri(render.png(a["rgb"], a["mask"])), "image_b": uri(render.png(b["rgb"], b["mask"])), "pas_m": round(float(px), 1),
         "part_comparable": round(100 * n / ok.size, 1), "surface_comparable_km2": round(n * km2, 1), "classes": []}
    lim = [f"Analyse calculée à {px:.0f} m par pixel pour cette emprise. Les changements plus petits ne sont pas détectés. Réduisez la zone pour gagner en finesse."]
    if n < 0.02 * ok.size:
        r["limites"] = lim + ["Trop peu de surface dégagée et commune aux deux dates : aucune statistique n'est produite."]
        return r
    ov = np.zeros((h, w, 3), "uint8")
    show = np.zeros((h, w), bool)

    def cls(mask, name, desc, col):
        mask = mask & ok & ~show
        ov[mask] = col
        show[mask] = True
        r["classes"].append({"nom": name, "description": desc, "couleur": "#%02x%02x%02x" % col, "km2": round(float(mask.sum() * km2), 2), "part": round(100 * float(mask.sum()) / n, 2)})
    with np.errstate(all="ignore"):
        if fam == "s1":
            d = 10 * np.log10(b["vv"] / a["vv"])
            cls(d > 3, "Signal radar renforcé", "Rétrodiffusion plus forte de plus de 3 dB", (240, 160, 60))
            cls(d < -3, "Signal radar affaibli", "Rétrodiffusion plus faible de plus de 3 dB", (70, 170, 240))
            r["indicateurs"] = [{"nom": "Écart médian (dB)", "valeur": round(float(np.median(d[ok])), 2)}]
            if len({(x.extra.get("orbit_state"), x.extra.get("relative_orbit")) for x in A + B}) > 1:
                lim.append("Les deux passages radar ont des orbites différentes. L'angle de vue change le signal : une grande part des écarts peut venir de là.")
        else:
            def nd(x, y):
                return np.clip((x - y) / np.where(np.abs(x + y) < 1e-4, np.nan, x + y), -1, 1)
            va, vb, wa, wb = nd(a["nir"], a["red"]), nd(b["nir"], b["red"]), nd(a["green"], a["nir"]), nd(b["green"], b["nir"])
            br = (b["red"] + b["green"]) / 2 - (a["red"] + a["green"]) / 2
            cls((wa <= 0) & (wb > 0.05), "Eau apparue", "Indice d'eau (NDWI) devenu positif", (60, 150, 255))
            cls((wa > 0.05) & (wb <= 0), "Eau disparue", "Indice d'eau (NDWI) devenu négatif", (190, 120, 255))
            cls(vb - va < -0.15, "Végétation en baisse", "Indice de végétation (NDVI) en baisse de plus de 0,15", (255, 120, 70))
            cls(vb - va > 0.15, "Végétation en hausse", "Indice de végétation (NDVI) en hausse de plus de 0,15", (90, 210, 110))
            cls(br < -0.06, "Surface assombrie", "Réflectance visible en baisse de plus de 0,06. Causes possibles : humidité, ombre, brûlis, brume dissipée", (225, 60, 130))
            cls(br > 0.06, "Surface éclaircie", "Réflectance visible en hausse de plus de 0,06. Causes possibles : poussière, voile nuageux, sol nu", (240, 225, 110))
            r["indicateurs"] = [{"nom": "NDVI médian", "avant": round(float(np.nanmedian(va[ok])), 3), "apres": round(float(np.nanmedian(vb[ok])), 3)},
                                {"nom": "Surface en eau (NDWI > 0,05), km²", "avant": round(float(((wa > .05) & ok).sum() * km2), 1), "apres": round(float(((wb > .05) & ok).sum() * km2), 1)}]
            lim.append("Nuages, cirrus et ombres sont exclus d'après la classification du fournisseur, qui en laisse passer. Un voile résiduel ou la brume peut créer de faux écarts.")
            lim.append("À quelques jours d'intervalle, une forte variation de végétation est peu plausible. Elle peut venir de l'angle de vue, de la brume ou de plantes flottantes déplacées par le vent.")
    r["part_changee"] = round(100 * float(show.sum()) / n, 2)
    r["ecarts"] = uri(render.png(ov, show))
    r["limites"] = lim
    return r
