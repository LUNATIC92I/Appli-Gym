"""Schémas vectoriels du manuel (ReportLab Graphics).

Chaque fonction publique renvoie un objet Drawing dont la largeur correspond à la
largeur utile de la page. Les schémas sont aussi exportés en SVG dans images/schemas.
"""
import math

from reportlab.graphics.shapes import Circle, Drawing, Group, Line, Polygon, Rect, String
from reportlab.lib import colors

from charte import (BLANC, BLEU_CLAIR, BLEU_ELEC, BLEU_NUIT, GRIS, GRIS_CLAIR, GRIS_TRAIT, LARGEUR_UTILE,
                    ORANGE, ORANGE_CLAIR, TEXTE, VERT, VERT_CLAIR, ROUGE)

W = LARGEUR_UTILE
F, FB, FM = "Plex", "Plex-SemiBold", "Mono"


def texte(d, x, y, s, taille=8, police=F, couleur=TEXTE, ancre="middle"):
    d.add(String(x, y, s, fontName=police, fontSize=taille, fillColor=couleur, textAnchor=ancre))


def boite(d, x, y, l, h, titre, sous=None, fond=BLEU_CLAIR, bord=BLEU_ELEC, couleur=BLEU_NUIT, taille=8.5,
          police=FB, rayon=4, sous_taille=7):
    d.add(Rect(x, y, l, h, rx=rayon, ry=rayon, fillColor=fond, strokeColor=bord, strokeWidth=0.9))
    lignes = titre.split("\n")
    total = len(lignes) * (taille + 2) + (len(sous.split("\n")) * (sous_taille + 2) if sous else 0)
    yy = y + h / 2 + total / 2 - taille
    for t in lignes:
        texte(d, x + l / 2, yy, t, taille, police, couleur)
        yy -= taille + 2
    if sous:
        for t in sous.split("\n"):
            texte(d, x + l / 2, yy, t, sous_taille, F, colors.HexColor("#C9D6EA") if couleur == BLANC else GRIS)
            yy -= sous_taille + 2


def fleche(d, x1, y1, x2, y2, couleur=BLEU_NUIT, epaisseur=1.0, tete=5, pointille=None, double=False):
    ln = Line(x1, y1, x2, y2, strokeColor=couleur, strokeWidth=epaisseur)
    if pointille:
        ln.strokeDashArray = pointille
    d.add(ln)
    a = math.atan2(y2 - y1, x2 - x1)

    def pointe(xa, ya, ang):
        p1 = (xa - tete * math.cos(ang - 0.42), ya - tete * math.sin(ang - 0.42))
        p2 = (xa - tete * math.cos(ang + 0.42), ya - tete * math.sin(ang + 0.42))
        d.add(Polygon([xa, ya, p1[0], p1[1], p2[0], p2[1]], fillColor=couleur, strokeColor=couleur, strokeWidth=0.5))
    pointe(x2, y2, a)
    if double:
        pointe(x1, y1, a + math.pi)


def sequence(participants, messages, hauteur_msg=26, largeur=W, notes=None, titre_h=34, marge=60):
    """Diagramme de séquence. messages : (i_source, i_dest, libellé, couleur, sous-libellé)."""
    n = len(participants)
    h = titre_h + len(messages) * hauteur_msg + 24
    d = Drawing(largeur, h)
    xs = [marge + i * (largeur - 2 * marge) / (n - 1) for i in range(n)]
    for x, p in zip(xs, participants):
        nom, sous = (p if isinstance(p, tuple) else (p, None))
        boite(d, x - 58, h - titre_h, 116, titre_h - 6, nom, sous, fond=BLEU_NUIT, bord=BLEU_NUIT,
              couleur=BLANC, taille=8, sous_taille=6.5)
        ln = Line(x, h - titre_h, x, 6, strokeColor=GRIS_TRAIT, strokeWidth=1.2)
        ln.strokeDashArray = [3, 2]
        d.add(ln)
    y = h - titre_h - 18
    for m in messages:
        s, t, lib = m[0], m[1], m[2]
        c = m[3] if len(m) > 3 and m[3] else BLEU_ELEC
        sous = m[4] if len(m) > 4 else None
        x1, x2 = xs[s], xs[t]
        if s == t:
            texte(d, x1 + 6, y, lib, 7.4, FB, c, "start")
        else:
            fleche(d, x1, y - 4, x2, y - 4, c, 1.1)
            texte(d, (x1 + x2) / 2, y, lib, 7.6, FB, c)
            if sous:
                texte(d, (x1 + x2) / 2, y - 13, sous, 6.6, FM, GRIS)
        y -= hauteur_msg
    if notes:
        for (xn, yn, s, c) in notes:
            texte(d, xn, yn, s, 7, F, c, "start")
    return d


def entete_protocole(nom, lignes, largeur=W, hauteur_ligne=22, bits=32):
    """Représentation d'un en-tête sur 32 bits. lignes : liste de listes (libellé, nb_bits, accent)."""
    marge_g = 30
    lu = largeur - marge_g - 4
    h = len(lignes) * hauteur_ligne + 26
    d = Drawing(largeur, h)
    for b in range(0, bits + 1, 8):
        x = marge_g + lu * b / bits
        texte(d, x, h - 10, str(b if b < bits else bits), 6.5, FM, GRIS)
    y = h - 18
    for i, ligne in enumerate(lignes):
        y -= hauteur_ligne
        x = marge_g
        texte(d, marge_g - 6, y + hauteur_ligne / 2 - 3, str(i * 4), 6.5, FM, GRIS, "end")
        for (lib, nb, accent) in ligne:
            l = lu * nb / bits
            fond = ORANGE_CLAIR if accent == 2 else (BLEU_CLAIR if accent else GRIS_CLAIR)
            bord = ORANGE if accent == 2 else (BLEU_ELEC if accent else GRIS_TRAIT)
            d.add(Rect(x, y, l, hauteur_ligne, fillColor=fond, strokeColor=bord, strokeWidth=0.7))
            taille = 7.2 if l > 60 else 6.3
            texte(d, x + l / 2, y + hauteur_ligne / 2 - 2.5, lib, taille, FB if accent else F, BLEU_NUIT)
            x += l
    return d


def _legende_couleurs(d, x, y, items):
    for c, lib in items:
        d.add(Rect(x, y, 9, 9, fillColor=c, strokeColor=c))
        texte(d, x + 13, y + 1.5, lib, 7, F, TEXTE, "start")
        x += 15 + len(lib) * 3.9


# ---------------------------------------------------------------------------
# Schémas du manuel
# ---------------------------------------------------------------------------

def architecture_labo():
    d = Drawing(W, 250)
    # Segment utilisateurs
    d.add(Rect(4, 8, 182, 236, rx=6, ry=6, fillColor=GRIS_CLAIR, strokeColor=GRIS_TRAIT))
    texte(d, 95, 230, "Segment utilisateurs 10.10.20.0/24", 7.6, FB, BLEU_NUIT)
    boite(d, 12, 160, 80, 52, "PC-COMPTA-015", "10.10.20.15\n(DHCP)")
    boite(d, 98, 160, 80, 52, "Attaquant", "10.10.20.66", fond=ORANGE_CLAIR, bord=ORANGE)
    boite(d, 20, 40, 150, 62, "Commutateur", "port miroir (SPAN)\nvers Wireshark", fond=BLANC, bord=BLEU_NUIT)
    fleche(d, 52, 160, 52, 102, BLEU_NUIT, 0.9, double=True)
    fleche(d, 138, 160, 138, 102, BLEU_NUIT, 0.9, double=True)
    texte(d, 95, 24, "capture : br0 (tout le segment)", 6.8, FM, GRIS)
    # Passerelle
    boite(d, 212, 92, 112, 72, "Passerelle", "10.10.20.1 / 10.10.30.1\nDNS et DHCP (dnsmasq)\n00:1b:54:3c:4d:01",
          fond=BLEU_NUIT, bord=BLEU_NUIT, couleur=BLANC)
    fleche(d, 170, 71, 212, 110, BLEU_NUIT, 0.9, double=True)
    # Serveurs
    d.add(Rect(346, 140, 126, 104, rx=6, ry=6, fillColor=GRIS_CLAIR, strokeColor=GRIS_TRAIT))
    texte(d, 409, 230, "Serveurs 10.10.30.0/24", 7.6, FB, BLEU_NUIT)
    boite(d, 356, 150, 106, 70, "srv", "10.10.30.20 intranet HTTP\n10.10.30.25 FTP\n10.10.30.30 SSH")
    fleche(d, 324, 145, 356, 180, BLEU_NUIT, 0.9, double=True)
    # Internet simulé
    d.add(Rect(346, 8, 126, 120, rx=6, ry=6, fillColor=GRIS_CLAIR, strokeColor=GRIS_TRAIT))
    texte(d, 409, 114, "Internet simulé", 7.6, FB, BLEU_NUIT)
    boite(d, 356, 18, 106, 86, "inet", "203.0.113.10 portail TLS\n198.51.100.23 serveur\nsuspect\n203.0.113.77 dépôt",
          fond=ORANGE_CLAIR, bord=ORANGE)
    fleche(d, 324, 110, 356, 70, BLEU_NUIT, 0.9, double=True)
    texte(d, 268, 70, "100.64.0.0/30", 6.8, FM, GRIS)
    return d


def osi_tcpip():
    d = Drawing(W, 262)
    couches = [("7", "Application", "HTTP, DNS, SMTP, SSH"), ("6", "Présentation", "TLS, encodages"),
               ("5", "Session", "sessions, RPC"), ("4", "Transport", "TCP, UDP, QUIC"),
               ("3", "Réseau", "IPv4, IPv6, ICMP"), ("2", "Liaison", "Ethernet, Wi-Fi, ARP"),
               ("1", "Physique", "câble, radio, signal")]
    h = 32
    y0 = 14
    texte(d, 110, 248, "Modèle OSI (ISO 7498)", 8.6, FB, BLEU_NUIT)
    texte(d, 330, 248, "Modèle TCP/IP (RFC 1122)", 8.6, FB, BLEU_NUIT)
    for i, (n, nom, ex) in enumerate(couches):
        y = y0 + (6 - i) * h
        d.add(Rect(30, y, 160, h - 3, rx=3, ry=3, fillColor=BLEU_CLAIR if i % 2 else GRIS_CLAIR,
                   strokeColor=GRIS_TRAIT))
        texte(d, 44, y + 11, n, 10, FB, BLEU_ELEC)
        texte(d, 60, y + 16, nom, 8.4, FB, BLEU_NUIT, "start")
        texte(d, 60, y + 6, ex, 6.8, F, GRIS, "start")
    groupes = [(0, 3, "Application", "HTTP, DNS, TLS, SSH, SMB"), (3, 1, "Transport", "TCP, UDP"),
               (4, 1, "Internet", "IP, ICMP"), (5, 2, "Accès réseau", "Ethernet, Wi-Fi, ARP")]
    for (deb, nb, nom, ex) in groupes:
        ytop = y0 + (7 - deb) * h - 3
        ybas = y0 + (7 - deb - nb) * h
        d.add(Rect(262, ybas, 150, ytop - ybas, rx=3, ry=3, fillColor=BLEU_NUIT, strokeColor=BLEU_NUIT))
        texte(d, 337, (ytop + ybas) / 2 + 2, nom, 8.6, FB, BLANC)
        texte(d, 337, (ytop + ybas) / 2 - 9, ex, 6.8, F, colors.HexColor("#C9D6EA"))
        ln = Line(192, (ytop + ybas) / 2, 260, (ytop + ybas) / 2, strokeColor=GRIS, strokeWidth=0.6)
        ln.strokeDashArray = [2, 2]
        d.add(ln)
    texte(d, 440, 200, "Données", 7, FB, ORANGE, "middle")
    texte(d, 440, 123, "Segment", 7, FB, ORANGE, "middle")
    texte(d, 440, 91, "Paquet", 7, FB, ORANGE, "middle")
    texte(d, 440, 46, "Trame", 7, FB, ORANGE, "middle")
    return d


def encapsulation():
    d = Drawing(W, 175)
    lignes = [
        ("Application", [("Données HTTP : GET /login HTTP/1.1", 0.62, BLEU_CLAIR)], 0.30),
        ("Transport", [("En-tête TCP", 0.14, ORANGE_CLAIR), ("Données HTTP", 0.62, BLEU_CLAIR)], 0.16),
        ("Réseau", [("En-tête IP", 0.12, VERT_CLAIR), ("En-tête TCP", 0.14, ORANGE_CLAIR),
                    ("Données HTTP", 0.62, BLEU_CLAIR)], 0.04),
        ("Liaison", [("Eth.", 0.08, GRIS_CLAIR), ("En-tête IP", 0.12, VERT_CLAIR), ("En-tête TCP", 0.14, ORANGE_CLAIR),
                     ("Données HTTP", 0.52, BLEU_CLAIR), ("FCS", 0.06, GRIS_CLAIR)], 0.0),
    ]
    lu = W - 90
    y = 140
    for nom, blocs, depart in lignes:
        texte(d, 4, y + 9, nom, 8, FB, BLEU_NUIT, "start")
        x = 88 + lu * depart
        for lib, fr, c in blocs:
            l = lu * fr
            d.add(Rect(x, y, l, 26, fillColor=c, strokeColor=GRIS, strokeWidth=0.6))
            texte(d, x + l / 2, y + 9.5, lib, 7.2, FB if "tête" in lib or lib in ("Eth.", "FCS") else F, BLEU_NUIT)
            x += l
        y -= 40
    texte(d, W / 2, 4, "Chaque couche ajoute son en-tête à l'unité de données reçue de la couche supérieure.", 7.2,
          "Plex-Italic", GRIS)
    return d


def ethernet_trame():
    d = Drawing(W, 70)
    champs = [("Adresse MAC\ndestination", 6), ("Adresse MAC\nsource", 6), ("EtherType", 2),
              ("Données (charge utile)\n46 à 1500 octets", 14), ("FCS", 4)]
    total = sum(n for _, n in champs)
    x = 4
    lu = W - 8
    for lib, n in champs:
        l = lu * n / total
        accent = lib.startswith("Ether")
        d.add(Rect(x, 22, l, 38, fillColor=ORANGE_CLAIR if accent else BLEU_CLAIR,
                   strokeColor=BLEU_ELEC, strokeWidth=0.7))
        ls = lib.split("\n")
        yy = 44 if len(ls) > 1 else 38
        for t in ls:
            texte(d, x + l / 2, yy, t, 7.2, FB, BLEU_NUIT)
            yy -= 10
        texte(d, x + l / 2, 10, f"{n} octets" if "Données" not in lib else "", 6.8, FM, GRIS)
        x += l
    return d


def ipv4_entete():
    return entete_protocole("IPv4", [
        [("Version", 4, 0), ("IHL", 4, 0), ("DSCP / ECN", 8, 0), ("Longueur totale", 16, 0)],
        [("Identification", 16, 0), ("Flags", 3, 0), ("Décalage de fragment", 13, 0)],
        [("TTL", 8, 2), ("Protocole", 8, 1), ("Somme de contrôle de l'en-tête", 16, 0)],
        [("Adresse IP source", 32, 1)],
        [("Adresse IP destination", 32, 1)],
        [("Options (rares, si IHL > 5)", 32, 0)],
    ])


def tcp_entete():
    return entete_protocole("TCP", [
        [("Port source", 16, 1), ("Port destination", 16, 1)],
        [("Numéro de séquence", 32, 2)],
        [("Numéro d'acquittement", 32, 2)],
        [("Data off.", 4, 0), ("Rés.", 4, 0), ("Flags", 8, 1),
         ("Fenêtre", 16, 2)],
        [("Somme de contrôle", 16, 0), ("Pointeur urgent", 16, 0)],
        [("Options : MSS, SACK, Window Scale, Timestamps", 32, 0)],
    ])


def udp_entete():
    return entete_protocole("UDP", [
        [("Port source", 16, 1), ("Port destination", 16, 1)],
        [("Longueur", 16, 0), ("Somme de contrôle", 16, 0)],
    ], hauteur_ligne=22)


def tcp_handshake():
    return sequence([("Client", "10.10.20.15:57730"), ("Serveur", "10.10.30.20:80")], [
        (0, 1, "SYN  Seq=0", BLEU_ELEC, "MSS=1460 SACK_PERM WS=1024"),
        (1, 0, "SYN, ACK  Seq=0 Ack=1", BLEU_ELEC, "le serveur accepte et annonce ses options"),
        (0, 1, "ACK  Seq=1 Ack=1", BLEU_ELEC, "connexion établie (ESTABLISHED)"),
        (0, 1, "PSH, ACK  Len=300 (POST /login)", VERT, None),
        (1, 0, "ACK  Ack=301", GRIS, None),
        (1, 0, "PSH, ACK  Len=208 (HTTP 302)", VERT, None),
        (0, 1, "FIN, ACK", ORANGE, "fermeture ordonnée en quatre temps"),
        (1, 0, "FIN, ACK", ORANGE, None),
        (0, 1, "ACK", ORANGE, None),
    ], hauteur_msg=24, marge=110)


def dhcp_dora():
    return sequence([("Client DHCP", "0.0.0.0:68"), ("Serveur DHCP", "10.10.20.1:67")], [
        (0, 1, "DHCP Discover (diffusion)", BLEU_ELEC, "dst 255.255.255.255, option 53 = 1"),
        (1, 0, "DHCP Offer", BLEU_ELEC, "yiaddr 10.10.20.15, option 53 = 2"),
        (0, 1, "DHCP Request (diffusion)", BLEU_ELEC, "option 50 = 10.10.20.15, option 54 = serveur"),
        (1, 0, "DHCP ACK", VERT, "bail 12 h, routeur, DNS, domaine"),
    ], hauteur_msg=27, marge=110)


def dns_resolution():
    d = Drawing(W, 200)
    boite(d, 6, 80, 96, 44, "Poste client", "résolveur local\n(stub)")
    boite(d, 150, 80, 110, 44, "Résolveur récursif", "serveur DNS interne\nou du FAI", fond=BLEU_NUIT,
          bord=BLEU_NUIT, couleur=BLANC)
    boite(d, 330, 150, 140, 40, "Serveur racine", "« . »", fond=GRIS_CLAIR, bord=GRIS)
    boite(d, 330, 82, 140, 40, "Serveur du TLD", "« com. »", fond=GRIS_CLAIR, bord=GRIS)
    boite(d, 330, 14, 140, 40, "Serveur faisant autorité", "« example.com. »", fond=ORANGE_CLAIR, bord=ORANGE)
    fleche(d, 102, 108, 150, 108, BLEU_ELEC, 1.1)
    texte(d, 126, 113, "1", 7.5, FB, BLEU_ELEC)
    fleche(d, 150, 96, 102, 96, VERT, 1.1)
    texte(d, 126, 86, "8", 7.5, FB, VERT)
    for (yc, n1, n2) in ((170, "2", "3"), (102, "4", "5"), (34, "6", "7")):
        fleche(d, 260, 106 + (yc - 102) * 0.25, 330, yc + 4, BLEU_ELEC, 0.9)
        fleche(d, 330, yc - 6, 260, 100 + (yc - 102) * 0.25, GRIS, 0.9, pointille=[2, 2])
        texte(d, 300, yc + 6 - (yc - 102) * 0.35, n1 + " / " + n2, 7, FB, BLEU_NUIT)
    texte(d, 6, 30, "1 : requête récursive (RD=1)", 7, F, TEXTE, "start")
    texte(d, 6, 20, "2 à 7 : requêtes itératives", 7, F, TEXTE, "start")
    texte(d, 6, 10, "8 : réponse finale au client", 7, F, TEXTE, "start")
    return d


def arp_mitm():
    d = Drawing(W, 196)
    boite(d, 10, 120, 120, 50, "Victime", "10.10.20.15\n00:0c:29:3a:1f:15")
    boite(d, 346, 120, 120, 50, "Passerelle", "10.10.20.1\n00:1b:54:3c:4d:01", fond=BLEU_NUIT, bord=BLEU_NUIT,
          couleur=BLANC)
    boite(d, 178, 12, 120, 50, "Attaquant", "10.10.20.66\n00:0c:29:9b:42:66", fond=ORANGE_CLAIR, bord=ORANGE)
    fleche(d, 130, 154, 346, 154, GRIS, 0.9, pointille=[3, 2], double=True)
    texte(d, 238, 160, "chemin légitime", 7, "Plex-Italic", GRIS)
    fleche(d, 178, 50, 120, 120, ORANGE, 1.2)
    texte(d, 70, 86, "ARP reply non sollicitée :", 7, FB, ORANGE, "start")
    texte(d, 70, 76, "10.10.20.1 is at 00:0c:29:9b:42:66", 6.8, FM, ORANGE, "start")
    fleche(d, 112, 120, 196, 62, ROUGE, 1.1)
    fleche(d, 280, 62, 364, 120, ROUGE, 1.1)
    texte(d, 345, 86, "trafic relayé (homme du milieu)", 7, FB, ROUGE, "start")
    return d


def points_capture():
    d = Drawing(W, 206)
    boite(d, 8, 120, 100, 46, "Poste", "capture locale\n(Wireshark installé)")
    boite(d, 188, 120, 100, 46, "Commutateur", "port SPAN\n(mirroring)", fond=BLEU_NUIT, bord=BLEU_NUIT,
          couleur=BLANC)
    boite(d, 368, 120, 100, 46, "Routeur / pare-feu", "lien vers Internet")
    fleche(d, 108, 143, 188, 143, BLEU_NUIT, 1, double=True)
    fleche(d, 288, 143, 324, 143, BLEU_NUIT, 1, double=True)
    fleche(d, 332, 143, 368, 143, BLEU_NUIT, 1, double=True)
    d.add(Rect(320, 132, 16, 22, fillColor=ORANGE, strokeColor=ORANGE))
    texte(d, 328, 172, "TAP", 7.6, FB, ORANGE)
    boite(d, 188, 22, 100, 44, "Sonde d'analyse", "Wireshark, dumpcap,\nZeek, Suricata", fond=ORANGE_CLAIR,
          bord=ORANGE)
    fleche(d, 238, 120, 238, 66, ORANGE, 1.1)
    texte(d, 244, 92, "copie SPAN", 7, F, ORANGE, "start")
    fleche(d, 328, 132, 280, 66, ORANGE, 1.1)
    texte(d, 318, 98, "copie TAP", 7, F, ORANGE, "start")
    texte(d, 58, 104, "1", 9, FB, BLEU_ELEC)
    texte(d, 225, 104, "2", 9, FB, BLEU_ELEC)
    texte(d, 345, 104, "3", 9, FB, BLEU_ELEC)
    return d


def wireshark_architecture():
    d = Drawing(W, 214)
    boite(d, 6, 150, 120, 44, "Carte réseau", "Ethernet, Wi-Fi, boucle", fond=GRIS_CLAIR, bord=GRIS)
    boite(d, 6, 84, 120, 44, "Pilote de capture", "Npcap (Windows)\nlibpcap / BPF (Unix)")
    boite(d, 6, 18, 120, 44, "dumpcap", "seul composant\nprivilégié", fond=ORANGE_CLAIR, bord=ORANGE)
    fleche(d, 66, 150, 66, 128)
    fleche(d, 66, 84, 66, 62)
    boite(d, 178, 18, 110, 44, "Fichier pcapng", "tampon temporaire\nou fichier nommé", fond=BLANC, bord=BLEU_NUIT)
    fleche(d, 126, 40, 178, 40)
    boite(d, 178, 100, 110, 72, "libwireshark", "moteur de dissection\n(epan) : plus de 3000\ndissecteurs,\n"
          "filtres d'affichage", fond=BLEU_NUIT, bord=BLEU_NUIT, couleur=BLANC)
    fleche(d, 233, 62, 233, 100)
    boite(d, 340, 150, 128, 40, "Wireshark", "interface graphique Qt")
    boite(d, 340, 96, 128, 40, "TShark", "ligne de commande")
    boite(d, 340, 24, 128, 52, "Outils associés", "editcap, mergecap,\ncapinfos, text2pcap", fond=GRIS_CLAIR,
          bord=GRIS)
    fleche(d, 288, 150, 340, 168)
    fleche(d, 288, 130, 340, 116)
    return d


def capture_vs_affichage():
    d = Drawing(W, 120)
    boite(d, 4, 40, 88, 44, "Trafic", "sur l'interface", fond=GRIS_CLAIR, bord=GRIS)
    boite(d, 116, 40, 110, 44, "Filtre de capture", "syntaxe BPF\nappliqué par le noyau", fond=ORANGE_CLAIR,
          bord=ORANGE)
    boite(d, 250, 40, 86, 44, "Fichier", "paquets conservés", fond=BLANC, bord=BLEU_NUIT)
    boite(d, 360, 40, 112, 44, "Filtre d'affichage", "syntaxe Wireshark\nmasque sans supprimer")
    fleche(d, 92, 62, 116, 62)
    fleche(d, 226, 62, 250, 62)
    fleche(d, 336, 62, 360, 62)
    texte(d, 171, 24, "irréversible : ce qui est rejeté", 6.8, "Plex-Italic", ORANGE)
    texte(d, 171, 15, "n'est jamais enregistré", 6.8, "Plex-Italic", ORANGE)
    texte(d, 416, 24, "réversible : on peut changer", 6.8, "Plex-Italic", BLEU_ELEC)
    texte(d, 416, 15, "de filtre à tout moment", 6.8, "Plex-Italic", BLEU_ELEC)
    return d


def tls13_handshake():
    return sequence([("Client", "navigateur, curl"), ("Serveur", "portal.example.com:443")], [
        (0, 1, "ClientHello", BLEU_ELEC, "SNI, versions, suites, key_share, ALPN"),
        (1, 0, "ServerHello", BLEU_ELEC, "suite choisie, key_share"),
        (1, 0, "Change Cipher Spec (compatibilité)", GRIS, None),
        (1, 0, "Données chiffrées : certificat, Finished", ORANGE, "invisibles sans clés de session"),
        (0, 1, "Finished (chiffré)", ORANGE, None),
        (0, 1, "Application Data", VERT, "HTTP chiffré"),
        (1, 0, "Application Data", VERT, None),
    ], hauteur_msg=25, marge=110)


def kerberos():
    d = Drawing(W, 196)
    boite(d, 6, 80, 110, 50, "Client", "utilisateur\nmachine Windows")
    boite(d, 300, 130, 170, 56, "KDC (contrôleur de domaine)", "AS : service d'authentification\n"
          "TGS : service de tickets", fond=BLEU_NUIT, bord=BLEU_NUIT, couleur=BLANC)
    boite(d, 300, 14, 170, 50, "Serveur de service", "partage SMB, HTTP, SQL\n(identifié par un SPN)",
          fond=ORANGE_CLAIR, bord=ORANGE)
    fleche(d, 116, 122, 300, 170, BLEU_ELEC)
    texte(d, 190, 158, "1. AS-REQ", 7.4, FB, BLEU_ELEC)
    fleche(d, 300, 160, 116, 114, VERT)
    texte(d, 216, 128, "2. AS-REP (TGT)", 7.4, FB, VERT)
    fleche(d, 116, 106, 300, 146, BLEU_ELEC)
    texte(d, 150, 132, "3. TGS-REQ", 7.4, FB, BLEU_ELEC, "start")
    fleche(d, 300, 136, 116, 98, VERT)
    texte(d, 232, 106, "4. TGS-REP (ticket de service)", 7.4, FB, VERT)
    fleche(d, 116, 88, 300, 44, ORANGE)
    texte(d, 190, 56, "5. AP-REQ", 7.4, FB, ORANGE)
    texte(d, 6, 20, "Ports : 88/udp et 88/tcp", 7, FM, GRIS, "start")
    return d


def soc_niveaux():
    d = Drawing(W, 170)
    etapes = [("Détection", "SIEM, EDR, IDS\nalerte Sentinel"), ("Triage N1", "qualifier, enrichir\nfaux positif ?"),
              ("Investigation N2", "PCAP, journaux\nportée, chronologie"), ("Réponse N3", "confinement\nchasse, expertise"),
              ("Clôture", "rapport, leçons\namélioration règles")]
    lb = 84
    gap = (W - 5 * lb) / 4
    for i, (t, s) in enumerate(etapes):
        x = i * (lb + gap)
        fond = BLEU_NUIT if i in (1, 2, 3) else GRIS_CLAIR
        boite(d, x, 70, lb, 60, t, s, fond=fond, bord=BLEU_NUIT if i in (1, 2, 3) else GRIS,
              couleur=BLANC if i in (1, 2, 3) else BLEU_NUIT)
        if i < 4:
            fleche(d, x + lb, 100, x + lb + gap, 100, BLEU_ELEC, 1.1)
    fleche(d, 2 * (lb + gap) + lb / 2, 70, 1 * (lb + gap) + lb / 2, 40, ORANGE, 0.9, pointille=[2, 2])
    fleche(d, 1 * (lb + gap) + lb / 2, 40, 1 * (lb + gap) + lb / 2, 70, ORANGE, 0.9)
    texte(d, W / 2, 24, "Escalade : chaque niveau transmet un dossier documenté, jamais une simple intuition.", 7.4,
          "Plex-Italic", GRIS)
    texte(d, W / 2, 148, "Wireshark intervient surtout aux étapes 2 et 3 pour confirmer ou infirmer une hypothèse.",
          7.4, "Plex-Italic", GRIS)
    return d


def chaine_forensique():
    d = Drawing(W, 150)
    etapes = [("1. Acquisition", "capture ou export\nPCAP d'origine"), ("2. Empreinte", "SHA-256 calculé\net consigné"),
              ("3. Scellé", "original en lecture\nseule, archivé"), ("4. Copie de travail", "analyse sur une\ncopie vérifiée"),
              ("5. Rapport", "faits, méthodes,\nlimites, annexes")]
    lb = 86
    gap = (W - 5 * lb) / 4
    for i, (t, s) in enumerate(etapes):
        x = i * (lb + gap)
        boite(d, x, 50, lb, 60, t, s, fond=BLEU_CLAIR if i != 1 else ORANGE_CLAIR,
              bord=BLEU_ELEC if i != 1 else ORANGE)
        if i < 4:
            fleche(d, x + lb, 80, x + lb + gap, 80, BLEU_NUIT, 1.1)
    texte(d, W / 2, 22, "Chaîne de conservation : chaque manipulation est datée, attribuée et justifiée.", 7.4,
          "Plex-Italic", GRIS)
    return d


def pipeline_automatisation():
    d = Drawing(W, 130)
    etapes = [("PCAP", "capture ou\nanneau dumpcap"), ("TShark", "-Y filtre\n-T fields / json"),
              ("CSV / JSON", "champs utiles\nnormalisés"), ("Python", "corrélation\nIOC, seuils"),
              ("Rapport", "alertes, tableau\npour le SIEM")]
    lb = 84
    gap = (W - 5 * lb) / 4
    for i, (t, s) in enumerate(etapes):
        x = i * (lb + gap)
        boite(d, x, 40, lb, 56, t, s, fond=BLEU_NUIT if i in (1, 3) else BLEU_CLAIR,
              bord=BLEU_NUIT if i in (1, 3) else BLEU_ELEC, couleur=BLANC if i in (1, 3) else BLEU_NUIT)
        if i < 4:
            fleche(d, x + lb, 68, x + lb + gap, 68, ORANGE, 1.1)
    texte(d, W / 2, 16, "Une chaîne reproductible : mêmes entrées, mêmes résultats, traces conservées.", 7.4,
          "Plex-Italic", GRIS)
    return d


def tcp_retransmission():
    return sequence([("Émetteur", "10.10.30.20:80"), ("Récepteur", "10.10.20.15")], [
        (0, 1, "Seq=1001 Len=1448", BLEU_ELEC, None),
        (0, 1, "Seq=2449 Len=1448  (perdu)", ROUGE, "le segment n'arrive jamais"),
        (0, 1, "Seq=3897 Len=1448", BLEU_ELEC, "[TCP Previous segment not captured]"),
        (1, 0, "ACK=2449  SLE=3897 SRE=5345", ORANGE, "[TCP Dup ACK #1] avec bloc SACK"),
        (0, 1, "Seq=5345 Len=1448", BLEU_ELEC, None),
        (1, 0, "ACK=2449", ORANGE, "[TCP Dup ACK #2]"),
        (0, 1, "Seq=2449 Len=1448", VERT, "[TCP Fast Retransmission]"),
        (1, 0, "ACK=6793", VERT, "trou comblé, acquittement cumulatif"),
    ], hauteur_msg=25, marge=110)


def tcp_fenetre():
    return sequence([("Émetteur", "10.10.20.15"), ("Récepteur lent", "10.10.30.20:9000")], [
        (0, 1, "données Len=1448", BLEU_ELEC, None),
        (0, 1, "données Len=1448", BLEU_ELEC, "[TCP Window Full]"),
        (1, 0, "ACK Win=0", ROUGE, "[TCP ZeroWindow] : tampon de réception plein"),
        (0, 1, "sonde de fenêtre (1 octet ou Len=0)", ORANGE, "[TCP ZeroWindowProbe] ou [TCP Keep-Alive]"),
        (1, 0, "ACK Win=0", ROUGE, "[TCP ZeroWindowProbeAck] / [TCP ZeroWindow]"),
        (1, 0, "ACK Win=1024", VERT, "[TCP Window Update] : l'application a lu"),
        (0, 1, "données Len=1024", BLEU_ELEC, "la transmission reprend"),
    ], hauteur_msg=25, marge=110)


def beaconing_frise():
    d = Drawing(W, 110)
    d.add(Line(20, 50, W - 10, 50, strokeColor=BLEU_NUIT, strokeWidth=1))
    import random
    r = random.Random(4)
    x = 30
    for i in range(16):
        d.add(Circle(x, 50, 4, fillColor=ORANGE, strokeColor=ORANGE))
        x += 26 + r.uniform(-2.5, 2.5)
    for xi in (70, 230, 380):
        d.add(Rect(xi, 60, 3, 18, fillColor=GRIS, strokeColor=GRIS))
    texte(d, 30, 80, "Requêtes de la machine infectée (intervalle quasi constant, faible gigue)", 7.4, FB, ORANGE,
          "start")
    texte(d, 70, 22, "Trafic humain : irrégulier, en rafales, lié à l'activité de l'utilisateur", 7.2,
          "Plex-Italic", GRIS, "start")
    fleche(d, 30, 36, 56, 36, BLEU_ELEC, 0.8, double=True)
    texte(d, 43, 26, "Δt", 7, FB, BLEU_ELEC)
    return d


TOUS = {k: v for k, v in dict(globals()).items() if callable(v) and k not in (
    "texte", "boite", "fleche", "sequence", "entete_protocole", "Drawing", "Group", "Line", "Polygon", "Rect",
    "String", "Circle", "_legende_couleurs")}
