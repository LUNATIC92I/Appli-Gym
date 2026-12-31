"""Génère les ressources de chaînes française et arabe depuis textes.txt (clé|français|arabe).
Pour ajouter l'anglais : ajouter une quatrième colonne et le dossier values-en."""
import re, pathlib
ici = pathlib.Path(__file__).parent; res = ici.parent / "android/app/src/main/res"
rows = [l.split("|") for l in (ici / "textes.txt").read_text().splitlines() if l.strip()]
assert all(len(r) == 3 and all(r) for r in rows), [r for r in rows if len(r) != 3]
assert len({r[0] for r in rows}) == len(rows)
fmt = lambda s: sorted(re.findall(r"%\d\$[.\d]*[sdf]", s))
for r in rows: assert fmt(r[1]) == fmt(r[2]), r
# Tous les textes passent par le formatage : un signe % isolé ferait planter l'écran, il s'écrit %%.
for r in rows: assert all("%" not in re.sub(r"%%|%\d\$[.\d]*[sdf]", "", x) for x in r[1:]), r
esc = lambda s: re.sub(r"(?<!\\)'", r"\\'", s.replace("&", "&amp;").replace("<", "&lt;"))
for col, d in ((1, "values"), (2, "values-ar")):
    body = "\n".join(f'    <string name="{r[0]}"{" translatable=" + chr(34) + "false" + chr(34) if r[0] == "app_name" else ""}>{esc(r[col])}</string>' for r in rows if not (r[0] == "app_name" and col == 2))
    (res / d / "strings.xml").write_text(f'<?xml version="1.0" encoding="utf-8"?>\n<!-- Fichier généré par outils/textes.py -->\n<resources>\n{body}\n</resources>\n')
print(len(rows), "chaînes")
