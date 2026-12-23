"""Pilotage de l'interface graphique de Wireshark sous Xvfb pour les captures d'écran du manuel.

Exemple :
  python3 ecran.py --pcap 03_http.pcapng --filtre http --paquet 36 --touches ctrl+Right --sortie ecran.png
"""
import argparse
import os
import subprocess
import time

ICI = os.path.dirname(os.path.abspath(__file__))
PCAPS = os.path.abspath(os.path.join(ICI, "..", "pcaps"))
os.environ["DISPLAY"] = ":99"


def sh(*a, **kw):
    return subprocess.run(list(a), capture_output=True, text=True, **kw).stdout.strip()


def fenetres(nom):
    out = sh("xdotool", "search", "--onlyvisible", "--name", nom)
    return [w for w in out.split() if w]


def lancer(pcap=None, filtre=None, paquet=None, prefs=(), extra=(), largeur=1280, hauteur=780):
    sh("pkill", "-x", "wireshark")
    time.sleep(0.8)
    cmd = ["wireshark"]
    if pcap:
        cmd += ["-r", os.path.join(PCAPS, pcap)]
    if filtre:
        cmd += ["-Y", filtre]
    if paquet:
        cmd += ["-g", str(paquet)]
    for p in prefs:
        cmd += ["-o", p]
    cmd += list(extra)
    env = dict(os.environ, LANG="C.UTF-8")
    subprocess.Popen(cmd, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, env=env)
    for _ in range(60):
        time.sleep(0.5)
        w = principale()
        if w:
            break
    time.sleep(2.5)
    w = principale()
    sh("xdotool", "windowmove", w, "0", "0")
    sh("xdotool", "windowsize", w, str(largeur), str(hauteur))
    time.sleep(1.2)
    return w


def principale():
    for w in fenetres(""):
        nom = sh("xdotool", "getwindowname", w)
        if nom.endswith(".pcapng") or nom.startswith("The Wireshark Network Analyzer") or nom == "Wireshark":
            geo = sh("xdotool", "getwindowgeometry", w)
            if "Geometry: 1x1" not in geo:
                return w
    return None


def touches(*ks, w=None, pause=0.6):
    for k in ks:
        if k.startswith("type:"):
            sh("xdotool", "type", "--delay", "40", k[5:])
        elif k.startswith("sleep:"):
            time.sleep(float(k[6:]))
        elif k.startswith("click:"):
            x, y = k[6:].split(",")
            sh("xdotool", "mousemove", x, y, "click", "1")
        elif k.startswith("dclick:"):
            x, y = k[7:].split(",")
            sh("xdotool", "mousemove", x, y, "click", "--repeat", "2", "1")
        elif k.startswith("rclick:"):
            x, y = k[7:].split(",")
            sh("xdotool", "mousemove", x, y, "click", "3")
        else:
            sh("xdotool", "key", k)
        time.sleep(pause)


def capture_fenetre(w, sortie, recadre=None):
    sh("import", "-window", "root", "/tmp/ecran_complet.png")
    geo = sh("xdotool", "getwindowgeometry", "--shell", w)
    g = dict(l.split("=") for l in geo.splitlines())
    x, y, lw, lh = int(g["X"]), int(g["Y"]), int(g["WIDTH"]), int(g["HEIGHT"])
    if recadre:
        x, y, lw, lh = recadre
    sh("convert", "/tmp/ecran_complet.png", "-crop", f"{lw}x{lh}+{x}+{y}", "+repage", sortie)


def capture_ecran(sortie, recadre=None):
    sh("import", "-window", "root", "/tmp/ecran_complet.png")
    if recadre:
        x, y, lw, lh = recadre
        sh("convert", "/tmp/ecran_complet.png", "-crop", f"{lw}x{lh}+{x}+{y}", "+repage", sortie)
    else:
        sh("cp", "/tmp/ecran_complet.png", sortie)


def dialogue(nom, largeur=None, hauteur=None, x=0, y=0, attente=10):
    for _ in range(attente * 2):
        ws = [w for w in fenetres(nom)]
        ws = [w for w in ws if "Geometry: 1x1" not in sh("xdotool", "getwindowgeometry", w)]
        if ws:
            w = ws[-1]
            sh("xdotool", "windowmove", w, str(x), str(y))
            if largeur:
                sh("xdotool", "windowsize", w, str(largeur), str(hauteur))
            time.sleep(1.5)
            return w
        time.sleep(0.5)
    return None


if __name__ == "__main__":
    a = argparse.ArgumentParser()
    a.add_argument("--pcap")
    a.add_argument("--filtre")
    a.add_argument("--paquet")
    a.add_argument("--pref", action="append", default=[])
    a.add_argument("--extra", action="append", default=[])
    a.add_argument("--touches", nargs="*", default=[])
    a.add_argument("--dialogue")
    a.add_argument("--taille", default="1280x780")
    a.add_argument("--dtaille")
    a.add_argument("--sortie", required=True)
    o = a.parse_args()
    lw, lh = map(int, o.taille.split("x"))
    w = lancer(o.pcap, o.filtre, o.paquet, o.pref, o.extra, lw, lh)
    touches(*o.touches)
    if o.dialogue:
        dw, dh = (map(int, o.dtaille.split("x")) if o.dtaille else (None, None))
        d = dialogue(o.dialogue, dw, dh)
        capture_fenetre(d, o.sortie)
    else:
        capture_fenetre(w, o.sortie)
    print(o.sortie)
