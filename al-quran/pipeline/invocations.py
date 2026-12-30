"""Invocations de « La Citadelle du Musulman » (Sa'îd Al-Qahtânî).
Arabe vocalisé : hisnmuslim.com. Traduction, phonétique et références : édition française d'IslamHouse.
Chaque texte retenu est un extrait exact de ces deux publications ; la concordance des lettres arabes est contrôlée."""
import html, re
from collections import Counter
from commun import MARQUES, jl, norm_ar

def lire_pdf(src):
    s = open(f"{src}/cit/r.xml", encoding="utf-8", errors="replace").read()
    F = {m[0]: (int(m[1]), m[2], m[3]) for m in re.findall(r'<fontspec id="(\d+)" size="(-?\d+)" family="([^"]*)" color="([^"]*)"', s)}
    def genre(f, t):
        sz, fa, co = F[f]
        if sz == 9: return "n"
        if sz in (12, 16, 31): return "x"
        if sz in (14, 15): return "f"
        if co == "#187600": return "ar" if re.search("[\u0600-\u06ff\ufb50-\ufefc]", t) else "tl"
        if co == "#000d80": return "fr"
        if ("AAAAAK" in fa or "AAAAAS" in fa) and sz == 19: return "h"
        return "b"
    flux, notes = [], {}
    for p, corps in re.findall(r'(?s)<page number="(\d+)".*?>(.*?)</page>', s):
        p = int(p); cur = None; T = []
        for top, left, f, t in re.findall(r'(?s)<text top="(-?\d+)" left="(-?\d+)" width="-?\d+" height="\d+" font="(\d+)">(.*?)</text>', corps):
            t = html.unescape(re.sub("<[^>]*>", "", t)); T.append((int(top), int(left), genre(f, t), t))
        y0 = min([a[0] for a in T if a[2] == "n" and a[1] <= 62 and any(b[2] == "f" and abs(b[0] - a[0]) < 8 for b in T)], default=9999)
        for top, left, k, t in T:
            if k == "x": continue
            if k == "f" or (top >= y0 - 8 and k == "n"):
                if k == "n" and left <= 62: cur = (p, t.strip()); notes[cur] = ""
                else:
                    if cur is None: cur = (p, "suite"); notes[cur] = ""
                    notes[cur] += t if t.strip() else " "
            elif top >= y0 - 8 and not t.strip():
                if cur: notes[cur] += " "
            elif k == "n": flux.append(("n", p, t.strip()))
            elif t.strip(): flux.append((k, p, t))
    notes = {k: " ".join(v.split()) for k, v in notes.items()}
    seq = []
    for k, p, t in flux:
        if k == "ar": t = t.strip()[::-1]
        if seq and seq[-1][0] == k and k != "n": seq[-1][2] += " " + t
        else: seq.append([k, p, t])
    ch, c, g = {}, None, None
    for k, p, t in seq:
        t = " ".join(t.replace("\u200f", "").split())
        if k == "h":
            m = re.match(r"(\d+)\s*[.\-]*\s*[\-–]?\s*(.*)", t)
            if m and (c is None or int(m[1]) == c + 1): c = int(m[1]); ch[c] = {"t": m[2], "g": []}; g = None
            elif c and g is None: ch[c]["t"] += " " + t
            continue
        if c is None: continue
        if k == "ar":
            if g and not g["tl"] and not g["fr"]: g["ar"] += " " + t
            else: g = {"ar": t, "tl": "", "fr": "", "n": [], "p": p}; ch[c]["g"].append(g)
        elif g is None: continue
        elif k == "tl": g["tl"] += " " + t
        elif k == "fr" and t.strip(". "): g["fr"] += " " + t
        elif k == "n": g["n"].append(notes.get((p, t), ""))
    return ch

def lettres(s):
    s = s.replace("اهَّلل", "الله").replace("صلى الله عليه وسلم", "").replace("ﷺ", "")
    return Counter(re.sub("[^\u0621-\u064a]", "", norm_ar(s).replace(" ", "")))
def concordance(a, b):
    a, b = lettres(a), lettres(b); return 2 * sum((a & b).values()) / max(1, sum(a.values()) + sum(b.values()))

# Variantes du soir : seuls les mots imprimés comme différents dans les deux éditions sont remplacés, puis les lettres sont recontrôlées.
SOIR = {
 21: [("أصبحنا وأصبح الملك", "أَمْسَيْنَا وَأَمْسَى الْمُلْكُ"), ("في هذا اليوم وخير ما بعده", "فِي هَذِهِ اللَّيْلَةِ وَخَيْرَ مَا بَعْدَهَا"), ("في هذا اليوم وشر ما بعده", "فِي هَذِهِ اللَّيْلَةِ وَشَرِّ مَا بَعْدَهَا")],
 23: [("بك أصبحنا وبك أمسينا", "بِكَ أَمْسَيْنَا، وَبِكَ أَصْبَحْنَا"), ("النشور", "الْمَصِيرُ")],
 26: [("أصبحت", "أَمْسَيْتُ")], 28: [("أصبح", "أَمْسَى")],
 37: [("أصبحنا وأصبح الملك", "أَمْسَيْنَا وَأَمْسَى الْمُلْكُ"), ("هذا اليوم فتحه ونصره ونوره وبركته وهداه", "هَذِهِ اللَّيْلَةِ: فَتْحَهَا، وَنَصْرَهَا، وَنُورَهَا، وَبَرَكَتَهَا، وَهُدَاهَا"), ("ما فيه وشر ما بعده", "مَا فِيهَا، وَشَرِّ مَا بَعْدَهَا")],
 39: [("أصبحنا", "أَمْسَيْنَا")]}

# Catégories par chapitre de l'ouvrage
CAT = {1: "reveil", 2: "gratitude quotidien", 3: "gratitude quotidien", 6: "protection quotidien", 7: "quotidien", 8: "quotidien", 9: "quotidien", 10: "protection quotidien", 11: "quotidien",
 13: "priere quotidien", 14: "priere quotidien", 16: "priere", 17: "priere", 18: "priere", 19: "priere", 20: "priere pardon", 21: "priere", 22: "priere", 23: "salat_prophete priere", 24: "priere pardon",
 25: "apres_priere", 26: "reussite", 28: "coucher", 29: "coucher", 30: "coucher angoisse protection", 32: "priere", 34: "angoisse", 35: "angoisse difficultes", 36: "protection difficultes",
 37: "protection difficultes", 38: "protection", 39: "protection", 41: "rizq difficultes", 43: "reussite difficultes", 46: "difficultes", 47: "enfants gratitude", 48: "enfants protection",
 49: "guerison", 51: "guerison", 53: "difficultes defunt", 54: "defunt", 55: "defunt", 56: "defunt enfants", 57: "defunt", 58: "defunt", 59: "defunt", 60: "defunt", 61: "protection nature", 62: "nature",
 63: "rizq nature", 64: "nature", 65: "nature gratitude", 66: "nature", 67: "nature", 68: "quotidien", 69: "quotidien", 70: "gratitude quotidien", 71: "gratitude", 73: "gratitude", 76: "gratitude nature",
 79: "famille", 81: "famille enfants", 83: "gratitude", 85: "pardon", 87: "gratitude", 90: "gratitude", 92: "protection", 95: "voyage", 96: "voyage", 97: "voyage protection", 98: "quotidien", 100: "voyage", 101: "voyage",
 103: "voyage", 104: "voyage protection", 105: "voyage", 115: "pelerinage", 117: "pelerinage", 118: "pelerinage", 119: "pelerinage tahlil", 124: "guerison", 129: "istighfar", 130: "tasbih"}
# (chapitre, groupes) -> (numéro hisnmuslim, début, fin, répétitions, catégories, rang des segments français gardés)
T = "تتتت"
SPEC = {
 (27, 20): (77, 0, 0, 1, "matin"), (27, 21): (77, "S", 0, 1, "soir"), (27, 22): (78, 0, 0, 1, "matin"), (27, 23): (78, "S", 0, 1, "soir"),
 (27, 24): (79, 0, 0, 1, "matin soir istighfar pardon"), (27, 25): (80, 0, 0, 4, "matin"), (27, 26): (80, "S", 0, 4, "soir"), (27, 27): (81, 0, 0, 1, "matin gratitude"), (27, 28): (81, "S", 0, 1, "soir gratitude"),
 (27, 29): (82, 0, 0, 3, "matin soir guerison"), (27, 30): (83, 0, 0, 7, "matin soir angoisse"), (27, 31): (84, 0, 0, 1, "matin soir protection"), (27, 32): (85, 0, 0, 1, "matin soir protection"),
 (27, 33): (86, 0, 0, 3, "matin soir protection"), (27, 34): (87, 0, 0, 3, "matin soir"), (27, 35): (88, 0, 0, 1, "matin soir difficultes"), (27, 36): (89, 0, 0, 1, "matin"), (27, 37): (89, "S", 0, 1, "soir"),
 (27, 38): (90, 0, 0, 1, "matin"), (27, 39): (90, "S", 0, 1, "soir"), (27, 40): (91, 0, 0, 100, "matin soir tasbih"), (27, 41): (92, 0, 0, 10, "matin soir tahlil"), (27, 42): (93, 0, 0, 100, "matin tahlil"),
 (27, 43): (94, 0, 0, 3, "matin tasbih"), (27, 44): (95, 0, 0, 1, "matin rizq reussite"), (27, 45): (96, 0, 0, 100, "istighfar"), (27, 46): (97, 0, 0, 3, "soir protection"), (27, 47): (98, 0, 0, 10, "matin soir salat_prophete"),
 (11, 0): (18, "بِسْمِ", "تَوَكَّلْنَا", 1, "quotidien"), (13, 0): (20, "أَعُوذُ", "الرَّجِيمِ", 1, "priere protection"), (13, 2): (20, "اللَّهُمَّ", "رَحْمَتِكَ", 1, "priere"),
 (17, 0): (33, 0, 0, 3, "priere"), (19, 0): (41, 0, 0, 3, "priere"),
 (25, 0): (66, "أَسْتَغْفِرُ", "اللَّهَ", 3, "apres_priere istighfar"), (25, 1): (66, "اللَّهُمَّ", "وَالْإِكْرَامِ", 1, "apres_priere"), (25, 2): (67, "لاَ إِلَهَ", "قَدِيرٌ", 3, "apres_priere tahlil"),
 (25, 3): (67, "اللَّهُمَّ", "الجَدُّ", 1, "apres_priere"), (25, 4): (68, 0, 0, 1, "apres_priere tahlil"), (25, 5): (69, "سُبْحَانَ", "أَكْبَرُ", 33, "apres_priere tasbih"), (25, 6): (69, "لاَ إِلَهَ", "قَدِيرٌ", 1, "apres_priere tahlil"),
 (25, 27): (72, 0, 0, 10, "apres_priere tahlil"), (25, 28): (73, 0, 0, 1, "apres_priere rizq"),
 (28, 27): (106, "سُبْحَانَ", "اللَّهِ", 33, "coucher tasbih"), (28, 28): (106, "وَالْحَمْدُ", "لِلَّهِ", 33, "coucher tahmid"), (28, 29): (106, "وَاللَّهُ", "أَكْبَرُ", 34, "coucher takbir"),
 (47, 0): (145, "بَارَكَ", "بِرَّهُ", 1, "enfants gratitude"), (48, 0): (146, "أُعِيذُكُمَا", "لاَمَّةٍ", 1, "enfants protection"), (49, 1): (148, "أَسْأَلُ", "يَشْفيَكَ", 7, "guerison"), (51, 2): None,
 (57, 0): (162, "إِنَّ", "وَلْتَحْتَسِبْ", 1, "defunt difficultes"), (57, 1): (162, "أَعْظَمَ", "لِمَيِّتِكَ", 1, "defunt"), (56, 1): (160, "اللَّهُمَّ اجْعَلْهُ", "بِالْإِيمَانِ", 1, "defunt enfants"),
 (96, 3): (207, "اللَّهُمَّ إِنّا", "الْمَالِ وَالْأَهْلِ", 1, "voyage"), (96, 4): (207, "آيِبُونَ", "حَامِدُونَ", 1, "voyage gratitude"), (105, 0): (217, "لاَ إِلَهَ", "الْأَحْزابَ وَحْدَهُ", 1, "voyage"),
 (124, 1): (243, "أَعُوذُ", "وَأُحَاذِرُ", 7, "guerison"), (102, 0): None, (102, 1): None, (45, 0): None, (45, 1): None, (31, 0): None, (42, 0): None, (40, 0): None, (40, 1): None,
 (129, 0): (250, "أَسْتَغْفِرُ", "وَأَتوبُ إِلَيهِ", 1, "istighfar pardon", "coupe"),
 (130, 2): (256, "سُبْحَانَ اللَّهِ وَ", "الْعَظِيمِ", 1, "tasbih", 1), (130, 5): (259, "سُبْحَانَ", "وَبِحَمْدِهِ", 1, "tasbih", "coupe"), (130, 6): (260, "لاَ حَوْلَ", "بِاللَّهِ", 1, "tasbih difficultes", 1),
 (130, 7): (261, "سُبْحَانَ", "أَكْبَرُ", 1, "tasbih tahmid takbir tahlil", 1), (130, 9): (262, "اللَّهُمَّ", "وَارْزُقْنِي", 1, "rizq pardon"), (130, 10): (263, "اللَّهُمَّ", "وَارْزُقْنِي", 1, "rizq pardon guerison", 1),
 (130, 12): (264, "لا إِلَهَ", "إِلاَّ اللَّهُ", 1, "tahlil", 1), (130, 11): (264, "الْحَمْدُ لِلَّهِ", "الْحَمْدُ لِلَّهِ", 1, "tahmid", "coupe"), (130, 13): (265, "سبحان", "إلا بالله", 1, "tasbih tahmid takbir tahlil"),
 (130, 0): None, (130, 1): None, (130, 3): None, (130, 4): None, (130, 8): None, (95, 0): None, (95, 1): None, (95, 2): None, (96, 0): None, (96, 1): None, (96, 2): None, (118, 0): None,
 (118, 1): (236, "لا إله إلا الله وحده", "وهزم الأحزاب وحده", 1, "pelerinage", 1), (119, 0): (237, "لا إله إلا الله", "قدير", 1, "pelerinage tahlil"),
 (95, 3): (206, "الْحَمْدُ لِلَّهِ، الْحَمْدُ", "إِلاَّ أَنْتَ", 1, "voyage pardon"), (26, 6): (74, "اللَّهُمَّ", "أَرْضِنِي بِهِ", 1, "reussite")}
COUPES = {(129, 0): "je me repens à Lui", (130, 5): "je Le loue", (130, 11): "Louange à Allah"}

def reperer(txt, m, depuis=0):
    """Position (début, fin) de m dans txt en ne comparant que les lettres. Le texte source n'est pas modifié."""
    pos, let = [], ""
    for k, c in enumerate(txt):
        if k < depuis: continue
        n = norm_ar(c)
        if n: pos.append(k); let += n
    cible = norm_ar(m).replace(" ", ""); i = let.find(cible)
    if i < 0: return -1, -1
    f = pos[i + len(cible) - 1] + 1
    while f < len(txt) and MARQUES.match(txt[f]): f += 1
    return pos[i], f

def propre(a):
    a = re.sub(r"\s*\[\s*وإذا أمسى.*$", "", a, flags=re.S)
    m = re.match(r"(?s)^\s*\(+\s*(.*?)\s*\)\)", a)
    a = m[1] if m else re.sub(r"^[\s(]+|[\s).]+$", "", a)
    return " ".join(a.split())

def construire(src):
    ch = lire_pdf(src); H = {}
    for f in range(1, 133):
        for x in list(jl(f"{src}/hisn/ar_{f}.json").values())[0]: H.setdefault(x["ID"], (f, x))
    out, rejets = [], []
    for c in sorted(ch):
        for i, g in enumerate(ch[c]["g"]):
            sp = SPEC.get((c, i), 0)
            if sp is None or not g["fr"] or not g["tl"].strip(): continue
            fr = " ".join(g["fr"].split())
            if sp:
                hid, a, b, rep, cats = sp[:5]; brut = H[hid][1]["ARABIC_TEXT"]
                if a and a != "S":
                    x, x2 = reperer(brut, a); _, y = reperer(brut, b, x if norm_ar(a) == norm_ar(b) else x2)
                    if x < 0 or y < 0: raise SystemExit(f"Repère introuvable {c}.{i} : {brut}")
                    ar = " ".join(brut[x:y].split())
                else: ar = propre(brut)
                if a == "S":
                    for u, v in SOIR[i]:
                        x, y = reperer(ar, u)
                        if x < 0: raise SystemExit(f"Variante du soir introuvable : {c}.{i} {u}")
                        ar = ar[:x] + v + ar[y:]
                if len(sp) > 5:
                    fr = fr[:fr.index(COUPES[(c, i)]) + len(COUPES[(c, i)])] if sp[5] == "coupe" else re.match(r"[^«]*«[^»]*»", fr)[0]
            else:
                if c not in CAT or c == 27: continue
                s, hid = max((concordance(g["ar"], propre(h["ARABIC_TEXT"])), k) for k, (f, h) in H.items() if f == c)
                if s < .95: rejets.append((c, i, round(s, 2))); continue
                ar = propre(H[hid][1]["ARABIC_TEXT"]); rep = int(H[hid][1]["REPEAT"]) or 1; cats = CAT[c]
            ar = re.sub(r"\s*\((?:ثلاث|سبع|مائة|عشر)[^)]*\)", "", ar)
            temoin = " ".join(h["ar"] for h in ch[c]["g"][:7]) if (c, i) == (26, 6) else g["ar"]
            s = concordance(temoin, ar)
            if s < (.90 if sp else .95): rejets.append((c, i, hid, round(s, 2), ar[:60])); continue
            fr = fr.replace("- ", "-") if re.search(r"\w- \w", fr) else fr
            ref = next((n for r in (r"n°", r"\d/\d|Rapporté|Voir", ".") for n in g["n"] if re.search(r, n)), "")
            k = i   # une note commune à plusieurs formules est imprimée après la dernière
            while not ref and k + 1 < len(ch[c]["g"]): k += 1; ref = next((n for n in ch[c]["g"][k]["n"] if re.search(r"n°|\d/\d", n)), "")
            k = i
            while (not ref or ref.startswith("Ibid")) and k > 0: k -= 1; ref = next((n for n in ch[c]["g"][k]["n"] if re.search(r"n°|\d/\d", n)), ref if k == 0 else "")
            if not ref: rejets.append((c, i, "sans référence")); continue
            out.append(dict(id=c * 100 + i, chapitre=c, titre=ch[c]["t"].strip(), ar=ar.strip("،. "), tl=" ".join(g["tl"].split()), fr=fr, rep=rep, ref=ref, page=g["p"] - 1, cats=cats.split(), score=round(s, 3)))
    return out, rejets
