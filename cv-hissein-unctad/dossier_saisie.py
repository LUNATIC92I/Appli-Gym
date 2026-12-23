"""Dossier de saisie du formulaire de candidature des Nations Unies, JO 288163."""
from reportlab.lib import colors
from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import ParagraphStyle
from reportlab.lib.units import cm
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.pdfbase.pdfmetrics import registerFontFamily
from reportlab.platypus import CondPageBreak, Paragraph, SimpleDocTemplate, Spacer, Table, TableStyle, KeepTogether

D = "/usr/share/fonts/truetype/crosextra/"
for n, f in (("C", "Carlito-Regular"), ("CB", "Carlito-Bold"), ("CI", "Carlito-Italic"), ("CBI", "Carlito-BoldItalic")):
    pdfmetrics.registerFont(TTFont(n, D + f + ".ttf"))
registerFontFamily("C", normal="C", bold="CB", italic="CI", boldItalic="CBI")
NAVY = colors.HexColor("#142B4C"); ANTH = colors.HexColor("#333A42"); GREY = colors.HexColor("#5F6770")
LIGHT = colors.HexColor("#EEF1F5"); LINE = colors.HexColor("#C9D0D8"); ORANGE = colors.HexColor("#B45A00")

corps = ParagraphStyle("c", fontName="C", fontSize=9.8, leading=13, textColor=ANTH, spaceAfter=5)
h1 = ParagraphStyle("h1", fontName="CB", fontSize=19, leading=23, textColor=NAVY, spaceAfter=3)
sous = ParagraphStyle("s", fontName="C", fontSize=10.5, leading=14, textColor=GREY, spaceAfter=8)
h2 = ParagraphStyle("h2", fontName="CB", fontSize=12.5, leading=16, textColor=NAVY, spaceBefore=10, spaceAfter=5)
lab = ParagraphStyle("l", fontName="CB", fontSize=8.8, leading=11, textColor=NAVY)
val = ParagraphStyle("v", fontName="C", fontSize=8.8, leading=11.4, textColor=ANTH)
alerte = ParagraphStyle("a", parent=corps, textColor=ORANGE, fontName="CB")
A = '<font color="#B45A00"><b>[À COMPLÉTER]</b></font>'

story = []


def P(t, s=corps):
    if s is h2:
        story.append(CondPageBreak(3 * cm))
    story.append(Paragraph(t, s))


def champs(lignes, w=(4.6, 12.4)):
    data = [[Paragraph(a, lab), Paragraph(b, val)] for a, b in lignes]
    t = Table(data, colWidths=[w[0] * cm, w[1] * cm])
    st = [("VALIGN", (0, 0), (-1, -1), "TOP"), ("LINEBELOW", (0, 0), (-1, -1), 0.4, LINE),
          ("TOPPADDING", (0, 0), (-1, -1), 3.5), ("BOTTOMPADDING", (0, 0), (-1, -1), 3.5),
          ("BACKGROUND", (0, 0), (0, -1), LIGHT)]
    t.setStyle(TableStyle(st))
    story.append(t); story.append(Spacer(1, 6))


P("Dossier de saisie de la candidature", h1)
P("Information Systems Officer (P-3), CNUCED, programme ASYCUDA, Kinshasa | Job Opening 288163 | "
  "Date limite : 16 janvier 2027 | Portail : inspira.un.org ou careers.un.org", sous)
P("Ce document donne, case par case, le texte à saisir dans le formulaire en ligne des Nations Unies. Les textes "
  "en anglais sont prêts à copier. Les mentions " + A + " désignent des informations que je ne connais pas ou qui "
  "doivent être confirmées : ne soumettez pas la candidature tant qu'il en reste. Les intitulés des rubriques du "
  "portail peuvent varier légèrement ; reportez chaque bloc dans la rubrique correspondante.")
P("Le formulaire en ligne, et non le CV joint, sert à la présélection. Il doit donc être complet, cohérent avec le "
  "CV et strictement exact : à la soumission, vous certifiez l'exactitude des informations.", alerte)

P("1. Informations personnelles", h2)
champs([
    ("Nom / Prénoms", "BANAYE HASSAN / Hissein (vérifier l'ordre exact du passeport) " + A),
    ("Date et lieu de naissance", A),
    ("Nationalité", "Chadian " + A + " (indiquer toute autre nationalité éventuelle)"),
    ("Pays de résidence", "Côte d'Ivoire"),
    ("Adresse permanente et actuelle", "Abidjan, Côte d'Ivoire " + A + " (adresse complète)"),
    ("Téléphone / E-mail", "+225 07 09 98 85 64 / hisseinbanaye39@gmail.com"),
    ("Liens familiaux avec le personnel ONU", A + " (répondre exactement)"),
    ("Disponibilité", "Immediately available " + A + " (préavis éventuel à la BAD)"),
    ("Accepter une affectation", A + " (mobilité : selon votre choix)"),
])

P("2. Formation", h2)
champs([
    ("Diplôme 1", "Master's degree (Master 2) in Systems, Networks and Security"),
    ("Établissement / pays", "ESGIS (École Supérieure de Gestion d'Informatique et des Sciences), Togo " + A + " (nom complet officiel)"),
    ("Dates / obtention", A + " (mois de début et de fin) / 2020"),
    ("Spécialisation", "Network and Systems Security. Honours: Très Bien. Thesis: Intrusion Detection and Prevention in "
                       "Critical Infrastructures: An Artificial Intelligence-Based Approach."),
    ("Diplôme 2", "Bachelor's degree (Licence) in Computer Science and Networks, ESGIS, Togo, 2017. Specialization: "
                  "Systems and Network Administration. Honours: Bien."),
    ("Équivalence niveau ONU", "Master = advanced university degree ; Licence = first-level university degree"),
])

P("3. Expérience professionnelle", h2)
P("Saisir les postes du plus récent au plus ancien. Pour chaque poste, le portail demande aussi le superviseur, "
  "le nombre de personnes encadrées, le type de contrat, le temps de travail et souvent le motif de départ. "
  "Le texte des fonctions ci-dessous fait moins de 1 500 caractères par poste.")

postes = [
    ("Poste 1 : African Development Bank", [
        ("Intitulé", "Senior SOC Analyst, Incident Detection and Response Specialist"),
        ("Employeur / lieu", "African Development Bank (AfDB), Abidjan, Côte d'Ivoire. Type: international financial institution."),
        ("Dates", "January 2025 to present. Full time " + A + " (contrat : fonctionnaire, consultant ou prestataire)"),
        ("Superviseur", A + " (nom, titre, e-mail) ; autoriser ou non le contact"),
        ("Personnes encadrées", "Mentoring of 5 junior analysts (no formal supervision) " + A),
        ("Fonctions et réalisations",
         "Member of the Bank's Security Operations Center, responsible for monitoring, protecting and responding to incidents across an "
         "enterprise IT environment of more than 5,000 endpoints built on Microsoft Azure, Microsoft 365 and Microsoft Entra ID. Analyse more "
         "than 2 million events per day from firewalls, IDS/IPS, VPN, Microsoft 365, proxies and endpoint platforms using Microsoft Sentinel "
         "and Microsoft Defender XDR. Developed more than 120 custom analytics rules, reducing false positives by 65%. Handle more than 350 "
         "major incidents per year (98% resolved within SLA), coordinating containment and remediation with infrastructure, application and "
         "cloud teams. Manage identity incidents in Microsoft Entra ID (session revocation, account deactivation, password resets). "
         "Investigate data protection alerts (Varonis, Microsoft Purview, Forcepoint DLP). Produce incident reports, post-mortem analyses, "
         "executive briefings and recommendations; authored investigation runbooks in French and English. Support ISO 27001, NIST 800-53 "
         "and SOC 2 audits with documentation and control evidence. Mentor and train 5 junior analysts."),
    ]),
    ("Poste 2 : World Food Programme", [
        ("Intitulé", "Cybersecurity Analyst, Cloud and Endpoint Security Specialist"),
        ("Employeur / lieu", "World Food Programme (WFP), United Nations, N'Djamena, Chad. Type: UN agency."),
        ("Dates", "August 2022 to December 2025 " + A + " CHEVAUCHEMENT DE 12 MOIS AVEC LA BAD : confirmer la date de fin, "
                  "le type de contrat (staff, consultant, contrat de service) et le temps de travail avant toute saisie."),
        ("Superviseur", A),
        ("Fonctions et réalisations",
         "Information security role within a United Nations humanitarian operation. Deployed and administered endpoint security "
         "(Microsoft Defender for Endpoint) on 3,500 Windows, Linux and macOS devices, achieving 99.7% protection coverage. Contributed to "
         "securing the migration to Microsoft Azure and Microsoft 365, including security policies, Conditional Access, Data Loss "
         "Prevention and CASB configuration. Managed vulnerabilities through regular scanning (Nessus, Qualys), risk-based prioritization "
         "and coordination of critical patch deployment, reducing the attack surface by 78%. Monitored Microsoft 365 and Azure security "
         "centers and coordinated incident response with DevOps teams. Developed incident response playbooks (malware, phishing, account "
         "compromise, DDoS), improving mean time to respond by 45%. Delivered awareness and training programmes for more than 500 staff. "
         "Contributed to aligning IT security processes with NIST and ISO 27001."),
    ]),
    ("Poste 3 : Ecobank Togo", [
        ("Intitulé", "Network and Systems Security Administrator"),
        ("Employeur / lieu", "Ecobank Togo, Lomé, Togo. Type: commercial bank."),
        ("Dates", "June 2020 to July 2022. Full time " + A),
        ("Superviseur / motif de départ", A),
        ("Fonctions et réalisations",
         "Administered and configured the bank's network security infrastructure: next-generation firewalls (Palo Alto Networks, "
         "Fortinet FortiGate), IDS/IPS (Snort) and VPN solutions. Hardened Windows and Linux servers against CIS Benchmarks, including "
         "privileged access management and implementation of security controls. Monitored network logs and analysed traffic to detect "
         "suspicious activity, intrusion attempts and policy violations. Participated in internal penetration tests and security "
         "assessments, remediated findings and documented corrective actions. Provided Level 2 support with IT teams to ensure the "
         "continuity of business operations."),
    ]),
    ("Poste 4 : ADETIC", [
        ("Intitulé", A + " intitulé exact du poste"),
        ("Employeur / lieu", "Agence de Développement des Technologies de l'Information et de la Communication (ADETIC), Chad. "
                             "Type: government agency."),
        ("Dates", "September 2019 to June 2020 " + A + " (type de contrat : emploi, stage ou autre)"),
        ("Fonctions", "IT infrastructure, systems and network administration and technical support. " + A +
                      " Détailler les missions réelles ; ne pas déclarer de formation d'agents publics si elle n'a pas eu lieu."),
    ]),
]
for titre, lignes in postes:
    story.append(CondPageBreak(4 * cm))
    P("<b>" + titre + "</b>", ParagraphStyle("pt", parent=corps, textColor=NAVY, spaceBefore=4, spaceAfter=3))
    champs(lignes)

P("4. Langues", h2)
champs([
    ("Français", "Langue maternelle. Lire, écrire, parler, comprendre : Fluent"),
    ("Anglais", "Lire, écrire, parler, comprendre : Fluent (C1)"),
    ("Arabe", "Parler, comprendre : Fluent ; lire, écrire : " + A),
    ("Espagnol", "Lire, écrire, parler, comprendre : Fluent (C1) " + A + " (confirmer l'écrit)"),
    ("Examen de compétence ONU", "Non " + A + " (sauf si vous avez passé un LPE)"),
])

P("5. Certifications, formations et compétences", h2)
champs([
    ("Certifications", "Microsoft Certified: Security Operations Analyst Associate (SC-200), 2023; CompTIA CySA+ (CS0-002), 2022; "
                       "Certified Ethical Hacker (CEH v11), EC-Council, 2022; Certified Critical Infrastructure Protection (CIP), OPSWAT, 2025; "
                       "CCEP, 2025; CLLMSP, 2026; CSOCF, 2026; CNSS Certified Network Security Specialist, 2019. " + A +
                       " organismes de délivrance de CCEP, CLLMSP, CSOCF et CNSS."),
    ("Formations", "Cloud Security Architecture, (ISC)2, 2024; SOAR Implementation and Automation, Palo Alto Networks, 2025; Advanced "
                   "Threat Hunting with MITRE ATT&CK, SANS Institute, 2023; Incident Response and Digital Forensics, EC-Council, 2022; "
                   "Zero Trust Security Model Implementation, Microsoft Learn, 2022; Microsoft Sentinel Ninja Training, 2021."),
    ("Publication", "Wireshark Masterclass: De zéro à héros, 177-page professional training manual on network analysis and network "
                    "forensics (French, 2026)."),
    ("Compétences IT", "Windows Server, Linux (Ubuntu, RHEL, CentOS), macOS, Active Directory, Microsoft Entra ID, Microsoft Azure, "
                       "Microsoft 365, TCP/IP, DNS, VPN, Palo Alto Networks, Fortinet, Cisco FTD, Microsoft Sentinel, Defender XDR, "
                       "CrowdStrike Falcon, KQL, Azure Logic Apps, ISO/IEC 27001, NIST. Ne pas cocher Java, Oracle ni SQL."),
])

P("6. Questions de présélection : principes de réponse", h2)
P("Le texte exact des questions n'apparaît qu'une fois connecté. Les réponses ci-dessous suivent les exigences de "
  "l'offre ; elles doivent rester strictement exactes.")
champs([
    ("Advanced university degree in computer science, information systems or related field?", "Yes. Master 2 in Systems, Networks and Security, ESGIS, 2020."),
    ("At least five years of progressively responsible experience in information systems?", "Yes. More than seven years (September 2019 to present)."),
    ("Experience in customs and international trade digitalisation?", "No. Répondre Non : aucune expérience de ce type n'est documentée."),
    ("Experience in systems deployment, development and support?", "Deployment and support: yes (endpoint security on 3,500 devices, Azure and "
     "Microsoft 365 migration, enterprise platforms). Software development: no. Préciser cette nuance si un champ de texte est proposé."),
    ("Prototyping and implementing complex customs systems?", "No."),
    ("Organising and delivering training to government organisations?", "Seulement si l'expérience ADETIC le confirme ; sinon No."),
    ("Experience in an international organisation?", "Yes. World Food Programme (United Nations) and African Development Bank."),
    ("Programming experience in Java, Linux and Oracle?", "Linux: yes (administration and hardening). Java: no. Oracle: no."),
    ("English and French?", "Yes, both fluent. Arabic and Spanish also fluent."),
], w=(7.2, 9.8))

P("7. Lettre de motivation et pièces jointes", h2)
champs([
    ("Lettre de motivation", "Copier le texte de Hissein_Banaye_Hassan_UNCTAD_P3_Cover_Letter.docx, sans l'en-tête, dans la case "
                             "prévue. Vérifier d'abord la phrase sur les compétences en cours d'acquisition (Java, bases de données, Linux, ASYCUDA)."),
    ("CV", "Joindre Hissein_Banaye_Hassan_UNCTAD_P3_CV.pdf après avoir réglé les dates du PAM et supprimé la mention orange ADETIC."),
    ("Références", A + " trois personnes (nom, fonction, organisation, e-mail, téléphone), de préférence un ancien superviseur au PAM "
                   "et un à la BAD."),
])

P("8. Vérifications avant de cliquer sur Submit", h2)
for t in ["Plus aucune mention " + A + " dans le formulaire.",
          "Les dates du formulaire, du CV et de la lettre sont identiques, sans chevauchement non expliqué.",
          "Les réponses de présélection sont cohérentes avec les fonctions décrites.",
          "Relecture complète, puis soumission avant le 16 janvier 2027, en gardant une copie du formulaire et de l'accusé de réception."]:
    P("\u2022  " + t)


def pied(c, d):
    c.saveState(); c.setFont("C", 8); c.setFillColor(GREY)
    c.drawString(2 * cm, 1.1 * cm, "Dossier de saisie | Hissein Banaye Hassan | UNCTAD Job Opening 288163 | Document personnel")
    c.drawRightString(A4[0] - 2 * cm, 1.1 * cm, f"Page {d.page}")
    c.setStrokeColor(NAVY); c.setLineWidth(2); c.line(2 * cm, A4[1] - 1.3 * cm, A4[0] - 2 * cm, A4[1] - 1.3 * cm)
    c.restoreState()


SimpleDocTemplate("/home/user/Appli-Gym/cv-hissein-unctad/sortie/Hissein_Banaye_Hassan_UNCTAD_P3_Dossier_de_saisie.pdf",
                  pagesize=A4, leftMargin=2 * cm, rightMargin=2 * cm, topMargin=1.8 * cm, bottomMargin=1.8 * cm,
                  title="Dossier de saisie, candidature UNCTAD P-3", author="Hissein Banaye Hassan").build(story, onFirstPage=pied, onLaterPages=pied)
print("ok")
