"""Valeurs pour 100 g issues de USDA FoodData Central, SR Legacy (domaine public). Usage : aliments.py DOSSIER_CSV SORTIE.json"""
import csv, json, sys, os, difflib
d, out = sys.argv[1:]; ici = os.path.dirname(os.path.abspath(__file__))
F = {r["description"].strip().replace(" (Includes foods for USDA's Food Distribution Program)", ""): r["fdc_id"] for r in csv.DictReader(open(f"{d}/food.csv", encoding="utf-8"))}
L = [l.rstrip("\n").split("|") for l in open(f"{ici}/aliments.txt", encoding="utf-8") if l.strip() and l[0] != "#"]; bad = 0
for l in L:
    if l[5] not in F:
        bad += 1; m = l[5].split(",")[0]; print("?", l[0], difflib.get_close_matches(l[5], [x for x in F if x.startswith(m)], 4, .3))
if bad: sys.exit(1)
N = {"1008": "kcal", "1003": "proteines", "1005": "glucides", "1004": "lipides", "1079": "fibres", "2000": "sucres", "1258": "satures", "1093": "sodium"}; V = {}; ids = {F[l[5]] for l in L}
for r in csv.DictReader(open(f"{d}/food_nutrient.csv", encoding="utf-8")):
    if r["fdc_id"] in ids and r["nutrient_id"] in N: V.setdefault(r["fdc_id"], {})[N[r["nutrient_id"]]] = round(float(r["amount"]), 2)
res = []
for i, nom, cat, g, p, desc in L:
    v = V[F[desc]]; assert all(k in v for k in ("kcal", "proteines", "glucides", "lipides")), i
    e = 4 * v["proteines"] + 4 * v["glucides"] + 9 * v["lipides"]
    if v["kcal"] > 40 and abs(e - v["kcal"]) / v["kcal"] > .25: print("écart énergie", i, v["kcal"], round(e))
    res.append(dict(id=i, nom=nom, categorie=cat, portion=float(g), portionNom=p, usda=int(F[desc]), **v))
json.dump(res, open(out, "w", encoding="utf-8"), ensure_ascii=False, separators=(",", ":")); print(len(res), "aliments")
