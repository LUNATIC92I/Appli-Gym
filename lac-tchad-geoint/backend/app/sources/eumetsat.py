"""EUMETSAT EUMETView : Meteosat Troisieme Generation, une image toutes les 10 minutes.

Le serveur WMS renvoie sans avertissement l'image la plus proche si l'heure demandee n'existe pas (nearestValue=1).
Chaque creneau est donc controle : une image vide, ou identique octet pour octet au creneau voisin, est rejetee.
"""
import asyncio
import hashlib
import io
from datetime import datetime, timedelta, timezone

import numpy as np
from PIL import Image
from shapely.geometry import box, mapping, shape

from ..models import Acquisition, iso
from ..net import request

WMS = "https://view.eumetsat.int/geoserver/wms"
NAME = "EUMETSAT (EUMETView)"
LAYERS = {"rgb": "mtg_fd:rgb_truecolour", "visible": "mtg_fd:vis06_hrfi", "infrarouge": "mtg_fd:ir105_hrfi", "feu": "mtg_fd:rgb_firetemperature"}
FIRST = datetime(2024, 9, 23, 2, tzinfo=timezone.utc)
_probe: dict[tuple, str | None] = {}
_sem = asyncio.Semaphore(8)


async def getmap(layer: str, t: datetime, bbox3857, w: int, h: int) -> bytes:
    r = await request("GET", WMS, params={"service": "WMS", "version": "1.3.0", "request": "GetMap", "layers": layer, "styles": "", "crs": "EPSG:3857",
                                          "bbox": ",".join(f"{v:.3f}" for v in bbox3857), "width": w, "height": h, "format": "image/png", "transparent": "true",
                                          "time": t.strftime("%Y-%m-%dT%H:%M:00.000Z")})
    if "image" not in r.headers.get("content-type", ""):
        raise RuntimeError("réponse WMS non exploitable")
    return r.content


def fingerprint(png: bytes) -> str | None:
    """Empreinte des pixels, ou None si l'image est vide."""
    a = np.asarray(Image.open(io.BytesIO(png)).convert("RGBA"))
    if (a[..., 3] == 0).mean() > 0.98 or a[..., :3].std() < 0.6:
        return None
    return hashlib.sha256(a.tobytes()).hexdigest()


def merc(g) -> tuple:
    from pyproj import Transformer
    w, s, e, n = g.bounds
    return Transformer.from_crs(4326, 3857, always_xy=True).transform_bounds(w, s, e, n)


async def probe(layer: str, t: datetime, bb: tuple) -> str | None:
    k = (layer, t, tuple(round(v, -3) for v in bb))
    if k not in _probe:
        async with _sem:
            v = fingerprint(await getmap(layer, t, bb, 160, 160))
        if len(_probe) > 20000:
            _probe.clear()
        # un creneau recent peut encore arriver : on ne memorise que les absences anciennes
        if v or datetime.now(timezone.utc) - t > timedelta(hours=6):
            _probe[k] = v
        return v
    return _probe[k]


def build(t: datetime, sha: str, aoi: dict) -> Acquisition:
    return Acquisition(
        id=f"eumetsat:mtg:{t:%Y%m%dT%H%M}Z", source="eumetsat", source_name=NAME, platform="Meteosat MTG", instrument="FCI", sensor="optique",
        product="FCI disque complet, compositions EUMETView", product_id=f"mtg_fd {iso(t)}", start=t, end=t + timedelta(minutes=10),
        time_note="Heure nominale du cycle de balayage de 10 minutes. L'instant exact du survol du lac n'est pas publié par ce service : incertitude de 10 minutes environ.",
        published=None, resolution_m=1000, resolution_note="1 km sous le satellite, plus grossière au lac Tchad (vue oblique)", crs="EPSG:4326 (diffusion)",
        geometry=mapping(box(-70, -70, 70, 70)), official_url="https://view.eumetsat.int/productviewer?v=default", catalog_url=f"{WMS}?service=WMS&request=GetCapabilities",
        download_url="https://data.eumetsat.int/", download_access="Compte gratuit EUMETSAT", display="wms", max_native_zoom=8,
        display_note="Affichage : image publiée par EUMETView à cette heure nominale.",
        variants=[{"key": "rgb", "label": "Couleur naturelle"}, {"key": "visible", "label": "Visible 0,6 µm, plus fin"}, {"key": "infrarouge", "label": "Infrarouge thermique 10,5 µm"}, {"key": "feu", "label": "Température de feu"}],
        processing=["Étalonnage et géolocalisation par EUMETSAT", "Vert corrigé à partir de l'indice de végétation (traitement True Colour d'EUMETSAT)", "Composition RGB et projection par EUMETView"],
        notes=["À cette résolution, ni véhicule, ni embarcation, ni bâtiment isolé n'est visible.", "En saison sèche, les feux de végétation et agricoles sont courants dans la région : un signal thermique n'indique pas sa cause."],
        extra={"slot": iso(t), "probe_sha256": sha})


async def search(aoi: dict, start, end) -> list[Acquisition]:
    if end - start > timedelta(hours=24):
        return []
    m = start.replace(second=0, microsecond=0)
    t = m + timedelta(minutes=(-m.minute) % 10)
    if t < start:
        t += timedelta(minutes=10)
    now, slots = datetime.now(timezone.utc), []
    while t <= end and t <= now:
        if t >= FIRST:
            slots.append(t)
        t += timedelta(minutes=10)
    if not slots:
        return []
    bb = merc(shape(aoi).buffer(0.3))
    chain = [slots[0] - timedelta(minutes=10), *slots, slots[-1] + timedelta(minutes=10)]
    fp = await asyncio.gather(*(probe(LAYERS["rgb"], x, bb) for x in chain))
    return [build(chain[i], fp[i], aoi) for i in range(1, len(chain) - 1) if fp[i] and fp[i] != fp[i - 1] and fp[i] != fp[i + 1]]


async def get(ident: str) -> Acquisition:
    t = datetime.strptime(ident.split(":", 1)[1], "%Y%m%dT%H%MZ").replace(tzinfo=timezone.utc)
    if t.minute % 10 or t < FIRST or t > datetime.now(timezone.utc):
        raise ValueError("créneau inexistant")
    g = mapping(box(12.8, 12.2, 15.6, 14.6))
    r = await search(g, t, t + timedelta(minutes=1))
    if not r:
        raise ValueError("aucune image vérifiée pour ce créneau")
    return r[0]
