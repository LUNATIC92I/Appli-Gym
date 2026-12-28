"""Tests sur les vrais catalogues. A lancer avec : GEOINT_LIVE=1 pytest tests/test_live.py"""
import asyncio
import os

import pytest

from app import net
from app.models import SearchRequest
from app.sources import registry

pytestmark = pytest.mark.skipif(not os.getenv("GEOINT_LIVE"), reason="reseau requis")
ZONE = {"type": "Polygon", "coordinates": [[[12.9, 12.4], [15.5, 12.4], [15.5, 14.4], [12.9, 14.4], [12.9, 12.4]]]}


def go(a, b):
    async def f():
        try:
            return await registry.search(SearchRequest(aoi=ZONE, start=a, end=b))
        finally:
            await net.close()
    return asyncio.run(f())


def test_24_decembre_sentinel3_present():
    items, st = go("2026-12-24T06:00:00Z", "2026-12-24T11:00:00Z")
    assert all(s.status != "erreur" for s in st)
    assert any(a.product_id.startswith("S3A_OL_1_EFR____20261224T085237") for a in items)


def test_temoin_le_23_decembre_sentinel2_est_trouve():
    """Controle : la meme requete, la veille, trouve bien des images. L'absence du 24 n'est donc pas un defaut de recherche."""
    items, _ = go("2026-12-23T06:00:00Z", "2026-12-23T11:00:00Z")
    assert sum(a.platform.startswith("Sentinel-2") for a in items) > 10


def test_temoin_nasa_trouve_apres_la_fenetre():
    items, _ = go("2026-12-24T11:00:00Z", "2026-12-24T14:00:00Z")
    assert {"NOAA-20", "NOAA-21"} <= {a.platform for a in items}
