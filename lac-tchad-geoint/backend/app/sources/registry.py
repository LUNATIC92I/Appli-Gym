import asyncio
from datetime import datetime, timezone

import httpx
from shapely.geometry import shape

from ..models import Acquisition, SearchRequest, SourceStatus
from . import cdse, commercial, eumetsat, nasa, usgs

SOURCES = {
    "cdse": ("Copernicus Data Space (Sentinel-1, 2, 3)", cdse.search, cdse.ROOT),
    "usgs": ("USGS (Landsat 8 et 9)", usgs.search, usgs.ROOT),
    "nasa": ("NASA Worldview (MODIS, VIIRS, PACE)", nasa.search, nasa.CMR),
    "eumetsat": ("EUMETSAT (Meteosat MTG)", eumetsat.search, eumetsat.WMS),
    "planet": ("Planet Labs", commercial.planet, "https://api.planet.com/data/v1"),
    "maxar": ("Maxar (Vantor)", commercial.maxar, "https://api.maxar.com/discovery/v1"),
    "sentinelhub": ("Sentinel Hub", commercial.sentinelhub, "https://sh.dataspace.copernicus.eu"),
    "gee": ("Google Earth Engine", commercial.gee, "https://earthengine.googleapis.com"),
}
GETTERS = {"cdse": cdse.get, "usgs": usgs.get, "nasa": nasa.get, "eumetsat": eumetsat.get}


async def _run(key: str, q: SearchRequest) -> tuple[SourceStatus, list[Acquisition]]:
    name, fn, url = SOURCES[key]
    st = dict(source=key, name=name, url=url, queried_at=datetime.now(timezone.utc))
    try:
        r = await asyncio.wait_for(fn(q.aoi, q.start, q.end), 100)
        msg = "Non interrogé au-delà de 24 heures (une image toutes les 10 minutes)." if key == "eumetsat" and (q.end - q.start).total_seconds() > 86400 else "Accès valide. Les images Sentinel sont listées par Copernicus." if key == "sentinelhub" else ""
        return SourceStatus(status="ok", message=msg, **st), r
    except commercial.CleManquante as e:
        return SourceStatus(status="cle_manquante", message=f"Source non interrogée : variable {e} absente.", **st), []
    except httpx.HTTPStatusError as e:
        return SourceStatus(status="erreur", message=f"Réponse HTTP {e.response.status_code}", **st), []
    except Exception as e:  # une source en panne ne doit pas masquer les autres
        return SourceStatus(status="erreur", message=f"{type(e).__name__} : source injoignable ou réponse invalide", **st), []


async def search(q: SearchRequest) -> tuple[list[Acquisition], list[SourceStatus]]:
    res = await asyncio.gather(*(_run(k, q) for k in SOURCES))
    g, out = shape(q.aoi), []
    for st, items in res:
        for a in items:
            f = shape(a.geometry)
            f = f if f.is_valid else f.buffer(0)
            # controle independant du filtre des catalogues : recouvrement temporel et spatial
            if a.end < q.start or a.start > q.end or not f.intersects(g):
                continue
            if a.source == "eumetsat" and a.end > q.end:
                continue
            a.aoi_coverage = round(100 * f.intersection(g).area / g.area, 1)
            st.count += 1
            out.append(a)
    keep = [a for a in out if a.sensor in q.sensors and (not q.platforms or a.platform in q.platforms) and (q.max_resolution_m is None or a.resolution_m <= q.max_resolution_m)
            and (q.max_cloud is None or a.cloud_cover is None or a.cloud_cover <= q.max_cloud)]
    return sorted(keep, key=lambda a: (a.start, a.resolution_m)), [s for s, _ in res]


async def get(ident: str) -> Acquisition:
    src, _, rest = ident.partition(":")
    if src not in GETTERS or len(ident) > 300:
        raise KeyError(ident)
    return await GETTERS[src](rest)
