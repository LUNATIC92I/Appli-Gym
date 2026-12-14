// Contenu du CV — Makka Ahmat Hachim (FR et EN).
// Source unique : le CV PDF fourni. Aucune expérience, date ou certification n'a été ajoutée.
// Syntaxe : **texte** = gras.

const contact = "N'Djamena, Tchad · +235 65 96 47 76 · makkaahmathachim5@gmail.com · linkedin.com/in/makka-ahmat-b2567536b";
const contactEn = "N'Djamena, Chad · +235 65 96 47 76 · makkaahmathachim5@gmail.com · linkedin.com/in/makka-ahmat-b2567536b";

const projetsFr = [
  "Analyse d'événements de sécurité dans un environnement Windows",
  "Investigation de journaux système",
  "Simulation de traitement d'alertes SOC",
  "Analyse de trafic réseau",
  "Identification d'activités suspectes",
  "Mise en place d'un laboratoire de cybersécurité",
];
const projetsEn = [
  "Security event analysis in a Windows environment",
  "System log investigation",
  "SOC alert triage simulation",
  "Network traffic analysis",
  "Suspicious activity identification",
  "Cybersecurity home lab setup",
];

module.exports = {
  fr: {
    lang: "fr-FR",
    nom: "Makka Ahmat Hachim",
    titre: "Technicienne informatique – Cybersécurité | Analyste SOC Junior",
    contact,
    motsCles: "SOC Analyst Junior · Cybersecurity Analyst · Security Operations · SIEM Analysis · Security Monitoring · Incident Detection · Threat Analysis · Windows Security · Network Security · Cloud Security · ISO 27001",
    h: {
      profil: "Profil professionnel",
      competences: "Compétences techniques",
      badges: "Badges SOC Academy – Cybersecurity-SOC.com",
      certifs: "Certifications et formations",
      formation: "Formation académique",
      projets: "Projets pratiques et environnements de laboratoire",
      langues: "Langues",
      qualites: "Qualités professionnelles",
    },
    profil:
      "Technicienne informatique titulaire d'un Bac+2 en Informatique de l'ENASTIC, orientée vers la cybersécurité opérationnelle et les métiers du Security Operations Center (SOC). Formée à la surveillance des événements de sécurité, à l'analyse des journaux et au fonctionnement des solutions SIEM, avec des bases solides en sécurité des systèmes Windows et Linux, en sécurité réseau, en sécurité cloud (AWS, Azure, GCP) et en analyse des vulnérabilités. Sensibilisée aux exigences de l'ISO 27001 et du RGPD. Titulaire de quatre badges SOC Academy, dont deux de niveau argent (SIEM Analyst et Windows Security Analyst). Je souhaite rejoindre une équipe SOC en tant qu'Analyste SOC Junior pour contribuer à la détection, à la qualification et au suivi des incidents de sécurité.",
    competences: [
      { titre: "SOC Operations et Security Monitoring", items: [
        "**Qualification des alertes :** analyse du contexte d'une alerte (hôte, utilisateur, source, horodatage) pour distinguer vrai et faux positif et fixer la priorité de traitement.",
        "**Fonctionnement d'un SOC :** rôles des analystes N1, N2 et N3, escalade, documentation des tickets et cycle de vie d'un incident (détection, analyse, confinement, remédiation, retour d'expérience).",
        "**Surveillance et détection :** suivi des journaux système et réseau ; repérage de comportements suspects (échecs d'authentification répétés, connexions inhabituelles, élévation de privilèges, processus anormaux).",
        "**Gestion des incidents :** classification par catégorie (logiciel malveillant, accès non autorisé, hameçonnage…) et évaluation de la sévérité selon l'impact.",
      ]},
      { titre: "SIEM et Log Analysis", items: [
        "**Architecture SIEM :** collecte, normalisation, centralisation et corrélation des journaux issus de postes, serveurs, équipements réseau et services cloud.",
        "**Événements Windows et Linux :** lecture des journaux de sécurité Windows (ex. 4624/4625 ouverture de session réussie ou échouée, 4688 création de processus, 4720 création de compte) et des journaux Linux (auth.log, syslog).",
        "**Indicateurs de compromission (IoC) :** adresses IP, domaines, hachages de fichiers, comptes et processus suspects.",
        "**Règles de détection :** logique des règles de corrélation, seuils de déclenchement, génération des alertes et réduction des faux positifs.",
      ]},
      { titre: "Windows et Linux Security", items: [
        "**Comptes et privilèges :** principe du moindre privilège, comptes administrateurs, groupes et droits d'accès.",
        "**Authentification :** mécanismes Windows (NTLM, Kerberos) et Linux (PAM, SSH), politiques de mots de passe, authentification multifacteur.",
        "**Journalisation et durcissement :** traçabilité via les journaux système, désactivation des services inutiles, application des correctifs, configurations sécurisées.",
      ]},
      { titre: "Network Security", items: [
        "**Fondamentaux TCP/IP :** modèles OSI et TCP/IP, adressage, ports et protocoles courants (DNS, HTTP/HTTPS, SSH, SMB).",
        "**Analyse des communications :** repérage d'activités réseau suspectes (balayages de ports, connexions vers des destinations inhabituelles, volumes anormaux).",
        "**Pare-feu et segmentation :** règles de filtrage, DMZ, VLAN et cloisonnement pour limiter la propagation d'une attaque.",
      ]},
      { titre: "Cloud Security", items: [
        "**AWS, Microsoft Azure, Google Cloud Platform :** fondamentaux de sécurité et modèle de responsabilité partagée.",
        "**Gestion des identités et des accès (IAM) :** rôles, permissions et moindre privilège ; risques liés aux mauvaises configurations, aux ressources exposées publiquement et aux identifiants compromis.",
      ]},
      { titre: "Governance, Risk and Compliance", items: [
        "**ISO 27001 :** principes du système de management de la sécurité de l'information (SMSI) et approche par les risques.",
        "**RGPD :** protection des données personnelles, notion de violation de données et obligation de notification.",
        "**Gestion des risques :** identification et évaluation (probabilité et impact) ; sensibilisation aux politiques de sécurité.",
      ]},
      { titre: "Autres domaines", items: [
        "**OSINT** (renseignement en sources ouvertes) · **Cryptographie et PKI** (chiffrement symétrique et asymétrique, hachage, certificats) · **Sécurité des applications web** (vulnérabilités courantes : injections, XSS) · **DevSecOps** · **Fondamentaux du pentest** · **Sécurité des modèles et applications LLM**.",
        "**Informatique générale :** Windows, Linux, architectures réseau, HTML, CSS ; bases en Python, PHP, Java et C.",
      ]},
    ],
    badgesIntro: "Quatre badges obtenus sur la plateforme d'apprentissage Cybersecurity-SOC.com, témoignant d'une progression structurée en cybersécurité opérationnelle :",
    badges: [
      ["SIEM Analyst", "Badge argent · Niveau 4", "SIEM et analyse des journaux"],
      ["Windows Security Analyst", "Badge argent · Niveau 3 · 300 XP", "Sécurité Windows et Linux"],
      ["Network Defender", "Badge bronze · Niveau 2 · 250 XP", "Sécurité réseau"],
      ["SOC Fundamentals", "Badge bronze · Niveau 1 · 250 XP", "Fondamentaux du SOC"],
    ],
    certifs: [
      ["Pack Hacking, Dark Web et Cybersécurité (plus de 27 heures)", "Udemy · juillet 2026", "Analyse SOC, fondamentaux du pentest, sécurité web et DevSecOps, sécurité cloud (AWS, Azure, GCP), cryptographie et PKI, sécurité réseau, OSINT, GRC (ISO 27001, RGPD)."],
      ["LLM Security – niveau professionnel", "Red Team Leaders", "Sécurité des grands modèles de langage (LLM) et des applications qui les intègrent."],
      ["Introduction à la cybersécurité", "Cisco Networking Academy", "Menaces et attaques courantes, protection des données et des équipements, principes de défense."],
      ["Introduction à la cybersécurité", "HP LIFE", "Bonnes pratiques de cybersécurité en environnement professionnel."],
      ["Cybersécurité – niveau débutant", "Mahrasoft, LUNATIC-IT Academy", "Notions fondamentales de la sécurité informatique."],
    ],
    formation: [
      ["Bac+2 en Informatique", "ENASTIC – École Nationale de Technologies de l'Information et de la Communication"],
      ["Baccalauréat scientifique", ""],
    ],
    projetsNote: "À compléter uniquement avec des travaux réellement réalisés. Supprimer avant envoi tout projet non réalisé ainsi que cette consigne.",
    projets: projetsFr,
    projetsChamps: ["Contexte", "Outils utilisés", "Tâches effectuées", "Résultats obtenus"],
    aCompleter: "[À compléter]",
    langues: ["**Français :** courant", "**Anglais :** niveau moyen"],
    qualites: [
      "**Rigueur et sens de l'analyse :** approche méthodique de l'investigation et de la documentation.",
      "**Autonomie :** progression continue par l'auto-formation (badges, formations en ligne).",
      "**Curiosité technique** et **veille technologique** sur les menaces et les vulnérabilités.",
      "**Esprit d'équipe :** goût du travail collaboratif, essentiel au fonctionnement d'un SOC.",
    ],
  },

  en: {
    lang: "en-US",
    nom: "Makka Ahmat Hachim",
    titre: "IT Technician – Cybersecurity | Junior SOC Analyst",
    contact: contactEn,
    motsCles: "SOC Analyst Junior · Cybersecurity Analyst · Security Operations · SIEM Analysis · Security Monitoring · Incident Detection · Threat Analysis · Windows Security · Network Security · Cloud Security · ISO 27001",
    h: {
      profil: "Professional Summary",
      competences: "Technical Skills",
      badges: "SOC Academy Badges – Cybersecurity-SOC.com",
      certifs: "Certifications and Training",
      formation: "Education",
      projets: "Hands-on Projects and Lab Environments",
      langues: "Languages",
      qualites: "Professional Strengths",
    },
    profil:
      "IT technician holding a two-year higher education degree in Computer Science (Bac+2) from ENASTIC, focused on operational cybersecurity and Security Operations Center (SOC) roles. Trained in security event monitoring, log analysis and SIEM operations, with a solid grounding in Windows and Linux security, network security, cloud security (AWS, Azure, GCP) and vulnerability analysis. Familiar with ISO 27001 and GDPR requirements. Holder of four SOC Academy badges, including two silver badges (SIEM Analyst and Windows Security Analyst). Seeking a Junior SOC Analyst position to contribute to the detection, triage and follow-up of security incidents within a SOC team.",
    competences: [
      { titre: "SOC Operations and Security Monitoring", items: [
        "**Alert triage:** reviewing alert context (host, user, source, timestamp) to separate true from false positives and set handling priority.",
        "**SOC operations:** Tier 1, 2 and 3 analyst roles, escalation, ticket documentation and the incident lifecycle (detection, analysis, containment, remediation, lessons learned).",
        "**Monitoring and detection:** reviewing system and network logs; spotting suspicious behavior (repeated authentication failures, unusual connections, privilege escalation, abnormal processes).",
        "**Incident handling:** classification by category (malware, unauthorized access, phishing…) and severity assessment based on impact.",
      ]},
      { titre: "SIEM and Log Analysis", items: [
        "**SIEM architecture:** collection, normalization, centralization and correlation of logs from endpoints, servers, network devices and cloud services.",
        "**Windows and Linux events:** reading Windows security logs (e.g. 4624/4625 successful or failed logon, 4688 process creation, 4720 account creation) and Linux logs (auth.log, syslog).",
        "**Indicators of compromise (IoCs):** IP addresses, domains, file hashes, suspicious accounts and processes.",
        "**Detection rules:** correlation rule logic, thresholds, alert generation and false-positive reduction.",
      ]},
      { titre: "Windows and Linux Security", items: [
        "**Accounts and privileges:** least privilege, administrator accounts, groups and access rights.",
        "**Authentication:** Windows (NTLM, Kerberos) and Linux (PAM, SSH) mechanisms, password policies, multi-factor authentication.",
        "**Logging and hardening:** traceability through system logs, disabling unnecessary services, patching, secure configurations.",
      ]},
      { titre: "Network Security", items: [
        "**TCP/IP fundamentals:** OSI and TCP/IP models, addressing, common ports and protocols (DNS, HTTP/HTTPS, SSH, SMB).",
        "**Traffic analysis:** identifying suspicious network activity (port scans, connections to unusual destinations, abnormal volumes).",
        "**Firewalls and segmentation:** filtering rules, DMZ, VLANs and network segmentation to limit the spread of an attack.",
      ]},
      { titre: "Cloud Security", items: [
        "**AWS, Microsoft Azure, Google Cloud Platform:** security fundamentals and the shared responsibility model.",
        "**Identity and Access Management (IAM):** roles, permissions and least privilege; risks from misconfigurations, publicly exposed resources and compromised credentials.",
      ]},
      { titre: "Governance, Risk and Compliance", items: [
        "**ISO 27001:** principles of an Information Security Management System (ISMS) and the risk-based approach.",
        "**GDPR:** personal data protection, data breaches and notification obligations.",
        "**Risk management:** risk identification and assessment (likelihood and impact); security policy awareness.",
      ]},
      { titre: "Other Areas", items: [
        "**OSINT** (open-source intelligence) · **Cryptography and PKI** (symmetric and asymmetric encryption, hashing, certificates) · **Web application security** (common vulnerabilities: injection, XSS) · **DevSecOps** · **Penetration testing fundamentals** · **LLM model and application security**.",
        "**General IT:** Windows, Linux, network architectures, HTML, CSS; basic Python, PHP, Java and C.",
      ]},
    ],
    badgesIntro: "Four badges earned on the Cybersecurity-SOC.com learning platform, showing structured progress in operational cybersecurity:",
    badges: [
      ["SIEM Analyst", "Silver badge · Level 4", "SIEM and log analysis"],
      ["Windows Security Analyst", "Silver badge · Level 3 · 300 XP", "Windows and Linux security"],
      ["Network Defender", "Bronze badge · Level 2 · 250 XP", "Network security"],
      ["SOC Fundamentals", "Bronze badge · Level 1 · 250 XP", "SOC fundamentals"],
    ],
    certifs: [
      ["Hacking, Dark Web and Cybersecurity Bundle (27+ hours)", "Udemy · July 2026", "SOC analysis, penetration testing fundamentals, web security and DevSecOps, cloud security (AWS, Azure, GCP), cryptography and PKI, network security, OSINT, GRC (ISO 27001, GDPR)."],
      ["LLM Security – Professional level", "Red Team Leaders", "Security of large language models (LLMs) and the applications built on them."],
      ["Introduction to Cybersecurity", "Cisco Networking Academy", "Common threats and attacks, data and device protection, defense principles."],
      ["Introduction to Cybersecurity", "HP LIFE", "Cybersecurity best practices in a business environment."],
      ["Cybersecurity – Beginner level", "Mahrasoft, LUNATIC-IT Academy", "Core information security concepts."],
    ],
    formation: [
      ["Two-year higher education degree in Computer Science (Bac+2)", "ENASTIC – National School of Information and Communication Technologies"],
      ["Scientific Baccalaureate (high school diploma, science track)", ""],
    ],
    projetsNote: "Fill in only with work actually completed. Before sending, delete any project not carried out, together with this note.",
    projets: projetsEn,
    projetsChamps: ["Context", "Tools used", "Tasks performed", "Results"],
    aCompleter: "[To be completed]",
    langues: ["**French:** fluent", "**English:** intermediate"],
    qualites: [
      "**Rigor and analytical mindset:** methodical approach to investigation and documentation.",
      "**Autonomy:** continuous self-directed learning (badges, online training).",
      "**Technical curiosity** and **ongoing technology watch** on threats and vulnerabilities.",
      "**Team spirit:** collaborative mindset, essential to SOC operations.",
    ],
  },
};
