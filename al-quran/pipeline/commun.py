import json, re, unicodedata
MARQUES = re.compile("[\u0610-\u061a\u064b-\u065f\u0670\u06d6-\u06ed\u0640]")
def norm_ar(s):
    """Forme de recherche : sans signes, alifs et hamzas unifiés. Ne sert jamais à l'affichage."""
    s = MARQUES.sub("", s); s = re.sub("[أإآٱ]", "ا", s)
    s = s.replace("ى", "ي").replace("ة", "ه").replace("ؤ", "و").replace("ئ", "ي")
    return " ".join(re.sub("[^\u0621-\u064a ]", " ", s).split())
def norm_fr(s):
    s = s.replace("œ", "oe").replace("Œ", "oe").replace("æ", "ae").replace("’", "'")
    s = "".join(c for c in unicodedata.normalize("NFD", s) if not unicodedata.combining(c)).lower()
    return " ".join(re.sub("[^0-9a-zʿ]+", " ", s).split())
def jl(f):
    t = open(f, encoding="utf-8-sig").read()
    try: return json.loads(t, strict=False)
    except ValueError: return json.loads(re.sub(r",\s*([\]}])", r"\1", t), strict=False)
