#!/usr/bin/env python3
"""Convertit les sources éditoriales (*.txt) en JSON et refuse tout contenu incomplet ou incohérent."""
import json, pathlib, re, sys
R = pathlib.Path(__file__).parent
OUT = R.parent / "android/app/src/main/assets/content"
OUT2 = R.parent / "backend/src/main/resources/content"
err = []
cells = lambda s: [c.strip() for c in s.split("|")]
rows = lambda f: [cells(l) for l in (R / f).read_text().splitlines() if l.strip() and not l.startswith("#")]

def blocks(f):
    cur = None
    for l in (R / f).read_text().splitlines():
        if l.startswith("#"): continue
        if l.startswith("=== "):
            if cur: yield cur
            cur = (cells(l[4:]), [])
        elif cur and l.strip(): cur[1].append(l)
    yield cur

def choice(kind, xid, c, skill, audio=None, passage=None):
    q, opts, why = c[0], c[1:-1], c[-1]
    good = [o[1:].strip() for o in opts if o.startswith("*")]
    if len(good) != 1 or len(opts) < 3: err.append(f"{xid}: choix invalide {c}")
    # Position déterministe et répartie de la bonne réponse, pour ne pas l'afficher toujours en tête.
    o = [x.lstrip("*").strip() for x in opts]
    if len(set(o)) != len(o): err.append(f"{xid}: options en double")
    k = sum(map(ord, xid)) % len(o); o = o[k:] + o[:k]
    return dict(id=xid, kind=kind, skill=skill, prompt=q, options=o, answers=good, explanation=why, audio=audio, passage=passage)

def exercise(xid, tag, body):
    c = cells(body)
    if tag == "mcq": return choice("MCQ", xid, c, "GRAMMAR" if "___" in c[0] else "VOCABULARY")
    if tag == "listen": return choice("LISTEN", xid, c[1:], "LISTENING", audio=c[0])
    if tag in ("gap", "fix", "tr"):
        if len(c) != 3: err.append(f"{xid}: {tag} attend 3 champs {c}"); c = (c + ["", "", ""])[:3]
        a = [x.strip() for x in c[1].split(" / ")]
        if tag == "gap" and "___" not in c[0]: err.append(f"{xid}: trou absent")
        if tag == "fix" and c[0] in a: err.append(f"{xid}: phrase déjà correcte")
        return dict(id=xid, kind={"gap": "GAP", "fix": "FIX", "tr": "TRANSLATE"}[tag], skill="GRAMMAR", prompt=c[0], options=[], answers=a, explanation=c[2], audio=None, passage=None)
    if tag == "order": return dict(id=xid, kind="ORDER", skill="GRAMMAR", prompt="", options=[], answers=[c[0]], explanation=c[1], audio=None, passage=None)
    if tag == "speak": return dict(id=xid, kind="SPEAK", skill="SPEAKING", prompt=body.strip(), options=[], answers=[body.strip()], explanation="", audio=body.strip(), passage=None)
    err.append(f"{xid}: type inconnu {tag}")

lessons = []
expected = dict(a1=15, a2=15, b1=15, b2=15, c1=15, c2=12)
for lv, n in expected.items():
    count = 0
    for (lid, title, fr), lines in blocks(f"course_{lv}.txt"):
        count += 1
        d = dict(id=lid, level=lv.upper(), order=count, title=title, titleFr=fr, goal="", explanationFr="", explanationEn="", pronunciation="", examples=[], words=[], exercises=[])
        for l in lines:
            tag, body = l.split(":", 1); body = body.strip()
            if tag == "goal": d["goal"] = body
            elif tag == "fr": d["explanationFr"] = body
            elif tag == "en": d["explanationEn"] = body
            elif tag == "say": d["pronunciation"] = body
            elif tag == "eg": e = cells(body); d["examples"].append(dict(en=e[0], fr=e[1]))
            elif tag == "w": w = cells(body); d["words"].append(dict(word=w[0], ipa=w[1], fr=w[2]))
            else: d["exercises"].append(exercise(f"{lid}-{len(d['exercises'])+1}", tag, body))
        for k in ("goal", "explanationFr", "explanationEn", "pronunciation"):
            if not d[k]: err.append(f"{lid}: {k} vide")
        if len(d["examples"]) < 3 or len(d["words"]) < 4 or len(d["exercises"]) < 6: err.append(f"{lid}: leçon trop courte")
        lessons.append(d)
    if count != n: err.append(f"{lv}: {count} modules au lieu de {n}")

vocab, seen = [], set()
for r in rows("vocabulary.txt"):
    if len(r) != 12: err.append(f"vocabulaire {r[:2]}"); continue
    sp = lambda s: [x.strip() for x in s.split(";") if x.strip()]
    vid = re.sub(r"[^a-z]+", "-", r[1].lower()).strip("-")
    if vid in seen: err.append(f"mot en double {vid}")
    seen.add(vid)
    vocab.append(dict(id=vid, domain=r[0], word=r[1].replace(" (verb)", ""), ipa=r[2], fr=r[3], level=r[4], definition=r[5], synonyms=sp(r[6]), antonyms=sp(r[7]), example=r[8], exampleFr=r[9], collocations=sp(r[10]), register=r[11]))
for l in lessons:
    for w in l["words"]:
        vid = re.sub(r"[^a-z]+", "-", w["word"].lower()).strip("-")
        if vid in seen: continue
        seen.add(vid)
        ex = next((e for e in l["examples"] if re.search(rf"\b{re.escape(w['word'])}", e["en"], re.I)), dict(en="", fr=""))
        vocab.append(dict(id=vid, domain="Leçons", word=w["word"], ipa=w["ipa"], fr=w["fr"], level=l["level"], definition="", synonyms=[], antonyms=[], example=ex["en"], exampleFr=ex["fr"], collocations=[], register=""))

SK = dict(grammar="GRAMMAR", vocabulary="VOCABULARY", reading="READING", listening="LISTENING", construction="CONSTRUCTION")
placement = []
for i, r in enumerate(rows("placement.txt")):
    audio = r[2] if r[1] == "listening" else None
    x = choice("LISTEN" if audio else "MCQ", f"p-{r[0].lower()}-{r[1][:3]}-{i%2+1}", r[3:], SK[r[1]], audio, None if audio else (r[2] or None))
    placement.append(dict(level=r[0], exercise=x))

listening = []
for (lid, ctx, lv, acc, title), lines in blocks("listening.txt"):
    turns, ex = [], []
    for l in lines:
        tag, body = l.split(":", 1)
        if len(tag) == 1: turns.append(dict(speaker=tag, text=body.strip())); continue
        xid = f"{lid}-{len(ex)+1}"
        if tag == "missing": e = exercise(xid, "gap", body); e["skill"] = "LISTENING"
        else: e = choice("MCQ", xid, cells(body), "LISTENING")
        ex.append(e)
    whole = " ".join(t["text"] for t in turns)
    for e in ex:
        if e["kind"] == "GAP" and e["prompt"].replace("___", e["answers"][0]).replace(" ,", ",").replace(" .", ".").rstrip(".") not in whole: err.append(f"{e['id']}: phrase absente du dialogue")
    listening.append(dict(id=lid, context=ctx, level=lv, accent=acc, title=title, turns=turns, exercises=ex))

reading = []
for (rid, kind, lv, title), lines in blocks("reading.txt"):
    d = dict(id=rid, kind=kind, level=lv, title=title, text=lines[0], glossary=[], exercises=[], summaryPrompt="", summaryModel="")
    for l in lines[1:]:
        tag, body = l.split(":", 1)
        if tag == "gloss":
            for g in body.split(";"):
                a, b = g.split("="); d["glossary"].append(dict(word=a.strip(), ipa="", fr=b.strip()))
                if a.strip().lower() not in d["text"].lower(): err.append(f"{rid}: '{a.strip()}' absent du texte")
        elif tag == "q": d["exercises"].append(choice("MCQ", f"{rid}-{len(d['exercises'])+1}", cells(body), "READING"))
        elif tag == "summary": d["summaryPrompt"], d["summaryModel"] = cells(body)
    reading.append(d)

grammar = [dict(zip(("title", "level", "use", "form", "example", "pitfall"), r)) for r in rows("grammar.txt")]
scenarios = [dict(zip(("id", "category", "title", "level", "role", "personality", "goal", "opening"), r), expressions=[x.strip() for x in r[8].split(";")]) for r in rows("scenarios.txt")]
interviews = [dict(zip(("type", "question", "looksFor", "advice"), r)) for r in rows("interviews.txt")]
templates = [dict(title=h[0], titleFr=h[1], body="\n".join(b)) for h, b in blocks("templates.txt")]

allx = [e for l in lessons for e in l["exercises"]] + [p["exercise"] for p in placement] + [e for x in listening + reading for e in x["exercises"]]
ids = [e["id"] for e in allx if e]
if len(ids) != len(set(ids)): err.append("identifiants d'exercices en double")
src = "".join(p.read_text() for p in R.glob("*.txt"))
if re.search("[\u2013\u2014]", src): err.append("tiret long interdit par la charte éditoriale")
if err: print("\n".join(err)); sys.exit(1)
data = dict(lessons=lessons, vocabulary=vocab, placement=placement, listening=listening, reading=reading, grammar=grammar, scenarios=scenarios, interviews=interviews, templates=templates)
for o in (OUT, OUT2):
    o.mkdir(parents=True, exist_ok=True)
    for k, v in data.items(): (o / f"{k}.json").write_text(json.dumps(v, ensure_ascii=False, separators=(",", ":")))
print({k: len(v) for k, v in data.items()}, "exercices:", len(allx))
