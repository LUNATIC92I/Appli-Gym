"""Lettre de motivation, UNCTAD Information Systems Officer P-3 (JO 288163).
Même charte que le CV ; le PDF est produit par LibreOffice."""
from docx import Document
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Pt, Cm, RGBColor

NAVY = RGBColor(0x14, 0x2B, 0x4C); ANTH = RGBColor(0x33, 0x3A, 0x42); GREY = RGBColor(0x5F, 0x67, 0x70)

doc = Document()
sec = doc.sections[0]
sec.page_height, sec.page_width = Cm(29.7), Cm(21.0)
sec.top_margin = Cm(1.6); sec.bottom_margin = Cm(1.4)
sec.left_margin = sec.right_margin = Cm(2.1)
st = doc.styles["Normal"]
st.font.name = "Calibri"; st.font.size = Pt(10.5); st.font.color.rgb = ANTH
st.element.rPr.rFonts.set(qn("w:eastAsia"), "Calibri")
st.paragraph_format.space_after = Pt(0); st.paragraph_format.line_spacing = 1.1
doc.core_properties.author = "Hissein Banaye Hassan"
doc.core_properties.title = "Cover letter, UNCTAD Information Systems Officer P-3 (JO 288163)"


def run(p, t, bold=False, size=None, color=None, italic=False):
    r = p.add_run(t); r.bold = bold; r.italic = italic
    if size: r.font.size = Pt(size)
    if color is not None: r.font.color.rgb = color
    return r


def bordure(p):
    b = OxmlElement("w:pBdr"); e = OxmlElement("w:bottom")
    for k, v in (("val", "single"), ("sz", "12"), ("space", "1"), ("color", "142B4C")):
        e.set(qn(f"w:{k}"), v)
    b.append(e); p._p.get_or_add_pPr().append(b)


def corps(t, after=7):
    p = doc.add_paragraph(); p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
    p.paragraph_format.space_after = Pt(after)
    run(p, t)
    return p


p = doc.add_paragraph(); run(p, "HISSEIN BANAYE HASSAN", True, 18, NAVY)
p = doc.add_paragraph(); run(p, "Senior Information Systems, IT Infrastructure and Cybersecurity Specialist", True, 11, ANTH)
p = doc.add_paragraph(); p.paragraph_format.space_before = Pt(3); p.paragraph_format.space_after = Pt(12)
run(p, "Abidjan, Côte d'Ivoire  |  hisseinbanaye39@gmail.com  |  +225 07 09 98 85 64", size=9.5, color=GREY)
bordure(p)

p = doc.add_paragraph(); p.paragraph_format.space_after = Pt(10)
for i, l in enumerate(["Hiring Manager, ASYCUDA Programme", "Division on Technology and Logistics",
                       "United Nations Conference on Trade and Development (UNCTAD)"]):
    run(p, l, bold=(i == 0), color=NAVY if i == 0 else ANTH)
    if i < 2: run(p, "\n")
p = doc.add_paragraph(); p.paragraph_format.space_after = Pt(10); run(p, "Abidjan, 23 December 2026", color=GREY)

p = doc.add_paragraph(); p.paragraph_format.space_after = Pt(10)
run(p, "Subject: Application for the position of Information Systems Officer (P-3), Kinshasa, Job Opening 288163", True, color=NAVY)

corps("Dear Hiring Manager,")
corps("I am applying for the position of Information Systems Officer with the ASYCUDA Programme in Kinshasa. Over more "
      "than seven years, I have administered, secured and supported information systems in demanding environments, "
      "most recently within the World Food Programme in Chad and the African Development Bank in Abidjan. I would like "
      "to put this experience at the service of the customs modernisation work that UNCTAD leads in the Democratic "
      "Republic of the Congo.")
corps("At the African Development Bank, I contribute to the operation and protection of an IT environment of more than "
      "5,000 endpoints built on Microsoft Azure, Microsoft 365 and Microsoft Entra ID. My daily work involves analysing "
      "large volumes of system and network data, resolving complex incidents with infrastructure, application and "
      "cloud teams, managing identities and access rights, and writing technical reports and recommendations for "
      "management. At the World Food Programme, I deployed and administered security solutions on 3,500 Windows, Linux "
      "and macOS devices and helped secure the migration to Azure and Microsoft 365, including access policies and data "
      "protection. Earlier, at Ecobank Togo, I administered network infrastructure and hardened Windows and Linux "
      "servers in a banking context where availability was critical.")
corps("Three aspects of this background relate directly to the post. First, data security and access control, which "
      "the vacancy highlights for single window systems that connect many administrations. Second, systems integration: "
      "I have integrated more than 45 data sources into a central platform and supported a large cloud migration. Third, "
      "documentation and training: I write procedures in French and English, have trained more than 500 staff, mentor "
      "junior analysts, and recently authored a 177-page training manual on network analysis with practical labs and a "
      "graded examination. These are the skills needed to prepare user manuals, train national project teams and "
      "support customs staff.")
corps("I have not yet worked on customs systems or on ASYCUDA, and my programming experience is limited to query and "
      "automation languages. I am committed to closing this gap quickly: I am strengthening my skills in Java, "
      "relational databases and Linux administration, and I am studying the ASYCUDA documentation and customs "
      "procedures. My experience in field operations in Chad, my fluency in French and English, and my command of "
      "Arabic and Spanish would also help me work effectively with national counterparts and with the regional "
      "coordination covering Arab countries, the DRC and Haiti.")
corps("I would welcome the opportunity to discuss how I can contribute to the success of ASYCUDA in the Democratic "
      "Republic of the Congo. Thank you for your consideration.", after=12)
corps("Yours sincerely,", after=16)
p = doc.add_paragraph(); run(p, "Hissein Banaye Hassan", True, 11, NAVY)

doc.save("/home/user/Appli-Gym/cv-hissein-unctad/sortie/Hissein_Banaye_Hassan_UNCTAD_P3_Cover_Letter.docx")
