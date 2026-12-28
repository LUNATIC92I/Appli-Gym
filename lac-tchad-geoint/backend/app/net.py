"""Client HTTP unique : liste blanche d'hotes, delais, nouvelles tentatives."""
import asyncio
from urllib.parse import urlparse

import httpx

ALLOWED = {
    "stac.dataspace.copernicus.eu", "catalogue.dataspace.copernicus.eu", "datahub.creodias.eu",
    "identity.dataspace.copernicus.eu", "sh.dataspace.copernicus.eu", "landsatlook.usgs.gov",
    "cmr.earthdata.nasa.gov", "gibs.earthdata.nasa.gov", "view.eumetsat.int",
    "earth-search.aws.element84.com", "e84-earth-search-sentinel-data.s3.us-west-2.amazonaws.com",
    "planetarycomputer.microsoft.com", "sentinel1euwestrtc.blob.core.windows.net", "landsateuwest.blob.core.windows.net",
    "api.planet.com", "api.maxar.com", "earthengine.googleapis.com",
}
_client: httpx.AsyncClient | None = None


def client() -> httpx.AsyncClient:
    global _client
    if _client is None:
        _client = httpx.AsyncClient(timeout=httpx.Timeout(40, connect=10), follow_redirects=False,
                                    limits=httpx.Limits(max_connections=40),
                                    headers={"User-Agent": "geoint-consultation/1.0"})
    return _client


async def close() -> None:
    global _client
    if _client:
        await _client.aclose()
        _client = None


def check(url: str) -> str:
    u = urlparse(url)
    if u.scheme != "https" or u.hostname not in ALLOWED:
        raise ValueError(f"hôte non autorisé : {u.hostname}")
    return url


async def request(method: str, url: str, tries: int = 3, **kw) -> httpx.Response:
    check(url)
    for i in range(tries):
        try:
            r = await client().request(method, url, **kw)
            if r.status_code in (429, 500, 502, 503, 504) and i < tries - 1:
                await asyncio.sleep(0.8 * 2**i)
                continue
            r.raise_for_status()
            return r
        except httpx.TransportError:
            if i == tries - 1:
                raise
            await asyncio.sleep(0.8 * 2**i)
    raise RuntimeError("inaccessible")


async def get_json(url: str, **kw):
    return (await request("GET", url, **kw)).json()


async def stac_search(root: str, body: dict, limit: int = 100, pages: int = 6) -> list[dict]:
    """Recherche STAC avec pagination complete : un resultat tronque fausserait un constat d'absence."""
    out, url, payload = [], f"{root}/search", {**body, "limit": limit}
    for _ in range(pages):
        d = (await request("POST", url, json=payload)).json()
        out += d.get("features", [])
        nxt = next((x for x in d.get("links", []) if x.get("rel") == "next"), None)
        if not nxt or not d.get("features"):
            return out
        if nxt.get("method", "GET").upper() == "POST":
            payload = {**payload, **nxt["body"]} if nxt.get("merge") else nxt.get("body", payload)
            url = nxt["href"]
        else:
            d = await get_json(nxt["href"])
            out += d.get("features", [])
            return out
    raise RuntimeError("trop de résultats : réduisez la zone ou la période")
