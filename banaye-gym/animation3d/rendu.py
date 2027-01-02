"""Rendu. Usage : python rendu.py SORTIE apercu|final [exercice ...]   PART=i/n pour répartir le travail."""
import os, sys, time
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np, bpy
from scene import Scene
import exercices
from exercices import EX, position
def main():
    sortie, mode, *noms = sys.argv[1:]; i, n = map(int, os.environ.get("PART", "0/1").split("/")); noms = (noms or list(EX))[i::n]; final = mode == "final"
    sc = Scene(640 if final else 300, 12 if final else 8); sc.s.render.threads_mode = "FIXED"; sc.s.render.threads = max(1, (os.cpu_count() or 4) // n)
    for nom in noms:
      try:
        e = EX[nom]; t0 = time.time()
        for o in list(sc.objs): bpy.data.objects.remove(o, do_unlink=True)
        sc.objs = []; sc.pieces = []; maj = e["mat"](sc); maj = maj if callable(maj) else (lambda *a: None); sc.muscles(e["prim"], e["sec"]); N = 24 if e["cycle"] else 16; manque = 0; pts = []
        ts = [k / N if e["cycle"] else k / (N - 1) for k in range(N)] if final else ([0, .25, .5, .75] if e["cycle"] else [0, .5, 1])
        for t in ([0, .25, .5, .75] if e["cycle"] else [0, .5, 1]):
            p = position(e, t); inf = sc.pose(p); maj(inf, t, p); bpy.context.view_layer.update(); pts += list(sc.X[sc.iC][::40]) + list(sc.X[sc.iP][::20]) + [q for m in sc.pieces if m.mobile for q in m.etendue()]
        sc.cadrer(e["cam"][0], e["cam"][1], pts)
        for k, t in enumerate(ts):
            f = f"{sortie}/{nom}_{k:02d}.png"
            if final and os.path.exists(f): continue
            p = position(e, t); inf = sc.pose(p); maj(inf, t, p); manque = max(manque, *(inf[x] for x in ("manqueL", "manqueR", "manquePL", "manquePR"))); sc.rendre(f)
        print("FAIT", nom, round(time.time() - t0, 1), "s", "" if manque < .012 else f"ECART {manque*100:.1f} cm", flush=True)
      except Exception as x: import traceback; print("FAIT ERREUR", nom, x, traceback.extract_tb(x.__traceback__)[-1].line, flush=True)
main()
