"""Rapport PDF. Toute image imprimee porte sa source, son heure de capture et, s'il y a lieu, la mention hors fenetre."""
import asyncio
import base64
import io
from datetime import datetime, timezone
from pathlib import Path
from xml.sax.saxutils import escape

import numpy as np
from PIL import Image as PImage
from PIL import ImageDraw, ImageFont
from pyproj import Transformer
from reportlab.lib import colors
from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import ParagraphStyle
from reportlab.lib.units import mm
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.platypus import BaseDocTemplate, CondPageBreak, Frame, Image, KeepTogether, PageTemplate, Paragraph, Spacer, Table, TableStyle
from shapely.geometry import shape
from shapely.ops import unary_union

from . import render
from .models import AUCUNE, Acquisition, SearchRequest, SourceStatus

F = Path(__file__).parent / "data" / "fonts"
for n in ("Regular", "SemiBold"):
    pdfmetrics.registerFont(TTFont(f"Plex-{n}", str(F / f"IBMPlexSans-{n}.ttf")))
pdfmetrics.registerFont(TTFont("PlexMono", str(F / "IBMPlexMono-Regular.ttf")))
INK, MUTE, RULE, ACC, WARN = (colors.HexColor(c) for c in ("#101B2D", "#55637A", "#CBD3DF", "#0B5FA5", "#9A4B00"))
W = A4[0] - 36 * mm


def st(name, font="Plex-Regular", size=9, lead=None, color=INK, **k):
    return ParagraphStyle(name, fontName=font, fontSize=size, leading=lead or size * 1.42, textColor=color, **k)


S = {"t": st("t", "Plex-SemiBold", 21, 25), "h": st("h", "Plex-SemiBold", 13, 17, spaceBefore=12, spaceAfter=5), "h3": st("h3", "Plex-SemiBold", 10, 14, spaceBefore=4, spaceAfter=3),
     "p": st("p", spaceAfter=5), "s": st("s", size=7.4, color=MUTE), "c": st("c", size=7.4), "ch": st("ch", "Plex-SemiBold", 7.4, color=MUTE), "m": st("m", "PlexMono", 6.7, 9.2, wordWrap="CJK"),
     "msg": st("msg", "Plex-SemiBold", 10.5, 15), "w": st("w", "Plex-SemiBold", 8.4, color=WARN)}


def P(t, s="p"):
    return Paragraph(escape(str(t)).replace("\n", "<br/>"), S[s])


def hh(d: datetime, sec=True) -> str:
    return d.strftime("%d/%m/%Y %H:%M:%S UTC" if sec else "%d/%m/%Y %H:%M UTC")


def fr(x, n=0) -> str:
    return f"{x:,.{n}f}".replace(",", " ").replace(".", ",")


def passes(xs: list[Acquisition], zone) -> list:
    gr: dict[tuple, list[Acquisition]] = {}
    for a in xs:
        gr.setdefault((a.start.strftime("%Y%m%d%H%M")[:11], a.platform, a.instrument), []).append(a)
    out = [["Capture (UTC)", "Satellite", "Type", "Résolution", "Tuiles", "Zone couverte", "Nuages, selon les tuiles"]]
    for v in gr.values():
        a, cl = v[0], [x.cloud_cover for x in v if x.cloud_cover is not None]
        cov = 100 * unary_union([shape(x.geometry).buffer(0) for x in v]).intersection(zone).area / zone.area
        out.append([a.start.strftime("%d/%m %H:%M:%S"), f"{a.platform}, {a.instrument}", a.sensor, f"{fr(a.resolution_m)} m", str(len(v)), f"{fr(cov)} %", f"{fr(min(cl))} à {fr(max(cl))} %" if cl else "Sans objet" if a.sensor == "radar" else "Inconnus"])
    return out


def table(rows, widths, head=True):
    t = Table([[c if not isinstance(c, str) else P(c, "ch" if head and i == 0 else "c") for c in r] for i, r in enumerate(rows)], colWidths=widths, repeatRows=1 if head else 0)
    t.setStyle(TableStyle([("VALIGN", (0, 0), (-1, -1), "TOP"), ("LINEBELOW", (0, 0), (-1, -1), 0.35, RULE), ("LEFTPADDING", (0, 0), (-1, -1), 3), ("RIGHTPADDING", (0, 0), (-1, -1), 3),
                           ("TOPPADDING", (0, 0), (-1, -1), 2.6), ("BOTTOMPADDING", (0, 0), (-1, -1), 2.6)] + ([("LINEBELOW", (0, 0), (-1, 0), 0.9, INK)] if head else [])))
    return t


def frame_map(img: PImage.Image, bb, aoi, foot=()) -> Image:
    """Ajoute graticule, coordonnees, zone d'etude et echelle autour de l'image, sans toucher a ses pixels hors des traits."""
    L, B, T = 122, 48, 14
    w, h = img.size
    c = PImage.new("RGB", (w + L + 14, h + B + T), "white")
    c.paste(img.convert("RGB"), (L, T))
    d, f = ImageDraw.Draw(c), ImageFont.truetype(str(F / "IBMPlexMono-Regular.ttf"), 23)
    to, inv = Transformer.from_crs(4326, 3857, always_xy=True), Transformer.from_crs(3857, 4326, always_xy=True)

    def px(lon, lat):
        x, y = to.transform(lon, lat)
        return L + (x - bb[0]) / (bb[2] - bb[0]) * w, T + (bb[3] - y) / (bb[3] - bb[1]) * h
    lo0, la0 = inv.transform(bb[0], bb[1])
    lo1, la1 = inv.transform(bb[2], bb[3])
    step = next(s for s in (0.01, 0.02, 0.05, 0.1, 0.2, 0.5, 1, 2, 5) if (lo1 - lo0) / s <= 6)
    nd = 2 if step < 0.1 else 1
    for lon in np.arange(np.ceil(lo0 / step) * step, lo1, step):
        x = px(lon, la0)[0]
        d.line([(x, T + h), (x, T + h + 7)], fill="#101B2D", width=2)
        d.text((x, T + h + 11), f"{lon:.{nd}f}° E".replace(".", ","), font=f, fill="#101B2D", anchor="ma")
    for lat in np.arange(np.ceil(la0 / step) * step, la1, step):
        y = px(lo0, lat)[1]
        d.line([(L - 7, y), (L, y)], fill="#101B2D", width=2)
        d.text((L - 11, y), f"{lat:.{nd}f}° N".replace(".", ","), font=f, fill="#101B2D", anchor="rm")

    def poly(g, col, wd):
        for p in getattr(shape(g), "geoms", [shape(g)]):
            o = PImage.new("RGBA", (w, h))
            ImageDraw.Draw(o).line([(a - L, b - T) for a, b in (px(*q[:2]) for q in p.exterior.coords)], fill=col, width=wd, joint="curve")
            c.paste(o, (L, T), o)
    for g in foot:
        poly(g, "#4FC3F7", 2)
    poly(aoi, "#FFB020", 4)
    km = (bb[2] - bb[0]) / 1000 * np.cos(np.radians((la0 + la1) / 2))
    bar = next(k for k in (100, 50, 20, 10, 5, 2, 1, 0.5) if k < km / 3)
    x0, y0, ln = L + 18, T + h - 22, bar / km * w
    d.rectangle([x0 - 8, y0 - 36, x0 + ln + 8, y0 + 10], fill="white")
    d.line([(x0, y0), (x0 + ln, y0)], fill="#101B2D", width=4)
    d.text((x0 + ln / 2, y0 - 33), f"{bar:g} km".replace(".", ","), font=f, fill="#101B2D", anchor="ma")
    d.rectangle([L, T, L + w, T + h], outline="#101B2D", width=2)
    return flow(c, W)


def flow(im: PImage.Image, width, maxh=118 * mm) -> Image:
    b = io.BytesIO()
    im.convert("RGB").save(b, "JPEG", quality=88)
    b.seek(0)
    k = min(width / im.width, maxh / im.height)
    i = Image(b, im.width * k, im.height * k)
    i.hAlign = "LEFT"
    return i


async def picture(items: list[Acquisition], bb, w, h, variant=None) -> PImage.Image | None:
    try:
        # inutile de demander plus de pixels que le capteur n'en fournit
        k = min(1.0, (bb[2] - bb[0]) / items[0].resolution_m * 1.1 / w, 900 / w if items[0].display == "wms" else 1.0)
        raw = await render.mosaic(items, variant or items[0].variants[0]["key"], bb, max(64, round(w * k)), max(64, round(h * k)))
        p = PImage.open(io.BytesIO(raw)).convert("RGBA").resize((w, h), PImage.Resampling.BICUBIC)
        bg = PImage.new("RGBA", p.size, "#E3E8EF")
        bg.alpha_composite(p)
        return bg
    except Exception:
        return None


async def build(q: SearchRequest, items: list[Acquisition], sources: list[SourceStatus], sheets: list[dict], context: list[Acquisition], comparison: dict | None) -> bytes:
    now = datetime.now(timezone.utc)
    g = shape(q.aoi)
    x0, y0, x1, y1 = g.bounds
    m = max(x1 - x0, y1 - y0) * 0.12
    tr = Transformer.from_crs(4326, 3857, always_xy=True)
    bb = tr.transform_bounds(x0 - m, y0 - m, x1 + m, y1 + m)
    r = (bb[3] - bb[1]) / (bb[2] - bb[0])
    iw, ih = (1300, int(1300 * r)) if r <= 1 else (int(1300 / r), 1300)
    best = next((a for a in sorted(items, key=lambda a: a.resolution_m) if a.display in ("cog", "wms")), None)
    same = next((i for i, s in enumerate(sheets) if best and [a.id for a in s["tuiles"]] == [best.id] and s.get("variant") in (None, best.variants[0]["key"])), None)
    pics = await asyncio.gather(*(picture(s["tuiles"], bb, iw, ih, s.get("variant")) for s in sheets), *([picture([best], bb, iw, ih)] if best and same is None else []))
    main = (pics[len(sheets)] if len(pics) > len(sheets) else pics[same]) if best else None
    hr = [a for a in items if a.resolution_m <= 30]
    e = [P("Lac Tchad, consultation d'images satellitaires", "t"), Spacer(1, 3), P(f"Fenêtre étudiée : du {hh(q.start, False)} au {hh(q.end, False)}. Rapport produit le {hh(now, False)}.", "p")]
    miss = [s for s in sources if s.status == "cle_manquante"]
    err = [s for s in sources if s.status == "erreur"]
    e.append(P("Résultat", "h"))
    if not items:
        e.append(P(AUCUNE, "msg"))
    else:
        e.append(P(f"{len(items)} acquisitions vérifiées dans la fenêtre, d'une résolution de {fr(min(a.resolution_m for a in items))} m au mieux.", "msg"))
        if not hr:
            e += [Spacer(1, 4), P("Haute résolution (30 m ou mieux) : " + AUCUNE, "msg"), Spacer(1, 3), P("Les images présentes sont trop peu détaillées pour distinguer un bâtiment, un véhicule, une embarcation ou une personne.")]
    if miss or err:
        e.append(P("Portée du constat : " + " ".join(f"{s.name} : {s.message}" for s in err + miss), "s"))
    e.append(P("Zone d'étude", "h"))
    if main:
        e += [frame_map(main, bb, q.aoi), P(f"Fond : {best.platform} {best.instrument}, capture du {hh(best.start)}, {best.resolution_m:g} m. Source : {best.source_name}. Cadre orange : zone d'étude.", "s")]
    else:
        e += [frame_map(PImage.new("RGB", (iw, ih), "#E3E8EF"), bb, q.aoi, [a.geometry for a in context[:30]]), P("Aucune image disponible pour servir de fond. Cadre orange : zone d'étude. Traits bleus : emprises des acquisitions hors fenêtre.", "s")]
    e.append(P(f"Limites : {fr(y0, 4)}° N à {fr(y1, 4)}° N, {fr(x0, 4)}° E à {fr(x1, 4)}° E (WGS 84). Centre : {fr(g.centroid.y, 4)}° N, {fr(g.centroid.x, 4)}° E.", "p"))
    e += [P("Sources interrogées", "h"), table([["Source", "État", "Dans la fenêtre", "Interrogée le"]] + [[s.name, {"ok": "Réponse reçue", "erreur": s.message, "cle_manquante": s.message}[s.status] + (f" {s.message}" if s.status == "ok" and s.message else ""), str(s.count) if s.status == "ok" else "Non connu", hh(s.queried_at)] for s in sources], [W * .32, W * .32, W * .13, W * .23])]

    def rows(xs):
        return [["Capture (UTC)", "Satellite", "Type", "Résolution", "Nuages", "Couvert", "Identifiant", "Publication (UTC)"]] + [
            [a.start.strftime("%d/%m %H:%M:%S"), f"{a.platform}, {a.instrument}", a.sensor, f"{fr(a.resolution_m)} m", f"{fr(a.cloud_cover)} %" if a.cloud_cover is not None else "Inconnus", f"{fr(a.aoi_coverage or 0)} %", P(a.product_id, "m"), a.published.strftime("%d/%m %H:%M") if a.published else "Non fournie"] for a in xs]
    ws = [W * x for x in (.135, .165, .085, .095, .08, .075, .255, .11)]
    if items:
        e += [P("Acquisitions dans la fenêtre", "h"), table(rows(items), ws)]
    for n, (s, pic) in enumerate(zip(sheets, pics)):
        a = s["acquisition"]
        out = a.end < q.start or a.start > q.end
        blk = [CondPageBreak(165 * mm)] + ([P("Fiches détaillées", "h")] if n == 0 else []) + [P(f"{a.platform} {a.instrument}, {hh(a.start)}", "h3")]
        if out:
            blk.append(P("Image hors de la fenêtre demandée, fournie à titre de contexte.", "w"))
        blk += [frame_map(pic, bb, q.aoi), P(f"Source : {a.source_name}. {a.display_note} Zone grise : hors de l'image.", "s")] if pic else [P(a.display_note or "Image non affichable.", "s")]
        c = shape(a.geometry).centroid
        ctr = "Disque terrestre complet, vu de 0° de longitude" if a.source == "eumetsat" else f"{fr(c.y, 4)}° N, {fr(c.x, 4)}° E"
        if len(s["tuiles"]) > 1:
            blk.append(P(f"Image assemblée à partir de {len(s['tuiles'])} tuiles du même passage. Les métadonnées ci-dessous décrivent la tuile principale.", "s"))
        blk += [Spacer(1, 4), table([["Identifiant d'acquisition", P(a.product_id, "m")], ["Capture", f"{hh(a.start)} à {hh(a.end)}. {a.time_note}"], ["Publication", hh(a.published) if a.published else "Non fournie par le catalogue"], ["Résolution", f"{a.resolution_m:g} m. {a.resolution_note}"],
                                     ["Centre de l'image", ctr], ["Catalogue officiel", P(a.catalog_url, "m")], ["Données originales", P(a.download_url or a.official_url, "m")], ["Accès", a.download_access]], [W * .24, W * .76], head=False),
                Spacer(1, 6), table([["Contrôle", "État", "Constat"]] + [[k["label"], {"ok": "Vérifié", "attention": "À nuancer", "info": "Information", "inconnu": "Inconnu", "echec": "Échec"}[k["state"]], k["detail"]] for k in s["checks"]], [W * .24, W * .12, W * .64]), Spacer(1, 10)]
        e += blk
    if comparison:
        c = comparison
        im = [PImage.open(io.BytesIO(base64.b64decode(c[k].split(",")[1]))).convert("RGBA") for k in ("image_a", "image_b", "ecarts") if c.get(k)]

        def flat(i, col="#E3E8EF"):
            b = PImage.new("RGBA", i.size, col)
            b.alpha_composite(i)
            return b
        n = len(im)
        cw = W / n
        lab = [f"A : {', '.join(c['a']['plateformes'])}, {c['a']['debut']}", f"B : {', '.join(c['b']['plateformes'])}, {c['b']['debut']}", "Écarts calculés (image dérivée)"][:n]
        t = Table([[flow(flat(i, "#101B2D" if k == 2 else "#E3E8EF"), cw - 6) for k, i in enumerate(im)], [P(x, "s") for x in lab]], colWidths=[cw] * n)
        t.setStyle(TableStyle([("LEFTPADDING", (0, 0), (-1, -1), 0), ("VALIGN", (0, 0), (-1, -1), "TOP")]))
        e += [CondPageBreak(110 * mm), P("Comparaison de deux dates", "h"), P(c["avertissement"], "w"), Spacer(1, 4), t]
        if c.get("classes"):
            e.append(table([["Écart observé", "Critère", "Surface", "Part comparable"]] + [[k["nom"], k["description"], f"{fr(k['km2'], 2)} km²", f"{fr(k['part'], 2)} %"] for k in c["classes"]], [W * .22, W * .48, W * .15, W * .15]))
        e += [Spacer(1, 4)] + [P(x, "s") for x in c["limites"]]
    if context:
        e += [P("Acquisitions hors fenêtre, à titre de contexte", "h"), P("Ces images n'ont pas été prises pendant la fenêtre demandée. Elles ne remplacent pas une image manquante.", "w"), Spacer(1, 3), table(passes(context, g), [W * x for x in (.16, .22, .1, .1, .1, .16, .16)])]
    e.append(KeepTogether([P("Limites et incertitudes", "h")] + [P(x) for x in (
        "Le constat porte sur les catalogues interrogés, à l'heure du rapport. Un produit peut être publié plus tard. Les archives commerciales et les moyens d'État ne sont pas couverts sans accès.",
        "Capture et publication sont deux dates distinctes. Seule la date de capture situe l'image dans le temps.",
        "Une image satellitaire ne donne pas la cause de ce qu'elle montre. Nuages, poussière, brûlis et variations du niveau de l'eau peuvent expliquer un écart. " + "Aucune conclusion sur une activité militaire ne peut en être tirée.",
        "Les images sont reprojetées et mises à l'échelle pour l'impression. Le fichier original, avec son empreinte, fait seul référence.")]))
    b = io.BytesIO()

    def deco(cv, doc):
        cv.saveState()
        cv.setFont("Plex-Regular", 7.2)
        cv.setFillColor(MUTE)
        cv.drawString(18 * mm, 10 * mm, "Données : Copernicus, USGS, NASA, EUMETSAT. Aucune image simulée.")
        cv.drawRightString(A4[0] - 18 * mm, 10 * mm, f"Page {doc.page}")
        cv.restoreState()
    doc = BaseDocTemplate(b, pagesize=A4, leftMargin=18 * mm, rightMargin=18 * mm, topMargin=16 * mm, bottomMargin=17 * mm, title="Lac Tchad, consultation d'images satellitaires", lang="fr")
    doc.addPageTemplates(PageTemplate(frames=[Frame(18 * mm, 17 * mm, W, A4[1] - 33 * mm, 0, 0, 0, 0)], onPage=deco))
    await asyncio.to_thread(doc.build, e)
    return b.getvalue()
