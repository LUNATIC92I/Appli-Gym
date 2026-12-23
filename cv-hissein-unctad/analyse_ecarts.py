"""Analyse des écarts de la candidature UNCTAD P-3 (JO 288163)."""
from reportlab.lib import colors
from reportlab.lib.enums import TA_JUSTIFY
from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import ParagraphStyle
from reportlab.lib.units import cm
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.platypus import (CondPageBreak, KeepTogether, ListFlowable, ListItem, Paragraph, SimpleDocTemplate, Spacer, Table,
                                TableStyle)

D = "/usr/share/fonts/truetype/crosextra/"
for n, f in (("C", "Carlito-Regular"), ("CB", "Carlito-Bold"), ("CI", "Carlito-Italic"), ("CBI", "Carlito-BoldItalic")):
    pdfmetrics.registerFont(TTFont(n, D + f + ".ttf"))
from reportlab.pdfbase.pdfmetrics import registerFontFamily
registerFontFamily("C", normal="C", bold="CB", italic="CI", boldItalic="CBI")

NAVY = colors.HexColor("#142B4C"); ANTH = colors.HexColor("#333A42"); GREY = colors.HexColor("#5F6770")
LIGHT = colors.HexColor("#EEF1F5"); LINE = colors.HexColor("#C9D0D8")
VERT = colors.HexColor("#1E6B3A"); ORANGE = colors.HexColor("#B45A00"); ROUGE = colors.HexColor("#A32020")

corps = ParagraphStyle("corps", fontName="C", fontSize=10, leading=13.6, textColor=ANTH, alignment=TA_JUSTIFY, spaceAfter=5)
petit = ParagraphStyle("petit", parent=corps, fontSize=8.8, leading=11.2, alignment=0, spaceAfter=0)
petitb = ParagraphStyle("petitb", parent=petit, fontName="CB", textColor=colors.white)
h1 = ParagraphStyle("h1", fontName="CB", fontSize=20, leading=24, textColor=NAVY, spaceAfter=2)
sous = ParagraphStyle("sous", fontName="C", fontSize=11, leading=14, textColor=GREY, spaceAfter=10)
h2 = ParagraphStyle("h2", fontName="CB", fontSize=12.5, leading=16, textColor=NAVY, spaceBefore=12, spaceAfter=5)
h3 = ParagraphStyle("h3", fontName="CB", fontSize=10.5, leading=14, textColor=ANTH, spaceBefore=6, spaceAfter=3)

story = []
def P(t, s=corps):
    if s is h2:
        story.append(CondPageBreak(3.2 * cm))
    story.append(Paragraph(t, s))


def liste(items):
    story.append(ListFlowable([ListItem(Paragraph(t, corps), leftIndent=12) for t in items],
                              bulletType="bullet", start="\u2022", leftIndent=12, bulletFontSize=8, bulletColor=NAVY))


def tableau(entetes, lignes, largeurs, couleurs_col=None):
    data = [[Paragraph(e, petitb) for e in entetes]]
    for l in lignes:
        data.append([Paragraph(c, petit) for c in l])
    t = Table(data, colWidths=[w * cm for w in largeurs], repeatRows=1)
    style = [("BACKGROUND", (0, 0), (-1, 0), NAVY), ("VALIGN", (0, 0), (-1, -1), "TOP"),
             ("LINEBELOW", (0, 1), (-1, -1), 0.4, LINE), ("TOPPADDING", (0, 0), (-1, -1), 4),
             ("BOTTOMPADDING", (0, 0), (-1, -1), 4), ("LEFTPADDING", (0, 0), (-1, -1), 5),
             ("RIGHTPADDING", (0, 0), (-1, -1), 5)]
    for i in range(1, len(data)):
        if i % 2 == 0:
            style.append(("BACKGROUND", (0, i), (-1, i), LIGHT))
    t.setStyle(TableStyle(style))
    story.append(t)
    story.append(Spacer(1, 6))


def niveau(n):
    c = {"Démontré": VERT, "Partiel": ORANGE, "Non démontré": ROUGE}[n]
    return f'<font name="CB" color="{c.hexval().replace("0x", "#")}">{n}</font>'


# --------------------------------------------------------------------------- Titre
P("Analyse des écarts de la candidature", h1)
P("Hissein Banaye Hassan | Information Systems Officer P-3, CNUCED, programme ASYCUDA, Kinshasa | "
  "Job Opening 288163 | Date limite de candidature : 16 janvier 2027", sous)

P("1. Synthèse", h2)
P("Le profil satisfait aux conditions formelles du poste : un Master en systèmes, réseaux et sécurité (diplôme "
  "universitaire supérieur exigé), plus de sept ans d'expérience professionnelle en informatique pour un minimum "
  "de cinq ans, et la maîtrise de l'anglais et du français exigés, complétée par l'arabe et l'espagnol, deux langues "
  "que l'offre cite comme souhaitables. L'expérience au Programme alimentaire mondial, une agence du système des "
  "Nations Unies, et à la Banque africaine de développement répond au critère souhaitable d'expérience dans une "
  "organisation internationale, et le contexte francophone de Kinshasa joue en faveur du candidat.")
P("Le poste reste néanmoins centré sur le cycle de vie des systèmes d'information : analyse, conception, "
  "développement, tests, déploiement et maintenance des systèmes ASYCUDA de dédouanement et de guichet unique. "
  "Le parcours du candidat est construit sur l'exploitation, l'administration et la sécurité des infrastructures. "
  "Trois écarts pèsent sur la présélection : l'absence d'expérience en numérisation des douanes et du commerce "
  "international, mentionnée dans l'expérience <b>exigée</b> ; l'absence d'expérience démontrée en programmation et "
  "en conception de bases de données (Java et Oracle sont souhaitables, la programmation figure dans la compétence "
  "Professionnalisme) ; l'absence de tests logiciels et de plans de reprise après sinistre documentés. Le CV a été "
  "construit pour valoriser honnêtement ce qui est transférable, sans prétendre combler ces écarts.")
P("<b>Appréciation globale :</b> candidature recevable et crédible sur les volets infrastructure, sécurité des "
  "données, contrôle d'accès, documentation, formation et expérience internationale ; candidature exposée lors de la "
  "présélection technique et de l'exercice d'évaluation sur les volets développement, bases de données et métier "
  "douanier. La lettre de motivation et le formulaire en ligne devront traiter ces points de front.")

# --------------------------------------------------------------------------- Correspondance
P("2. Correspondance entre l'offre et le parcours", h2)
tableau(["Exigence de l'offre", "Éléments du parcours", "Niveau"], [
    ["Master en informatique, systèmes d'information ou domaine apparenté", "Master 2 Systèmes, Réseaux et Sécurité, ESGIS, 2020, mention Très Bien", niveau("Démontré")],
    ["Au moins 5 ans d'expérience progressive en systèmes d'information", "Plus de 7 ans (septembre 2019 à aujourd'hui), d'administrateur à analyste senior", niveau("Démontré")],
    ["Anglais et français, niveau II des Nations Unies", "Français langue maternelle, anglais C1 ; arabe et espagnol en plus (souhaitables)", niveau("Démontré")],
    ["Expérience dans une organisation internationale (souhaitable)", "PAM (Nations Unies) 2022 à 2025, BAD depuis 2025", niveau("Démontré")],
    ["Sécurité des données et contrôles d'accès appropriés", "Entra ID, Conditional Access, MFA, PAM, Purview, Varonis, DLP", niveau("Démontré")],
    ["Rapports techniques et recommandations, documentation", "Rapports d'incident, post mortem, notes à la direction, runbooks FR et EN, preuves d'audit ISO 27001", niveau("Démontré")],
    ["Formation des utilisateurs, supports de formation", "Plus de 500 agents sensibilisés au PAM, équipe SOC formée, manuel Wireshark de 177 pages", niveau("Démontré")],
    ["Encadrement du personnel junior", "Mentorat de 5 analystes juniors à la BAD", niveau("Démontré")],
    ["Maintenance, évolution, résolution de problèmes complexes", "Exploitation de plateformes à grande échelle, analyse des causes racines, support de niveau 2", niveau("Partiel")],
    ["Intégration de systèmes et interfaces", "Intégration de plus de 45 sources de données dans Sentinel, migration Azure et Microsoft 365", niveau("Partiel")],
    ["Linux (souhaitable)", "Durcissement de serveurs Linux, parc Linux au PAM ; pas d'administration Linux avancée décrite", niveau("Partiel")],
    ["Gestion de projets, études de faisabilité", "Déploiement d'un SOC régional (projet non rattaché à un employeur dans le CV source)", niveau("Partiel")],
    ["Formation d'organismes gouvernementaux (souhaitable)", "Expérience à l'ADETIC, agence publique tchadienne, dont le contenu reste à confirmer", niveau("Partiel")],
    ["Continuité et plans de reprise après sinistre", "Contribution à la continuité des opérations (Ecobank) ; aucun plan de reprise rédigé ou testé", niveau("Non démontré")],
    ["Analyse, conception et développement de systèmes", "Règles KQL et playbooks Logic Apps uniquement ; pas de développement applicatif", niveau("Non démontré")],
    ["Tests unitaires, d'intégration et d'acceptation", "Non mentionnés dans le CV source", niveau("Non démontré")],
    ["Programmation (plusieurs langages), Java, Oracle, conception de bases de données", "KQL seulement ; aucune mention de Java, Oracle, SQL ou d'un langage de script", niveau("Non démontré")],
    ["Numérisation des douanes et du commerce international, ASYCUDA", "Aucune expérience dans ce domaine", niveau("Non démontré")],
], [5.6, 8.4, 2.6])

# --------------------------------------------------------------------------- Transférable
P("3. Compétences transférables à mettre en avant", h2)
liste([
    "<b>Exploitation de systèmes critiques à grande échelle</b> : supervision de plus de 5 000 postes et de plus de "
    "2 millions d'événements par jour, un contexte comparable en exigence de disponibilité aux systèmes douaniers "
    "nationaux.",
    "<b>Sécurité des données et contrôle d'accès</b> : responsabilité explicitement citée dans l'offre pour les "
    "systèmes de guichet unique, qui interconnectent de nombreuses administrations.",
    "<b>Intégration et migration</b> : sécurisation de la migration vers Azure et Microsoft 365, raccordement de plus "
    "de 45 sources de données ; ces expériences se rapprochent des problématiques d'interfaces de l'offre.",
    "<b>Documentation et formation</b> : procédures bilingues, playbooks, preuves d'audit, programmes de "
    "sensibilisation, manuel de formation de 177 pages. L'offre demande des manuels utilisateurs, des guides et des "
    "supports de formation sur mesure.",
    "<b>Environnement de terrain et multiculturel</b> : opérations du PAM au Tchad, utile pour un poste rattaché à un "
    "coordinateur régional couvrant les pays arabes, la RDC et Haïti, où l'arabe et le français sont des atouts.",
])

# --------------------------------------------------------------------------- Faiblesses
P("4. Faiblesses et risques de la candidature", h2)
liste([
    "<b>Profil perçu comme sécurité opérationnelle.</b> Les intitulés de poste (SOC Analyst, Cybersecurity Analyst) "
    "restent ceux du CV source et ne doivent pas être modifiés ; le recruteur verra donc d'abord un profil "
    "cybersécurité. Le titre professionnel et le résumé élargissent la lecture, mais ne peuvent pas changer la nature "
    "des postes occupés.",
    "<b>Expérience exigée en numérisation des douanes et du commerce.</b> Le texte de l'offre l'inclut dans l'expérience "
    "requise. Le système de présélection des Nations Unies pose des questions fermées sur ces critères : il faut y "
    "répondre honnêtement, ce qui peut conduire à l'écartement automatique.",
    "<b>Programmation et bases de données.</b> L'exercice d'évaluation technique annoncé peut comporter de la "
    "programmation, de l'analyse de systèmes ou de la conception de base de données.",
    "<b>Chiffres de résultats élevés.</b> Plusieurs résultats du CV source (réduction de 78 % de la surface d'attaque, "
    "réduction de 73 % du temps de détection, 23 menaces persistantes avancées découvertes) seront examinés lors de "
    "l'entretien par compétences et des vérifications de références. Le candidat doit pouvoir expliquer la méthode de "
    "mesure de chacun. La mention des 23 menaces persistantes avancées a été retirée du CV ciblé, car elle ne sert pas "
    "ce poste et attire l'attention sur un chiffre difficile à étayer.",
])

# --------------------------------------------------------------------------- Cohérence
P("5. Contrôle de cohérence des dates et des informations", h2)
P("Aucune date n'a été modifiée. Les points suivants doivent être réglés avant l'envoi.", ParagraphStyle("k", parent=corps, keepWithNext=1))
tableau(["Point", "Constat", "Action recommandée"], [
    ["Chevauchement PAM et BAD", "Le PAM est indiqué jusqu'en décembre 2025 et la BAD depuis janvier 2025 : douze mois de chevauchement, dans deux pays différents (N'Djamena et Abidjan).",
     "Confirmer la date réelle de fin au PAM. S'il s'agit d'une erreur, corriger la date. Si les deux engagements ont coexisté (contrat de consultant à distance, par exemple), le préciser, car le formulaire des Nations Unies demande le statut et le temps de travail de chaque emploi."],
    ["Expérience ADETIC", "L'intitulé et les responsabilités sont marqués « à confirmer » dans le CV source.",
     "Renseigner l'intitulé exact, le type de contrat et les missions. Supprimer la mention orange du CV avant l'envoi."],
    ["Années d'expérience", "Le CV source annonce 8 ans ; les dates donnent 7 ans et 3 mois (septembre 2019 à décembre 2026).",
     "Le CV ciblé indique « plus de sept ans ». Si une expérience antérieure existe (stage, alternance), l'ajouter avec ses dates."],
    ["Projets non rattachés", "La section Key Projects ne précise ni employeur ni date pour le SOC régional, l'audit ISO 27001:2013, l'exercice Red Team et Blue Team et l'automatisation.",
     "Indiquer pour chaque projet l'organisation, l'année et le rôle exact (pilote ou contributeur). L'exercice sur une infrastructure bancaire semble lié à Ecobank : à confirmer."],
    ["Intitulé du résumé source", "Le CV source indique « Leads 24/7 SOC operations » pour un poste d'analyste senior.",
     "Le CV ciblé reprend « Lead 24/7 monitoring » : vérifier que le terme correspond bien aux responsabilités confiées."],
    ["Certifications", "CLLMSP et CSOCF datées de 2026 ; organismes de délivrance non précisés pour CCEP, CLLMSP, CSOCF et CNSS.",
     "Ajouter l'organisme de délivrance et garder les justificatifs : les Nations Unies vérifient diplômes et certifications."],
], [3.3, 6.4, 6.9])

# --------------------------------------------------------------------------- À renforcer
P("6. Compétences à renforcer pour ce poste", h2)
liste([
    "<b>Bases de données relationnelles</b> : SQL, modélisation, administration d'Oracle Database (par exemple les "
    "parcours Oracle Database SQL et Administration).",
    "<b>Programmation</b> : Java (objet, accès aux bases de données) et un langage de script (Python, Bash ou "
    "PowerShell), avec un ou deux projets publiés et démontrables.",
    "<b>Administration Linux</b> : niveau certifiable de type RHCSA ou LFCS, en cohérence avec la compétence Linux "
    "souhaitée.",
    "<b>Cycle de vie et tests</b> : rédaction de spécifications, tests unitaires, d'intégration et d'acceptation.",
    "<b>Continuité et reprise après sinistre</b> : rédaction et test d'un plan de reprise, par exemple selon ISO 22301 "
    "ou NIST SP 800-34.",
    "<b>Gestion de services et de projets</b> : ITIL 4 Foundation, PRINCE2 Foundation ou équivalent.",
    "<b>Connaissance du métier</b> : processus douaniers, guichet unique du commerce extérieur et documentation publique "
    "du programme ASYCUDA de la CNUCED, à étudier avant l'entretien.",
])

# --------------------------------------------------------------------------- À fournir
P("7. Informations à fournir pour améliorer le CV", h2)
liste([
    "Date exacte de fin au PAM et nature des engagements pendant la période de chevauchement.",
    "Intitulé, contrat et missions à l'ADETIC, et toute collaboration avec des administrations publiques.",
    "Employeur, année et rôle pour chacun des projets de la section Selected Projects.",
    "Tout projet de développement, de base de données, de script ou de test, même modeste, y compris universitaire.",
    "Toute participation à des plans de continuité, des sauvegardes, des tests de reprise ou des exercices de crise.",
    "Toute formation délivrée à des agents publics ou à des organisations gouvernementales.",
    "Votre rôle exact au sein de SOC Academy (www.cybersecurity-soc.com), s'il s'agit d'une activité de formation que "
    "vous dirigez ou à laquelle vous enseignez : c'est une preuve directe de la compétence « organiser et dispenser des "
    "formations ».",
    "Organismes de délivrance des certifications CCEP, CLLMSP, CSOCF et CNSS.",
])

# --------------------------------------------------------------------------- Recommandations
P("8. Recommandations pour la candidature", h2)
liste([
    "Postuler sur careers.un.org avant le 16 janvier 2027 et reprendre le contenu du CV dans le formulaire en ligne : "
    "c'est ce formulaire, et non le CV joint, qui sert à la présélection.",
    "Répondre avec exactitude aux questions de présélection, notamment sur l'expérience en numérisation des douanes.",
    "Rédiger une lettre de motivation qui reconnaît l'absence d'expérience douanière et la compense par trois preuves "
    "concrètes : sécurité des données et contrôles d'accès, intégration et migration de systèmes, documentation et "
    "formation.",
    "Préparer des exemples selon la méthode STAR (situation, tâche, action, résultat) pour les trois compétences de "
    "l'offre : professionnalisme, travail d'équipe et ouverture à la technologie.",
    "Retirer la mention orange de l'expérience ADETIC une fois l'information confirmée. Les intitulés de section du CV "
    "sont en anglais standard pour faciliter la lecture automatique.",
])

P("<i>Les intitulés de poste, les employeurs, les dates, les diplômes, les certifications et les chiffres du CV ciblé "
  "proviennent du CV source. Aucune expérience, aucun résultat et aucune compétence n'a été ajouté, à l'exception du "
  "manuel Wireshark Masterclass, dont vous êtes l'auteur. Java, Oracle, ASYCUDA, les systèmes douaniers et les plans de "
  "reprise après sinistre ne figurent pas dans le CV ciblé, car ils ne sont pas démontrés.</i>",
  ParagraphStyle("note", parent=corps, fontSize=9, leading=12, textColor=GREY, spaceBefore=8))


def pied(c, d):
    c.saveState()
    c.setFont("C", 8); c.setFillColor(GREY)
    c.drawString(2 * cm, 1.1 * cm, "Analyse des écarts | Hissein Banaye Hassan | UNCTAD Job Opening 288163 | Document confidentiel")
    c.drawRightString(A4[0] - 2 * cm, 1.1 * cm, f"Page {d.page}")
    c.setStrokeColor(NAVY); c.setLineWidth(2)
    c.line(2 * cm, A4[1] - 1.3 * cm, A4[0] - 2 * cm, A4[1] - 1.3 * cm)
    c.restoreState()


doc = SimpleDocTemplate("/home/user/Appli-Gym/cv-hissein-unctad/sortie/Hissein_Banaye_Hassan_CV_Gap_Analysis.pdf",
                        pagesize=A4, leftMargin=2 * cm, rightMargin=2 * cm, topMargin=1.8 * cm, bottomMargin=1.8 * cm,
                        title="Analyse des écarts, candidature UNCTAD P-3", author="Hissein Banaye Hassan")
doc.build(story, onFirstPage=pied, onLaterPages=pied)
print("ok")
