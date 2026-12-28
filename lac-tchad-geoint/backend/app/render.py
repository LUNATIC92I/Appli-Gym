"""Lecture des images officielles : COG (Sentinel-2, Landsat, Sentinel-1 RTC), WMS EUMETSAT, WMTS NASA."""
import asyncio
import io
import os
import time
from collections import OrderedDict
from datetime import timedelta

for k, v in {"GDAL_DISABLE_READDIR_ON_OPEN": "EMPTY_DIR", "CPL_VSIL_CURL_ALLOWED_EXTENSIONS": ".tif,.TIF,.tiff", "GDAL_HTTP_MULTIPLEX": "YES", "GDAL_HTTP_VERSION": "2",
             "GDAL_HTTP_MERGE_CONSECUTIVE_RANGES": "YES", "VSI_CACHE": "TRUE", "VSI_CACHE_SIZE": "5000000", "GDAL_CACHEMAX": "256", "GDAL_HTTP_MAX_RETRY": "3",
             "GDAL_HTTP_RETRY_DELAY": "1", "GDAL_HTTP_TIMEOUT": "40", "GDAL_INGESTED_BYTES_AT_OPEN": "32768"}.items():
    os.environ.setdefault(k, v)

import mercantile  # noqa: E402
import numpy as np  # noqa: E402
import rasterio  # noqa: E402
from PIL import Image  # noqa: E402
from rasterio.enums import Resampling  # noqa: E402
from rasterio.transform import from_bounds  # noqa: E402
from rasterio.vrt import WarpedVRT  # noqa: E402

from .models import Acquisition  # noqa: E402
from .net import check, get_json, request, stac_search  # noqa: E402
from .sources import eumetsat  # noqa: E402

E84 = "https://earth-search.aws.element84.com/v1"
MPC = "https://planetarycomputer.microsoft.com/api"
OLCI = {"Sentinel-3A": "copernicus:sentinel3a_olci_l1_rgb_fullres", "Sentinel-3B": "copernicus:sentinel3b_olci_l1_rgb_fullres"}
_assets: dict[str, dict] = {}
_tokens: dict[str, tuple[float, str]] = {}
_cache: OrderedDict[tuple, bytes] = OrderedDict()
_locks: dict[str, asyncio.Lock] = {}


class RenduIndisponible(Exception):
    pass


def png(rgb: np.ndarray, mask: np.ndarray) -> bytes:
    b = io.BytesIO()
    Image.fromarray(np.dstack([rgb, np.where(mask, 255, 0).astype("uint8")]), "RGBA").save(b, "PNG", compress_level=3)
    return b.getvalue()


EMPTY = png(np.zeros((1, 1, 3), "uint8"), np.zeros((1, 1), bool))


async def _token(col: str) -> str:
    if col not in _tokens or _tokens[col][0] < time.time():
        _tokens[col] = (time.time() + 1500, (await get_json(f"{MPC}/sas/v1/token/{col}"))["token"])
    return _tokens[col][1]


async def assets(a: Acquisition) -> dict:
    """Trouve la copie COG publique du produit officiel. Le lien repose sur l'identifiant du produit, jamais sur une simple proximite de date."""
    async with _locks.setdefault(a.id, asyncio.Lock()):
        if a.id not in _assets:
            _assets[a.id] = await _find(a)
        r = _assets[a.id]
    if r.get("token"):
        t = await _token(r["token"])
        return {**r, "href": {k: f"{v}?{t}" for k, v in r["href"].items()}}
    return r


async def _find(a: Acquisition) -> dict:
    if a.source == "cdse" and "sentinel-2-l2a" in a.id:
        t = a.product_id.split("_")
        day = a.start.strftime("%Y-%m-%d")
        fs = await stac_search(E84, {"collections": ["sentinel-2-c1-l2a"], "datetime": f"{day}T00:00:00Z/{day}T23:59:59Z", "query": {"grid:code": {"eq": f"MGRS-{t[5][1:]}"}}})
        same = [f for f in fs if f["properties"].get("s2:product_uri", "").removesuffix(".SAFE") == a.product_id]
        exact = bool(same)
        # repli admis seulement pour la meme prise de vue (satellite, heure et tuile identiques), retraitee
        same = same or [f for f in fs if f["properties"].get("s2:product_uri", "").split("_")[0:3:2] == [t[0], t[2]]]
        if not same:
            raise RenduIndisponible("Copie COG publique de ce produit introuvable.")
        f = same[0]
        k = ("visual", "red", "green", "blue", "nir", "nir08", "swir16", "swir22", "scl")
        band = f["assets"]["red"].get("raster:bands", [{}])[0]
        return {"href": {x: check(f["assets"][x]["href"]) for x in k if x in f["assets"]}, "exact": exact, "host": "Element 84 / AWS", "item": f["id"], "uri": f["properties"].get("s2:product_uri"),
                "tile_time": f["properties"]["datetime"], "scale": band.get("scale", 0.0001), "offset": band.get("offset", -0.1), "item_url": f"{E84}/collections/sentinel-2-c1-l2a/items/{f['id']}"}
    if a.source == "cdse" and "sentinel-1" in a.id:
        col, iid = "sentinel-1-rtc", a.extra["s1_base"] + "_rtc"
    elif a.source == "usgs" and a.extra.get("mpc_id"):
        col, iid = "landsat-c2-l2", a.extra["mpc_id"]
    else:
        raise RenduIndisponible(a.display_note or "Pas de rendu public.")
    url = f"{MPC}/stac/v1/collections/{col}/items/{iid}"
    try:
        f = await get_json(url)
    except Exception as e:
        raise RenduIndisponible("Copie publique de ce produit introuvable ou pas encore publiée.") from e
    return {"href": {k: check(v["href"]) for k, v in f["assets"].items() if k in ("vv", "vh", "red", "green", "blue", "nir08", "qa_pixel")}, "exact": True, "host": "Microsoft Planetary Computer",
            "item": f["id"], "token": col, "scale": 0.0000275, "offset": -0.2, "item_url": url}


_ovr: dict[str, tuple[float, list[int]]] = {}


def open_scaled(url: str, bbox: tuple, w: int):
    """Ouvre l'apercu interne adapte a l'echelle demandee. Sans cela, une vue large relirait tout le fichier a pleine resolution."""
    key = url.split("?")[0]
    if key not in _ovr:
        with rasterio.open(url) as s:
            _ovr[key] = (abs(s.res[0]), s.overviews(1))
    res, ov = _ovr[key]
    y = (bbox[1] + bbox[3]) / 2
    ground = (bbox[2] - bbox[0]) / w / float(np.cosh(y / 6378137))
    lv = [i for i, f in enumerate(ov) if f * res <= ground * 1.05]
    return rasterio.open(url, overview_level=lv[-1]) if lv else rasterio.open(url)


def read(url: str, bbox: tuple, w: int, h: int, crs="EPSG:3857", res=Resampling.bilinear, nodata=None) -> np.ma.MaskedArray:
    with open_scaled(url, bbox, w) as s:
        nd = s.nodata if s.nodata is not None else nodata
        with WarpedVRT(s, crs=crs, transform=from_bounds(*bbox, w, h), width=w, height=h, resampling=res, src_nodata=nd, nodata=nd) as v:
            return v.read(masked=True)


def describe(url: str) -> dict:
    with rasterio.open(url) as s:
        return {"crs": s.crs.to_string() if s.crs else None, "resolution": round(abs(s.res[0]), 3), "taille": [s.width, s.height], "bandes": s.count, "type": s.dtypes[0]}


BANDS = {"infrarouge": ("nir", "red", "green"), "swir": ("swir22", "nir08", "red")}


def compose(r: dict, a: Acquisition, variant: str, bbox, w, h) -> tuple[np.ndarray, np.ndarray]:
    href = r["href"]
    if a.sensor == "radar":
        v = read(href["vh" if variant == "vh" else "vv"], bbox, w, h, nodata=-32768)[0]
        m = ~np.ma.getmaskarray(v) & (v.data > 0)
        lo, hi = (-32, -8) if variant == "vh" else (-25, 0)
        db = 10 * np.log10(np.where(m, v.data, 1))
        g = (np.clip((db - lo) / (hi - lo), 0, 1) * 255).astype("uint8")
        return np.dstack([g] * 3), m
    if a.source == "cdse" and variant == "visual":
        v = read(href["visual"], bbox, w, h, nodata=0)
        return np.moveaxis(v.data, 0, 2).astype("uint8"), ~np.ma.getmaskarray(v).all(axis=0)
    names = ("red", "green", "blue") if variant == "visual" else BANDS[variant]
    names = [("nir08" if n == "nir" and "nir" not in href else n) for n in names]
    out, mk = [], None
    for n in names:
        v = read(href[n], bbox, w, h, nodata=0)[0]
        out.append((np.clip((v.data * r["scale"] + r["offset"]) / 0.3, 0, 1) * 255).astype("uint8"))
        m = ~np.ma.getmaskarray(v)
        mk = m if mk is None else mk & m
    return np.dstack(out), mk


async def image(a: Acquisition, variant: str, bbox: tuple, w: int, h: int) -> bytes:
    """Image PNG d'une acquisition sur une emprise EPSG:3857."""
    if a.variants and variant not in [v["key"] for v in a.variants]:
        raise KeyError(variant)
    if a.display == "cog":
        r = await assets(a)
        return png(*await asyncio.to_thread(compose, r, a, variant, bbox, w, h))
    if a.display == "wms":
        layer = eumetsat.LAYERS[variant] if a.source == "eumetsat" else OLCI[a.platform]
        return await eumetsat.getmap(layer, a.start, bbox, w, h)
    if a.display == "gibs":
        q = await request("GET", "https://gibs.earthdata.nasa.gov/wms/epsg3857/best/wms.cgi", params={"SERVICE": "WMS", "VERSION": "1.3.0", "REQUEST": "GetMap", "LAYERS": a.extra["layer"], "STYLES": "", "CRS": "EPSG:3857",
                          "BBOX": ",".join(f"{v:.3f}" for v in bbox), "WIDTH": w, "HEIGHT": h, "FORMAT": "image/png", "TIME": f"{a.start:%Y-%m-%d}"})
        return q.content
    raise RenduIndisponible(a.display_note or "Pas de rendu public.")


async def mosaic(items: list[Acquisition], variant: str, bbox: tuple, w: int, h: int) -> bytes:
    """Assemble les tuiles d'un seul et meme passage. Le melange de deux dates est refuse."""
    if len({(a.platform, a.product, a.start.date()) for a in items}) != 1 or max(a.start for a in items) - min(a.start for a in items) > timedelta(minutes=15):
        raise RenduIndisponible("Les images n'appartiennent pas au même passage.")
    parts = await asyncio.gather(*(image(a, variant, bbox, w, h) for a in items), return_exceptions=True)
    ok = [p for p in parts if isinstance(p, bytes)]
    if not ok:
        raise next(p for p in parts if isinstance(p, BaseException))
    out = Image.new("RGBA", (w, h))
    for p in ok:
        out.alpha_composite(Image.open(io.BytesIO(p)).convert("RGBA"))
    b = io.BytesIO()
    out.save(b, "PNG", compress_level=3)
    return b.getvalue()


async def tile(a: Acquisition, variant: str, z: int, x: int, y: int) -> bytes:
    k = (a.id, variant, z, x, y)
    if k in _cache:
        _cache.move_to_end(k)
        return _cache[k]
    if a.display == "gibs":
        r = await request("GET", f"https://gibs.earthdata.nasa.gov/wmts/epsg3857/best/{a.extra['layer']}/default/{a.start:%Y-%m-%d}/GoogleMapsCompatible_Level{a.max_native_zoom}/{z}/{y}/{x}.jpg")
        b = r.content
    else:
        t = mercantile.xy_bounds(x, y, z)
        b = await image(a, variant, (t.left, t.bottom, t.right, t.top), 256, 256)
    _cache[k] = b
    if len(_cache) > 3000:
        _cache.popitem(last=False)
    return b


async def olci_authentic(a: Acquisition, bb: tuple) -> bool:
    """Le WMS arrondit a l'heure la plus proche : l'image doit differer des orbites voisines."""
    f = []
    for d in (0, -101, 101):
        f.append(eumetsat.fingerprint(await eumetsat.getmap(OLCI[a.platform], a.start + timedelta(minutes=d), bb, 160, 160)))
    return bool(f[0]) and f[0] not in f[1:]
