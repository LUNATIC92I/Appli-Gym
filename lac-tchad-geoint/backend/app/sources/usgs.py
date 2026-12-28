"""USGS LandsatLook : catalogue STAC officiel Landsat 8 et 9."""
from ..models import Acquisition, iso, utc
from ..net import get_json, stac_search

ROOT = "https://landsatlook.usgs.gov/stac-server"
NAME = "USGS (Landsat Collection 2)"


def normalise(f: dict) -> Acquisition:
    p, c, name = f["properties"], f["collection"], f["id"]
    l2 = c.endswith("-sr")
    s = utc(p["datetime"])
    prod = name.removesuffix("_SR")
    t = prod.split("_")
    return Acquisition(
        id=f"usgs:{c}:{name}", source="usgs", source_name=NAME, platform=p["platform"].replace("LANDSAT_", "Landsat "), instrument="OLI et TIRS",
        sensor="optique", product="Landsat Collection 2 " + ("niveau 2" if l2 else "niveau 1"), product_id=prod, start=s, end=s,
        time_note="Heure du centre de la scène.", published=utc(p["created"]) if p.get("created") else None, resolution_m=30,
        resolution_note="15 m en panchromatique", crs=f"EPSG:{p['proj:epsg']}" if p.get("proj:epsg") else None, cloud_cover=p.get("eo:cloud_cover"),
        geometry=f["geometry"], official_url=f"https://landsatlook.usgs.gov/stac-browser/collections/{c}/items/{name}",
        catalog_url=f"{ROOT}/collections/{c}/items/{name}", download_url="https://earthexplorer.usgs.gov/", download_access="Compte gratuit USGS EarthExplorer",
        display="cog" if l2 else "aucun", max_native_zoom=13,
        display_note="Affichage : copie du même produit USGS hébergée par Microsoft Planetary Computer." if l2 else "Le niveau 2 de cette scène n'est pas encore publié. Rendu disponible après publication par l'USGS.",
        variants=[{"key": "visual", "label": "Couleur naturelle"}, {"key": "infrarouge", "label": "Proche infrarouge"}] if l2 else [],
        processing=["Orthorectification par l'USGS", "Réflectance de surface (LaSRC)" if l2 else "Radiance étalonnée"] + (["Affichage : étirement linéaire de 0 à 0,3 de réflectance"] if l2 else []),
        extra={"collection": c, "path": t[2][:3], "row": t[2][3:], "mpc_id": "_".join([t[0], t[1], t[2], t[3], *t[5:]]) if l2 else None})


async def search(aoi: dict, start, end) -> list[Acquisition]:
    fs = await stac_search(ROOT, {"collections": ["landsat-c2l1", "landsat-c2l2-sr"], "intersects": aoi, "datetime": f"{iso(start)}/{iso(end)}"})
    out: dict[tuple, Acquisition] = {}
    for a in map(normalise, fs):
        k = (a.platform, a.extra["path"], a.extra["row"], a.start.date())
        if k not in out or a.display == "cog":
            out[k] = a
    return list(out.values())


async def get(ident: str) -> Acquisition:
    c, name = ident.split(":", 1)
    if c not in ("landsat-c2l1", "landsat-c2l2-sr") or not name.replace("_", "").isalnum():
        raise ValueError("identifiant inconnu")
    return normalise(await get_json(f"{ROOT}/collections/{c}/items/{name}"))
