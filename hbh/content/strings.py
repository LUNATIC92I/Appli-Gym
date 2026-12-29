"""Produit les ressources Android françaises (par défaut) et anglaises, et vérifie leur cohérence avec le code."""
import pathlib, re, sys
from xml.sax.saxutils import escape
root = pathlib.Path(__file__).resolve().parent.parent / "android/app/src/main"
errors, out, defs = [], {"fr": [], "en": []}, {}
def android(s, args):
    s = escape(s).replace("'", "\\'").replace('"', '\\"')
    if args: s = s.replace("%", "%%")
    return re.sub(r"\{(\d)\}", r"%\1$s", s)
for n, line in enumerate((pathlib.Path(__file__).parent / "strings.txt").read_text().splitlines(), 1):
    if not line.strip(): continue
    p = line.split("|")
    if len(p) != 3: errors.append(f"ligne {n} : {len(p)} champs"); continue
    k, fr, en = p
    if re.search("[\u2013\u2014]", line): errors.append(f"{k} : tiret long")
    if k in defs: errors.append(f"{k} : doublon")
    a, b = (sorted(set(re.findall(r"\{(\d)\}", x))) for x in (fr, en))
    if a != b: errors.append(f"{k} : arguments différents")
    defs[k] = len(a)
    for lang, v in (("fr", fr), ("en", en)):
        if k[0] == "[":
            items = v.split(";")
            if len(items) != len(fr.split(";")): errors.append(f"{k} : longueurs différentes")
            out[lang].append(f'    <string-array name="{k[1:-1]}">' + "".join(f"<item>{android(i, 0)}</item>" for i in items) + "</string-array>")
        else:
            if lang == "fr": v = re.sub(r" ([:;?!%])", "\u00a0\\1", v)
            attr = "" if a or "%" not in v else ' formatted="false"'
            if k == "app_name": 
                if lang == "en": continue
                attr = ' translatable="false"'
            out[lang].append(f'    <string name="{k}"{attr}>{android(v, a)}</string>')
used = {}
src = "\n".join(f.read_text() for f in root.rglob("*.kt"))
for m in re.finditer(r"(?<![\w.])R\.string\.(\w+)", src): used[m[1]] = 1
for k in used:
    if k not in defs: errors.append(f"{k} : utilisé mais absent")
for k in defs:
    if k[0] != "[" and k not in used and k != "app_name": errors.append(f"{k} : jamais utilisé")
# Nombre d'arguments des appels directs t(R.string.x, a, b)
for m in re.finditer(r"\bt\(R\.string\.(\w+)", src):
    i, depth, commas, instr = m.end(), 1, 0, False
    while depth and i < len(src):
        c = src[i]
        if c == '"': instr = not instr
        if not instr:
            if c in "([{": depth += 1
            elif c in ")]}": depth -= 1
            elif c == "," and depth == 1: commas += 1
        i += 1
    if commas != defs.get(m[1], commas): errors.append(f"{m[1]} : {commas} arguments fournis, {defs[m[1]]} attendus")
for lang, d in (("fr", "values"), ("en", "values-en")):
    (root / "res" / d / "strings.xml").write_text("<resources>\n" + "\n".join(out[lang]) + "\n</resources>\n")
print("\n".join(errors) or f"{len(defs)} textes, cohérents avec le code"); sys.exit(bool(errors))
