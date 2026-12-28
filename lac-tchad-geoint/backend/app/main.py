import asyncio
import hmac
import logging
import time
from collections import defaultdict, deque
from contextlib import asynccontextmanager
from datetime import datetime, timedelta, timezone
from pathlib import Path

import httpx
from fastapi import BackgroundTasks, FastAPI, HTTPException, Query, Request, Response
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse
from fastapi.staticfiles import StaticFiles
from pydantic import BaseModel, Field

from . import compare, db, net, render, report, verify
from .config import secret, settings
from .models import AUCUNE, SearchRequest
from .sources import eumetsat, registry
from shapely.geometry import box

log = logging.getLogger("geoint")
logging.getLogger("httpx").setLevel(logging.WARNING)
logging.getLogger("rasterio").setLevel(logging.CRITICAL)  # ses messages contiennent des adresses signees


@asynccontextmanager
async def life(_):
    await db.open_pool()
    yield
    await db.close_pool()
    await net.close()


app = FastAPI(title="Lac Tchad, consultation satellitaire", version="1.0.0", lifespan=life)
app.add_middleware(CORSMiddleware, allow_origins=[x.strip() for x in settings.cors_origins.split(",") if x.strip()], allow_methods=["GET", "POST"], allow_headers=["Content-Type", "X-App-Token"])
_hits: dict[str, deque] = defaultdict(deque)
CSP = ("default-src 'self'; img-src 'self' data: blob: https://tiles.openfreemap.org; connect-src 'self' https://tiles.openfreemap.org; worker-src 'self' blob:; "
       "style-src 'self' 'unsafe-inline'; font-src 'self'; object-src 'none'; base-uri 'self'; frame-ancestors 'none'")


@app.middleware("http")
async def guard(req: Request, nxt):
    if req.url.path.startswith("/api/"):
        tk = secret(settings.app_token)
        given = req.headers.get("x-app-token") or ""
        if tk and req.url.path != "/api/sante" and not hmac.compare_digest(given.encode(), tk.encode()):
            return JSONResponse({"detail": "Jeton d'accès requis."}, 401)
        q, now = _hits[req.client.host if req.client else "?"], time.monotonic()
        while q and q[0] < now - 60:
            q.popleft()
        if len(q) >= settings.rate_limit_per_minute:
            return JSONResponse({"detail": "Trop de requêtes. Réessayez dans une minute."}, 429)
        q.append(now)
    r = await nxt(req)
    r.headers.update({"X-Content-Type-Options": "nosniff", "Referrer-Policy": "no-referrer", "Content-Security-Policy": CSP} if not req.url.path.startswith(("/docs", "/openapi")) else {})
    return r


@app.exception_handler(Exception)
async def crash(_, e):
    log.error("erreur interne : %s", type(e).__name__)
    return JSONResponse({"detail": "Erreur interne."}, 500)


async def acq(ident: str):
    try:
        return await registry.get(ident)
    except (KeyError, ValueError, IndexError) as e:
        raise HTTPException(404, "Acquisition inconnue") from e
    except httpx.HTTPStatusError as e:
        raise HTTPException(404 if e.response.status_code == 404 else 502, "Catalogue officiel : acquisition introuvable") from e
    except httpx.HTTPError as e:
        raise HTTPException(502, "Catalogue officiel injoignable") from e


_acq: dict[str, tuple[float, object]] = {}
_flight: dict[str, asyncio.Lock] = defaultdict(asyncio.Lock)


async def acq_cached(ident: str):
    async with _flight[ident]:
        h = _acq.get(ident)
        if not h or h[0] < time.monotonic() - 900:
            h = _acq[ident] = (time.monotonic(), await acq(ident))
        return h[1]


@app.get("/api/sante")
async def sante():
    return {"etat": "ok", "postgis": db.ready(), "heure_utc": datetime.now(timezone.utc)}


@app.post("/api/recherche")
async def recherche(q: SearchRequest, bg: BackgroundTasks):
    items, st = await registry.search(q)
    for a in items:
        if a.source in registry.GETTERS:
            _acq[a.id] = (time.monotonic(), a)
    bg.add_task(db.store, q, items, st)
    hr = [a for a in items if a.resolution_m <= 30]
    return {"interroge_le": datetime.now(timezone.utc), "acquisitions": items, "sources": st, "message": None if items else AUCUNE, "haute_resolution": {"nombre": len(hr), "message": None if hr else AUCUNE}}


@app.get("/api/tuiles/{variant}/{z}/{x}/{y}.png")
async def tuile(variant: str, z: int, x: int, y: int, id: str):
    if not (0 <= z <= 16 and 0 <= x < 2**z and 0 <= y < 2**z):
        raise HTTPException(400, "tuile hors limites")
    a = await acq_cached(id)
    if a.variants and variant not in [v["key"] for v in a.variants]:
        raise HTTPException(404, "rendu inconnu")
    try:
        b = await render.tile(a, variant, z, x, y)
    except render.RenduIndisponible as e:
        raise HTTPException(404, str(e)) from e
    except httpx.HTTPStatusError as e:
        if e.response.status_code in (400, 404):
            b = render.EMPTY
        else:
            raise HTTPException(502, "Service de rendu indisponible") from e
    except Exception as e:
        log.warning("tuile en erreur : %s", type(e).__name__)
        raise HTTPException(502, "Lecture de l'image impossible") from e
    return Response(b, media_type="image/jpeg" if b[:2] == b"\xff\xd8" else "image/png", headers={"Cache-Control": "private, max-age=3600"})


_thumbs = asyncio.Semaphore(6)


@app.get("/api/apercu.png")
async def apercu(variant: str, bbox: str, id: list[str] = Query(min_length=1, max_length=24)):
    try:
        w, s, e, n = map(float, bbox.split(","))
        assert -180 <= w < e <= 180 and -85 <= s < n <= 85
    except (ValueError, AssertionError) as x:
        raise HTTPException(422, "emprise invalide") from x
    items = await asyncio.gather(*map(acq_cached, id))
    if any(variant not in [v["key"] for v in a.variants] for a in items):
        raise HTTPException(404, "Pas de rendu public")
    bb = eumetsat.merc(box(w, s, e, n))
    h = max(40, min(400, round(260 * (bb[3] - bb[1]) / (bb[2] - bb[0]))))
    k = ("apercu", variant, bbox, *id)
    if k not in render._cache:
        async with _thumbs:
            try:
                render._cache[k] = await render.mosaic(list(items), variant, bb, 260, h)
            except render.RenduIndisponible as x:
                raise HTTPException(404, str(x)) from x
            except Exception as x:
                log.warning("apercu : %s", type(x).__name__)
                raise HTTPException(502, "Lecture de l'image impossible") from x
    return Response(render._cache[k], media_type="image/png", headers={"Cache-Control": "private, max-age=3600"})


class Zone(SearchRequest):
    start: datetime = datetime(2026, 12, 24, 6, tzinfo=timezone.utc)
    end: datetime = datetime(2026, 12, 24, 11, tzinfo=timezone.utc)
    id: str = Field(max_length=300)


@app.post("/api/verification")
async def verification(z: Zone):
    await acq(z.id)
    try:
        return await verify.verify(z.id, z.aoi)
    except Exception as e:
        log.warning("verification : %s", type(e).__name__)
        raise HTTPException(502, "Vérification impossible : une source officielle n'a pas répondu.") from e


class Comparaison(BaseModel):
    a: list[str] = Field(min_length=1, max_length=24)
    b: list[str] = Field(min_length=1, max_length=24)
    bbox: tuple[float, float, float, float]


async def _compare(c: Comparaison) -> dict:
    w, s, e, n = c.bbox
    if not (-180 <= w < e <= 180 and -85 <= s < n <= 85) or (e - w) * (n - s) > 12:
        raise HTTPException(422, "Emprise de comparaison invalide ou trop vaste.")
    A, B = await asyncio.gather(asyncio.gather(*map(acq_cached, c.a)), asyncio.gather(*map(acq_cached, c.b)))
    if max(a.start for a in A) > min(b.start for b in B):
        A, B = B, A
    try:
        return await compare.compare(A, B, c.bbox, eumetsat.merc(box(*c.bbox)))
    except render.RenduIndisponible as x:
        raise HTTPException(422, str(x)) from x
    except HTTPException:
        raise
    except Exception as x:
        log.warning("comparaison : %s", type(x).__name__)
        raise HTTPException(502, "Lecture des images impossible.") from x


@app.post("/api/comparaison")
async def comparaison(c: Comparaison):
    return await _compare(c)


class Fiche(BaseModel):
    id: str = Field(max_length=300)
    tuiles: list[str] = Field(default=[], max_length=24)
    variant: str | None = Field(default=None, max_length=20)


class Rapport(BaseModel):
    recherche: SearchRequest
    fiches: list[Fiche] = Field(default=[], max_length=8)
    comparaison: Comparaison | None = None
    contexte_jours: int = Field(default=0, ge=0, le=7)


@app.post("/api/rapport")
async def rapport(r: Rapport):
    q = r.recherche

    async def ctx():
        if not r.contexte_jours:
            return []
        d = timedelta(days=r.contexte_jours)
        w = q.model_copy(update={"start": q.start - d, "end": min(q.end + d, datetime.now(timezone.utc)), "max_resolution_m": 30.0})
        return [a for a in (await registry.search(w))[0] if a.end < q.start or a.start > q.end]

    async def fiche(f: Fiche):
        t = await asyncio.gather(*map(acq_cached, f.tuiles or [f.id]))
        return {**await verify.verify(f.id, q.aoi), "tuiles": list(t), "variant": f.variant}
    res = await asyncio.gather(registry.search(q), ctx(), *(fiche(f) for f in r.fiches), return_exceptions=True)
    for x in res:
        if isinstance(x, HTTPException):
            raise x
        if isinstance(x, BaseException):
            raise HTTPException(502, "Une source officielle n'a pas répondu. Réessayez.") from x
    (items, st), context, *sheets = res
    cmp = await _compare(r.comparaison) if r.comparaison else None
    pdf = await report.build(q, items, st, sheets, context, cmp)
    return Response(pdf, media_type="application/pdf", headers={"Content-Disposition": f'attachment; filename="lac-tchad-{q.start:%Y%m%d-%H%M}.pdf"'})


@app.get("/api/historique")
async def historique():
    if not db.ready():
        raise HTTPException(503, "Archive PostGIS non configurée")
    return await db.history()


@app.post("/api/archive")
async def archive(q: SearchRequest):
    if not db.ready():
        raise HTTPException(503, "Archive PostGIS non configurée")
    return await db.archive(q.aoi, q.start, q.end)


_static = Path(settings.static_dir) if settings.static_dir else Path(__file__).resolve().parents[2] / "frontend" / "dist"
if _static.is_dir():
    app.mount("/", StaticFiles(directory=_static, html=True))
