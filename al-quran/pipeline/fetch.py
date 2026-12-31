"""Télécharge les sources publiées. Rien n'est écrit à la main : chaque fichier vient de son éditeur.
Usage : python3 fetch.py DOSSIER   (environ 300 Mo avec les tafsirs classiques)"""
import json, os, re, subprocess, sys, time
from concurrent.futures import ThreadPoolExecutor

TAFSIR = "https://raw.githubusercontent.com/spa5k/tafsir_api/v1.4.1/tafsir"
UNIQUE = {
    "chapters_fr.json": "https://api.quran.com/api/v4/chapters?language=fr",
    "tanzil-uthmani.txt": "https://tanzil.net/pub/download/index.php?quranType=uthmani&outType=txt-2&agree=true&marks=true&sajdah=true&tatweel=true",
    "tanzil-simple.txt": "https://tanzil.net/pub/download/index.php?quranType=simple-clean&outType=txt-2&agree=true",
    "quran-data.xml": "https://tanzil.net/res/text/metadata/quran-data.xml",
    "translit.txt": "https://tanzil.net/trans/en.transliteration",
    "rashid.csv": "https://quranenc.com/downloads/csv/french_rashid_v1.0.6-csv.1.csv",
    "montada.csv": "https://quranenc.com/downloads/csv/french_montada_v1.0.0-csv.1.csv",
    "hafs20.zip": "https://quranenc.com/downloads/assets/Hafs_20.zip",
    "cities.zip": "https://download.geonames.org/export/dump/cities15000.zip",
    "countryInfo.txt": "https://download.geonames.org/export/dump/countryInfo.txt",
    "hisn_ar.json": "https://www.hisnmuslim.com/api/ar/husn_ar.json",
    "he_cat.json": "https://hadeethenc.com/api/v1/categories/list/?language=fr",
    "cit/risala_fr_hisnul_muslim.pdf": "https://d1.islamhouse.com/data/fr/ih_books/single/risala_fr_hisnul_muslim.pdf",
}
EDITIONS = ["ar-tafseer-al-saddi", "ar-asbab-al-nuzul-al-wahidi", "al-muyassar-fi-al-gharib",
            "ar-tafsir-ibn-kathir", "ar-tafsir-al-tabari", "ar-tafseer-al-qurtubi"]

RECUEILS = ["bukhari", "muslim", "abudawud", "tirmidhi", "nasai", "ibnmajah"]

def get(url, path):
    if os.path.exists(path) and os.path.getsize(path) > 2: return
    os.makedirs(os.path.dirname(path) or ".", exist_ok=True)
    for k in range(5):
        if subprocess.run(["curl", "-sfL", "-m", "120", "-o", path + ".part", url]).returncode == 0:
            os.rename(path + ".part", path); return
        time.sleep(1.5 * (k + 1))
    raise SystemExit("Echec : " + url)

def tous(jobs, n=8):
    with ThreadPoolExecutor(n) as x: list(x.map(lambda a: get(*a), jobs))

def main(d):
    os.makedirs(d, exist_ok=True); os.chdir(d)
    tous([(u, p) for p, u in UNIQUE.items()], 6)
    subprocess.run(["unzip", "-oq", "hafs20.zip", "-d", "h20"], check=True)
    subprocess.run(["pdftohtml", "-xml", "-i", "-q", "cit/risala_fr_hisnul_muslim.pdf", "cit/r"], check=True, stdout=subprocess.DEVNULL)
    tous([(f"https://quranenc.com/api/v1/translation/sura/french_mokhtasar/{i}", f"qe/{i}.json") for i in range(1, 115)])
    tous([(f"{TAFSIR}/{e}/{i}.json", f"taf/{e}/{i}.json") for e in EDITIONS for i in range(1, 115)])
    tous([(f"https://cdn.jsdelivr.net/gh/fawazahmed0/hadith-api@1/editions/ara-{k}.json", f"fra/ara-{k}.json") for k in RECUEILS])
    ids = [c["ID"] for c in json.loads(open("hisn_ar.json", encoding="utf-8-sig").read())["العربية"]]
    tous([(f"https://www.hisnmuslim.com/api/ar/{i}.json", f"hisn/ar_{i}.json") for i in ids], 5)
    hs = set()
    for c in range(1, 8):
        p = 1
        while True:
            f = f"he/list_{c}_{p}.json"
            get(f"https://hadeethenc.com/api/v1/hadeeths/list/?language=fr&category_id={c}&page={p}&per_page=500", f)
            j = json.load(open(f)); hs |= {x["id"] for x in j["data"]}
            if p >= int(j["meta"]["last_page"]): break
            p += 1
    tous([(f"https://hadeethenc.com/api/v1/hadeeths/one/?language=fr&id={i}", f"he/{i}.json") for i in sorted(hs)])

if __name__ == "__main__": main(sys.argv[1])
