"""Construction du PDF « Wireshark Masterclass » avec ReportLab.

Le contenu est rédigé dans contenu/*.txt avec un balisage léger :
  # Module N : Titre          ouverture de module (nouvelle page, bandeau)
  #* Titre                    partie non numérotée (avant-propos, glossaire...)
  ## Titre / ### Titre        section et sous-section numérotées automatiquement
  #### Titre                  intertitre non numéroté
  ```filtre | ```bpf | ```bash | ```python | ```texte   blocs de code
  ::: note|attention|definition|pratique|soc|exercice|corrige|lab Titre   encadré, fermé par :::
  ::: filtres Titre           tableau de filtres « filtre | utilité | exemple », fermé par :::
  | a | b |                   tableau (première ligne = en-tête) ; @@colonnes 30 70 pour les largeurs
  ![légende](fichier){80}     image (largeur en % de la page utile)
  @@schema nom | légende      schéma vectoriel
  @@page                      saut de page
"""
import glob
import os
import re

from reportlab.lib import colors
from reportlab.lib.units import mm
from reportlab.platypus import (BaseDocTemplate, CondPageBreak, Flowable, Frame, Image, KeepTogether,
                                ListFlowable, ListItem, NextPageTemplate, PageBreak, PageTemplate, Paragraph,
                                Spacer, Table, TableStyle, XPreformatted)
from reportlab.platypus.tableofcontents import TableOfContents

import charte as C
import schemas

RACINE = C.RACINE
IMAGES = os.path.join(RACINE, "images")


# ---------------------------------------------------------------------------
# Texte enrichi
# ---------------------------------------------------------------------------

def echapper(t):
    return t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")


def enrichir(t):
    """Convertit le balisage en ligne (`code`, **gras**, *italique*, [lien](url))."""
    morceaux = re.split(r"(`[^`]+`)", t)
    sortie = []
    for m in morceaux:
        if m.startswith("`") and m.endswith("`") and len(m) > 1:
            sortie.append('<font name="Mono" size="8.6" color="#0A3D9C">' + echapper(m[1:-1]) + "</font>")
            continue
        m = echapper(m)
        m = re.sub(r"\[([^\]]+)\]\((https?://[^)]+)\)",
                   r'<a href="\2" color="#1260E6">\1</a>', m)
        m = re.sub(r"\*\*(.+?)\*\*", r"<b>\1</b>", m)
        m = re.sub(r"(?<![\w*])\*(?!\s)(.+?)(?<!\s)\*(?![\w*])", r"<i>\1</i>", m)
        sortie.append(m)
    return "".join(sortie)


# ---------------------------------------------------------------------------
# Flowables spécifiques
# ---------------------------------------------------------------------------



class ParagrapheSur(Paragraph):
    """Paragraphe dont la coupure en fin de page est vérifiée : si la première
    partie ne tient pas dans l'espace disponible (cas rare dû à la césure),
    le paragraphe entier passe à la page suivante."""

    def split(self, aw, ah):
        parts = Paragraph.split(self, aw, ah)
        if parts:
            _, h = parts[0].wrap(aw, ah)
            if h > ah + 0.01:
                return []
        return parts

def couper_ligne(l, lang, largeur=96):
    """Coupe une ligne de code trop longue pour la page. En shell, la coupure
    utilise la continuation par barre oblique inverse, ce qui conserve une
    commande valide ; ailleurs, la suite est simplement indentée."""
    if len(l) <= largeur + 1:
        return [l]
    shell = lang in ("bash", "tshark", "powershell")
    retrait = len(l) - len(l.lstrip()) + 4
    morceaux = []
    reste = l
    limite = largeur - (2 if shell else 0)
    while len(reste) > largeur + 1:
        i = reste.rfind(" -", retrait + 10, limite) if shell else -1
        if i <= 0:
            i = reste.rfind(" ", retrait + 10, limite)
        if i <= 0:
            break
        morceaux.append(reste[:i] + (" \\" if shell else ""))
        reste = " " * retrait + reste[i + 1:].lstrip()
    morceaux.append(reste)
    return morceaux

class BandeauModule(Flowable):
    def __init__(self, numero, titre, cle):
        super().__init__()
        self.numero, self.titre, self.cle = numero, titre, cle
        self.toc = (0, (f"Module {numero} : {titre}" if numero else titre), cle)

    def wrap(self, aw, ah):
        self.aw = aw
        self.lignes = self._couper(self.titre, aw - 10)
        self.haut = 44 if self.numero else 22
        self.h = self.haut + 26 * (len(self.lignes) - 1) + 22
        return aw, self.h

    def _couper(self, t, largeur):
        from reportlab.pdfbase.pdfmetrics import stringWidth
        mots, lignes, cur = t.split(), [], ""
        for m in mots:
            essai = (cur + " " + m).strip()
            if stringWidth(essai, "Plex-SemiBold", 23) > largeur and cur:
                lignes.append(cur)
                cur = m
            else:
                cur = essai
        lignes.append(cur)
        return lignes

    def draw(self):
        c = self.canv
        y = self.h
        if self.numero:
            c.setFillColor(C.BLEU_ELEC)
            c.setFont("Plex-SemiBold", 10.5)
            c.drawString(0, y - 14, f"MODULE {self.numero}")
            c.setFillColor(C.GRIS_TRAIT)
            c.rect(78, y - 11, self.aw - 78, 0.8, stroke=0, fill=1)
        c.setFillColor(C.BLEU_NUIT)
        c.setFont("Plex-SemiBold", 23)
        yy = y - self.haut
        for l in self.lignes:
            c.drawString(0, yy, l)
            yy -= 26
        c.setFillColor(C.ORANGE)
        c.rect(0, yy + 10, 46, 3, stroke=0, fill=1)


class Titre(Paragraph):
    def __init__(self, texte, style, niveau=None, cle=None, toc_texte=None):
        super().__init__(texte, style)
        if niveau is not None:
            self.toc = (niveau, toc_texte, cle)


class Repere(Flowable):
    """Repère invisible qui met à jour le titre courant affiché en en-tête."""

    def __init__(self, texte):
        super().__init__()
        self.texte = texte

    def wrap(self, aw, ah):
        return 0, 0

    def draw(self):
        self.canv._titre_courant = self.texte


# ---------------------------------------------------------------------------
# Document
# ---------------------------------------------------------------------------

class Manuel(BaseDocTemplate):
    def __init__(self, chemin, **kw):
        super().__init__(chemin, pagesize=(C.PAGE_L, C.PAGE_H), leftMargin=C.MARGE_G, rightMargin=C.MARGE_D,
                         topMargin=C.MARGE_H, bottomMargin=C.MARGE_B, title="Wireshark Masterclass : de zéro à héros",
                         author="Hissein Banaye Hassan",
                         subject="Analyse réseau, Packet Analysis et Network Forensics avec Wireshark",
                         keywords="Wireshark, TShark, analyse réseau, forensics, SOC, PCAP", lang="fr-FR", **kw)
        cadre = Frame(C.MARGE_G, C.MARGE_B, C.LARGEUR_UTILE, C.PAGE_H - C.MARGE_H - C.MARGE_B, id="corps",
                      leftPadding=0, rightPadding=0, topPadding=0, bottomPadding=0)
        self.addPageTemplates([
            PageTemplate("couverture", [cadre], onPage=dessiner_couverture),
            PageTemplate("liminaire", [cadre], onPageEnd=self.pied_simple),
            PageTemplate("normal", [cadre], onPageEnd=self.decor),
        ])
        self.titre_courant = ""

    def beforeDocument(self):
        self._niv = -1
        self.titre_courant = ""

    def afterFlowable(self, f):
        if isinstance(f, Repere):
            self.titre_courant = f.texte
        if hasattr(f, "toc"):
            niveau, texte, cle = f.toc
            self.canv.bookmarkPage(cle)
            niv = min(niveau, getattr(self, "_niv", -1) + 1)
            self._niv = niv
            self.canv.addOutlineEntry(texte, cle, level=niv, closed=niv >= 1)
            self.notify("TOCEntry", (niveau, texte, self.page, cle))

    def pied_simple(self, c, doc):
        c.saveState()
        c.setFont("Plex", 8)
        c.setFillColor(C.GRIS)
        c.drawCentredString(C.PAGE_L / 2, 12 * mm, str(doc.page))
        c.restoreState()

    def decor(self, c, doc):
        c.saveState()
        haut = C.PAGE_H - 14 * mm
        c.setStrokeColor(C.GRIS_TRAIT)
        c.setLineWidth(0.6)
        c.line(C.MARGE_G, haut - 3, C.PAGE_L - C.MARGE_D, haut - 3)
        c.setFont("Plex-SemiBold", 7.6)
        c.setFillColor(C.BLEU_NUIT)
        c.drawString(C.MARGE_G, haut, "WIRESHARK MASTERCLASS")
        c.setFont("Plex", 7.6)
        c.setFillColor(C.GRIS)
        c.drawRightString(C.PAGE_L - C.MARGE_D, haut, self.titre_courant)
        bas = 12 * mm
        c.line(C.MARGE_G, bas + 9, C.PAGE_L - C.MARGE_D, bas + 9)
        c.setFont("Plex", 7.4)
        c.drawString(C.MARGE_G, bas, "Hissein Banaye Hassan, Expert certifié en Cybersécurité")
        c.setFont("Plex-SemiBold", 8.2)
        c.setFillColor(C.BLEU_NUIT)
        c.drawRightString(C.PAGE_L - C.MARGE_D, bas, str(doc.page))
        c.restoreState()


def dessiner_couverture(c, doc):
    import math
    import random
    L, H = C.PAGE_L, C.PAGE_H
    c.saveState()
    c.setFillColor(C.BLEU_NUIT)
    c.rect(0, H * 0.34, L, H * 0.66, stroke=0, fill=1)
    # Illustration : graphe de flux réseau et trame de paquets
    r = random.Random(11)
    noeuds = [(r.uniform(40, L - 40), r.uniform(H * 0.40, H * 0.70)) for _ in range(34)]
    c.setLineWidth(0.45)
    for i, (x, y) in enumerate(noeuds):
        voisins = sorted(noeuds, key=lambda p: (p[0] - x) ** 2 + (p[1] - y) ** 2)[1:4]
        for (x2, y2) in voisins:
            c.setStrokeColor(colors.Color(0.07, 0.38, 0.9, alpha=0.45))
            c.line(x, y, x2, y2)
    for i, (x, y) in enumerate(noeuds):
        rayon = 2.2 if i % 5 else 4.2
        c.setFillColor(C.ORANGE if i % 9 == 0 else C.BLEU_ELEC)
        c.circle(x, y, rayon, stroke=0, fill=1)
    # Bandes évoquant la liste des paquets
    y = H * 0.355
    for i in range(7):
        largeur = r.uniform(0.35, 0.95) * (L - 80)
        c.setFillColor(colors.Color(1, 1, 1, alpha=0.06 + 0.03 * (i % 3)))
        c.rect(40, y + i * 9, largeur, 5, stroke=0, fill=1)
    # Courbe type I/O Graph
    c.setStrokeColor(C.ORANGE)
    c.setLineWidth(1.3)
    p = c.beginPath()
    p.moveTo(40, H * 0.74)
    for k in range(0, 260):
        x = 40 + k * (L - 80) / 260
        v = 6 * math.sin(k / 6.0) + (22 if k % 26 in (0, 1) else 0)
        p.lineTo(x, H * 0.74 + v)
    c.drawPath(p, stroke=1, fill=0)
    # Titre
    c.setFillColor(C.BLEU_ELEC)
    c.setFont("Plex-SemiBold", 11)
    c.drawString(48, H - 70, "FORMATION PROFESSIONNELLE EN CYBERSÉCURITÉ")
    c.setFillColor(C.BLANC)
    c.setFont("Plex-Bold", 46)
    c.drawString(46, H - 140, "WIRESHARK")
    c.drawString(46, H - 188, "MASTERCLASS")
    c.setFillColor(C.ORANGE)
    c.rect(48, H - 210, 70, 4, stroke=0, fill=1)
    c.setFillColor(colors.HexColor("#C9D6EA"))
    c.setFont("Plex-Light", 19)
    c.drawString(48, H - 242, "De zéro à héros")
    # Bas de page
    c.setFillColor(C.BLEU_NUIT)
    c.setFont("Plex-SemiBold", 15.5)
    c.drawString(48, H * 0.34 - 58, "Le guide complet de l'analyse réseau,")
    c.drawString(48, H * 0.34 - 79, "du Packet Analysis et du Network Forensics")
    c.setFillColor(C.GRIS)
    c.setFont("Plex", 10)
    lignes = ["Réseaux et protocoles, captures, filtres d'affichage, TCP avancé,",
              "analyse de sécurité, investigation SOC, forensique réseau, TShark et automatisation.",
              "Dix laboratoires, cinq études de cas et un examen final corrigé."]
    for i, t in enumerate(lignes):
        c.drawString(48, H * 0.34 - 112 - i * 15, t)
    # Auteur
    c.setFillColor(C.ORANGE)
    c.rect(48, 92, 3, 30, stroke=0, fill=1)
    c.setFillColor(C.BLEU_NUIT)
    c.setFont("Plex-SemiBold", 13)
    c.drawString(58, 110, "Hissein Banaye Hassan")
    c.setFillColor(C.BLEU_ELEC)
    c.setFont("Plex", 10)
    c.drawString(58, 94, "Expert certifié en Cybersécurité")
    c.setStrokeColor(C.GRIS_TRAIT)
    c.line(48, 70, L - 48, 70)
    c.setFillColor(C.BLEU_NUIT)
    c.setFont("Plex-SemiBold", 9.5)
    c.drawString(48, 52, "Formation professionnelle en cybersécurité")
    c.setFont("Plex", 9)
    c.setFillColor(C.GRIS)
    c.drawRightString(L - 48, 52, "Édition 2026")
    c.restoreState()


# ---------------------------------------------------------------------------
# Analyse du contenu
# ---------------------------------------------------------------------------

BOITES = {
    "note": (C.BLEU_ELEC, C.BLEU_CLAIR, "À retenir"),
    "definition": (C.BLEU_NUIT, C.GRIS_CLAIR, "Définition"),
    "attention": (C.ORANGE, C.ORANGE_CLAIR, "Attention"),
    "pratique": (C.VERT, C.VERT_CLAIR, "Bonne pratique"),
    "soc": (C.BLEU_NUIT, C.BLEU_CLAIR, "Point de vue SOC"),
    "exercice": (C.BLEU_ELEC, C.GRIS_CLAIR, "Exercice"),
    "corrige": (C.VERT, C.VERT_CLAIR, "Corrigé"),
    "lab": (C.BLEU_NUIT, C.GRIS_CLAIR, "Laboratoire"),
}

LIBELLES_CODE = {"filtre": "Filtre d'affichage", "bpf": "Filtre de capture (BPF)", "bash": "Terminal",
                 "python": "Python", "texte": "Sortie", "kql": "KQL (Microsoft Sentinel)", "tshark": "Terminal",
                 "powershell": "PowerShell", "ini": "Configuration"}


class Analyseur:
    def __init__(self, st):
        self.st = st
        self.module = 0
        self.section = 0
        self.sous = 0
        self.figure = 0
        self.tableau = 0
        self.cles = 0
        self.filtres = []  # (filtre, source) pour la vérification
        self.codes = []    # (langage, code, source)
        self.alertes = []
        self.numerote = True

    def cle(self):
        self.cles += 1
        return f"k{self.cles}"

    # -- blocs ---------------------------------------------------------------
    def paragraphe(self, t, style="corps"):
        return ParagrapheSur(enrichir(t), self.st[style])

    def code(self, lang, lignes, source):
        texte = "\n".join(lignes)
        self.codes.append((lang, texte, source))
        if lang == "filtre":
            for l in lignes:
                if l.strip() and not l.strip().startswith("#"):
                    self.filtres.append((l.strip(), source))
        affichees = []
        for l in lignes:
            affichees.extend(couper_ligne(l, lang))
        for l in affichees:
            if len(l) > 97:
                self.alertes.append(f"{source} : ligne de code trop longue ({len(l)}) : {l[:50]}")
        lib = LIBELLES_CODE.get(lang, lang)
        corps = XPreformatted(echapper("\n".join(affichees)), self.st["code"])
        etiquette = Paragraph(f'<font name="Plex-SemiBold" size="6.6" color="#5B6573">{lib.upper()}</font>',
                              self.st["cellule"])
        t = Table([[etiquette], [corps]], colWidths=[C.LARGEUR_UTILE])
        t.setStyle(TableStyle([
            ("BACKGROUND", (0, 0), (-1, -1), C.GRIS_CLAIR),
            ("LINEBEFORE", (0, 0), (0, -1), 2.2, C.ORANGE if lang == "bpf" else C.BLEU_ELEC),
            ("LEFTPADDING", (0, 0), (-1, -1), 9), ("RIGHTPADDING", (0, 0), (-1, -1), 6),
            ("TOPPADDING", (0, 0), (-1, 0), 4), ("BOTTOMPADDING", (0, 0), (-1, 0), 0),
            ("TOPPADDING", (0, 1), (-1, 1), 2), ("BOTTOMPADDING", (0, 1), (-1, 1), 6),
        ]))
        return [t, Spacer(1, 7)]

    def tableau_md(self, lignes, largeurs=None, mono_col=None):
        rangs = []
        for l in lignes:
            l = l.strip()
            if re.match(r"^\|[\s:|-]+\|$", l) and "-" in l:
                continue
            cellules = [c.strip().replace("\\|", "|") for c in re.split(r"(?<!\\)\|", l.strip()[1:-1])]
            rangs.append(cellules)
        n = max(len(r) for r in rangs)
        data = []
        for i, r in enumerate(rangs):
            r = r + [""] * (n - len(r))
            if i == 0:
                data.append([Paragraph(enrichir(c), self.st["entete"]) for c in r])
            else:
                ligne = []
                for j, c in enumerate(r):
                    if mono_col is not None and j == mono_col:
                        ligne.append(Paragraph(echapper(c), self.st["cellule_mono"]))
                    else:
                        ligne.append(Paragraph(enrichir(c), self.st["cellule"]))
                data.append(ligne)
        if largeurs:
            tot = sum(largeurs)
            cw = [C.LARGEUR_UTILE * x / tot for x in largeurs]
        else:
            longueurs = [max(len(r[j]) if j < len(r) else 0 for r in rangs) + 6 for j in range(n)]
            longueurs = [min(max(x, 10), 70) for x in longueurs]
            tot = sum(longueurs)
            cw = [C.LARGEUR_UTILE * x / tot for x in longueurs]
        t = Table(data, colWidths=cw, repeatRows=1)
        style = [
            ("BACKGROUND", (0, 0), (-1, 0), C.BLEU_NUIT),
            ("VALIGN", (0, 0), (-1, -1), "TOP"),
            ("LINEBELOW", (0, 0), (-1, -1), 0.4, C.GRIS_TRAIT),
            ("LEFTPADDING", (0, 0), (-1, -1), 5), ("RIGHTPADDING", (0, 0), (-1, -1), 5),
            ("TOPPADDING", (0, 0), (-1, -1), 3.2), ("BOTTOMPADDING", (0, 0), (-1, -1), 3.6),
        ]
        for i in range(1, len(data)):
            if i % 2 == 0:
                style.append(("BACKGROUND", (0, i), (-1, i), C.GRIS_CLAIR))
        t.setStyle(TableStyle(style))
        return [t, Spacer(1, 9)]

    def boite(self, genre, titre, lignes_internes, source):
        bord, fond, defaut = BOITES[genre]
        contenu = self.analyser(lignes_internes, source, dans_boite=True)
        titre = titre or defaut
        rangs = [[Paragraph(enrichir(titre), self.st["boite_titre"])]]
        for f in contenu:
            rangs.append([f])
        t = Table(rangs, colWidths=[C.LARGEUR_UTILE])
        t.setStyle(TableStyle([
            ("BACKGROUND", (0, 0), (-1, -1), fond),
            ("LINEBEFORE", (0, 0), (0, -1), 3, bord),
            ("LEFTPADDING", (0, 0), (-1, -1), 11), ("RIGHTPADDING", (0, 0), (-1, -1), 10),
            ("TOPPADDING", (0, 0), (-1, -1), 1), ("BOTTOMPADDING", (0, 0), (-1, -1), 1),
            ("TOPPADDING", (0, 0), (-1, 0), 7), ("BOTTOMPADDING", (0, -1), (-1, -1), 6),
        ]))
        return [CondPageBreak(32 * mm), Spacer(1, 2), t, Spacer(1, 9)]

    def tableau_filtres(self, titre, lignes, source):
        rangs = [["Filtre d'affichage", "Utilité", "Exemple d'usage"]]
        for l in lignes:
            if not l.strip():
                continue
            parts = [p.strip() for p in l.split(" @@ ")]
            if len(parts) != 3:
                self.alertes.append(f"{source} : ligne de filtres mal formée : {l[:60]}")
                continue
            rangs.append(parts)
            self.filtres.append((parts[0], source))
        self.tableau += 1
        data = [[Paragraph(c, self.st["entete"]) for c in rangs[0]]]
        for r in rangs[1:]:
            data.append([Paragraph(echapper(r[0]), self.st["cellule_mono"]),
                         Paragraph(enrichir(r[1]), self.st["cellule"]),
                         Paragraph(enrichir(r[2]), self.st["cellule"])])
        cw = [C.LARGEUR_UTILE * x for x in (0.40, 0.33, 0.27)]
        t = Table(data, colWidths=cw, repeatRows=1)
        style = [("BACKGROUND", (0, 0), (-1, 0), C.BLEU_NUIT), ("VALIGN", (0, 0), (-1, -1), "TOP"),
                 ("LINEBELOW", (0, 0), (-1, -1), 0.4, C.GRIS_TRAIT),
                 ("LEFTPADDING", (0, 0), (-1, -1), 5), ("RIGHTPADDING", (0, 0), (-1, -1), 5),
                 ("TOPPADDING", (0, 0), (-1, -1), 3), ("BOTTOMPADDING", (0, 0), (-1, -1), 3.4)]
        for i in range(1, len(data)):
            if i % 2 == 0:
                style.append(("BACKGROUND", (0, i), (-1, i), C.GRIS_CLAIR))
        t.setStyle(TableStyle(style))
        tit = Paragraph(f'<font color="#1260E6">Tableau {self.tableau}</font>  {enrichir(titre)}', self.st["h4"])
        return [CondPageBreak(60 * mm), tit, t, Spacer(1, 10)]

    def image(self, legende, fichier, largeur_pct):
        chemin = os.path.join(IMAGES, fichier)
        if not os.path.exists(chemin):
            self.alertes.append(f"image manquante : {fichier}")
            return []
        from PIL import Image as PI
        with PI.open(chemin) as im:
            w, h = im.size
        lw = C.LARGEUR_UTILE * largeur_pct / 100
        lh = lw * h / w
        hmax = 175 * mm
        if lh > hmax:
            lh = hmax
            lw = lh * w / h
        self.figure += 1
        img = Image(chemin, width=lw, height=lh)
        cadre = Table([[img]], colWidths=[lw + 2])
        cadre.setStyle(TableStyle([("BOX", (0, 0), (-1, -1), 0.6, C.GRIS_TRAIT),
                                   ("LEFTPADDING", (0, 0), (-1, -1), 1), ("RIGHTPADDING", (0, 0), (-1, -1), 1),
                                   ("TOPPADDING", (0, 0), (-1, -1), 1), ("BOTTOMPADDING", (0, 0), (-1, -1), 1)]))
        leg = Paragraph(f"<b>Figure {self.figure}</b> : {enrichir(legende)}", self.st["legende"])
        return [Spacer(1, 3), KeepTogether([cadre, leg])]

    def schema(self, nom, legende):
        fn = schemas.TOUS.get(nom)
        if not fn:
            self.alertes.append(f"schéma inconnu : {nom}")
            return []
        d = fn()
        try:
            from reportlab.graphics import renderSVG
            renderSVG.drawToFile(d, os.path.join(IMAGES, "schemas", nom + ".svg"))
        except Exception:
            pass
        self.figure += 1
        leg = Paragraph(f"<b>Figure {self.figure}</b> : {enrichir(legende)}", self.st["legende"])
        return [Spacer(1, 4), KeepTogether([d, Spacer(1, 2), leg])]

    def liste(self, items, ordonnee=False):
        elements = []
        for it in items:
            elements.append(ListItem(Paragraph(enrichir(it), self.st["liste"]), leftIndent=14,
                                     bulletColor=C.BLEU_ELEC))
        if ordonnee:
            lf = ListFlowable(elements, bulletType="1", bulletFormat="%s.", leftIndent=16,
                              bulletFontName="Plex-SemiBold", bulletFontSize=8.8, bulletColor=C.BLEU_ELEC)
        else:
            lf = ListFlowable(elements, bulletType="bullet", start="\u2022", leftIndent=14,
                              bulletFontName="Plex", bulletFontSize=8.5, bulletColor=C.BLEU_ELEC)
        return [lf, Spacer(1, 5)]

    def qcm(self, numero, question, options):
        bloc = [Paragraph(f'<font name="Plex-SemiBold" color="#1260E6">{numero}.</font> '
                          + enrichir(question), self.st["qcm_q"])]
        for o in options:
            lettre, _, texte = o.partition(" ")
            bloc.append(Paragraph(f'<font name="Plex-SemiBold">{lettre}</font> ' + enrichir(texte),
                                  self.st["qcm_o"]))
        bloc.append(Spacer(1, 4))
        return [KeepTogether(bloc)]

    # -- analyse ---------------------------------------------------------------
    def analyser(self, lignes, source, dans_boite=False):
        out = []
        i = 0
        para = []
        largeurs = None

        def vider():
            if para:
                out.append(self.paragraphe(" ".join(para), "boite" if dans_boite else "corps"))
                para.clear()

        while i < len(lignes):
            l = lignes[i]
            s = l.strip()
            if not s:
                vider()
                i += 1
                continue
            if s.startswith("```"):
                vider()
                lang = s[3:].strip() or "texte"
                j = i + 1
                bloc = []
                while j < len(lignes) and not lignes[j].strip().startswith("```"):
                    bloc.append(lignes[j].rstrip("\n"))
                    j += 1
                out += self.code(lang, bloc, source)
                i = j + 1
                continue
            if s.startswith(":::") and len(s) > 3:
                vider()
                entete = s[3:].strip()
                genre, _, titre = entete.partition(" ")
                j = i + 1
                bloc = []
                prof = 0
                while j < len(lignes):
                    sj = lignes[j].strip()
                    if sj == ":::" and prof == 0:
                        break
                    bloc.append(lignes[j])
                    j += 1
                if genre == "filtres":
                    out += self.tableau_filtres(titre, bloc, source)
                else:
                    out += self.boite(genre, titre.strip(), bloc, source)
                i = j + 1
                continue
            if s.startswith("@@colonnes"):
                largeurs = [float(x) for x in s.split()[1:]]
                i += 1
                continue
            if s.startswith("@@page"):
                vider()
                out.append(PageBreak())
                i += 1
                continue
            if s.startswith("@@cond"):
                vider()
                out.append(CondPageBreak(float(s.split()[1]) * mm))
                i += 1
                continue
            if s.startswith("@@schema"):
                vider()
                nom, _, leg = s[8:].partition("|")
                out += self.schema(nom.strip(), leg.strip())
                i += 1
                continue
            m = re.match(r"^!\[(.*)\]\(([^)]+)\)(\{(\d+)\})?$", s)
            if m:
                vider()
                out += self.image(m.group(1), m.group(2), int(m.group(4) or 100))
                i += 1
                continue
            if s.startswith("|"):
                vider()
                j = i
                bloc = []
                while j < len(lignes) and lignes[j].strip().startswith("|"):
                    bloc.append(lignes[j])
                    j += 1
                out += self.tableau_md(bloc, largeurs)
                largeurs = None
                i = j
                continue
            if re.match(r"^(- |\d+\. )", s):
                vider()
                ordonnee = bool(re.match(r"^\d+\. ", s))
                items = []
                j = i
                while j < len(lignes) and re.match(r"^(- |\d+\. )", lignes[j].strip()):
                    t = re.sub(r"^(- |\d+\. )", "", lignes[j].strip())
                    j += 1
                    while j < len(lignes) and lignes[j].startswith("  ") and lignes[j].strip() and \
                            not re.match(r"^(- |\d+\. )", lignes[j].strip()):
                        t += " " + lignes[j].strip()
                        j += 1
                    items.append(t)
                out += self.liste(items, ordonnee)
                i = j
                continue
            if s.startswith("??"):
                vider()
                numero, _, question = s[2:].strip().partition("|")
                options = []
                j = i + 1
                while j < len(lignes) and re.match(r"^[A-E]\. ", lignes[j].strip()):
                    options.append(lignes[j].strip())
                    j += 1
                out += self.qcm(numero.strip(), question.strip(), options)
                i = j
                continue
            if s.startswith("#"):
                vider()
                out += self.titre(s)
                i += 1
                continue
            if s.startswith(">>"):
                vider()
                out.append(self.paragraphe(s[2:].strip(), "chapeau"))
                i += 1
                continue
            para.append(s)
            i += 1
        vider()
        return out

    def titre(self, s):
        niveau = len(s) - len(s.lstrip("#"))
        texte = s[niveau:].strip()
        non_num = texte.startswith("*")
        if non_num:
            texte = texte[1:].strip()
        cle = self.cle()
        if niveau == 1:
            m = re.match(r"Module (\d+)\s*:\s*(.+)", texte)
            self.section = 0
            elements = [NextPageTemplate("normal"), PageBreak()]
            if m:
                self.module = int(m.group(1))
                self.numerote = True
                elements += [Repere(f"Module {self.module} : {m.group(2)}"),
                             BandeauModule(self.module, m.group(2), cle), Spacer(1, 14)]
            else:
                self.numerote = not non_num
                if non_num:
                    self.module = 0
                elements += [Repere(texte), BandeauModule(None, texte, cle), Spacer(1, 14)]
            return elements
        if niveau == 2:
            if self.numerote and self.module:
                self.section += 1
                self.sous = 0
                num = f"{self.module}.{self.section}"
                p = Titre(f'<font color="#1260E6">{num}</font>  {enrichir(texte)}', self.st["h2"], 1, cle,
                          f"{num}  {texte}")
            else:
                p = Titre(enrichir(texte), self.st["h2"], 1, cle, texte)
            return [CondPageBreak(38 * mm), p]
        if niveau == 3:
            if self.numerote and self.module:
                self.sous += 1
                num = f"{self.module}.{self.section}.{self.sous}"
                return [CondPageBreak(26 * mm), Paragraph(f"{num}  {enrichir(texte)}", self.st["h3"])]
            return [CondPageBreak(26 * mm), Paragraph(enrichir(texte), self.st["h3"])]
        return [Paragraph(enrichir(texte), self.st["h4"])]


def construire(sortie, verifier=True):
    C.enregistrer_polices()
    st = C.styles()
    doc = Manuel(sortie)
    an = Analyseur(st)
    histoire = [Spacer(1, 1), NextPageTemplate("liminaire"), PageBreak()]
    fichiers = sorted(glob.glob(os.path.join(RACINE, "contenu", "*.txt")))
    toc_insere = False
    for f in fichiers:
        nom = os.path.basename(f)
        with open(f, encoding="utf-8") as fh:
            lignes = fh.read().split("\n")
        if nom.startswith("01") and not toc_insere:
            pass
        if "@@sommaire" in "\n".join(lignes):
            idx = [k for k, l in enumerate(lignes) if l.strip() == "@@sommaire"][0]
            histoire += an.analyser(lignes[:idx], nom)
            toc = TableOfContents()
            toc.levelStyles = [st["toc0"], st["toc1"]]
            toc.dotsMinLevel = 0
            histoire += [PageBreak(), Paragraph("Table des matières", st["h2"]), Spacer(1, 4), toc]
            histoire += an.analyser(lignes[idx + 1:], nom)
            toc_insere = True
        else:
            histoire += an.analyser(lignes, nom)
    doc.multiBuild(histoire)
    return an
