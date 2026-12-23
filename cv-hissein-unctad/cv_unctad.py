"""CV Hissein Banaye Hassan, candidature UNCTAD P-3 (JO 288163).
Génère le .docx avec python-docx ; le PDF est produit par LibreOffice
pour que les deux versions aient exactement la même mise en page."""
from docx import Document
from docx.enum.section import WD_SECTION
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_TAB_ALIGNMENT, WD_BREAK
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Pt, Cm, RGBColor

NAVY = RGBColor(0x14, 0x2B, 0x4C)
ANTH = RGBColor(0x33, 0x3A, 0x42)
GREY = RGBColor(0x5F, 0x67, 0x70)
FONT = "Calibri"
BODY = 10

doc = Document()
sec = doc.sections[0]
sec.page_height, sec.page_width = Cm(29.7), Cm(21.0)
sec.top_margin = Cm(1.6); sec.bottom_margin = Cm(1.5)
sec.left_margin = sec.right_margin = Cm(1.9)
sec.footer_distance = Cm(0.8)
LARGEUR = sec.page_width - sec.left_margin - sec.right_margin

st = doc.styles["Normal"]
st.font.name = FONT; st.font.size = Pt(BODY); st.font.color.rgb = ANTH
st.element.rPr.rFonts.set(qn("w:eastAsia"), FONT)
pf = st.paragraph_format
pf.space_before = Pt(0); pf.space_after = Pt(0); pf.line_spacing = 1.08

lb = doc.styles["List Bullet"]
lb.font.name = FONT; lb.font.size = Pt(BODY)
lb.paragraph_format.left_indent = Cm(0.5)
lb.paragraph_format.first_line_indent = Cm(-0.35)
lb.paragraph_format.space_after = Pt(1.5)

doc.core_properties.author = "Hissein Banaye Hassan"
doc.core_properties.title = "Hissein Banaye Hassan, Curriculum Vitae, UNCTAD Information Systems Officer P-3 (JO 288163)"


def run(p, text, bold=False, italic=False, size=None, color=None, caps=False):
    r = p.add_run(text)
    r.bold = bold; r.italic = italic
    if size: r.font.size = Pt(size)
    if color is not None: r.font.color.rgb = color
    if caps: r.font.all_caps = True
    return r


def bordure_bas(p, couleur="142B4C", taille=6):
    pPr = p._p.get_or_add_pPr()
    b = OxmlElement("w:pBdr")
    e = OxmlElement("w:bottom")
    for k, v in (("val", "single"), ("sz", str(taille)), ("space", "1"), ("color", couleur)):
        e.set(qn(f"w:{k}"), v)
    b.append(e); pPr.append(b)


def keep_next(p):
    p.paragraph_format.keep_with_next = True


def section(titre):
    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(9); p.paragraph_format.space_after = Pt(4)
    run(p, titre, bold=True, size=11, color=NAVY, caps=True)
    r = p.runs[0]; r.font.spacing = Pt(0.6) if hasattr(r.font, "spacing") else None
    bordure_bas(p); keep_next(p)
    return p


def para(texte, after=3, align_justify=True):
    p = doc.add_paragraph()
    if align_justify: p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
    p.paragraph_format.space_after = Pt(after)
    _riche(p, texte)
    return p


def _riche(p, texte, base_color=None):
    """**gras** dans le texte."""
    morceaux = texte.split("**")
    for i, m in enumerate(morceaux):
        if m:
            run(p, m, bold=(i % 2 == 1), color=(NAVY if i % 2 == 1 and base_color is None else base_color))


def puce(texte):
    p = doc.add_paragraph(style="List Bullet")
    p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
    p.paragraph_format.keep_together = True
    _riche(p, texte)
    return p


def poste(titre, dates, organisation, lieu, avant=7):
    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(avant)
    p.paragraph_format.tab_stops.add_tab_stop(LARGEUR, WD_TAB_ALIGNMENT.RIGHT)
    run(p, titre, bold=True, size=10.5, color=NAVY)
    run(p, "\t" + dates, bold=True, size=9.5, color=ANTH)
    keep_next(p)
    p = doc.add_paragraph()
    p.paragraph_format.space_after = Pt(3)
    run(p, organisation, bold=True, color=ANTH)
    run(p, "  |  " + lieu, color=GREY)
    keep_next(p)


def sous_titre(texte, saut=False):
    p = doc.add_paragraph()
    p.paragraph_format.page_break_before = saut
    p.paragraph_format.space_before = Pt(3); p.paragraph_format.space_after = Pt(1.5)
    run(p, texte, bold=True, italic=True, size=9.5, color=GREY)
    keep_next(p)


def ligne_competence(titre, contenu):
    p = doc.add_paragraph()
    p.paragraph_format.space_after = Pt(3.5)
    p.alignment = WD_ALIGN_PARAGRAPH.LEFT
    run(p, titre + ": ", bold=True, color=NAVY)
    run(p, contenu)


def champ(p, instr):
    r = p.add_run()
    f1 = OxmlElement("w:fldChar"); f1.set(qn("w:fldCharType"), "begin")
    it = OxmlElement("w:instrText"); it.set(qn("xml:space"), "preserve"); it.text = instr
    f2 = OxmlElement("w:fldChar"); f2.set(qn("w:fldCharType"), "separate")
    t = OxmlElement("w:t"); t.text = "1"
    f3 = OxmlElement("w:fldChar"); f3.set(qn("w:fldCharType"), "end")
    for e in (f1, it, f2, t, f3): r._r.append(e)
    r.font.size = Pt(8); r.font.color.rgb = GREY


# Pied de page
fp = sec.footer.paragraphs[0]
fp.paragraph_format.tab_stops.add_tab_stop(LARGEUR, WD_TAB_ALIGNMENT.RIGHT)
run(fp, "Hissein Banaye Hassan  |  Curriculum Vitae  |  UNCTAD Job Opening 288163", size=8, color=GREY)
run(fp, "\tPage ", size=8, color=GREY); champ(fp, "PAGE"); run(fp, " of ", size=8, color=GREY); champ(fp, "NUMPAGES")

# ---------------------------------------------------------------- En-tête
p = doc.add_paragraph()
run(p, "HISSEIN BANAYE HASSAN", bold=True, size=21, color=NAVY)
p = doc.add_paragraph(); p.paragraph_format.space_before = Pt(2)
run(p, "Senior Information Systems, IT Infrastructure and Cybersecurity Specialist", bold=True, size=12, color=ANTH)
p = doc.add_paragraph(); p.paragraph_format.space_before = Pt(5)
run(p, "Abidjan, Côte d'Ivoire  |  Nationality: Chadian  |  Availability: Immediate", size=9.5, color=GREY)
p = doc.add_paragraph(); p.paragraph_format.space_after = Pt(4)
run(p, "Email: hisseinbanaye39@gmail.com  |  Phone: +225 07 09 98 85 64  |  Languages: French, English, Arabic, Spanish", size=9.5, color=GREY)
bordure_bas(p, "142B4C", 12)

# ---------------------------------------------------------------- Profil
section("Professional Profile")
para("Information systems and IT security professional with more than seven years of progressively responsible "
     "experience in IT infrastructure, systems and network administration, cloud services and information security, "
     "including over four years in international organizations of the United Nations system and the multilateral "
     "development community (World Food Programme, African Development Bank). Currently responsible for the "
     "monitoring, protection and operational resilience of an enterprise IT environment of more than 5,000 endpoints "
     "at the African Development Bank, working across Microsoft Azure, Microsoft 365, Microsoft Entra ID, Windows "
     "and Linux systems and enterprise network infrastructure.")
para("Experienced in securing large-scale systems deployments and cloud migrations, integrating multiple data "
     "sources into central platforms, managing access control and data protection, coordinating with infrastructure, "
     "application, cloud and DevOps teams, and producing technical documentation, procedures, reports and "
     "recommendations for management. Has trained more than 500 staff and mentored junior analysts. "
     "Fully operational in French and English, fluent in Arabic and Spanish.", after=2)

# ---------------------------------------------------------------- Domaines
section("Areas of Expertise")
for t, c in [
    ("Information Systems and IT Infrastructure", "systems administration (Windows Server, Linux, macOS), Active Directory, Microsoft Entra ID, "
     "IT infrastructure operations and monitoring, systems hardening, endpoint management at enterprise scale"),
    ("Cloud and Enterprise Services", "Microsoft Azure, Microsoft 365, cloud security, identity management, systems and data source integration"),
    ("Information Security Governance", "ISO/IEC 27001, NIST, access control, data protection, vulnerability and risk management, compliance audits"),
    ("IT Operations and Service Delivery", "incident management, root cause analysis, Level 2 technical support, operational reporting, "
     "technical documentation, user training, team mentoring, continuity of IT operations"),
]:
    ligne_competence(t, c)

# ---------------------------------------------------------------- Expérience
section("Professional Experience")

poste("Senior SOC Analyst, Incident Detection and Response Specialist", "January 2025 to present",
      "African Development Bank (AfDB)", "Abidjan, Côte d'Ivoire", avant=2)
para("Member of the Bank's Security Operations Center, responsible for the monitoring, protection and incident "
     "response of an international enterprise IT environment built on Microsoft technologies.", after=2)
sous_titre("IT operations, systems monitoring and integration")
puce("Lead 24/7 monitoring of an infrastructure of more than **5,000 endpoints** through Microsoft Sentinel, analysing "
     "more than **2 million events per day** from firewalls, IDS/IPS, VPN, Microsoft 365, proxies and endpoint platforms.")
puce("Operate Microsoft Sentinel and Microsoft Defender XDR within the Microsoft Defender unified portal; develop and "
     "maintain more than **120 custom analytics rules** in the Log Analytics workspace, reducing false positives by 65%.")
puce("Analyse system, identity, network, DNS, proxy and cloud data (SecurityEvent, SigninLogs, AuditLogs, Syslog, "
     "CommonSecurityLog, NetFlow) to assess the health, integrity and exposure of systems.")
puce("Led a forensic investigation into Microsoft Sentinel incident synchronization latency, producing an action plan "
     "and escalating to Microsoft support.")
sous_titre("Identity, access control and data protection")
puce("Manage identity incidents through **Microsoft Entra ID**: revoke sessions, disable compromised accounts and "
     "initiate password resets within assigned permissions.")
puce("Investigate data access and data protection alerts (Varonis, Microsoft Purview, Forcepoint DLP), including abnormal "
     "file access, permissions exposure and sensitive data transfers.")
sous_titre("Incident management and technical coordination", saut=True)
puce("Handle more than **350 major incidents per year** at Level 2 and Level 3, with a **98% resolution rate within SLA**; "
     "determine scope and impact and coordinate containment and remediation with infrastructure, application and "
     "cloud teams.")
puce("Initiate endpoint containment, block malicious indicators where authorized and coordinate remediation of "
     "affected systems (Microsoft Defender XDR, CrowdStrike Falcon).")
sous_titre("Documentation, reporting, compliance and staff development")
puce("Produce detailed incident reports, post-mortem analyses and executive briefings; contribute to quarterly threat "
     "trend reports and strategic recommendations for management.")
puce("Authored investigation runbooks in **French and English** and improved operational procedures.")
puce("Support ISO 27001, NIST 800-53 and SOC 2 compliance audits by preparing security documentation, control "
     "evidence and audit questionnaire responses.")
puce("Mentor and train **5 junior analysts** on investigation techniques, Microsoft Sentinel and Defender, and incident "
     "response practices.")

poste("Cybersecurity Analyst, Cloud and Endpoint Security Specialist", "August 2022 to December 2025",
      "World Food Programme (WFP), United Nations", "N'Djamena, Chad")
para("Information security role within a United Nations humanitarian operation, supporting IT systems used by "
     "national and international staff in a multicultural field environment.", after=2)
puce("Deployed and administered endpoint security solutions (Microsoft Defender for Endpoint) across **3,500 Windows, "
     "Linux and macOS devices**, achieving 99.7% protection coverage.")
puce("Contributed to securing the **migration to Microsoft Azure and Microsoft 365**, including security policies, "
     "Conditional Access, Data Loss Prevention and CASB configuration.")
puce("Managed vulnerabilities through regular scanning (Nessus, Qualys), risk-based prioritization and coordination of "
     "critical patch deployment, reducing the attack surface by 78%.")
puce("Monitored Microsoft 365 and Azure security centers, investigated cloud incidents and coordinated response with "
     "DevOps teams.")
puce("Developed and maintained incident response playbooks (malware, phishing, account compromise, DDoS), improving "
     "mean time to respond by 45%.")
puce("Delivered awareness and training programmes for **more than 500 staff**, including phishing simulations, "
     "good practice sessions and user documentation.")
puce("Contributed to the continuous improvement of IT security processes and their alignment with NIST and ISO 27001.")

poste("Network and Systems Security Administrator", "June 2020 to July 2022",
      "Ecobank Togo", "Lomé, Togo")
puce("Administered and configured network security infrastructure: next-generation firewalls (Palo Alto Networks, "
     "Fortinet FortiGate), IDS/IPS (Snort) and VPN solutions protecting the bank's network.")
puce("Hardened **Windows and Linux servers** against CIS Benchmarks, including privileged access management and the "
     "implementation of security controls.")
puce("Monitored network logs and analysed traffic to detect suspicious activity, intrusion attempts and policy violations.")
puce("Participated in internal penetration tests and security assessments, remediated findings and documented "
     "corrective actions.")
puce("Provided Level 2 support in collaboration with IT teams to ensure the continuity of business operations.")

poste("IT, Systems and Network Position", "September 2019 to June 2020",
      "Agence de Développement des Technologies de l'Information et de la Communication (ADETIC)", "Chad")
puce("IT infrastructure, systems and network administration and technical support.")
p = doc.add_paragraph(); p.paragraph_format.left_indent = Cm(0.5)
run(p, "[TO CONFIRM BEFORE SUBMISSION: exact job title and responsibilities]", italic=True, size=9, color=RGBColor(0xB4, 0x5A, 0x00))

# ---------------------------------------------------------------- Projets
section("Selected Projects")
puce("**Deployment of a Microsoft Sentinel-based regional SOC** for a multi-site organization of more than 5,000 users: "
     "solution architecture, integration of more than 45 data sources and training of the operations team; threat "
     "detection time reduced by 73%.")
puce("**Automation of operational workflows** with Microsoft Sentinel playbooks (Azure Logic Apps) for high-volume "
     "scenarios, reducing mean time to respond by 65% and freeing 30% of team time.")
puce("**ISO 27001:2013 certification audit**: contributed to preparation and successful completion, documenting 114 "
     "security controls, preparing evidence and responding to non-conformities.")
puce("**Red Team and Blue Team simulation exercise** on banking infrastructure (ransomware, APT and supply chain scenarios), "
     "validating security controls and identifying 12 critical improvement areas.")

# ---------------------------------------------------------------- Compétences
section("Technical Skills")
for t, c in [
    ("Operating systems and directory services", "Windows Server and Desktop, Linux and Unix (Ubuntu, RHEL, CentOS), macOS, "
     "Active Directory, Microsoft Entra ID"),
    ("Cloud and enterprise services", "Microsoft Azure, Microsoft 365, Azure Logic Apps, Log Analytics; AWS security"),
    ("Identity, access control and data protection", "Conditional Access, MFA, Privileged Access Management, Identity and "
     "Access Management, Microsoft Purview, Varonis, Forcepoint DLP, CASB"),
    ("Networking and infrastructure security", "TCP/IP, DNS, VPN, Cisco Firepower Threat Defense, Palo Alto Networks, "
     "Fortinet FortiGate, Cloudflare, IDS/IPS (Snort, Suricata), network traffic analysis"),
    ("Monitoring and security platforms", "Microsoft Sentinel, Microsoft Defender XDR, Microsoft Defender for Endpoint, "
     "CrowdStrike Falcon, Splunk, IBM QRadar, ELK Stack"),
    ("Query languages and automation", "Kusto Query Language (KQL), Microsoft Sentinel playbooks, log analysis and correlation"),
    ("Vulnerability and risk management", "Nessus, Qualys, risk-based prioritization, patch coordination, CIS Benchmarks, "
     "systems hardening"),
    ("Governance and frameworks", "ISO/IEC 27001 and 27002, NIST 800-53, NIST CSF, SOC 2, CIS Controls, Zero Trust, MITRE ATT&CK"),
]:
    ligne_competence(t, c)

# ---------------------------------------------------------------- Formation
section("Education")
p = doc.add_paragraph(); p.paragraph_format.tab_stops.add_tab_stop(LARGEUR, WD_TAB_ALIGNMENT.RIGHT)
run(p, "Master 2 in Systems, Networks and Security", bold=True, color=NAVY); run(p, "\t2020", bold=True)
keep_next(p)
para("ESGIS, Togo. Specialization: Network and Systems Security. Honours: Très Bien (highest honours). Thesis: "
     "\u201cIntrusion Detection and Prevention in Critical Infrastructures: An Artificial Intelligence-Based Approach\u201d.", after=5)
p = doc.add_paragraph(); p.paragraph_format.tab_stops.add_tab_stop(LARGEUR, WD_TAB_ALIGNMENT.RIGHT)
run(p, "Bachelor's Degree (Licence) in Computer Science and Networks", bold=True, color=NAVY); run(p, "\t2017", bold=True)
keep_next(p)
para("ESGIS, Togo. Specialization: Systems and Network Administration. Honours: Bien (good).", after=2)

section("Languages")
para("**French**: native, full professional proficiency.  **English**: fluent (C1), working language in international "
     "environments.  **Arabic**: fluent, professional communication.  **Spanish**: fluent (C1).", after=0, align_justify=False)

# ---------------------------------------------------------------- Certifications
section("Certifications")
for c in [
    "Microsoft Certified: Security Operations Analyst Associate (SC-200), Microsoft, 2023",
    "CompTIA Cybersecurity Analyst (CySA+, CS0-002), CompTIA, 2022",
    "Certified Ethical Hacker (CEH v11), EC-Council, 2022",
    "Certified Critical Infrastructure Protection (CIP), OPSWAT, 2025",
    "Certified Cybersecurity Educator Professional (CCEP), 2025",
    "Certified LLM Security Professional (CLLMSP), 2026",
    "Certified SOC Analyst Fundamentals (CSOCF), 2026",
    "CNSS Certified Network Security Specialist, 2019",
]:
    puce(c)

section("Professional Development")
para("Cloud Security Architecture, (ISC)\u00b2 (2024); SOAR Implementation and Automation, Palo Alto Networks (2025); "
     "Advanced Threat Hunting with MITRE ATT&CK, SANS Institute (2023); Incident Response and Digital Forensics, "
     "EC-Council (2022); Zero Trust Security Model Implementation, Microsoft Learn (2022); Microsoft Sentinel Ninja "
     "Training, Microsoft Security (2021).", after=2)

section("Publications and Training Materials")
puce("Author of \u201cWireshark Masterclass: De zéro à héros\u201d, a 177-page professional training manual in French on network "
     "traffic analysis and network forensics, including ten practical labs, five case studies and a graded final "
     "examination (2026).")

doc.save("/home/user/Appli-Gym/cv-hissein-unctad/sortie/Hissein_Banaye_Hassan_UNCTAD_P3_CV.docx")
print("ok")
