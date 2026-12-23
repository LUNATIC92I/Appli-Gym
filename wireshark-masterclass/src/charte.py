"""Charte graphique du manuel : couleurs, polices et styles de paragraphes."""
import os

from reportlab.lib import colors
from reportlab.lib.enums import TA_CENTER, TA_JUSTIFY, TA_LEFT
from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import ParagraphStyle
from reportlab.lib.units import mm
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.lib.fonts import addMapping

RACINE = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
POLICES = os.path.join(RACINE, "ressources", "polices")

# Couleurs
BLEU_NUIT = colors.HexColor("#0B1F3A")
BLEU_NUIT_2 = colors.HexColor("#142C4F")
BLEU_ELEC = colors.HexColor("#1260E6")
BLEU_CLAIR = colors.HexColor("#E8F0FE")
ORANGE = colors.HexColor("#E8710A")
ORANGE_CLAIR = colors.HexColor("#FFF3E6")
TEXTE = colors.HexColor("#1F2328")
GRIS = colors.HexColor("#5B6573")
GRIS_CLAIR = colors.HexColor("#F4F6F9")
GRIS_TRAIT = colors.HexColor("#D5DBE3")
VERT = colors.HexColor("#1E7F4F")
VERT_CLAIR = colors.HexColor("#EAF6EF")
ROUGE = colors.HexColor("#B42318")
BLANC = colors.white

PAGE_L, PAGE_H = A4
MARGE_G, MARGE_D, MARGE_H, MARGE_B = 22 * mm, 20 * mm, 24 * mm, 22 * mm
LARGEUR_UTILE = PAGE_L - MARGE_G - MARGE_D


def enregistrer_polices():
    p = lambda f: os.path.join(POLICES, f)
    pdfmetrics.registerFont(TTFont("Plex", p("IBMPlexSans-Regular.ttf")))
    pdfmetrics.registerFont(TTFont("Plex-Bold", p("IBMPlexSans-Bold.ttf")))
    pdfmetrics.registerFont(TTFont("Plex-Italic", p("IBMPlexSans-Italic.ttf")))
    pdfmetrics.registerFont(TTFont("Plex-BoldItalic", p("IBMPlexSans-BoldItalic.ttf")))
    pdfmetrics.registerFont(TTFont("Plex-SemiBold", p("IBMPlexSans-SemiBold.ttf")))
    pdfmetrics.registerFont(TTFont("Plex-Medium", p("IBMPlexSans-Medium.ttf")))
    pdfmetrics.registerFont(TTFont("Plex-Light", p("IBMPlexSans-Light.ttf")))
    pdfmetrics.registerFont(TTFont("Mono", p("IBMPlexMono-Regular.ttf")))
    pdfmetrics.registerFont(TTFont("Mono-Bold", p("IBMPlexMono-Bold.ttf")))
    pdfmetrics.registerFont(TTFont("Mono-Medium", p("IBMPlexMono-Medium.ttf")))
    addMapping("Plex", 0, 0, "Plex")
    addMapping("Plex", 1, 0, "Plex-Bold")
    addMapping("Plex", 0, 1, "Plex-Italic")
    addMapping("Plex", 1, 1, "Plex-BoldItalic")
    addMapping("Mono", 0, 0, "Mono")
    addMapping("Mono", 1, 0, "Mono-Bold")
    addMapping("Mono", 0, 1, "Mono")
    addMapping("Mono", 1, 1, "Mono-Bold")


CORPS = 9.7
INTERLIGNE = 14.4


def styles():
    s = {}
    base = dict(fontName="Plex", fontSize=CORPS, leading=INTERLIGNE, textColor=TEXTE,
                hyphenationLang="fr_FR", embeddedHyphenation=1, uriWasteReduce=0.3)
    s["corps"] = ParagraphStyle("corps", alignment=TA_JUSTIFY, spaceAfter=6.5, **base)
    s["corps_g"] = ParagraphStyle("corps_g", alignment=TA_LEFT, spaceAfter=6.5, **base)
    s["chapeau"] = ParagraphStyle("chapeau", parent=s["corps"], fontName="Plex-Light", fontSize=11.2,
                                  leading=16.5, textColor=BLEU_NUIT, spaceAfter=10)
    s["h2"] = ParagraphStyle("h2", fontName="Plex-SemiBold", fontSize=15, leading=19, textColor=BLEU_NUIT,
                             spaceBefore=16, spaceAfter=7, keepWithNext=1)
    s["h3"] = ParagraphStyle("h3", fontName="Plex-SemiBold", fontSize=11.6, leading=15, textColor=BLEU_ELEC,
                             spaceBefore=11, spaceAfter=4.5, keepWithNext=1)
    s["h4"] = ParagraphStyle("h4", fontName="Plex-Bold", fontSize=9.9, leading=13.5, textColor=BLEU_NUIT,
                             spaceBefore=8, spaceAfter=3, keepWithNext=1)
    s["liste"] = ParagraphStyle("liste", parent=s["corps"], spaceAfter=2.5, alignment=TA_LEFT)
    s["qcm_q"] = ParagraphStyle("qcm_q", parent=s["corps"], spaceAfter=2, alignment=TA_LEFT)
    s["qcm_o"] = ParagraphStyle("qcm_o", parent=s["corps"], leftIndent=16, spaceAfter=0.5,
                                alignment=TA_LEFT, leading=13)
    s["code"] = ParagraphStyle("code", fontName="Mono", fontSize=7.9, leading=10.6, textColor=colors.HexColor("#14233B"))
    s["cellule"] = ParagraphStyle("cellule", fontName="Plex", fontSize=8.4, leading=11.2, textColor=TEXTE,
                                  hyphenationLang="fr_FR", embeddedHyphenation=1)
    s["cellule_mono"] = ParagraphStyle("cellule_mono", fontName="Mono", fontSize=7.7, leading=10.4,
                                       textColor=colors.HexColor("#0A3D9C"))
    s["entete"] = ParagraphStyle("entete", fontName="Plex-SemiBold", fontSize=8.4, leading=11, textColor=BLANC)
    s["legende"] = ParagraphStyle("legende", fontName="Plex-Italic", fontSize=8.3, leading=11, textColor=GRIS,
                                  alignment=TA_CENTER, spaceBefore=3, spaceAfter=10)
    s["boite_titre"] = ParagraphStyle("boite_titre", fontName="Plex-Bold", fontSize=9.2, leading=12.5,
                                      textColor=BLEU_NUIT, spaceAfter=2)
    s["boite"] = ParagraphStyle("boite", parent=s["corps"], fontSize=9.1, leading=13.2, spaceAfter=3.5)
    s["toc0"] = ParagraphStyle("toc0", fontName="Plex-SemiBold", fontSize=10.2, leading=14, textColor=BLEU_NUIT,
                               spaceBefore=7, leftIndent=0)
    s["toc1"] = ParagraphStyle("toc1", fontName="Plex", fontSize=8.9, leading=12.2, textColor=TEXTE,
                               leftIndent=16, spaceBefore=0.5)
    s["centre"] = ParagraphStyle("centre", parent=s["corps"], alignment=TA_CENTER)
    return s
