"""Transforme les fiches en JSON et contrôle leur cohérence avec les animations. Usage : exercices.py SORTIE.json"""
import json, sys, os, re
ici = os.path.dirname(os.path.abspath(__file__)); res = []; cur = None
for l in open(f"{ici}/exercices.txt", encoding="utf-8"):
    l = l.rstrip("\n")
    if l.startswith("# "):
        i, nom, g, niv, mat, mode, ser, rep, repos, met, charge, prim, sec = l[2:].split("|"); a, b = map(int, rep.split("-"))
        cur = dict(id=i, nom=nom, groupe=g, niveau=int(niv), materiel=mat.split(", "), mode=mode, series=int(ser), min=a, max=b, repos=int(repos), met=float(met), charge=charge == "1", principaux=prim.split(", "), secondaires=[] if sec.startswith("Aucun") else sec.split(", ")); res.append(cur)
    elif l[:2] in ("P ", "E ", "R ", "F ", "C "): k = dict(P="depart", E="execution", R="respiration", F="erreurs", C="conseil")[l[0]]; cur[k] = [x.strip() for x in l[2:].split("|")] if l[0] in "EF" else l[2:]
anim = re.findall(r'^ex\("(\w+)"', open(f"{ici}/../animation3d/exercices.py", encoding="utf-8").read(), re.M); ids = [e["id"] for e in res]
assert sorted(anim) == sorted(ids), (set(anim) ^ set(ids)); assert len(set(ids)) == len(ids)
for e in res:
    for k in ("depart", "execution", "respiration", "erreurs", "conseil"): assert e.get(k), (e["id"], k)
    for t in (e["depart"], e["respiration"], e["conseil"], *e["execution"]): assert t.endswith((".", "?", "!")), (e["id"], t)
json.dump(res, open(sys.argv[1], "w", encoding="utf-8"), ensure_ascii=False, separators=(",", ":")); from collections import Counter; print(len(res), Counter(e["groupe"] for e in res))
