"""Série de captures d'écran de l'interface de Wireshark utilisées dans le manuel.

Chaque entrée décrit : fichier PCAP, filtre d'affichage, paquet sélectionné, préférences,
actions clavier ou souris, puis la fenêtre à photographier (principale ou dialogue).
Coordonnées valables pour une fenêtre principale de 1280 x 780 placée en (0, 0).
Usage : python3 ecrans_manuel.py [nom ...]
"""
import os
import sys
import time

import ecran as E

SORTIE = os.path.abspath(os.path.join(E.ICI, "..", "images", "brutes"))
EMPILE = "gui.layout_type:1"
STAT = "click:298,9"
ANALYSE = "click:235,9"
EDITION = "click:54,9"
AFFICHAGE = "click:93,9"
FICHIER = "click:19,9"
COLONNES_DELTA = ('gui.column.format:"No.","%m","Time","%t","Delta","%Cus:frame.time_delta_displayed:0:R",'
                  '"Source","%s","Destination","%d","Protocol","%p","Length","%L","Info","%i"')
SUIVRE = [ANALYSE, "click:310,290", "click:580,405", "sleep:2"]
D = 320  # première ligne du volet Packet Details en disposition empilée
L = 14   # hauteur d'une ligne

ECRANS = {
    "fenetre_principale": dict(pcap="03_http.pcapng", paquet=36, prefs=[EMPILE],
                               actions=[f"click:120,{D + 4 * L}", "shift+Right", f"click:120,{D + 5 * L}", "shift+Right"]),
    "accueil": dict(pcap=None, actions=["sleep:3"]),
    "options_capture": dict(pcap=None, actions=["sleep:2", "click:175,9", "click:204,31", "sleep:3"], dialogue="Capture Options", dtaille="980x620"),
    "filtre_vert": dict(pcap="03_http.pcapng", filtre='http.request.method == "POST"', prefs=[EMPILE],
                        recadre=(0, 0, 1280, 200)),
    "filtre_rouge": dict(pcap="03_http.pcapng", prefs=[EMPILE],
                         actions=["click:600,73", "type:ip.adr == 10.10.20.15", "sleep:1"], recadre=(0, 0, 1280, 200)),
    "dhcp": dict(pcap="01_premiere_capture.pcapng", filtre="dhcp", paquet=4, prefs=[EMPILE],
                 actions=[f"click:120,{D + 4 * L}", "shift+Right"]),
    "dns": dict(pcap="02_dns.pcapng", filtre="dns", prefs=[EMPILE], paquet=8,
                actions=[f"click:120,{D + 4 * L}", "shift+Right"]),
    "tcp_handshake": dict(pcap="01_premiere_capture.pcapng", filtre="tcp", paquet=28, prefs=[EMPILE],
                          actions=[f"click:120,{D + 3 * L}", "shift+Right"]),
    "follow_http": dict(pcap="03_http.pcapng", paquet=36, actions=SUIVRE,
                        dialogue="Follow TCP Stream", dtaille="900x620"),
    "follow_ftp": dict(pcap="05_ftp.pcapng", filtre="ftp", paquet=4, actions=SUIVRE,
                       dialogue="Follow TCP Stream", dtaille="900x560"),
    "ftp_liste": dict(pcap="05_ftp.pcapng", filtre="ftp || ftp-data", prefs=[EMPILE], recadre=(0, 0, 1280, 420)),
    "tls_client_hello": dict(pcap="04_tls.pcapng", filtre="tls.handshake.type == 1", prefs=[EMPILE], paquet=9,
                             actions=[f"click:120,{D + 4 * L}", "shift+Right"]),
    "tls_dechiffre": dict(pcap="04_tls.pcapng", filtre="tls || http", prefs=[EMPILE, "tls.keylog_file:" +
                          os.path.join(E.PCAPS, "04_tls_cles.log")], recadre=(0, 0, 1280, 420)),
    "scan_syn": dict(pcap="08_scan.pcapng", filtre="tcp.flags.syn == 1 && tcp.flags.ack == 0", prefs=[EMPILE],
                     recadre=(0, 0, 1280, 420)),
    "scan_reponses": dict(pcap="08_scan.pcapng", filtre="ip.src == 10.10.30.20 && tcp", prefs=[EMPILE],
                          recadre=(0, 0, 1280, 420)),
    "tcp_anomalies": dict(pcap="09_tcp_pertes.pcapng", filtre="tcp.analysis.flags && !tcp.analysis.window_update",
                          prefs=[EMPILE], recadre=(0, 0, 1280, 420)),
    "zero_window": dict(pcap="10_zero_window.pcapng", prefs=[EMPILE], recadre=(0, 0, 1280, 420)),
    "expert": dict(pcap="09_tcp_pertes.pcapng", actions=[ANALYSE, "click:310,338", "sleep:2"],
                   dialogue="Expert Information", dtaille="1000x520"),
    "conversations": dict(pcap="15_incident_complet.pcapng", actions=[STAT, "click:350,100", "sleep:3"],
                          dialogue="Conversations", dtaille="1200x520",
                          apres=["click:410,84", "sleep:1"]),
    "conversations_tcp": dict(pcap="15_incident_complet.pcapng", actions=[STAT, "click:350,100", "sleep:3"],
                              dialogue="Conversations", dtaille="1200x520", apres=["click:525,84", "sleep:1"]),
    "export_objets": dict(pcap="15_incident_complet.pcapng", actions=[FICHIER, "click:75,359", "click:370,404", "sleep:2"],
                          dialogue="Export", dtaille="1000x420"),
    "endpoints": dict(pcap="15_incident_complet.pcapng", actions=[STAT, "click:350,123", "sleep:3"],
                      dialogue="Endpoints", dtaille="1100x480",
                      apres=["click:410,84", "sleep:1"]),
    "hierarchie": dict(pcap="15_incident_complet.pcapng", actions=[STAT, "click:350,77", "sleep:3"],
                       dialogue="Protocol Hierarchy", dtaille="1100x520"),
    "io_graph": dict(pcap="12_beaconing.pcapng", actions=[STAT, "click:350,169", "sleep:4"],
                     dialogue="I/O Graphs", dtaille="1100x640"),
    "flow_graph": dict(pcap="01_premiere_capture.pcapng", actions=[STAT, "click:350,401", "sleep:3"],
                       dialogue="Flow", dtaille="1100x700"),
    "regles_couleur": dict(pcap="03_http.pcapng", actions=[AFFICHAGE, "click:150,434", "sleep:2"],
                           dialogue="Coloring Rules", dtaille="1000x620"),
    "arp_spoofing": dict(pcap="14_arp_spoofing.pcapng", filtre="arp", paquet=17, prefs=[EMPILE],
                         actions=[f"click:120,{D + 2 * L}", "shift+Right"]),
    "beaconing": dict(pcap="12_beaconing.pcapng", filtre="http.request", prefs=[EMPILE, COLONNES_DELTA],
                      recadre=(0, 0, 1280, 420)),
    "preferences": dict(pcap="03_http.pcapng", actions=[EDITION, "click:100,551", "sleep:2"],
                        dialogue="Preferences", dtaille="1000x640"),
    "profils": dict(pcap="03_http.pcapng", actions=[EDITION, "click:100,528", "sleep:2"],
                    dialogue="Configuration Profiles", dtaille="900x520"),
    "proprietes_fichier": dict(pcap="15_incident_complet.pcapng", actions=[STAT, "click:350,31", "sleep:2"],
                               dialogue="Capture File Properties", dtaille="900x700"),
    "icmp": dict(pcap="07_icmp.pcapng", filtre="icmp", prefs=[EMPILE], recadre=(0, 0, 1280, 300)),
    "dns_exfiltration": dict(pcap="13_exfiltration.pcapng", filtre="dns.flags.response == 0", prefs=[EMPILE],
                             recadre=(0, 0, 1280, 420)),
    "expression_filtre": dict(pcap="03_http.pcapng", actions=[ANALYSE, "click:310,77", "sleep:2"],
                              dialogue="Display Filter Expression", dtaille="900x620"),
}


def faire(nom, spec):
    sortie = os.path.join(SORTIE, nom + ".png")
    w = E.lancer(spec.get("pcap"), spec.get("filtre"), spec.get("paquet"), spec.get("prefs", []), [],
                 1280, 780)
    E.touches(*spec.get("actions", []))
    if spec.get("dialogue"):
        dw, dh = map(int, spec["dtaille"].split("x")) if spec.get("dtaille") else (None, None)
        d = E.dialogue(spec["dialogue"], dw, dh, x=60, y=60)
        if not d:
            print("  dialogue introuvable :", nom)
            return
        E.touches(*spec.get("apres", []))
        time.sleep(1)
        E.capture_fenetre(d, sortie)
    else:
        E.capture_fenetre(w, sortie, spec.get("recadre"))
    print("  ", nom)


if __name__ == "__main__":
    os.makedirs(SORTIE, exist_ok=True)
    for nom in (sys.argv[1:] or list(ECRANS)):
        faire(nom, ECRANS[nom])
    E.sh("pkill", "-x", "wireshark")
