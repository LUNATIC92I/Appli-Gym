#!/usr/bin/env python3
"""Compte les ouvertures de connexion par source avec Scapy."""
import sys
from collections import Counter

from scapy.all import IP, TCP, PcapNgReader

compteur = Counter()
ports = {}
with PcapNgReader(sys.argv[1]) as lecteur:
    for paquet in lecteur:
        if IP in paquet and TCP in paquet and paquet[TCP].flags == "S":
            source = paquet[IP].src
            compteur[source] += 1
            ports.setdefault(source, set()).add((paquet[IP].dst, paquet[TCP].dport))

for source, nombre in compteur.most_common():
    print(f"{source:>15} : {nombre:4} SYN vers {len(ports[source]):4} "
          "couples adresse et port distincts")
