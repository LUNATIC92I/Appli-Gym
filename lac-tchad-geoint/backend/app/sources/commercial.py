"""Sources a cle : Planet, Maxar (Vantor), Sentinel Hub, Google Earth Engine.

Sans cle, aucune donnee n'est affichee et le statut "cle manquante" est renvoye. Ces connecteurs suivent la
documentation publique des fournisseurs ; ils restent a valider avec un compte reel.
"""
import asyncio
import json
from pathlib import Path

from ..config import secret, settings
from ..models import Acquisition, iso, utc
from ..net import request


class CleManquante(Exception):
    pass


async def planet(aoi, start, end) -> list[Acquisition]:
    key = secret(settings.planet_api_key)
    if not key:
        raise CleManquante("PLANET_API_KEY")
    types = {"PSScene": (3, 15), "SkySatCollect": (0.5, 17)}
    body = {"item_types": list(types), "filter": {"type": "AndFilter", "config": [
        {"type": "GeometryFilter", "field_name": "geometry", "config": aoi},
        {"type": "DateRangeFilter", "field_name": "acquired", "config": {"gte": iso(start), "lte": iso(end)}}]}}
    d = (await request("POST", "https://api.planet.com/data/v1/quick-search", params={"_page_size": 250}, json=body, auth=(key, ""))).json()
    out = []
    for f in d["features"]:
        p, it = f["properties"], f["properties"]["item_type"]
        t = utc(p["acquired"])
        cc = p.get("cloud_cover")
        out.append(Acquisition(
            id=f"planet:{it}:{f['id']}", source="planet", source_name="Planet Labs", platform="PlanetScope" if it == "PSScene" else "SkySat", instrument=str(p.get("instrument", "")), sensor="optique",
            product=it, product_id=f["id"], start=t, end=t, published=utc(p["published"]) if p.get("published") else None, resolution_m=p.get("gsd") or types[it][0],
            crs=f"EPSG:{p['epsg_code']}" if p.get("epsg_code") else None, cloud_cover=round(cc * 100, 1) if cc is not None else None, geometry=f["geometry"],
            official_url="https://www.planet.com/explorer/", catalog_url=f["_links"]["_self"], download_access="Abonnement Planet", max_native_zoom=types[it][1],
            display_note="Métadonnées seulement. L'image s'obtient auprès de Planet, selon votre contrat.", processing=["Traitement et rendu par Planet"], extra={"item_type": it}))
    return out


async def maxar(aoi, start, end) -> list[Acquisition]:
    key = secret(settings.maxar_api_key)
    if not key:
        raise CleManquante("MAXAR_API_KEY")
    d = (await request("POST", "https://api.maxar.com/discovery/v1/search", headers={"MAXAR-API-KEY": key},
                       json={"collections": ["wv01", "wv02", "wv03-vnir", "wv04", "ge01", "lg01", "lg02"], "intersects": aoi, "datetime": f"{iso(start)}/{iso(end)}", "limit": 100})).json()
    out = []
    for f in d["features"]:
        p = f["properties"]
        t = utc(p["datetime"])
        out.append(Acquisition(
            id=f"maxar:{f['collection']}:{f['id']}", source="maxar", source_name="Maxar (Vantor)", platform=p.get("platform", f["collection"]), instrument=", ".join(p.get("instruments", [])), sensor="optique",
            product=f["collection"], product_id=f["id"], start=t, end=t, resolution_m=p.get("gsd") or 0.5, cloud_cover=p.get("eo:cloud_cover"), geometry=f["geometry"],
            official_url="https://discover.maxar.com/", catalog_url=f"https://api.maxar.com/discovery/v1/collections/{f['collection']}/items/{f['id']}", download_access="Contrat Maxar",
            display_note="Métadonnées seulement. L'image s'obtient auprès du fournisseur.", max_native_zoom=18, processing=["Voir la licence du fournisseur"]))
    return out


async def sentinelhub(aoi, start, end) -> list[Acquisition]:
    """Verifie l'acces : les memes archives Sentinel sont deja listees par le catalogue officiel, sans doublon ici."""
    a, b = secret(settings.sh_client_id), secret(settings.sh_client_secret)
    if not (a and b):
        raise CleManquante("SH_CLIENT_ID et SH_CLIENT_SECRET")
    tk = (await request("POST", "https://identity.dataspace.copernicus.eu/auth/realms/CDSE/protocol/openid-connect/token",
                        data={"grant_type": "client_credentials", "client_id": a, "client_secret": b})).json()["access_token"]
    await request("POST", "https://sh.dataspace.copernicus.eu/api/v1/catalog/1.0.0/search", headers={"Authorization": f"Bearer {tk}"},
                  json={"collections": ["sentinel-2-l2a"], "intersects": aoi, "datetime": f"{iso(start)}/{iso(end)}", "limit": 1})
    return []


async def gee(aoi, start, end) -> list[Acquisition]:
    if not (settings.gee_service_account and settings.gee_key_file and Path(settings.gee_key_file).is_file()):
        raise CleManquante("GEE_SERVICE_ACCOUNT et GEE_KEY_FILE")

    def run():
        import ee  # dependance facultative : pip install earthengine-api
        ee.Initialize(ee.ServiceAccountCredentials(settings.gee_service_account, settings.gee_key_file))
        out = []
        for col, pf, sensor, res in (("COPERNICUS/S2_SR_HARMONIZED", "Sentinel-2", "optique", 10), ("COPERNICUS/S1_GRD", "Sentinel-1", "radar", 10), ("LANDSAT/LC09/C02/T1_L2", "Landsat 9", "optique", 30), ("LANDSAT/LC08/C02/T1_L2", "Landsat 8", "optique", 30)):
            fs = ee.ImageCollection(col).filterBounds(ee.Geometry(json.loads(json.dumps(aoi)))).filterDate(iso(start), iso(end)).limit(200).getInfo()["features"]
            for f in fs:
                p = f["properties"]
                from datetime import datetime, timezone
                t = datetime.fromtimestamp(p["system:time_start"] / 1000, timezone.utc)
                out.append(Acquisition(id=f"gee:{f['id'].replace('/', '~')}", source="gee", source_name="Google Earth Engine", platform=pf, instrument="", sensor=sensor, product=col, product_id=f["id"], start=t, end=t, resolution_m=res,
                                       geometry=p.get("system:footprint") and {"type": "Polygon", "coordinates": [p["system:footprint"]["coordinates"]]} or aoi, cloud_cover=p.get("CLOUDY_PIXEL_PERCENTAGE") or p.get("CLOUD_COVER"),
                                       official_url=f"https://developers.google.com/earth-engine/datasets/catalog/{col.replace('/', '_')}", catalog_url="https://code.earthengine.google.com/", display_note="Métadonnées. L'image officielle est affichée par le connecteur Copernicus ou USGS."))
        return out
    return await asyncio.to_thread(run)
