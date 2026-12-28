from datetime import datetime, timedelta, timezone
from typing import Any, Literal

from pydantic import BaseModel, Field, field_validator, model_validator
from shapely.geometry import box, mapping, shape

AUCUNE = "Aucune acquisition satellitaire vérifiée n'a été identifiée pour cette fenêtre temporelle."


def utc(v: str | datetime) -> datetime:
    d = v if isinstance(v, datetime) else datetime.fromisoformat(v.replace("Z", "+00:00"))
    return d.replace(tzinfo=timezone.utc) if d.tzinfo is None else d.astimezone(timezone.utc)


def iso(d: datetime) -> str:
    return d.strftime("%Y-%m-%dT%H:%M:%SZ")


class Acquisition(BaseModel):
    id: str
    source: str
    source_name: str
    platform: str
    instrument: str
    sensor: Literal["optique", "radar", "thermique"]
    product: str
    product_id: str
    start: datetime
    end: datetime
    time_note: str = ""
    published: datetime | None = None
    resolution_m: float
    resolution_note: str = ""
    crs: str | None = None
    cloud_cover: float | None = None
    geometry: dict[str, Any]
    aoi_coverage: float | None = None
    official_url: str
    catalog_url: str
    download_url: str | None = None
    download_access: str = ""
    display: Literal["cog", "wms", "gibs", "xyz", "aucun"] = "aucun"
    display_note: str = ""
    variants: list[dict[str, str]] = []
    max_native_zoom: int = 8
    processing: list[str] = []
    notes: list[str] = []
    checksum: dict[str, str] | None = None
    extra: dict[str, Any] = {}


class SourceStatus(BaseModel):
    source: str
    name: str
    status: Literal["ok", "erreur", "cle_manquante"]
    count: int = 0
    message: str = ""
    url: str = ""
    queried_at: datetime


class SearchRequest(BaseModel):
    aoi: dict[str, Any]
    start: datetime
    end: datetime
    sensors: list[Literal["optique", "radar", "thermique"]] = ["optique", "radar", "thermique"]
    platforms: list[str] = Field(default=[], max_length=40)
    max_resolution_m: float | None = Field(default=None, gt=0)
    max_cloud: float | None = Field(default=None, ge=0, le=100)

    @field_validator("start", "end")
    @classmethod
    def _utc(cls, v: datetime) -> datetime:
        return utc(v)

    @field_validator("aoi")
    @classmethod
    def _aoi(cls, v: dict) -> dict:
        try:
            g = shape(v)
        except Exception as e:
            raise ValueError("zone d'étude illisible") from e
        if g.geom_type not in ("Polygon", "MultiPolygon") or not g.is_valid or g.is_empty:
            raise ValueError("la zone d'étude doit être un polygone valide")
        if not box(-180, -85, 180, 85).contains(g):
            raise ValueError("coordonnées hors limites")
        if g.area > 40:
            raise ValueError("zone d'étude trop vaste (40 degrés carrés au maximum)")
        if len(str(v)) > 60000:
            raise ValueError("géométrie trop complexe")
        return mapping(g)

    @model_validator(mode="after")
    def _window(self):
        if self.end <= self.start:
            raise ValueError("l'heure de fin doit suivre l'heure de début")
        if self.end - self.start > timedelta(days=31):
            raise ValueError("fenêtre limitée à 31 jours")
        return self
