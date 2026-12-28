"""Copernicus Data Space Ecosystem : catalogue officiel Sentinel-1, 2 et 3 (recherche sans compte)."""
from urllib.parse import quote

from ..models import Acquisition, iso, utc
from ..net import get_json, stac_search

ROOT = "https://stac.dataspace.copernicus.eu/v1"
NAME = "Copernicus Data Space Ecosystem"
COLS = {
    "sentinel-1-grd": ("SAR bande C", "radar", 10, "Sentinel-1 GRD"),
    "sentinel-2-l2a": ("MSI", "optique", 10, "Sentinel-2 niveau 2A"),
    "sentinel-2-l1c": ("MSI", "optique", 10, "Sentinel-2 niveau 1C"),
    "sentinel-3-olci-1-efr-ntc": ("OLCI", "optique", 300, "Sentinel-3 OLCI, pleine résolution, différé"),
    "sentinel-3-olci-1-efr-nrt": ("OLCI", "optique", 300, "Sentinel-3 OLCI, pleine résolution, temps quasi réel"),
    "sentinel-3-sl-1-rbt-ntc": ("SLSTR", "thermique", 500, "Sentinel-3 SLSTR, différé"),
    "sentinel-3-sl-1-rbt-nrt": ("SLSTR", "thermique", 500, "Sentinel-3 SLSTR, temps quasi réel"),
}


def normalise(f: dict) -> Acquisition:
    p, c, name = f["properties"], f["collection"], f["id"]
    inst, sensor, res, prod = COLS[c]
    a = f["assets"]
    dl = next((a[k]["href"] for k in ("Product", "product") if k in a), None)
    s, e = utc(p.get("start_datetime") or p["datetime"]), utc(p.get("end_datetime") or p["datetime"])
    s1, s2, s3 = "sentinel-1" in c, "sentinel-2" in c, "sentinel-3" in c
    proc, note, disp, dn, var, tn, z = [], [], "aucun", "", [], "", 9
    if s1:
        disp, z = "cog", 14
        dn = "Affichage : dérivé RTC (correction radiométrique et de terrain) diffusé par Microsoft Planetary Computer à partir de ce même produit GRD."
        proc = ["Produit officiel GRD : détection, multivue et projection au sol par l'ESA",
                "Affichage : rétrodiffusion VV convertie en décibels, étirée de -25 à 0 dB, en niveaux de gris"]
        note = ["Le radar traverse les nuages. Une image radar n'est pas une photographie : l'eau calme est sombre, les surfaces rugueuses sont claires."]
        var = [{"key": "vv", "label": "Polarisation VV"}, {"key": "vh", "label": "Polarisation VH"}]
    elif s2:
        z, tn = 14, "Heure de début de la prise de vue (datatake). La tuile est survolée quelques minutes plus tard : voir l'heure de tuile dans la vérification."
        proc = ["Correction atmosphérique Sen2Cor par l'ESA" if c.endswith("l2a") else "Réflectance au sommet de l'atmosphère", "Orthorectification par l'ESA"]
        if c.endswith("l2a"):
            disp = "cog"
            dn = "Affichage : fichiers COG publics Element 84 / AWS, rattachés au même produit ESA par son identifiant."
            proc.append("Affichage : composition couleur naturelle fournie avec le produit (TCI)")
            var = [{"key": "visual", "label": "Couleur naturelle"}, {"key": "infrarouge", "label": "Proche infrarouge"}, {"key": "swir", "label": "Infrarouge moyen (12, 8A, 4)"}]
    elif "olci" in c:
        disp = "wms"
        dn = "Affichage : composition RGB publiée par EUMETSAT (EUMETView) à partir du passage du même satellite."
        proc = ["Étalonnage radiométrique de niveau 1B par EUMETSAT", "Affichage : composition RGB des bandes Oa08, Oa06, Oa02, sans correction atmosphérique"]
        var = [{"key": "rgb", "label": "Couleur (Oa08, Oa06, Oa02)"}]
    else:
        proc = ["Étalonnage de niveau 1B par EUMETSAT"]
        dn = "Pas de rendu public direct : fichier à télécharger depuis la source officielle."
    if s3:
        tn = "Début de la trame de 3 minutes. Le lac est survolé pendant cette trame."
    base = "_".join(name.split("_")[:8]) if s1 else name
    return Acquisition(
        id=f"cdse:{c}:{name}", source="cdse", source_name=NAME, platform=p.get("platform", "").replace("sentinel-", "Sentinel-").upper().replace("SENTINEL", "Sentinel"),
        instrument=inst, sensor=sensor, product=prod, product_id=name, start=s, end=e, time_note=tn,
        published=utc(p["published"]) if p.get("published") else None, resolution_m=res,
        resolution_note="Pas d'échantillonnage. Résolution réelle d'environ 20 m." if s1 else "Au nadir" if s3 else "Bandes visibles et proche infrarouge",
        crs=p.get("proj:code"), cloud_cover=p.get("eo:cloud_cover") if s2 else None, geometry=f["geometry"],
        official_url=f"https://browser.dataspace.copernicus.eu/?zoom=9&lat=13.2&lng=14.2&fromTime={quote(iso(s)[:10] + 'T00:00:00.000Z')}&toTime={quote(iso(s)[:10] + 'T23:59:59.999Z')}",
        catalog_url=f"{ROOT}/collections/{c}/items/{name}", download_url=dl,
        download_access="Compte gratuit Copernicus Data Space", display=disp, display_note=dn, variants=var, max_native_zoom=z,
        processing=proc, notes=note,
        extra={"collection": c, "created": p.get("created"), "relative_orbit": p.get("sat:relative_orbit"), "orbit_state": p.get("sat:orbit_state"),
               "processing_version": p.get("processing:version"), "s1_base": base if s1 else None,
               "odata_id": dl.split("(")[1].split(")")[0] if dl and "(" in dl else None})


async def search(aoi: dict, start, end) -> list[Acquisition]:
    fs = await stac_search(ROOT, {"collections": list(COLS), "intersects": aoi, "datetime": f"{iso(start)}/{iso(end)}"})
    return dedupe([normalise(f) for f in fs])


def dedupe(items: list[Acquisition]) -> list[Acquisition]:
    """Un meme passage peut exister en temps reel et en differe, ou en L1C et L2A : on garde le niveau le plus abouti.

    Deux produits L2A de la meme tuile et de la meme heure sont conserves : ce sont deux segments complementaires.
    """
    groups: dict[tuple, list[tuple[int, Acquisition]]] = {}
    for a in items:
        c = a.extra["collection"]
        if "sentinel-3" in c:
            k, rank = (a.platform, a.instrument, round(a.start.timestamp() / 60)), 1 if c.endswith("ntc") else 0
        elif "sentinel-2" in c:
            t = a.product_id.split("_")
            k, rank = (t[0], t[2], t[5]), 1 if c.endswith("l2a") else 0
        else:
            k, rank = (a.id,), 0
        groups.setdefault(k, []).append((rank, a))
    return [a for g in groups.values() for r, a in g if r == max(x for x, _ in g)]


async def get(ident: str) -> Acquisition:
    c, name = ident.split(":", 1)
    if c not in COLS or not name.replace("_", "").replace("-", "").replace(".", "").isalnum():
        raise ValueError("identifiant inconnu")
    return normalise(await get_json(f"{ROOT}/collections/{c}/items/{name}"))


async def checksum(a: Acquisition) -> dict | None:
    if not a.extra.get("odata_id"):
        return None
    d = await get_json(f"https://catalogue.dataspace.copernicus.eu/odata/v1/Products({a.extra['odata_id']})")
    r = {c["Algorithm"]: c["Value"] for c in d.get("Checksum", []) if c.get("Value")}
    return {**r, "nom": d.get("Name", ""), "publication": d.get("PublicationDate", ""), "debut": d.get("ContentDate", {}).get("Start", "")}
