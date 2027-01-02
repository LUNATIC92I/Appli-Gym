"""Planches anatomiques : un corps au repos par groupe musculaire, vu du côté où le muscle se voit."""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from scene import Scene
from exercices import deux, pieds, NEU
import numpy as np
G = dict(pectoraux=(["pectoraux"], 18), dos=(["dorsaux", "trapezes", "lombaires"], 198), biceps=(["biceps"], 28), triceps=(["triceps"], 212), epaules=(["deltoides"], 30), abdominaux=(["abdominaux", "obliques"], 16), quadriceps=(["quadriceps"], 24), ischios=(["ischios"], 204), fessiers=(["fessiers"], 206), mollets=(["mollets"], 204), avantbras=(["avantbras"], 24), cardio=(["pectoraux", "abdominaux", "quadriceps", "deltoides"], 22))
ZONE = dict(pectoraux=(1.0, 1.82), dos=(.90, 1.72), biceps=(.98, 1.72), triceps=(.98, 1.72), epaules=(1.05, 1.82), abdominaux=(.86, 1.60), quadriceps=(.35, 1.10), ischios=(.35, 1.10), fessiers=(.50, 1.25), mollets=(0, .78), avantbras=(.70, 1.45), cardio=(0, 1.80))
s = Scene(640, 32); S = sys.argv[1]
s.pose(dict(bassin=(0, 0, .962), pieds=pieds(.14, ouvre=10), mains=deux((.39, -.04, .85), NEU, (.3, 1, 0), ferme=.45, doigts=(.1, -.1, -1))))
for n, (m, az) in G.items():
    s.muscles(m); X = s.X[s.iC]; lo, hi = ZONE[n]; P = X[(X[:, 2] > lo) & (X[:, 2] < hi)]; s.cadrer(az, (lo + hi) / 2 + .1, P, 1.02 if n != "cardio" else 1.08); s.rendre(f"{S}/carte_{n}.png"); print(n, flush=True)
