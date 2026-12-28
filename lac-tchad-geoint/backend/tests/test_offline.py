"""Tests sans reseau. Les objets fabriques ici servent a eprouver le code et ne sont jamais servis par l'application."""
import asyncio
import io

import numpy as np
import pytest
from fastapi.testclient import TestClient
from PIL import Image

from app import compare, main, net, render
from app.models import AUCUNE, Acquisition, SearchRequest, SourceStatus, utc
from app.sources import cdse, commercial, eumetsat, registry

ZONE = {"type": "Polygon", "coordinates": [[[12.9, 12.4], [15.5, 12.4], [15.5, 14.4], [12.9, 14.4], [12.9, 12.4]]]}
Q = dict(aoi=ZONE, start="2026-12-24T06:00:00Z", end="2026-12-24T11:00:00Z")


def acq(i, start, end=None, res=10, source="cdse", **k):
    d = dict(id=i, source=source, source_name="essai", platform="Sentinel-2A", instrument="MSI", sensor="optique", product="essai", product_id=i, start=utc(start), end=utc(end or start),
             resolution_m=res, geometry=ZONE, official_url="https://x", catalog_url="https://x")
    return Acquisition(**{**d, **k})


def fake(items):
    async def f(*_):
        return items
    return f


def only(monkeypatch, **src):
    monkeypatch.setattr(registry, "SOURCES", {k: (k, f, "https://x") for k, f in src.items()})


def test_message_exact(monkeypatch):
    only(monkeypatch, cdse=fake([]))
    with TestClient(main.app) as c:
        r = c.post("/api/recherche", json=Q).json()
    assert r["message"] == "Aucune acquisition satellitaire vérifiée n'a été identifiée pour cette fenêtre temporelle." == AUCUNE
    assert r["acquisitions"] == []


def test_hors_fenetre_rejete_meme_si_le_catalogue_le_renvoie(monkeypatch):
    only(monkeypatch, cdse=fake([acq("veille", "2026-12-23T09:45:00Z"), acq("apres", "2026-12-24T11:00:01Z"), acq("dedans", "2026-12-24T08:52:00Z")]))
    items, _ = asyncio.run(registry.search(SearchRequest(**Q)))
    assert [a.id for a in items] == ["dedans"]


def test_hors_zone_rejete(monkeypatch):
    loin = {"type": "Polygon", "coordinates": [[[0, 0], [1, 0], [1, 1], [0, 1], [0, 0]]]}
    only(monkeypatch, cdse=fake([acq("loin", "2026-12-24T08:00:00Z", geometry=loin)]))
    assert asyncio.run(registry.search(SearchRequest(**Q)))[0] == []


def test_panne_distincte_d_une_absence(monkeypatch):
    async def panne(*_):
        raise RuntimeError("secret=abc")
    only(monkeypatch, cdse=panne, usgs=fake([]))
    _, st = asyncio.run(registry.search(SearchRequest(**Q)))
    assert [s.status for s in st] == ["erreur", "ok"] and "abc" not in st[0].message


def test_sans_cle_aucune_donnee():
    for f in (commercial.planet, commercial.maxar, commercial.sentinelhub, commercial.gee):
        with pytest.raises(commercial.CleManquante):
            asyncio.run(f(ZONE, utc(Q["start"]), utc(Q["end"])))


def img(v):
    a = np.zeros((160, 160, 4), "uint8")
    a[..., 3] = 255
    a[..., 0] = np.arange(160) + v if v is not None else 0
    b = io.BytesIO()
    Image.fromarray(a).save(b, "PNG")
    return b.getvalue()


def test_meteosat_image_substituee_rejetee(monkeypatch):
    """07:10 absent : le serveur renvoie celle de 07:00. Les deux creneaux ambigus sont ecartes. 07:40 est vide."""
    async def gm(layer, t, *a):
        m = t.hour * 60 + t.minute - 400
        return img(None) if m == 60 else img({30: 20}.get(m, m) % 90)
    monkeypatch.setattr(eumetsat, "getmap", gm)
    monkeypatch.setattr(eumetsat, "_probe", {})
    r = asyncio.run(eumetsat.search(ZONE, utc("2026-12-24T07:00:00Z"), utc("2026-12-24T07:50:00Z")))
    assert [a.start.minute for a in r] == [20, 30, 50]


def s2(name, col):
    return acq(name, "2026-12-23T09:45:21Z", extra={"collection": col})


def test_segments_sentinel2_conserves_et_l1c_ecarte():
    a = s2("S2A_MSIL2A_20261223T094521_N0513_R136_T33PUQ_20261223T140050", "sentinel-2-l2a")
    b = s2("S2A_MSIL2A_20261223T094521_N0513_R136_T33PUQ_20261223T155749", "sentinel-2-l2a")
    c = s2("S2A_MSIL1C_20261223T094521_N0513_R136_T33PUQ_20261223T113000", "sentinel-2-l1c")
    assert cdse.dedupe([a, b, c]) == [a, b]


def test_mosaique_de_deux_dates_refusee():
    with pytest.raises(render.RenduIndisponible):
        asyncio.run(render.mosaic([acq("a", "2026-12-23T09:45:00Z"), acq("b", "2026-12-26T09:45:00Z")], "visual", (0, 0, 1, 1), 8, 8))


def test_hote_non_autorise():
    for u in ("http://cmr.earthdata.nasa.gov/x", "https://169.254.169.254/", "https://exemple.org/", "https://cmr.earthdata.nasa.gov.exemple.org/"):
        with pytest.raises(ValueError):
            net.check(u)


@pytest.mark.parametrize("mod", [dict(end=Q["start"]), dict(end="2027-03-01T00:00:00Z"), dict(aoi={"type": "Point", "coordinates": [1, 1]}), dict(aoi={"type": "Polygon", "coordinates": [[[0, 0], [20, 0], [20, 20], [0, 20], [0, 0]]]})])
def test_requete_invalide(mod):
    with TestClient(main.app) as c:
        assert c.post("/api/recherche", json={**Q, **mod}).status_code == 422


def test_jeton_et_entetes(monkeypatch):
    from pydantic import SecretStr
    monkeypatch.setattr(main.settings, "app_token", SecretStr("essai"))
    only(monkeypatch, cdse=fake([]))
    with TestClient(main.app) as c:
        assert c.post("/api/recherche", json=Q).status_code == 401
        r = c.post("/api/recherche", json=Q, headers={"X-App-Token": "essai"})
        assert r.status_code == 200 and "frame-ancestors 'none'" in r.headers["content-security-policy"]


def test_comparaison_calcul_connu(monkeypatch):
    """Quart superieur gauche : la vegetation devient de l'eau. Un nuage masque une bande de l'image B."""
    def scene(eau, n):
        r, g, nir, q = (np.full((n, n), v, "float32") for v in (0.05, 0.08, 0.4, 4))
        if eau:
            g[: n // 2, : n // 2], nir[: n // 2, : n // 2] = 0.1, 0.02
            q[n * 3 // 4 :] = 9
        return {"rgb": np.zeros((n, n, 3), "uint8"), "mask": np.ones((n, n), bool), "red": r, "green": g, "nir": nir, "q": q}

    async def st(items, bb, w, h):
        assert w == h
        return scene(items[0].id.endswith("b"), w)
    monkeypatch.setattr(compare, "stack", st)
    m = 4000.0
    r = asyncio.run(compare.compare([acq("sentinel-2-l2a:a", "2026-12-23T09:00:00Z")], [acq("sentinel-2-l2a:b", "2026-12-26T09:00:00Z")], (0, -0.018, 0.036, 0.018), (0, -m / 2, m, m / 2)))
    assert r["part_comparable"] == 75.0
    assert r["classes"][0]["nom"] == "Eau apparue" and r["classes"][0]["part"] == pytest.approx(33.33, abs=0.01)
    assert sum(k["km2"] for k in r["classes"][1:]) == 0 and "militaire" in r["avertissement"]


def test_statut_inconnu_n_est_pas_zero():
    s = SourceStatus(source="x", name="x", status="cle_manquante", queried_at=utc(Q["start"]))
    assert s.status != "ok"
