"""NASA : trames MODIS, VIIRS et PACE (catalogue CMR), rendu Worldview/GIBS."""
import asyncio

from shapely.geometry import Polygon, mapping, shape

from ..models import Acquisition, iso, utc
from ..net import get_json

CMR = "https://cmr.earthdata.nasa.gov/search/granules.json"
NAME = "NASA Earthdata et Worldview"
# collection CMR : satellite, instrument, resolution, couche GIBS journaliere, premier chiffre d'heure
COLS = {
    "MOD021KM": ("Terra", "MODIS", 250, "MODIS_Terra_CorrectedReflectance_TrueColor"),
    "MYD021KM": ("Aqua", "MODIS", 250, "MODIS_Aqua_CorrectedReflectance_TrueColor"),
    "VNP14IMG": ("Suomi NPP", "VIIRS", 375, "VIIRS_SNPP_CorrectedReflectance_TrueColor"),
    "VJ114IMG": ("NOAA-20", "VIIRS", 375, "VIIRS_NOAA20_CorrectedReflectance_TrueColor"),
    "VJ214IMG": ("NOAA-21", "VIIRS", 375, "VIIRS_NOAA21_CorrectedReflectance_TrueColor"),
    "PACE_OCI_L1B_SCI": ("PACE", "OCI", 1200, "OCI_PACE_True_Color"),
}


def footprint(e: dict) -> dict:
    if e.get("polygons"):
        v = list(map(float, e["polygons"][0][0].split()))
        return mapping(Polygon([(v[i + 1], v[i]) for i in range(0, len(v), 2)]))
    s, w, n, ea = map(float, e["boxes"][0].split())
    return mapping(Polygon([(w, s), (ea, s), (ea, n), (w, n)]))


def normalise(sn: str, e: dict) -> Acquisition:
    pf, inst, res, layer = COLS[sn]
    s, day = utc(e["time_start"]), e.get("day_night_flag") == "DAY"
    url = f"https://cmr.earthdata.nasa.gov/search/concepts/{e['id']}.html"
    fire = sn.endswith("14IMG")
    return Acquisition(
        id=f"nasa:{sn}:{e['id']}", source="nasa", source_name=NAME, platform=pf, instrument=inst, sensor="optique" if day else "thermique",
        product=f"{sn} ({'trame de jour' if day else 'trame de nuit'})", product_id=e.get("producer_granule_id") or e["title"], start=s, end=utc(e["time_end"]),
        time_note="Début et fin de la trame. Le lac est survolé pendant cette trame.", published=None, resolution_m=res, resolution_note="Au nadir, dégradée en bord de trace",
        geometry=footprint(e), official_url=f"https://worldview.earthdata.nasa.gov/?v=12,11.5,16.5,15.5&l={layer}&t={iso(s)[:10]}", catalog_url=url,
        download_url=next((x["href"] for x in e.get("links", []) if x["rel"].endswith("/data#") and x["href"].startswith("https")), None),
        download_access="Compte gratuit NASA Earthdata", display="gibs" if day else "aucun", max_native_zoom=9 if res < 1000 else 7,
        display_note="Affichage : mosaïque journalière Worldview. Elle peut réunir plusieurs passages du même jour, donc un pixel peut provenir d'une autre trame que celle citée." if day else "Trame de nuit, sans rendu couleur.",
        variants=[{"key": "rgb", "label": "Couleur naturelle (mosaïque du jour)"}] if day else [],
        processing=["Étalonnage par la NASA"] + (["Affichage : réflectance corrigée, mosaïque journalière"] if day else []),
        notes=["Passage attesté par le produit de détection thermique de la même trame."] if fire else [],
        extra={"layer": layer, "short_name": sn})


async def search(aoi: dict, start, end) -> list[Acquisition]:
    w, s, e, n = shape(aoi).bounds

    async def one(sn):
        r = await get_json(CMR, params={"short_name": sn, "temporal": f"{iso(start)},{iso(end)}", "bounding_box": f"{w},{s},{e},{n}", "page_size": 200, "sort_key": "start_date"})
        return [normalise(sn, x) for x in r["feed"]["entry"]]
    seen, out = set(), []
    for a in [x for y in await asyncio.gather(*map(one, COLS)) for x in y]:
        if (a.platform, a.start) not in seen:
            seen.add((a.platform, a.start))
            out.append(a)
    return out


async def get(ident: str) -> Acquisition:
    sn, cid = ident.split(":", 1)
    if sn not in COLS or not cid.replace("-", "").replace("_", "").isalnum():
        raise ValueError("identifiant inconnu")
    return normalise(sn, (await get_json(CMR, params={"concept_id": cid}))["feed"]["entry"][0])
