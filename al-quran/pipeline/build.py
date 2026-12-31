"""Construit content.db. Usage : python3 build.py DOSSIER_SOURCES SCHEMA_ROOM.json SORTIE.db
Règle : aucun texte religieux n'est écrit ici. Les textes viennent des fichiers des éditeurs, à l'identique.
Seuls les textes pédagogiques d'editorial/ sont rédigés, et l'application les signale comme tels."""
import csv, hashlib, html, json, os, re, sqlite3, sys, zipfile
import xml.etree.ElementTree as ET
from collections import Counter, defaultdict
from commun import MARQUES, jl, norm_ar, norm_fr
import invocations

SRC, SCHEMA, OUT = sys.argv[1:4]
ICI = os.path.dirname(os.path.abspath(__file__))
p = lambda f: os.path.join(SRC, f)
sha = lambda f: hashlib.sha256(open(p(f), "rb").read()).hexdigest()
def sha_dossier(d, noms):
    h = hashlib.sha256()
    for n in noms: h.update(open(p(f"{d}/{n}"), "rb").read())
    return h.hexdigest()
def stop(ok, msg):
    if not ok: raise SystemExit("CONTROLE REFUSE : " + msg)
rapport = []
def note(*a): rapport.append(" ".join(map(str, a))); print(*a)

if os.path.exists(OUT): os.remove(OUT)
db = sqlite3.connect(OUT); db.execute("PRAGMA page_size=4096")
sch = json.load(open(SCHEMA))["database"]
for e in sch["entities"]:
    db.execute(e["createSql"].replace("${TABLE_NAME}", e["tableName"]))
    for i in e.get("indices", []): db.execute(i["createSql"].replace("${TABLE_NAME}", e["tableName"]))
for q in sch["setupQueries"]: db.execute(q)
db.execute(f"PRAGMA user_version={sch['version']}")
def ins(t, rows):
    rows = list(rows); n = len(rows[0]); cols = "(rowid," + ("topic," if n == 4 else "") + "ar,fr)" if t.endswith("_fts") else ""
    db.executemany(f"INSERT INTO {t}{cols} VALUES({','.join('?' * n)})", rows); return len(rows)

# 1. Coran : Tanzil, contrôlé contre l'édition du Complexe du Roi Fahd
lignes = [l for l in open(p("tanzil-uthmani.txt"), encoding="utf-8").read().split("\n") if re.match(r"\d+\|", l)]
stop(len(lignes) == 6236, f"{len(lignes)} versets")
coran = [(int(a), int(b), t) for a, b, t in (l.split("|", 2) for l in lignes)]
qsha = hashlib.sha256("".join(f"{s}|{a}|{t}\n" for s, a, t in coran).encode()).hexdigest()
simple = [l.split("|", 2)[2] for l in open(p("tanzil-simple.txt"), encoding="utf-8").read().split("\n") if re.match(r"\d+\|", l)]
translit = [html.unescape(re.sub("<[^>]+>", "", l.split("|", 2)[2])).strip() for l in open(p("translit.txt"), encoding="utf-8").read().split("\n") if re.match(r"\d+\|", l)]
kf = [r["uthmani"] for r in csv.DictReader(open(p("h20/Quran_text.csv"), encoding="utf-8-sig"))]
stop(len(simple) == len(translit) == len(kf) == 6236, "éditions de longueurs différentes")
def squelette(t): return re.sub("[اىيءئؤأإآٱ ]", "", re.sub("[^\u0621-\u064a]", "", MARQUES.sub("", t))).replace("ة", "ه")
# 56:23 : Tanzil code « ؤ » là où l'autre édition code « و » suivi d'une hamza combinée. Même mot, même lecture.
CODAGE_HAMZA = {(56, 23)}
base1 = squelette(coran[0][2]); diff = 0
for (s, a, t), k in zip(coran, kf):
    x, y = squelette(t), squelette(k)
    if a == 1 and s not in (1, 9): stop(x.startswith(base1), f"basmala {s}"); x = x[len(base1):]
    if x != y and (s, a) in CODAGE_HAMZA and x == y.replace("للللو", "لللل", 1): note("Codage de hamza différent, sans effet sur la lecture :", f"{s}:{a}"); continue
    diff += x != y
note("Coran : 6236 versets, écarts de squelette consonantique avec le Complexe du Roi Fahd :", diff); stop(diff == 0, "texte coranique divergent")
note("SHA-256 du texte coranique :", qsha)
meta = ET.parse(p("quran-data.xml")).getroot()
debut = {}; gid = {}
for i, (s, a, _) in enumerate(coran, 1): gid[(s, a)] = i; debut.setdefault(s, i)
def bornes(tag): return [gid[(int(x.get("sura")), int(x.get("aya")))] for x in meta.iter(tag)]
import bisect
pages, juz, quart = bornes("page"), bornes("juz"), bornes("quarter")
stop((len(pages), len(juz), len(quart)) == (604, 30, 240), "découpage")
sajda = {gid[(int(x.get("sura")), int(x.get("aya")))]: 2 if x.get("type") == "obligatory" else 1 for x in meta.iter("sajda")}
stop(len(sajda) == 15, "prosternations")
R = bisect.bisect_right
ins("ayah", ((i, s, a, t, translit[i - 1], R(pages, i), R(juz, i), R(quart, i), sajda.get(i, 0)) for i, (s, a, t) in enumerate(coran, 1)))
fr = {c["id"]: c for c in json.load(open(p("chapters_fr.json")))["chapters"]}
fr[3]["translated_name"]["name"] = "La famille de 'Imran"; fr[30]["translated_name"]["name"] = "Les Romains"   # majuscules des noms propres
nb = Counter(s for s, _, _ in coran)
for x in meta.iter("sura"): stop(int(x.get("ayas")) == nb[int(x.get("index"))] == fr[int(x.get("index"))]["verses_count"], "nombre de versets " + x.get("index"))
ins("surah", ((i, x.get("name"), fr[i]["name_simple"], fr[i]["translated_name"]["name"], int(x.get("type") == "Meccan"), int(x.get("order")), nb[i], debut[i], R(pages, debut[i]), R(juz, debut[i]))
              for x in meta.iter("sura") for i in [int(x.get("index"))]))

# 2. Traductions
trad = {}
for sid, f in (("rashid", "rashid.csv"), ("montada", "montada.csv")):
    rows = list(csv.reader(open(p(f), encoding="utf-8-sig"))); d = next(i for i, r in enumerate(rows) if r[0] == "id") + 1
    r = {gid[(int(x[1]), int(x[2]))]: (x[3].strip(), x[4].strip()) for x in rows[d:] if len(x) > 4}
    stop(len(r) == 6236 and all(v[0] for v in r.values()), f"traduction {sid}"); trad[sid] = r
    ins("translation", ((sid, i, *r[i]) for i in sorted(r)))
ins("ayah_fts", ((i, norm_ar(simple[i - 1]) + " | " + norm_ar(coran[i - 1][2]), norm_fr(re.sub(r"\[\d+\]", " ", trad["rashid"][i][0]) + " | " + re.sub(r"\[\d+\]", " ", trad["montada"][i][0]))) for i in range(1, 6237)))

# 3. Tafsirs
stop(sum(len(json.load(open(p(f"qe/{s}.json")))["result"]) for s in range(1, 115)) == 6236, "mokhtasar")
ins("tafsir", (("mokhtasar", gid[(int(x["sura"]), int(x["aya"]))], re.sub(r"\(\s*\)", "", x["translation"].replace("`", "")).strip()) for s in range(1, 115) for x in json.load(open(p(f"qe/{s}.json")))["result"]))
def edition(e):
    for s in range(1, 115):
        j = jl(p(f"taf/{e}/{s}.json"))
        for x in (j if isinstance(j, list) else j["ayahs"]): yield gid[(int(x["surah"]), int(x["ayah"]))], x["text"]
for sid, e in (("saadi", "ar-tafseer-al-saddi"), ("wahidi", "ar-asbab-al-nuzul-al-wahidi"), ("gharib", "al-muyassar-fi-al-gharib")):
    note("Tafsir", sid, ":", ins("tafsir", ((sid, i, t.strip()) for i, t in edition(e) if t.strip())), "entrées")
for sid, e in (("ibn_kathir", "ar-tafsir-ibn-kathir"), ("tabari", "ar-tafsir-al-tabari"), ("qurtubi", "ar-tafseer-al-qurtubi")):
    note("Empreintes", sid, ":", ins("tafsir_hash", ((sid, i, hashlib.sha256(t.encode()).hexdigest()[:32]) for i, t in edition(e))))

# 4. Zikr et invocations
cats = [l.rstrip("\n").split("|") for l in open(f"{ICI}/editorial/categories.txt", encoding="utf-8")]
ins("category", ((f"{k}_{i}", k, a, b, n) for n, (k, i, a, b) in enumerate(cats)))
connues = {f"{k}_{i}" for k, i, _, _ in cats}
inv, rejets = invocations.construire(SRC)
note("Invocations retenues :", len(inv), "; écartées faute de concordance entre les deux éditions :", len(rejets))
titres_ar = {x["ID"]: x["TITLE"] for x in list(jl(p("hisn_ar.json")).values())[0]}
def titre(t): t = " ".join(t.split()).rstrip(". "); return t[0].upper() + t[1:]
liens = defaultdict(list); dh = []
pdf = invocations.lire_pdf(SRC)
for n, l in enumerate(x for x in open(f"{ICI}/editorial/coran.txt", encoding="utf-8") if x[0] != "#"):
    ref, c, rep, tf, ta, nt = l.rstrip("\n").split("|"); s, v = ref.split(":"); a, b = (v.split("-") * 2)[:2]
    i, j = gid[(int(s), int(a))], gid[(int(s), int(b))]; r = f"Coran {ref}"
    if nt != "-":
        x, y = map(int, nt.split(".")); r += ". " + next(z for z in pdf[x]["g"][y]["n"] if re.search("n°|/", z))
    dh.append((n + 1, "tanzil", tf, ta, "", "", "", int(rep), r, 0, i, j))
    for k in {{"z": "zikr", "d": "dua"}[q[0]] + "_" + q[2:] for q in c.split()} | ({"dua_coran"} if "d:" in c else set()): liens[k].append(n + 1)
for x in inv:
    dh.append((x["id"], "hisn", titre(x["titre"]), titres_ar[x["chapitre"]], x["ar"], x["tl"], x["fr"], x["rep"], x["ref"], x["page"], 0, 0))
    ks = {f"{k}_{c}" for c in x["cats"] for k in ("zikr", "dua")} & connues
    if re.search(r"Muslim|Bukh|Sahîh", x["ref"]) and not re.search("Al-Adhkâr|Mughnî|Tuhfah", x["ref"]): ks.add("dua_sunna")
    stop(bool(ks), f"sans catégorie {x['id']}")
    for k in ks: liens[k].append(x["id"])
json.dump([{k: x[k] for k in ("id", "chapitre", "titre", "ar", "tl", "fr", "rep", "ref", "page", "score")} for x in inv], open(os.path.join(os.path.dirname(os.path.abspath(OUT)), "invocations.json"), "w"), ensure_ascii=False, indent=1)
ins("dhikr", dh); ins("dhikr_category", ((k, d, i) for k, v in liens.items() for i, d in enumerate(dict.fromkeys(v))))
for c in connues:
    if c.startswith(("zikr", "dua")): stop(liens[c], "catégorie vide " + c)
note("Catégories :", {k: len(set(v)) for k, v in sorted(liens.items())})
def passage(i, j, f): return " ".join(f(k) for k in range(i, j + 1))
nomcat = {f"{k}_{i}": (a, b) for k, i, a, b in cats}
def dfts(d):
    c = [nomcat[k] for k, v in sorted(liens.items()) if d[0] in v]
    ar = d[4] or passage(d[10], d[11], lambda k: simple[k - 1]); f = d[6] or passage(d[10], d[11], lambda k: trad["rashid"][k][0])
    return d[0], norm_ar(" ".join([ar, d[3]] + [x[1] for x in c])), norm_fr(" ".join([f, d[2], d[5]] + [x[0] for x in c]))
ins("dhikr_fts", map(dfts, dh))

# 5. Hadiths de HadeethEnc
hs, refus = [], []
for f in sorted(os.listdir(p("he"))):
    if not re.match(r"\d+\.json$", f): continue
    h = json.load(open(p("he/" + f))); g = h.get("grade") or ""
    r = len(h["hadeeth"]) / max(1, len(MARQUES.sub("", h["hadeeth_ar"])))
    if h["id"] in ("5491", "10622"): refus.append((h["id"], "traduction non conforme à l'arabe")); continue
    if not g.startswith(("Authentique", "Bon")): refus.append((h["id"], g or "sans degré")); continue
    if not .7 < r < 3.2: refus.append((h["id"], f"longueurs incohérentes {r:.2f}")); continue
    t = lambda k: (h.get(k) or "").strip()
    L = lambda k: "\n".join(x.strip() for x in (h.get(k) or []) if x.strip())
    hs.append((int(h["id"]), t("title"), t("hadeeth"), t("hadeeth_ar"), t("attribution"), t("attribution_ar"), t("grade"), t("grade_ar"), t("explanation"), t("explanation_ar"), L("hints"), L("hints_ar")))
ins("hadith", hs); note("Hadiths :", len(hs), "retenus,", len(refus), "écartés")
ins("hadith_fts", ((h[0], norm_ar(h[3]), norm_fr(h[1] + " " + h[2])) for h in hs))
hid = {h[0]: h for h in hs}

# 6. Merveilles et histoire : textes pédagogiques et références contrôlées
ordre = Counter(); refs, tops, tfts = [], [], []
controle = open(os.path.join(os.path.dirname(os.path.abspath(OUT)), "controle_references.txt"), "w")
for genre, fic in (("wonder", "merveilles.txt"), ("history", "histoire.txt")):
    for bloc in open(f"{ICI}/editorial/{fic}", encoding="utf-8").read().split("@")[1:]:
        tete, *corps = bloc.strip().split("\n"); i, c, st = tete.split("|"); d = defaultdict(list)
        for l in corps: k, v = l.split(": ", 1); d[k].append(v)
        stop(f"{genre}_{c}" in connues and st in ("texte", "interpretation"), i)
        stop(d["v"] or d["h"] or d["r"], "sujet sans référence " + i); stop(len(d["lf"]) == len(d["la"]) > 0, "leçons " + i)
        tid = f"{genre[0]}_{i}"; ordre[genre + c] += 1; n = 0
        print(f"\n== {tid} : {d['tf'][0]}\n   {d['pf'][0]}", file=controle)
        for v in (d["v"] or [""])[0].split(";"):
            if not v: continue
            s, x = v.split(":"); a, b = (x.split("-") * 2)[:2]; a, b = gid[(int(s), int(a))], gid[(int(s), int(b))]
            refs.append((tid, n, "ayah", a, b)); n += 1; print("  ", v, passage(a, b, lambda k: trad["rashid"][k][0])[:420], file=controle)
        for v in (d["h"] or [""])[0].split(";"):
            if not v: continue
            if int(v) not in hid: note("Hadith écarté du sujet", tid, v); continue
            refs.append((tid, n, "hadith", int(v), int(v))); n += 1; print("   H", v, hid[int(v)][1][:200], file=controle)
        g = lambda k: (d[k] or [""])[0]
        tops.append((tid, f"{genre}_{c}", ordre[genre + c], st, g("d"), g("tf"), g("ta"), g("pf"), g("pa"), "\n".join(d["lf"]), "\n".join(d["la"]), g("r"), g("rr")))
        tfts.append((len(tfts) + 1, tid, norm_ar(" ".join([g("ta"), g("pa")] + d["la"] + [nomcat[f"{genre}_{c}"][1]])), norm_fr(" ".join([g("tf"), g("pf")] + d["lf"] + [nomcat[f"{genre}_{c}"][0]]))))
ins("topic", tops); ins("topic_ref", refs); ins("topic_fts", tfts); note("Sujets :", dict(ordre), "références :", len(refs))

# 7. Vocabulaire : mots relevés dans le texte, exemple choisi dans un verset court
sm = [[norm_ar(w) for w in t.split()] for t in simple]; ut = [[w for w in t.split() if norm_ar(w)] for _, _, t in coran]
occ = Counter(w for l in sm for w in l); PRE = ["", "و", "ف", "ب", "ل", "ال", "وال", "فال", "بال", "ك"]
voc = []
for l in open(f"{ICI}/editorial/vocabulaire.txt", encoding="utf-8"):
    if l[0] == "#" or not l.strip(): continue
    w, rac, sens, lec, voy = (l.rstrip("\n") + "|").split("|")[:5]; w = norm_ar(w)
    formes = {q + w for q in PRE} | ({"لل" + w} if len(w) > 2 else set()); nb_occ = sum(occ[f] for f in formes)
    ex = [(len(sm[i]), i, sm[i].index(f)) for f in (w, "ال" + w) for i in range(6236) if f in sm[i] and len(sm[i]) == len(ut[i]) and 3 <= len(sm[i]) <= 30 and coran[i][1] > 1]
    ex = [e for e in ex if voy in ut[e[1]][e[2]]]
    ex = [e for e in ex if not re.match(".[\u064b-\u0650]?\u0651", ut[e[1]][e[2]])] or ex   # évite les formes assimilées au mot précédent
    stop(ex, "mot introuvable " + w); _, i, k = min(ex, key=lambda e: (abs(e[0] - 6), e[1]))
    mot = re.sub("[\u06d6-\u06dc\u06de-\u06ed]", "", ut[i][k]); voc.append((len(voc) + 1, mot, rac, sens, int(lec), nb_occ, i + 1, k))
    print("VOC", mot, sens, nb_occ, f"{coran[i][0]}:{coran[i][1]}", ut[i][k], trad["rashid"][i + 1][0][:90], file=controle)
ins("vocab", voc); note("Vocabulaire :", len(voc))

# 8. Villes GeoNames
def alt(s, pop):
    if pop < 80000: return ""
    o = []
    for a in s.split(","):
        if re.fullmatch("[\u0600-\u06ff ]+", a): o.append(norm_ar(a))
        elif re.fullmatch("[A-Za-zÀ-ÿ' -]{3,24}", a): o.append(norm_fr(a))
    return " ".join(dict.fromkeys(o))
vil = [x.split("\t") for x in zipfile.ZipFile(p("cities.zip")).read("cities15000.txt").decode().split("\n") if x]
def recherche(v):
    return " ".join(dict.fromkeys(x for x in (norm_fr(v[1]), norm_fr(v[2]), norm_fr(re.sub("['’`-]", "", v[2])), alt(v[3], int(v[14]))) if x))
ins("city", ((int(v[0]), v[1], recherche(v), v[8], float(v[4]), float(v[5]), v[17], int(v[14])) for v in vil)); note("Villes :", len(vil))

# 9. Guide pratique : rites, avis des écoles, exercices. Chaque référence est contrôlée ; une seule erreur arrête la construction.
RECUEILS = {"bukhari": "Sahih al-Bukhari", "muslim": "Sahih Muslim", "abudawud": "Sunan Abu Dawud", "tirmidhi": "Jami' at-Tirmidhi", "nasai": "Sunan an-Nasa'i", "ibnmajah": "Sunan Ibn Majah"}
recueil = {k: json.load(open(p(f"fra/ara-{k}.json"), encoding="utf-8"))["hadiths"] for k in RECUEILS if os.path.exists(p(f"fra/ara-{k}.json"))}
DEGRES = {"sahih": ("Authentique", "صحيح"), "hasan": ("Bon", "حسن")}
SAVANTS = {"Al-Albani": ("al-Albani", "الألباني"), "Zubair Ali Zai": ("Zubair Ali Zai", "زبير علي زئي"), "Shuaib Al Arnaut": ("Shu'ayb al-Arna'ut", "شعيب الأرناؤوط")}
def propre(t):
    t = re.sub("[\u200e\u200f]", "", t).replace('"', " ").replace("{", "﴿").replace("}", "﴾")
    t = re.sub(r"﴿\s+", "﴿", re.sub(r"\s+﴾", "﴾", " ".join(t.split())))
    return re.sub(r"\s+([.،؛:؟!])", r"\1", t).strip(" .،-")
def suite(mots, cherche, depuis=0):
    for i in range(depuis, len(mots) - len(cherche) + 1):
        if mots[i:i + len(cherche)] == cherche: return i
    return -1
def extrait(col, num, deb, fin):
    """Découpe l'extrait dans le recueil, entre les premiers et les derniers mots, sans réécrire le texte."""
    d, f = norm_ar(deb).split(), norm_ar(fin).split()
    for h in recueil[col]:
        if int(float(h.get("arabicnumber") or 0)) != num: continue
        brut = propre(h["text"]).split(); idx = [(k, m) for k, w in enumerate(brut) for m in norm_ar(w).split()]; mots = [m for _, m in idx]
        i = suite(mots, d); j = suite(mots, f, i) if i >= 0 else -1
        if j >= 0: return propre(" ".join(brut[idx[i][0]:idx[j + len(f) - 1][0] + 1])), h.get("grades") or []
    return None, []
cites = {}; manque = []
for l in open(f"{ICI}/editorial/guide/citations.txt", encoding="utf-8"):
    if l[0] == "#" or not l.strip(): continue
    cle, deb, fin, sens = l.rstrip("\n").split("|"); col, num = cle.split(":"); num = int(re.sub("[a-z]", "", num)); stop(cle not in cites, "citation en double " + cle)
    ar, notes = extrait(col, num, deb, fin)
    if not ar: manque.append(cle); continue
    if col in ("bukhari", "muslim"): gf, ga = "Authentique", "صحيح"
    else:
        avis = {g["name"]: "sahih" if "sahih" in g["grade"].lower() else "hasan" if "hasan" in g["grade"].lower() and "da" not in g["grade"].lower().split("hasan")[0] else "" for g in notes}
        bons = [n for n in avis if avis[n]]; stop(len(bons) * 2 > len(avis), f"degré insuffisant {cle} {notes}")
        n = next((n for n in SAVANTS if avis.get(n)), None); stop(n, f"degré sans auteur connu {cle} {notes}")
        gf, ga = DEGRES[avis[n]][0] + " selon " + SAVANTS[n][0], DEGRES[avis[n]][1] + "، " + SAVANTS[n][1]
    cites[cle] = (cle, col, num, ar, sens, gf, ga); print(f"\nCIT {cle} [{gf}]\n  {ar}\n  {sens}", file=controle)
stop(not manque, "extraits introuvables : " + " ".join(manque))
gm, gs, gb, ge, gq, gf_ = [], [], [], [], [], []; servies = set(); dids = {d[0]: d for d in dh}
GENRE = {"x": "text", "a": "action", "c": "condition", "e": "error", "n": "note"}
for fic in sorted(f for f in os.listdir(f"{ICI}/editorial/guide") if re.match(r"\d_", f)):
    mod = None; etape = None
    for no, l in enumerate(open(f"{ICI}/editorial/guide/{fic}", encoding="utf-8"), 1):
        l = l.rstrip("\n"); ou = f"{fic}:{no}"
        if not l.strip(): continue
        if l.startswith("@@"):
            c = l[2:].split("|"); stop(len(c) == 6, ou); mod = c[0]; gm.append([mod, len(gm) + 1, *c[1:], "", ""]); print(f"\n######## {c[2]}", file=controle); continue
        if l.startswith("@"):
            c = l[1:].split("|"); stop(len(c) == 4 and all(c) and c[0].startswith(mod + "_"), ou); etape = c[0]; pos = nec = 0
            gs.append((etape, mod, sum(1 for s in gs if s[1] == mod) + 1, *c[1:])); gf_.append([etape, [c[2], gm[-1][4]], [c[1], gm[-1][3]]]); print(f"\n== {etape} {c[1]}", file=controle); continue
        stop(re.match(r"[oxacendvhsfq]: ", l), ou); k, v = l[0], l[3:].strip()
        if k == "o":
            c = v.split("|"); stop(5 <= len(c) <= 10, ou); gm[-1][7:9] = [c[0], "\n".join(c[1:])]; continue
        def bloc(genre, texte="", a=0, b=0, ref=""):
            global pos
            gb.append((etape, pos, genre, texte, a, b, ref)); pos += 1
        if k in GENRE: bloc(GENRE[k], v); gf_[-1][2].append(v)
        elif k == "d":
            for x in v.split(";"): stop(int(x) in dids, f"{ou} invocation {x}"); bloc("dhikr", a=int(x)); gf_[-1][1].append(dids[int(x)][4]); print("  D", x, dids[int(x)][4][:160], "|", dids[int(x)][6][:200], file=controle)
        elif k == "v":
            for x in v.split(";"):
                m = re.fullmatch(r"(\d+):(\d+)(?:-(\d+))?", x); stop(m, ou); s_, a_, b_ = int(m[1]), int(m[2]), int(m[3] or m[2]); stop((s_, a_) in gid and (s_, b_) in gid and a_ <= b_ <= a_ + 12, f"{ou} verset {x}")
                a_, b_ = gid[(s_, a_)], gid[(s_, b_)]; bloc("ayah", a=a_, b=b_); print("  V", x, passage(a_, b_, lambda k: trad["rashid"][k][0])[:500], file=controle)
        elif k == "h":
            for x in v.split(";"): stop(int(x) in hid, f"{ou} hadith {x}"); bloc("hadith", a=int(x)); print("  H", x, hid[int(x)][2][:400], "|", hid[int(x)][4], "|", hid[int(x)][6], file=controle)
        elif k == "s":
            for x in v.split(";"): stop(x in cites, f"{ou} citation {x}"); bloc("citation", ref=x); servies.add(x); gf_[-1][1].append(cites[x][3]); gf_[-1][2].append(cites[x][4]); print("  S", x, cites[x][4][:300], file=controle)
        elif k == "f": c = v.split("|"); stop(len(c) == 6 and all(c), ou); ge.append((etape, nec, *c)); nec += 1; gf_[-1][2].append(c[0])
        elif k == "q": c = v.split("|"); stop(len(c) == 5 and all(c) and len(set(c[1:4])) == 3, ou); gq.append((len(gq) + 1, mod, etape, *c))
stop(len({s[0] for s in gs}) == len(gs), "étape en double"); nq = Counter(q[1] for q in gq); avec = {b[0] for b in gb if b[2] in ("ayah", "hadith", "citation", "dhikr")}
for m in gm: stop(m[8] and nq[m[0]] >= 10, "module incomplet " + m[0])
sans = [s[0] for s in gs if s[0] not in avec and s[0] not in {e[0] for e in ge}]; note("Guide, étapes sans référence scripturaire ni page de fiqh :", sans or "aucune")
note("Guide, citations préparées mais non utilisées :", sorted(set(cites) - servies) or "aucune")
dess = {s[5] for s in gs}; note("Guide :", len(gm), "modules,", len(gs), "étapes,", len(gb), "blocs,", len(ge), "comparaisons d'écoles,", len(gq), "questions,", len(servies), "citations,", len(dess), "illustrations")
ins("guide_module", gm); ins("guide_step", gs); ins("guide_block", gb); ins("guide_school", ge); ins("guide_quiz", gq); ins("citation", [cites[c] for c in sorted(servies)])
ins("guide_fts", ((i, e, norm_ar(" ".join(a)), norm_fr(" ".join(f))) for i, (e, a, f) in enumerate(gf_, 1)))

# 10. Sources
L = "Republication autorisée sans modification, avec mention de l'éditeur, de la source et de la version"
S = [("tanzil", "quran", "Texte coranique, graphie uthmanienne, lecture Hafs", "النص القرآني بالرسم العثماني، رواية حفص", "Tanzil Project", "1.1", "https://tanzil.net", "Creative Commons Attribution 3.0, copie à l'identique uniquement", 1, qsha),
 ("kfgqpc", "quran", "Édition de contrôle du texte coranique", "نسخة المقارنة للنص القرآني", "Complexe du Roi Fahd pour l'impression du Saint Coran", "Hafs 20", "https://quranenc.com", "Utilisée pour la comparaison, non affichée", 1, sha("h20/Quran_text.csv")),
 ("translit", "phonetic", "Translittération du Coran", "الكتابة الصوتية للقرآن", "Tanzil Project", "en.transliteration", "https://tanzil.net/trans/", "Usage non commercial indiqué par Tanzil pour ses traductions", 1, sha("translit.txt")),
 ("rashid", "translation", "Traduction française de Rachid Maach", "الترجمة الفرنسية، رشيد معاش", "Rachid Maach, QuranEnc.com", "1.0.6", "https://quranenc.com/fr/browse/french_rashid", L, 1, sha("rashid.csv")),
 ("montada", "translation", "Traduction française du Noor International Center", "الترجمة الفرنسية، مركز نور إنترناشيونال", "Dr Nabil Rudwan, QuranEnc.com", "1.0.0", "https://quranenc.com/fr/browse/french_montada", L, 1, sha("montada.csv")),
 ("mokhtasar", "tafsir_fr", "Al-Mukhtasar, résumé de l'exégèse du Coran", "المختصر في تفسير القرآن الكريم، بالفرنسية", "Centre Tafsir des études coraniques, QuranEnc.com", "1.0.0", "https://quranenc.com/fr/browse/french_mokhtasar", L, 1, sha_dossier("qe", [f"{i}.json" for i in range(1, 115)])),
 ("saadi", "tafsir_ar", "Tafsir As-Sa'di", "تفسير السعدي، تيسير الكريم الرحمن", "'Abd Ar-Rahman As-Sa'di (m. 1376 H)", "tafsir_api 1.4.1", "https://github.com/spa5k/tafsir_api", "Ouvrage classique, numérisation diffusée sous licence MIT", 1, sha_dossier("taf/ar-tafseer-al-saddi", [f"{i}.json" for i in range(1, 115)])),
 ("ibn_kathir", "tafsir_ar", "Tafsir Ibn Kathir", "تفسير ابن كثير", "Ibn Kathir (m. 774 H)", "tafsir_api 1.4.1", "https://github.com/spa5k/tafsir_api", "Ouvrage classique, numérisation diffusée sous licence MIT", 0, sha_dossier("taf/ar-tafsir-ibn-kathir", [f"{i}.json" for i in range(1, 115)])),
 ("tabari", "tafsir_ar", "Tafsir At-Tabari", "تفسير الطبري، جامع البيان", "At-Tabari (m. 310 H)", "tafsir_api 1.4.1", "https://github.com/spa5k/tafsir_api", "Ouvrage classique, numérisation diffusée sous licence MIT", 0, sha_dossier("taf/ar-tafsir-al-tabari", [f"{i}.json" for i in range(1, 115)])),
 ("qurtubi", "tafsir_ar", "Tafsir Al-Qurtubi", "تفسير القرطبي، الجامع لأحكام القرآن", "Al-Qurtubi (m. 671 H)", "tafsir_api 1.4.1", "https://github.com/spa5k/tafsir_api", "Ouvrage classique, numérisation diffusée sous licence MIT", 0, sha_dossier("taf/ar-tafseer-al-qurtubi", [f"{i}.json" for i in range(1, 115)])),
 ("wahidi", "asbab", "Circonstances de la révélation, Al-Wahidi", "أسباب النزول للواحدي", "Al-Wahidi (m. 468 H)", "tafsir_api 1.4.1", "https://github.com/spa5k/tafsir_api", "Ouvrage classique, numérisation diffusée sous licence MIT", 1, sha_dossier("taf/ar-asbab-al-nuzul-al-wahidi", [f"{i}.json" for i in range(1, 115)])),
 ("gharib", "words", "Al-Muyassar, sens des mots du Coran", "الميسر في غريب القرآن الكريم", "Complexe du Roi Fahd pour l'impression du Saint Coran", "tafsir_api 1.4.1", "https://github.com/spa5k/tafsir_api", "Numérisation diffusée sous licence MIT", 1, sha_dossier("taf/al-muyassar-fi-al-gharib", [f"{i}.json" for i in range(1, 115)])),
 ("hisn", "dhikr", "La Citadelle du Musulman (Hisn al-Muslim)", "حصن المسلم من أذكار الكتاب والسنة", "Sa'îd ibn 'Alî Al-Qahtânî ; édition française IslamHouse, texte arabe hisnmuslim.com", "IslamHouse 2846930", "https://islamhouse.com/fr/books/2846930", "Diffusion gratuite par IslamHouse", 1, sha("cit/risala_fr_hisnul_muslim.pdf")),
 ("hadeethenc", "hadith", "Encyclopédie des hadiths prophétiques traduits", "موسوعة الأحاديث النبوية", "HadeethEnc.com", "API 1", "https://hadeethenc.com/fr", L, 1, sha_dossier("he", sorted(f for f in os.listdir(p("he")) if re.match(r"\d+\.json$", f)))),
 ("hadith_api", "hadith", "Six recueils de hadiths, texte arabe vocalisé et degrés", "الكتب الستة، النص العربي المشكول والدرجات", "Projet hadith-api, d'après les éditions numérisées des recueils", "1", "https://github.com/fawazahmed0/hadith-api", "Domaine public (Unlicense)", 1, sha_dossier("fra", [f"ara-{k}.json" for k in RECUEILS if k in recueil])),
 ("jaziri", "fiqh", "Le fiqh selon les quatre écoles", "الفقه على المذاهب الأربعة", "'Abd ar-Rahman al-Jazîrî (m. 1360 H), volume 1", "Dar al-Kutub al-'Ilmiyya, 2e édition, 1424 H", "https://shamela.ws/book/9849", "Ouvrage consulté et résumé en français, texte non reproduit", 1, ""),
 ("iifa", "fiqh", "Résolutions 21 et 28 sur la monnaie et les actions", "القراران ٢١ و٢٨ بشأن النقود والأسهم", "Académie internationale du fiqh islamique", "1986 et 1988", "https://iifa-aifi.org", "Décisions citées", 1, ""),
 ("everyayah", "audio", "Récitations verset par verset", "التلاوات آية آية", "EveryAyah.com", "", "https://everyayah.com", "Écoute et téléchargement à la demande, conditions à confirmer avant publication commerciale", 0, ""),
 ("geonames", "geo", "Villes et coordonnées", "المدن والإحداثيات", "GeoNames", "cities15000", "https://www.geonames.org", "Creative Commons Attribution 4.0", 1, sha("cities.zip")),
 ("editorial", "editorial", "Textes pédagogiques de l'application", "النصوص التعليمية للتطبيق", "Rédaction AL-QURAN", "1", "", "Textes explicatifs, à relire par une personne qualifiée. Ils ne sont ni Coran, ni hadith, ni tafsir", 1, "")]
ins("source", (s + (i,) for i, s in enumerate(S)))

db.commit()
for t in ("ayah_fts", "dhikr_fts", "hadith_fts", "topic_fts", "guide_fts"): db.execute(f"INSERT INTO {t}({t}) VALUES('optimize')")
db.commit(); db.execute("VACUUM"); stop(db.execute("PRAGMA integrity_check").fetchone()[0] == "ok", "intégrité SQLite"); db.close()
z = os.path.getsize(OUT) / 1e6; note(f"content.db : {z:.1f} Mo")
kt = os.path.join(ICI, "../android/core/domain/src/main/kotlin/com/alquran/domain/Text.kt"); s = open(kt, encoding="utf-8").read()
s = re.sub(r'QURAN_SHA256 = "[^"]*"', f'QURAN_SHA256 = "{qsha}"', s); open(kt, "w", encoding="utf-8").write(s)
open(os.path.join(os.path.dirname(os.path.abspath(OUT)), "rapport.txt"), "w").write("\n".join(rapport + ["", "Invocations écartées : " + str(rejets), "Hadiths écartés : " + str(refus)]) + "\n")
