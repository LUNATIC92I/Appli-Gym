"""Contrôle rapide : écart entre la position demandée et la position atteinte pour chaque main et chaque pied."""
import sys; sys.path.insert(0, ".")
from corps import Corps; from posture import Poseur; from exercices import EX, position
P = Poseur(Corps())
for n, e in EX.items():
    m = {}
    for k in range(13):
        t = k / 12; i = P(position(e, t))[2]
        for x in ("manqueL", "manqueR", "manquePL", "manquePR"):
            if i[x] > m.get(x, (.012,))[0]: m[x] = (round(i[x], 3), round(t, 2))
    if m: print(n, m)
