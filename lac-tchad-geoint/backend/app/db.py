"""Archive PostGIS : emprises, metadonnees et journal des recherches. Facultative : sans DATABASE_URL, la consultation reste possible."""
import json
import logging

from psycopg.rows import dict_row
from psycopg_pool import AsyncConnectionPool

from .config import secret, settings
from .models import Acquisition, SearchRequest, SourceStatus

log = logging.getLogger("geoint.db")
_pool: AsyncConnectionPool | None = None


async def open_pool() -> None:
    global _pool
    url = secret(settings.database_url)
    if not url:
        return
    p = AsyncConnectionPool(url, min_size=1, max_size=6, open=False, kwargs={"row_factory": dict_row})
    try:
        await p.open(wait=True, timeout=10)
        _pool = p
    except Exception as e:
        log.warning("PostGIS indisponible : %s", type(e).__name__)
        await p.close()


async def close_pool() -> None:
    if _pool:
        await _pool.close()


def ready() -> bool:
    return _pool is not None


async def store(q: SearchRequest, items: list[Acquisition], st: list[SourceStatus]) -> None:
    if not _pool:
        return
    try:
        async with _pool.connection() as c, c.cursor() as k:
            await k.execute("""INSERT INTO recherche(zone, debut, fin, criteres, nb_resultats, etat_sources)
                VALUES (ST_Multi(ST_SetSRID(ST_GeomFromGeoJSON(%s),4326)),%s,%s,%s,%s,%s) RETURNING id""",
                            (json.dumps(q.aoi), q.start, q.end, q.model_dump_json(include={"sensors", "platforms", "max_resolution_m", "max_cloud"}), len(items), json.dumps([s.model_dump(mode="json") for s in st])))
            rid = (await k.fetchone())["id"]
            await k.executemany("""INSERT INTO acquisition(id, source, satellite, instrument, type_capteur, produit, capture, resolution_m, nuages, scr, emprise, url_catalogue, metadonnees)
                VALUES (%s,%s,%s,%s,%s,%s,tstzrange(%s,%s,'[]'),%s,%s,%s,ST_Multi(ST_CollectionExtract(ST_MakeValid(ST_SetSRID(ST_GeomFromGeoJSON(%s),4326)),3)),%s,%s)
                ON CONFLICT (id) DO UPDATE SET metadonnees=EXCLUDED.metadonnees, nuages=EXCLUDED.nuages, publication=EXCLUDED.publication, vu_le=now()""",
                                [(a.id, a.source, a.platform, a.instrument, a.sensor, a.product_id, a.start, a.end, a.resolution_m, a.cloud_cover, a.crs, json.dumps(a.geometry), a.catalog_url, a.model_dump_json(exclude={"geometry"})) for a in items])
            await k.executemany("UPDATE acquisition SET publication=%s WHERE id=%s", [(a.published, a.id) for a in items if a.published])
            await k.executemany("INSERT INTO recherche_acquisition VALUES (%s,%s) ON CONFLICT DO NOTHING", [(rid, a.id) for a in items])
    except Exception as e:
        log.warning("archivage impossible : %s", type(e).__name__)


async def history(limit: int = 50) -> list[dict]:
    async with _pool.connection() as c:
        r = await c.execute("SELECT id, demandee_le, debut, fin, criteres, nb_resultats, ST_AsGeoJSON(zone)::json AS zone FROM recherche ORDER BY id DESC LIMIT %s", (limit,))
        return await r.fetchall()


async def archive(aoi: dict, start, end) -> list[dict]:
    """Interrogation spatiale et temporelle de l'archive locale, sans appel exterieur."""
    async with _pool.connection() as c:
        r = await c.execute("""WITH z AS (SELECT ST_SetSRID(ST_GeomFromGeoJSON(%s),4326) g)
            SELECT a.id, a.satellite, a.produit, lower(a.capture) AS debut, a.publication, a.resolution_m, a.nuages, a.vu_le,
                   round((100*ST_Area(ST_Intersection(a.emprise,z.g))/ST_Area(z.g))::numeric,1)::float AS couverture
            FROM acquisition a, z WHERE a.capture && tstzrange(%s,%s,'[]') AND ST_Intersects(a.emprise,z.g) ORDER BY lower(a.capture) LIMIT 1000""", (json.dumps(aoi), start, end))
        return await r.fetchall()
