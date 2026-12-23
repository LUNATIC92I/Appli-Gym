#!/usr/bin/env python3
"""Détecte les communications périodiques dans une capture à l'aide de TShark."""
import statistics
import subprocess
import sys
from collections import defaultdict


def connexions(fichier):
    """Renvoie, pour chaque couple (source, destination, port), les instants des SYN."""
    cmd = ["tshark", "-r", fichier, "-Y", "tcp.flags.syn == 1 && tcp.flags.ack == 0",
           "-T", "fields", "-e", "frame.time_epoch", "-e", "ip.src", "-e", "ip.dst",
           "-e", "tcp.dstport"]
    sortie = subprocess.run(cmd, capture_output=True, text=True, check=True).stdout
    flux = defaultdict(list)
    for ligne in sortie.splitlines():
        instant, src, dst, port = ligne.split("\t")
        flux[(src, dst, port)].append(float(instant))
    return flux


def analyser(fichier, minimum=6, seuil_cv=0.15):
    for (src, dst, port), instants in sorted(connexions(fichier).items()):
        if len(instants) < minimum:
            continue
        ecarts = [b - a for a, b in zip(instants, instants[1:])]
        moyenne = statistics.mean(ecarts)
        ecart_type = statistics.pstdev(ecarts)
        cv = ecart_type / moyenne if moyenne else 0
        verdict = "PÉRIODIQUE" if cv < seuil_cv else "irrégulier"
        print(f"{src} -> {dst}:{port} {len(instants)} connexions, moyenne {moyenne:.2f} s, "
              f"écart type {ecart_type:.2f} s, CV {cv:.2f}, {verdict}")


if __name__ == "__main__":
    analyser(sys.argv[1])
