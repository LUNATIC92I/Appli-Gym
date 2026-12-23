"""Contrôle qualité du manuel.

1. Compile chaque filtre d'affichage avec TShark (syntaxe et noms de champs).
2. Compile chaque filtre de capture avec dumpcap -d (syntaxe BPF).
3. Exécute les commandes TShark, capinfos et editcap des blocs « bash » qui portent sur les PCAP fournis.
4. Recherche les caractères interdits par la charte éditoriale dans le contenu.
Usage : python3 scripts/verifier.py   (après python3 build.py)
"""
import json
import os
import re
import shlex
import subprocess
import sys
import tempfile

ICI = os.path.dirname(os.path.abspath(__file__))
RACINE = os.path.abspath(os.path.join(ICI, ".."))
PCAPS = os.path.join(RACINE, "pcaps")
REF = os.path.join(PCAPS, "01_premiere_capture.pcapng")
INTERDITS = {"\u2014": "tiret cadratin", "\u2013": "tiret demi-cadratin", "\u2192": "flèche", "\u2190": "flèche",
             "\u21d2": "flèche", "\u2713": "coche", "\u2714": "coche", "\u2605": "étoile", "\u2606": "étoile",
             "\u25aa": "puce décorative", "\u27a4": "flèche décorative", "\u2794": "flèche"}


def filtre_affichage_ok(f):
    r = subprocess.run(["tshark", "-n", "-r", REF, "-Y", f, "-c", "1"], capture_output=True, text=True)
    err = "\n".join(l for l in r.stderr.splitlines() if "Running as user" not in l and "dangerous" not in l)
    return r.returncode == 0 and not err.strip(), err.strip()


def filtre_capture_ok(f):
    r = subprocess.run(["dumpcap", "-i", "lo", "-f", f, "-d"], capture_output=True, text=True)
    return r.returncode == 0, r.stderr.strip()[-200:]


def commandes_executables(code):
    """Commandes tshark/capinfos/editcap/mergecap/sha256sum portant sur les fichiers fournis."""
    cmds = []
    code = re.sub(r"\\\n\s*", " ", code)
    for l in code.splitlines():
        l = l.split("  #")[0].strip()
        if not l or l.startswith("#"):
            continue
        if re.match(r"^(tshark|capinfos|editcap|mergecap|sha256sum|mkdir)\b", l) and \
                (re.search(r"\d\d[a-z]?_[a-z_0-9]+\.pcapng", l) or l.startswith("mkdir")):
            cmds.append(l)
    return cmds


def main():
    with open(os.path.join(RACINE, "sortie", "elements_a_verifier.json"), encoding="utf-8") as fh:
        el = json.load(fh)
    erreurs = 0
    vus = set()
    nb_aff = 0
    for f, src in el["filtres"]:
        if f in vus:
            continue
        vus.add(f)
        nb_aff += 1
        ok, err = filtre_affichage_ok(f)
        if not ok:
            erreurs += 1
            print(f"[filtre d'affichage] {src} : {f}\n    {err[:240]}")
    nb_bpf = 0
    nb_cmd = 0
    tmp = tempfile.mkdtemp()
    for f in os.listdir(PCAPS):
        os.symlink(os.path.join(PCAPS, f), os.path.join(tmp, f))
    for lang, code, src in el["codes"]:
        if lang == "bpf":
            for l in code.splitlines():
                l = l.strip()
                if not l or l.startswith("#"):
                    continue
                nb_bpf += 1
                ok, err = filtre_capture_ok(l)
                if not ok:
                    erreurs += 1
                    print(f"[filtre de capture] {src} : {l}\n    {err}")
        if lang in ("bash", "tshark"):
            for c in commandes_executables(code):
                nb_cmd += 1
                r = subprocess.run(["bash", "-c", c], capture_output=True, text=True, cwd=tmp,
                                   env=dict(os.environ, PCAPS=PCAPS))
                err = "\n".join(l for l in r.stderr.splitlines() if "Running as user" not in l and "dangerous" not in l)
                if (r.returncode != 0 and "|" not in c) or ("tshark: " in err) or "editcap: " in err or "No such file" in err or "isn't a valid" in err:
                    erreurs += 1
                    print(f"[commande] {src} : {c}\n    {err[:300]}")
    subprocess.run(["rm", "-rf", tmp])
    # caractères interdits
    nb_car = 0
    for f in sorted(os.listdir(os.path.join(RACINE, "contenu"))):
        with open(os.path.join(RACINE, "contenu", f), encoding="utf-8") as fh:
            for n, ligne in enumerate(fh, 1):
                for c, nom in INTERDITS.items():
                    if c in ligne:
                        nb_car += 1
                        print(f"[caractère interdit] {f}:{n} {nom} : {ligne.strip()[:80]}")
                if re.search(r"[\U0001F300-\U0001FAFF\u2600-\u26FF\u2700-\u27BF]", ligne):
                    nb_car += 1
                    print(f"[emoji ou symbole] {f}:{n} : {ligne.strip()[:80]}")
                if re.search(r"\s-\s", ligne) and not ligne.startswith(("|", " ", "```")) and "`" not in ligne:
                    print(f"[tiret séparateur ?] {f}:{n} : {ligne.strip()[:80]}")
    print(f"\nFiltres d'affichage vérifiés : {nb_aff}")
    print(f"Filtres de capture vérifiés : {nb_bpf}")
    print(f"Commandes exécutées : {nb_cmd}")
    print(f"Caractères interdits : {nb_car}")
    print(f"Erreurs : {erreurs}")
    return 1 if erreurs or nb_car else 0


if __name__ == "__main__":
    sys.exit(main())
