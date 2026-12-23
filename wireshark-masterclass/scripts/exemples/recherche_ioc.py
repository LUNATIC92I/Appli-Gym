#!/usr/bin/env python3
"""Recherche une liste d'indicateurs de compromission dans un ensemble de captures."""
import csv
import ipaddress
import pathlib
import subprocess
import sys


def filtre_pour(ioc):
    """Construit le filtre d'affichage adapté au type d'indicateur."""
    try:
        ipaddress.ip_address(ioc)
        return f"ip.addr == {ioc}"
    except ValueError:
        pass
    if len(ioc) == 32 and all(c in "0123456789abcdef" for c in ioc):
        return f'tls.handshake.ja3 == "{ioc}"'
    return (f'dns.qry.name contains "{ioc}" || http.host contains "{ioc}" '
            f'|| tls.handshake.extensions_server_name contains "{ioc}"')


def rechercher(repertoire, fichier_ioc, rapport):
    iocs = [l.strip() for l in open(fichier_ioc, encoding="utf-8")
            if l.strip() and not l.startswith("#")]
    captures = sorted(pathlib.Path(repertoire).glob("*.pcapng"))
    with open(rapport, "w", newline="", encoding="utf-8") as fh:
        ecrivain = csv.writer(fh)
        ecrivain.writerow(["indicateur", "capture", "paquets", "premiere_trame",
                           "premier_instant_utc"])
        for ioc in iocs:
            for capture in captures:
                cmd = ["tshark", "-r", str(capture), "-Y", filtre_pour(ioc),
                       "-T", "fields", "-e", "frame.number", "-e", "frame.time_utc"]
                lignes = subprocess.run(cmd, capture_output=True, text=True).stdout.splitlines()
                if lignes:
                    numero, instant = lignes[0].split("\t")
                    ecrivain.writerow([ioc, capture.name, len(lignes), numero, instant])
                    print(f"{ioc:<35} {capture.name:<28} {len(lignes):4} paquets, "
                          f"dès la trame {numero}")


if __name__ == "__main__":
    rechercher(sys.argv[1], sys.argv[2], sys.argv[3])
