"""Mouvements. Chaque exercice donne ses positions clés ; les mains et les pieds suivent des trajectoires réalistes, les articulations en découlent."""
import numpy as np, math
from corps import norm, rot
from materiel import *
from scene import matiere
v3 = lambda *a: np.array(a, float)
def deux(pos=None, axe=(-1, 0, 0), coude=(.4, 1, -.2), **k):
    """Deux mains symétriques, décrites pour la gauche."""
    o = {}
    for s, g in (("L", 1), ("R", -1)):
        m = v3(g, 1, 1); d = dict(axe=v3(*axe) * m, coude=v3(*coude) * m)
        if pos is not None: d["pos"] = v3(*pos) * m
        for a, b in k.items(): d[a] = v3(*b) * m if isinstance(b, tuple) else b
        o[s] = d
    return o
def pieds(x=.13, y=0, z=.074, **k):
    o = {}
    for s, g in (("L", 1), ("R", -1)): o[s] = dict(pos=v3(g * x, y, z), **{a: v3(*b) * v3(g, 1, 1) if isinstance(b, tuple) else b for a, b in k.items()})
    return o
def un(pos=None, **k): d = {a: v3(*b) if isinstance(b, tuple) else b for a, b in k.items()}; d.update(dict(pos=v3(*pos)) if pos else {}); return d
def mel(a, b, t):
    if isinstance(a, dict): return {k: mel(a[k], b.get(k, a[k]), t) if k in a else b[k] for k in {**b, **a}}
    if isinstance(a, (bool, str)) or a is None: return a
    return a * (1 - t) + b * t
def resoudre(p):
    for grp in ("mains", "pieds"):
        for m in p[grp].values():
            if "pivot" in m:
                a = math.radians(m["ang"]); u, v = norm(m["u"]), norm(m["v"]); d = math.cos(a) * u + math.sin(a) * v; m["pos"] = m["pivot"] + m["r"] * d + m.get("dec", 0)
                if m.get("axe_plan"): m["axe"] = m["axe_plan"] * (math.cos(a) * v - math.sin(a) * u)
    return p
def allonge(h, angle=0, y=0, ep=.112):
    """Corps adossé à un plan incliné de angle degrés. Renvoie le bassin et un repérage (le long du dos, vers l'avant)."""
    a = math.radians(angle); d = v3(0, math.cos(a), math.sin(a)); n = v3(0, -math.sin(a), math.cos(a)); H = v3(0, y, h) + .07 * d + ep * n; return H, lambda s, f, x=0: tuple(H + s * d + f * n + v3(x, 0, 0))
def planche(ze, yc=1.30, zc=.17):
    a = math.asin((ze - zc) / 1.352); return dict(bassin=v3(0, yc - .889 * math.cos(a), zc + .889 * math.sin(a)), incline=90 - math.degrees(a))
def avant_pied(x, y, z, t, ouvre=6, **k): R = rot((1, 0, 0), t) @ v3(0, .146, .046); return dict(pos=v3(x, y, z) + R, talon=t, ouvre=ouvre, orteils=max(0, t), **k)
def sur_avant(x, y, z, t, **k): return {"L": avant_pied(x, y, z, t, **k), "R": avant_pied(-x, y, z, t, **k)}
DEBOUT = dict(bassin=v3(0, 0, .960), pieds=pieds(.13, ouvre=10))
AVANT, BAS, HAUT, ARR, COTE = (0, -1, 0), (0, 0, -1), (0, 0, 1), (0, 1, 0), (1, 0, 0)
PRO, SUP, NEU = (-1, 0, 0), (1, 0, 0), (0, -1, 0)
TETE = deux((.115, .0, 1.665), (0, 1, 0), (1, .1, .15), doigts=(0, .2, 1), plat=True, tronc=True, ferme=.25)
POITRINE = {"L": un((-.09, -.175, 1.35), axe=(0, 0, 1), coude=(.6, -.3, -1), doigts=(-1, 0, .25), plat=True, tronc=True, ferme=.1), "R": un((.09, -.165, 1.31), axe=(0, 0, 1), coude=(-.6, -.3, -1), doigts=(1, 0, .25), plat=True, tronc=True, ferme=.1)}

# Accessoires tenus en main
def tenir_barre(f=barre, **k):
    def m(sc): b = f(sc, **k); return lambda i, t, p: b.mettre((i["priseL"] + i["priseR"]) / 2, i["priseL"] - i["priseR"])
    return m
def tenir_halteres(cotes="LR", **k):
    def m(sc): h = {c: haltere(sc, **k) for c in cotes}; return lambda i, t, p: [o.mettre(i["prise" + c], i["axe" + c]) for c, o in h.items()]
    return m
def fixe(f, *a, **k):
    def m(sc): f(sc, *a, **k); return lambda i, t, p: None
    return m
def ens(*l):
    def m(sc): u = [f(sc) for f in l]; return lambda i, t, p: [x(i, t, p) for x in u if callable(x)]
    return m
def poignee_cable(haut, col=None, sorte="barre", l=.24):
    """Poulie, câble et poignée. haut : sortie du câble."""
    def m(sc):
        if col: poulie(sc, col)
        g = galet(sc); g.mettre(haut); bras = Piece(sc)
        if col: bras.tube((col[0], col[1], haut[2]), haut, .02, CADRE())
        c = cable(sc); c2 = cable(sc, 3, .011) if sorte == "corde" else None; b = Piece(sc)
        if sorte == "barre": b.tube((-l, 0, 0), (l, 0, 0), .0155, ACIER())
        if sorte == "v":
            for s in (1, -1): b.tube((s * .065, 0, -.07), (s * .065, 0, .07), .0155, ACIER()); b.tube((s * .065, 0, 0), (0, -.13, 0), .008, ACIER())
        def maj(i, t, p):
            m_ = (i["priseL"] + i["priseR"]) / 2
            if sorte == "corde":
                n = m_ + norm(np.array(haut) - m_) * .16; c.points([haut, n]); c2.points([i["priseL"] - i["axeL"] * .09 * (1 if i["axeL"][2] > 0 else 1), n, i["priseR"] - i["axeR"] * .09]); return
            if sorte == "v": b.mettre(m_, (1, 0, 0), (0, 1, 0)); c.points([haut, m_ + v3(0, -.13, 0)])
            else: b.mettre(m_, i["priseL"] - i["priseR"]); c.points([haut, m_])
        return maj
    return m
def cables_croises(haut, cols):
    def m(sc):
        for c in cols: poulie(sc, c)
        cs = {}
        for s, h, c in zip("LR", haut, cols): g = galet(sc); g.mettre(h); Piece(sc).tube((c[0], c[1], h[2]), h, .02, CADRE()); k = Piece(sc); k.tube((-.06, 0, 0), (.06, 0, 0), .0155, ACIER()); k.tore((0, 0, 0), .06, .006, NOIR(), (90, 0, 0)); cs[s] = (cable(sc), k, h)
        def maj(i, t, p):
            for s, (c, k, h) in cs.items(): q = i["prise" + s]; d = norm(np.array(h) - q); k.mettre(q, i["axe" + s], d); c.points([h, q + d * .05])
        return maj
    return m

EX = {}
def ex(nom, prim, sec, cles, mat=None, cam=(35, 1.35, (0, 0, .92), 4.9), cycle=False, duree=2.6): EX[nom] = dict(prim=prim, sec=sec, cles=cles, mat=mat or (lambda sc: (lambda i, t, p: None)), cam=cam, cycle=cycle, duree=duree)
def etape(mains, **k): d = dict(DEBOUT); d.update(k); d["mains"] = mains; return d

# ---------------------------------------------------------------- Pectoraux
H0, pt = allonge(.44); pb = pieds(.29, -.40, ouvre=18, genou=(.35, -1, .5)); cb = (0, 0, 1)
L = lambda mains, H=H0, a=-90, **k: dict(bassin=H, incline=a, pieds=pb, mains=mains, **{"dos": -7, "nuque": 5, **k})
CAMB = (52, 1.45, (0, .12, .62), 4.3)
ex("developpe_couche", ["pectoraux"], ["triceps", "deltoides"], [L(deux((.40, .36, .735), PRO, (.7, -.25, -1))), L(deux((.40, .455, 1.125), PRO, (.7, -.25, -1)))], ens(tenir_barre(), fixe(banc, 0, 0, L=.82), fixe(supports, .55, .78, 1.02)), CAMB)
Hi, pi = allonge(.44, 32); pf = lambda b, a, **k: dict(bassin=Hi, incline=-90 + 32, pieds=pb, mains=b, **{"dos": -5, **k})
ex("developpe_incline", ["pectoraux"], ["deltoides", "triceps"], [pf(deux(pi(.385, .185, .40), PRO, (.7, .1, -1)), 0), pf(deux((.40, .36, 1.41), PRO, (.7, .1, -1)), 0)], ens(tenir_barre(), fixe(banc, 32, 0, L=.82)), (52, 1.5, (0, .12, .78), 4.5))
ex("developpe_couche_halteres", ["pectoraux"], ["triceps", "deltoides"], [L(deux((.43, .38, .74), PRO, (.7, -.2, -1))), L(deux((.19, .46, 1.14), PRO, (.8, -.2, -1)))], ens(tenir_halteres(), fixe(banc, 0, 0, L=.82)), CAMB)
ex("ecarte_halteres", ["pectoraux"], ["deltoides"], [L(deux((.69, .43, .70), ARR, (.3, -.1, -1))), L(deux((.10, .46, 1.13), ARR, (1, -.1, -.35)))], ens(tenir_halteres(), fixe(banc, 0, 0, L=.82)), (30, 1.7, (0, .12, .68), 4.5))
ORT = lambda: pieds(.10, 1.30, .17, talon=70, orteils=62)
ex("pompes", ["pectoraux"], ["triceps", "deltoides", "abdominaux"], [dict(**planche(z), pieds=ORT(), mains=deux((.33, 0, 0), PRO, (.75, 1, .1), doigts=AVANT, plat=True), nuque=-18) for z in (.598, .265)], fixe(tapis, (0, .55), 2.1, .8), (62, .95, (0, .55, .33), 4.9))
ex("poulie_vis_a_vis", ["pectoraux"], ["deltoides"], [dict(bassin=v3(0, .06, .945), incline=14, pieds={"L": un((.13, -.22, .074), ouvre=6), "R": un((-.13, .24, .11), talon=22, orteils=22)}, mains=deux(a, x, e), nuque=-6) for a, x, e in (((.74, -.10, 1.40), (0, -.9, .5), (.3, 1, -.4)), ((.055, -.50, 1.03), (0, -.5, 1), (1, .5, .2)))], cables_croises([(1.02, .22, 1.98), (-1.02, .22, 1.98)], [(1.22, .22), (-1.22, .22)]), (14, 1.3, (0, 0, 1.06), 5.7))
def barres_paralleles(sc):
    p = Piece(sc)
    for s in (1, -1):
        p.tube((s * .29, -.38, 1.25), (s * .29, .42, 1.25), .0185, ACIER())
        for y in (-.34, .38): p.boite((s * .29, y, .62), (.05, .05, 1.22), CADRE())
        p.boite((s * .29, 0.02, .025), (.07, 1.0, .05), CADRE())
    p.boite((0, .38, .5), (.58, .05, .05), CADRE()); return p
ex("dips", ["pectoraux", "triceps"], ["deltoides"], [dict(bassin=v3(0, y, z), incline=a, pieds=pieds(.07, y + .33, z - .62, libre=30), mains=deux((.29, -.03, 1.265), NEU, (.25, 1, .1)), nuque=-a * .6) for y, z, a in ((.02, 1.375, 8), (.13, 1.10, 30))], fixe(barres_paralleles), (48, 1.5, (0, .05, 1.12), 5.0))
# ---------------------------------------------------------------- Dos
ex("tractions", ["dorsaux"], ["biceps", "trapezes", "avantbras"], [dict(bassin=v3(0, y, z), incline=a, pieds=pieds(.07, y + .28, z - .74, libre=35), mains=deux((.40, 0, 2.31), PRO, (.9, -.05, -1)), nuque=n) for y, z, a, n in ((.03, 1.265, 0, -12), (.15, 1.655, -12, -14))], fixe(portique), (152, 1.75, (0, .05, 1.42), 5.6))
def assise(sc, z=.44, y=.03, prof=.36): p = Piece(sc); p.boite((0, y, z - .035), (.36, prof, .07), CUIR(), biseau=.028); p.boite((0, y, (z - .07) / 2), (.07, .07, z - .07), CADRE()); p.boite((0, y, .025), (.5, .07, .05), CADRE()); return p
def appui_cuisses(sc): p = Piece(sc); p.tube((-.24, -.30, .70), (.24, -.30, .70), .05, CUIR(), 40); p.boite((0, -.44, .5), (.06, .06, .46), CADRE()); p.boite((0, -.37, .70), (.05, .16, .04), CADRE()); return p
ASSIS = lambda mains, z=.545, **k: dict(bassin=v3(0, 0, z), pieds=pieds(.16, -.42, ouvre=8), mains=mains, **k)
ex("tirage_vertical", ["dorsaux"], ["biceps", "trapezes"], [ASSIS(deux((.42, -.10, 1.60), PRO, (.9, -.05, -1)), incline=-4, nuque=-10), ASSIS(deux((.42, -.215, 1.08), PRO, (.55, .25, -1)), incline=-16, dos=-5, nuque=0)], ens(poignee_cable((0, -.16, 2.02), (0, -.78), l=.56), assise, appui_cuisses), (146, 1.5, (0, -.15, 1.02), 5.2))
def rameur_assis(sc): p = Piece(sc); p.boite((0, .05, .285), (.36, .50, .07), CUIR(), biseau=.028); p.boite((0, -.35, .2), (.07, 1.3, .07), CADRE()); p.boite((0, .2, .10), (.4, .07, .2), CADRE()); p.boite((0, -.83, .33), (.52, .03, .30), FONTE(), (-14, 0, 0)); return p
PR = pieds(.14, -.735, .34, talon=-76, ouvre=3, genou=(.12, -.2, 1))
ex("tirage_horizontal", ["dorsaux"], ["biceps", "trapezes", "lombaires"], [dict(bassin=v3(0, .02, .425), pieds=PR, incline=18, dos=14, nuque=-16, mains=deux((.065, -.70, .74), HAUT, (.3, .5, -1), avance=12)), dict(bassin=v3(0, .02, .425), pieds=PR, incline=-3, dos=-6, mains=deux((.065, -.245, .68), HAUT, (.2, 1, -.25), avance=-10))], ens(poignee_cable((0, -1.05, .62), (0, -1.22), "v"), rameur_assis), (60, 1.15, (0, -.32, .66), 4.9))
PENCHE = dict(bassin=v3(0, .20, .865), incline=58, pieds=pieds(.14, 0, ouvre=8), nuque=-28, dos=-4)
ex("rowing_barre", ["dorsaux"], ["trapezes", "biceps", "lombaires"], [dict(PENCHE, mains=deux((.31, -.21, .545), PRO, (.5, 1, .8))), dict(PENCHE, mains=deux((.31, -.055, .80), PRO, (.5, 1, .8), avance=-10))], tenir_barre(), (64, 1.25, (0, -.03, .72), 4.7))
RH = dict(bassin=v3(0, .10, .885), incline=77, nuque=-25, pieds={"L": un((.12, .565, .515), talon=170, genou=(0, -1, -.6)), "R": un((-.27, .16, .074), ouvre=6)})
ML = un((.16, -.40, .44), axe=PRO, coude=(.4, 1, 0), doigts=AVANT, plat=True)
ex("rowing_haltere", ["dorsaux"], ["biceps", "trapezes"], [dict(RH, mains={"L": ML, "R": un((-.24, -.36, .40), axe=NEU, coude=(-.1, 1, .4), leve=-6)}, torsion=-4), dict(RH, mains={"L": ML, "R": un((-.25, -.07, .80), axe=NEU, coude=(-.15, 1, .5), avance=-8)}, torsion=6)], ens(tenir_halteres("R"), fixe(banc, 0, -.28, L=.95, x=.13, assise=.35)), (-58, 1.3, (0, -.02, .66), 4.4))
ex("souleve_de_terre", ["dorsaux", "lombaires", "fessiers"], ["ischios", "quadriceps", "trapezes", "avantbras"], [etape(deux((.29, -.135, .228), PRO, (.4, 1, .2)), bassin=v3(0, .30, .615), incline=63, dos=-4, nuque=-32, pieds=pieds(.13, 0, ouvre=10)), etape(deux((.29, -.155, .835), PRO, (.4, 1, .2)), dos=-4)], tenir_barre(charge=3), (58, 1.2, (0, 0, .80), 5.2), duree=3.0)
def banc_lombaires(sc):
    p = Piece(sc)
    for s in (1, -1): p.boite((s * .13, .135, .72), (.20, .10, .30), CUIR(), (-45, 0, 0), .03)
    p.boite((0, .42, .42), (.07, .07, 1.05), CADRE(), (45, 0, 0)); p.boite((0, .35, .03), (.07, 1.3, .06), CADRE()); p.boite((0, .18, .36), (.07, .07, .62), CADRE()); p.boite((0, .80, .09), (.5, .34, .03), FONTE(), (45, 0, 0)); p.tube((-.24, .80, .36), (.24, .80, .36), .045, CUIR(), 32); return p
ex("extension_lombaire", ["lombaires"], ["fessiers", "ischios"], [dict(bassin=v3(0, -.01, .83), incline=a, dos=d, nuque=n, pieds=pieds(.10, .645, .215, talon=45), mains=POITRINE) for a, d, n in ((92, 34, 5), (46, -5, -6))], banc_lombaires, (62, 1.2, (0, .15, .74), 4.9))
# ---------------------------------------------------------------- Biceps
def curl(axe, a0, a1, piv=(.225, -.025, 1.168), **k): return [etape(deux(axe=axe, coude=(.1, 1, -.3), pivot=piv, r=.345, u=BAS, v=AVANT, ang=a, **k)) for a in (a0, a1)]
CAMD = (38, 1.35, (0, -.05, .93), 4.9); CAMH = (38, 1.45, (0, -.05, 1.12), 3.9)
ex("curl_barre", ["biceps"], ["avantbras"], curl(SUP, 12, 138), tenir_barre(petite_barre), CAMH)
ex("curl_halteres", ["biceps"], ["avantbras"], curl(SUP, 8, 138, dec=v3(0, 0, 0)), tenir_halteres(), CAMH)
ex("curl_marteau", ["biceps", "avantbras"], [], curl(NEU, 5, 132, axe_plan=True), tenir_halteres(), CAMH)
Hc, pc = allonge(.44, 58); Sc = v3(*pc(.463, .026, .22)); CI = [dict(bassin=Hc, incline=-32, pieds=pieds(.20, -.45, ouvre=10), mains=deux(axe=SUP, coude=(.1, 1, -.5), pivot=tuple(Sc + v3(.02, .015, -.262)), r=.345, u=BAS, v=AVANT, ang=a)) for a in (6, 128)]
ex("curl_incline", ["biceps"], ["avantbras"], CI, ens(tenir_halteres(), fixe(banc, 58, 0, L=.82)), (52, 1.35, (0, .02, .76), 4.4))
def pupitre(sc): p = assise(sc, .44, .06, .32); p.boite((0, -.335, .745), (.52, .06, .40), CUIR(), (-45, 0, 0), .025); p.boite((0, -.33, .36), (.07, .07, .66), CADRE()); p.boite((0, -.15, .03), (.07, .9, .06), CADRE()); p.boite((0, -.5, .03), (.5, .07, .06), CADRE()); return p
PU = lambda a: ASSIS(deux(axe=SUP, coude=(.1, .3, -1), pivot=(.165, -.285, .835), r=.345, u=(0, -.72, -.69), v=(0, -.69, .72), ang=a), incline=20, dos=8, nuque=5)
ex("curl_pupitre", ["biceps"], ["avantbras"], [PU(6), PU(112)], ens(tenir_barre(petite_barre, r=.10, L=1.0), pupitre), (58, 1.3, (0, -.18, .72), 4.2))
ex("curl_poulie", ["biceps"], ["avantbras"], curl(SUP, 20, 138), poignee_cable((0, -.52, .16), (0, -.80)), (48, 1.4, (0, -.25, 1.0), 4.9))
# ---------------------------------------------------------------- Triceps
ex("extension_poulie", ["triceps"], ["avantbras"], [etape(deux(axe=PRO, coude=(.15, 1, -.2), pivot=(.205, -.03, 1.155), r=.345, u=BAS, v=AVANT, ang=a), incline=8, bassin=v3(0, .03, .955)) for a in (112, 14)], poignee_cable((0, -.34, 1.98), (0, -.66)), (50, 1.45, (0, -.15, 1.12), 4.7))
def sous_disque(sc): h = haltere(sc, .075, .05); return lambda i, t, p: (lambda f: h.mettre((i["priseL"] + i["priseR"]) / 2 * 0 + (p["mains"]["L"]["pos"] + p["mains"]["R"]["pos"]) / 2 - f * .068, f))(norm(i["poignetL"] + i["poignetR"] - i["coudeL"] - i["coudeR"]))
ex("extension_nuque", ["triceps"], ["deltoides"], [etape(deux(axe_plan=-1, coude=(.35, -1, .6), pivot=(.155, -.06, 1.70), r=.300, u=HAUT, v=ARR, ang=a, dec=(-.115, 0, 0), doigts=(-1, 0, 0), plat=True, ferme=.25), dos=-4, nuque=8) for a in (122, 8)], sous_disque, (104, 1.75, (0, 0, 1.3), 4.2))
BF = lambda a: L(deux(axe=PRO, coude=(.1, -.35, 1), pivot=(.185, .50, .845), r=.345, u=(0, .12, 1), v=(0, 1, -.1), ang=a))
ex("barre_au_front", ["triceps"], ["avantbras"], [BF(98), BF(4)], ens(tenir_barre(petite_barre, r=.10, L=1.05), fixe(banc, 0, 0, L=.82)), (62, 1.35, (0, .15, .70), 4.2))
KI = dict(bassin=v3(0, .17, .885), incline=66, pieds=pieds(.13, 0, ouvre=6), nuque=-26)
ex("kickback_triceps", ["triceps"], ["deltoides"], [dict(KI, mains=deux(axe=NEU, coude=(.1, 1, .8), pivot=(.215, .01, 1.13), r=.345, u=BAS, v=ARR, ang=a, axe_plan=-1, avance=-6)) for a in (4, 76)], tenir_halteres(), (66, 1.3, (0, .02, .82), 4.3))
ex("dips_banc", ["triceps"], ["deltoides", "pectoraux"], [dict(bassin=v3(0, y, z), incline=-4, pieds=pieds(.11, -.70, .078, talon=-22), mains=deux((.235, .155, .44), PRO, (.15, 1, 0), doigts=(0, -1, -.35), plat=True, ferme=.45)) for y, z in ((.02, .54), (-.03, .315))], fixe(caisse, (0, .32, .20), (1.15, .36, .40)), (58, 1.05, (0, -.25, .50), 4.4))
ex("developpe_serre", ["triceps"], ["pectoraux", "deltoides"], [L(deux((.19, .30, .735), PRO, (.35, -.7, -1))), L(deux((.19, .455, 1.16), PRO, (.35, -.7, -1)))], ens(tenir_barre(charge=1), fixe(banc, 0, 0, L=.82), fixe(supports, .55, .78, 1.02)), CAMB)
# ---------------------------------------------------------------- Épaules
ex("developpe_militaire", ["deltoides"], ["triceps", "trapezes"], [etape(deux((.33, -.165, 1.475), PRO, (.45, -.5, -1)), dos=-7), etape(deux((.35, -.28, 1.76), PRO, (.8, -.5, -1)), dos=-9), etape(deux((.33, -.015, 2.035), PRO, (1, -.3, -.3)), dos=-2)], tenir_barre(charge=1), (34, 1.35, (0, 0, 1.08), 5.4))
HA, pa = allonge(.44, 80, ep=.112); HA = v3(0, .02, .55)
ex("developpe_halteres_assis", ["deltoides"], ["triceps", "trapezes"], [dict(bassin=HA, incline=-7, pieds=pieds(.20, -.44, ouvre=12), mains=deux(a, PRO, (.8, -.25, -1))) for a in ((.43, -.04, 1.10), (.20, -.01, 1.625))], ens(tenir_halteres(), fixe(banc, 82, .10, L=.80, assise=.36)), (32, 1.3, (0, 0, .88), 4.9))
ex("elevations_laterales", ["deltoides"], ["trapezes"], [etape(deux(axe=(-.12, -1, 0), coude=(.1, 1, -.5), pivot=(.22, -.045, 1.42), r=.575, u=BAS, v=(1, -.14, 0), ang=a)) for a in (9, 86)], tenir_halteres(r=.05, e=.045), (12, 1.35, (0, 0, .98), 4.9))
ex("elevations_frontales", ["deltoides"], ["pectoraux", "trapezes"], [etape(deux(axe=PRO, coude=(.6, .6, -.6), pivot=(.20, -.03, 1.42), r=.58, u=BAS, v=(-.08, -1, 0), ang=a), dos=-3) for a in (13, 86)], tenir_halteres(r=.05, e=.045), (48, 1.35, (0, -.1, .98), 4.9))
OI = dict(bassin=v3(0, .20, .875), incline=70, pieds=pieds(.13, 0, ouvre=6), nuque=-20)
ex("oiseau", ["deltoides"], ["trapezes", "dorsaux"], [dict(OI, mains=deux(axe=NEU, coude=(.4, .3, 1), pivot=(.22, -.235, 1.05), r=.55, u=BAS, v=COTE, ang=a, avance=b)) for a, b in ((4, 6), (82, -10))], tenir_halteres(r=.05, e=.045), (24, 1.35, (0, 0, .80), 4.5))
ex("tirage_visage", ["deltoides", "trapezes"], ["dorsaux"], [etape(deux((.05, -.63, 1.56), (.1, .1, 1), (1, .2, -.3), avance=10), incline=-3), etape(deux((.235, -.20, 1.62), (.25, .35, 1), (1, .25, .05), avance=-10), incline=-5, dos=-3)], poignee_cable((0, -1.0, 1.72), (0, -1.18), "corde"), (132, 1.6, (0, -.25, 1.18), 4.9))
ex("haussements_epaules", ["trapezes"], ["avantbras"], [etape(deux((.315, -.02, z), NEU, (.1, 1, 0), leve=l)) for z, l in ((.825, -3), (.905, 20))], tenir_halteres(r=.072, e=.07), (160, 1.45, (0, 0, 1.08), 4.2))
# ---------------------------------------------------------------- Abdominaux
SOL = lambda **k: dict(**{**dict(bassin=v3(0, 0, .118), incline=-90, pieds=pieds(.12, -.50, ouvre=4), mains=TETE), **k})
ex("crunch", ["abdominaux"], ["obliques"], [SOL(dos=2, nuque=2), SOL(dos=46, nuque=16, incline=-86)], fixe(tapis, (0, .15)), (62, 1.05, (0, .05, .30), 3.9))
ex("gainage", ["abdominaux"], ["lombaires", "deltoides", "fessiers"], [dict(**planche(z), pieds=ORT(), nuque=-14, dos=d, mains=deux((.13, -.30, .042), HAUT, (.12, .05, -1))) for z, d in ((.322, 0), (.318, 2.5))], fixe(tapis, (0, .55), 2.1, .8), (62, .85, (0, .48, .28), 4.7), duree=3.4)
an = math.radians(16.5); d_ = v3(math.cos(an), 0, math.sin(an)); g_ = v3(math.sin(an), 0, -math.cos(an)); c_ = v3(-.86, 0, .105)
GL = lambda b: dict(bassin=c_ + .885 * d_ + v3(0, 0, b), roulis=73.5 - b * 60, pieds={"L": dict(pos=c_ + .035 * g_, libre=0.), "R": dict(pos=c_ - .055 * g_ + v3(0, -.03, 0), libre=0.)}, lateral=b * 120, mains={"L": un((.405, -.315, .045), axe=HAUT, coude=(.0, .1, -1)), "R": un((-.155, -.075, 1.06), axe=HAUT, coude=(-1, .6, 0), doigts=AVANT, plat=True, tronc=True, ferme=.3)})
ex("gainage_lateral", ["obliques"], ["abdominaux", "deltoides", "fessiers"], [GL(0), GL(-.07)], fixe(tapis, (-.1, 0), .8, 1.9), (8, .9, (-.15, 0, .36), 4.5), duree=3.2)
def jambes(a, piv, r=.875, v=AVANT, x=.09, **k): return {s: dict(pivot=v3(g * x, *piv), r=r, u=v3(*BAS), v=v3(*v), ang=a, **k) for s, g in (("L", 1), ("R", -1))}
ex("releve_de_jambes", ["abdominaux"], ["obliques", "avantbras"], [dict(bassin=v3(0, .03 + dy, 1.265), incline=i, dos=d, pieds=jambes(a, (.03 + dy, 1.265), libre=28), mains=deux((.33, 0, 2.31), PRO, (.9, .1, -1)), nuque=-5) for a, i, d, dy in ((3, 0, 0, 0), (92, -30, 30, -.06))], fixe(portique), (62, 1.5, (0, -.1, 1.32), 5.7))
RT = lambda t: dict(bassin=v3(0, .10, .098), incline=-32, dos=22, torsion=t, tourne=-t * .4, pieds=pieds(.09, -.50, .20, talon=-18), mains=deux((.03, -.40, 1.20), (.4, 0, 1), (.6, .2, -1), tronc=True))
ex("rotation_russe", ["obliques"], ["abdominaux"], [RT(-52), RT(52)], ens(lambda sc: (lambda h: lambda i, t, p: h.mettre((i["priseL"] + i["priseR"]) / 2, i["tronc"] @ v3(0, 0, 1)))(haltere(sc, .07, .05)), fixe(tapis, (0, .0))), (38, 1.2, (0, -.08, .40), 3.7))
VE = lambda s: SOL(dos=40, nuque=14, torsion=34 * s, incline=-84, pieds={"L" if s < 0 else "R": un((-.09 * s if s < 0 else -.09, -.36, .40), libre=10.), "R" if s < 0 else "L": un((-.10 if s < 0 else .10, -.845, .27), libre=25.)})
ex("crunch_velo", ["abdominaux", "obliques"], ["quadriceps"], [VE(1), VE(-1)], fixe(tapis, (0, .1)), (56, 1.15, (0, -.12, .32), 4.1))
def roue(sc):
    p = Piece(sc); p.tube((-.03, 0, 0), (.03, 0, 0), .09, CAOUT(), 48, .012); p.tube((-.032, 0, 0), (.032, 0, 0), .06, ORANGE(), 48); p.tube((-.16, 0, 0), (.16, 0, 0), .0155, NOIR()); return lambda i, t, q: p.mettre((i["priseL"] + i["priseR"]) / 2)
GEN = pieds(.11, .773, .08, talon=165, genou=(0, -1, -1.2))
ex("roue_abdominale", ["abdominaux"], ["dorsaux", "deltoides", "lombaires"], [dict(bassin=v3(0, .30, .475), incline=62, dos=18, nuque=-10, pieds=GEN, mains=deux((.095, -.17, .09), PRO, (.5, 1, .3))), dict(bassin=v3(0, -.045, .300), incline=84, dos=2, nuque=-14, pieds=GEN, mains=deux((.095, -1.055, .09), PRO, (.8, .3, .5)))], ens(roue, fixe(tapis, (0, .1), 2.2, .8)), (62, .95, (0, -.12, .34), 4.6))
# ---------------------------------------------------------------- Quadriceps
DOS_B = deux((.42, .078, 1.475), PRO, (.25, .35, -1), tronc=True)
ex("squat", ["quadriceps", "fessiers"], ["ischios", "lombaires", "adducteurs"], [etape(DOS_B, bassin=v3(0, 0, .945), pieds=pieds(.19, 0, ouvre=18), nuque=-4, incline=4), etape(DOS_B, bassin=v3(0, .26, .46), pieds=pieds(.19, 0, ouvre=18, genou=(.35, -1, 0)), incline=38, dos=-4, nuque=-26)], tenir_barre(), (42, 1.2, (0, 0, .84), 5.4))
AV_B = deux((.235, -.135, 1.50), PRO, (.15, -1, -.1), tronc=True, doigts=(0, .6, .7), avance=6)
ex("squat_avant", ["quadriceps"], ["fessiers", "abdominaux"], [etape(AV_B, bassin=v3(0, 0, .945), pieds=pieds(.18, 0, ouvre=16), nuque=-4), etape(AV_B, bassin=v3(0, .20, .45), pieds=pieds(.18, 0, ouvre=16, genou=(.35, -1, 0)), incline=22, dos=-3, nuque=-16)], tenir_barre(charge=1), (42, 1.2, (0, 0, .84), 5.4))
def presse_m(sc):
    p = Piece(sc); p.boite((0, .33, .54), (.44, .80, .08), CUIR(), (40, 0, 0), .03); p.boite((0, -.09, .285), (.44, .32, .08), CUIR(), (-12, 0, 0), .03)
    for s in (1, -1): p.boite((s * .36, -.52, .75), (.05, 1.75, .05), CADRE(), (-45, 0, 0)); p.boite((s * .36, .1, .03), (.06, 1.7, .06), CADRE()); p.boite((s * .36, -1.12, .68), (.05, .05, 1.34), CADRE()); p.tube((s * .285, -.02, .34), (s * .285, .14, .34), .016, ACIER()); p.boite((s * .30, .06, .19), (.04, .05, .3), CADRE())
    q = Piece(sc); q.boite((0, 0, 0), (.62, .46, .035), CAOUT())
    for s in (1, -1): q.tube((s * .31, 0, -.05), (s * .46, 0, -.05), .02, ACIER()); q.tube((s * .36, 0, -.05), (s * .43, 0, -.05), .2, FONTE(), 64)
    def maj(i, t, pz): d = v3(0, -.707, .707); c = (i["chevilleL"] + i["chevilleR"]) / 2 + d * .118 + v3(0, .707, .707) * .05; q.mettre(c, (1, 0, 0), v3(0, .707, .707))
    return maj
PRS = lambda r, t=-135: dict(bassin=v3(0, 0, .44), incline=-50, dos=8, nuque=10, pieds={s: dict(pos=v3(g * .17, -.707 * r, .44 + .707 * r), talon=t, ouvre=-8, genou=v3(g * .3, 0, 1)) for s, g in (("L", 1), ("R", -1))}, mains=deux((.285, .06, .345), NEU, (.4, 1, .2)))
ex("presse_cuisses", ["quadriceps"], ["fessiers", "ischios"], [PRS(.845), PRS(.50)], presse_m, (64, 1.25, (0, -.25, .72), 5.0))
def siege(sc, z=.49): p = Piece(sc); p.boite((0, -.10, z - .04), (.44, .52, .08), CUIR(), biseau=.03); p.boite((0, .20, z + .33), (.42, .07, .66), CUIR(), (-10, 0, 0), .03); p.boite((0, .02, (z - .08) / 2), (.10, .10, z - .08), CADRE()); p.boite((0, -.05, .03), (.5, .9, .06), CADRE()); p.boite((0, .36, .7), (.34, .12, 1.34), CADRE()); return p
def bras_levier(zk, yk, devant):
    def m(sc):
        siege(sc, zk - .12)
        for s in (1, -1): q = Piece(sc); q.tube((s * .25, .0, zk - .14), (s * .25, .0, zk - .05), .016, ACIER()); q.tube((s * .25, -.03, zk - .05), (s * .25, .10, zk - .05), .017, NOIR())
        b = Piece(sc); b.tube((-.17, 0, 0), (.17, 0, 0), .048, CUIR(), 40); b.tube((-.28, 0, 0), (-.17, 0, 0), .014, ACIER()); g = Piece(sc).ligne([(0, 0, 0)] * 2, .02, CADRE()); pv = Piece(sc); pv.tube((-.31, yk, zk), (-.25, yk, zk), .07, FONTE(), 48)
        def maj(i, t, p): a = (i["chevilleL"] + i["chevilleR"]) / 2; k = (i["genouL"] + i["genouR"]) / 2; d = norm(a - k); n = np.cross(d, (1, 0, 0)) * (1 if devant else -1); n = n if (n @ v3(0, -1, 0) > 0) == devant or abs(n[1]) < .2 else -n; n = norm(np.cross((1, 0, 0), d)) * (-1 if devant else 1); c = a - d * .075 - n * (-.092); b.mettre(c); g.points([v3(-.28, yk, zk), c + v3(-.28, 0, 0)])
        return maj
    return m
LE = lambda a, i=-10: dict(bassin=v3(0, .02, .60), incline=i, mains=deux((.25, .03, .575), NEU, (.3, 1, .1)), pieds=jambes(a, (-.405, .615), .462, x=.125, libre=-4, genou=v3(0, -.6, 1)))
ex("leg_extension", ["quadriceps"], [], [LE(-12), LE(80)], bras_levier(.615, -.405, True), (58, 1.15, (0, -.25, .68), 4.5))
HALT = deux((.315, -.02, .83), NEU, (.1, 1, 0), tronc=True)
FE = dict(L=un((.10, -.46, .074), ouvre=2), R=avant_pied(-.10, .44, .022, 52, 0))
ex("fentes", ["quadriceps", "fessiers"], ["ischios", "mollets"], [dict(bassin=v3(0, -.02, z), incline=i, pieds=FE, mains=HALT, nuque=-3) for z, i in ((.845, 2), (.52, 5))], tenir_halteres(), (64, 1.2, (0, -.02, .80), 4.9))
GOB = deux((.045, -.245, 1.33), (.35, 0, 1), (.3, -.2, -1), tronc=True)
ex("goblet_squat", ["quadriceps"], ["fessiers", "abdominaux", "adducteurs"], [etape(GOB, bassin=v3(0, 0, .935), pieds=pieds(.21, 0, ouvre=22)), etape(GOB, bassin=v3(0, .19, .42), pieds=pieds(.21, 0, ouvre=22, genou=(.5, -1, 0)), incline=22, dos=2, nuque=-16)], lambda sc: (lambda h: lambda i, t, p: h.mettre((i["priseL"] + i["priseR"]) / 2 - i["tronc"] @ v3(0, 0, .03), i["tronc"] @ v3(0, 0, 1)))(haltere(sc, .075, .055)), (40, 1.15, (0, 0, .80), 4.9))
SB = dict(L=un((.10, -.26, .074), ouvre=2), R=un((-.10, .70, .505), talon=160, genou=(0, -.4, -1)))
ex("squat_bulgare", ["quadriceps", "fessiers"], ["ischios"], [dict(bassin=v3(0, y, z), incline=i, pieds=SB, mains=HALT, nuque=-i * .5) for y, z, i in ((.02, .905, 6), (.10, .575, 17))], ens(tenir_halteres(), fixe(caisse, (0, .80, .20), (.9, .36, .40))), (62, 1.2, (0, .15, .80), 5.0))
# ---------------------------------------------------------------- Ischio-jambiers
RDL = dict(bassin=v3(0, .285, .868), incline=70, dos=-3, nuque=-30, pieds=pieds(.13, 0, ouvre=6))
ex("souleve_roumain", ["ischios", "fessiers"], ["lombaires", "dorsaux"], [etape(deux((.27, -.155, .835), PRO, (.4, 1, .2)), pieds=pieds(.13, 0, ouvre=6)), dict(RDL, mains=deux((.27, -.125, .455), PRO, (.4, 1, .2)))], tenir_barre(), (62, 1.2, (0, 0, .84), 5.2))
ex("souleve_jambes_tendues", ["ischios"], ["fessiers", "lombaires"], [etape(deux((.27, -.14, .84), PRO, (.3, 1, .2)), bassin=v3(0, 0, .962), pieds=pieds(.11, 0, ouvre=4)), dict(bassin=v3(0, .14, .950), incline=86, dos=10, nuque=-18, pieds=pieds(.11, 0, ouvre=4), mains=deux((.24, -.28, .42), PRO, (.3, 1, .3)))], tenir_halteres(), (64, 1.2, (0, 0, .84), 5.0))
ex("good_morning", ["ischios", "lombaires"], ["fessiers"], [etape(DOS_B, bassin=v3(0, 0, .952), incline=2, pieds=pieds(.15, 0, ouvre=8)), etape(DOS_B, bassin=v3(0, .27, .872), incline=68, dos=-3, nuque=-26, pieds=pieds(.15, 0, ouvre=8))], tenir_barre(charge=1), (62, 1.2, (0, -.05, .88), 5.3))
def banc_curl(sc):
    p = Piece(sc); p.boite((0, -.36, .46), (.44, .72, .08), CUIR(), (0, 0, 0), .03); p.boite((0, .18, .46), (.44, .36, .08), CUIR(), (0, 0, 0), .03); p.boite((0, -.05, .38), (.08, 1.2, .07), CADRE())
    for y in (-.5, .25): p.boite((0, y, .2), (.08, .08, .36), CADRE()); p.boite((0, y, .025), (.55, .08, .05), CADRE())
    for s in (1, -1): p.tube((s * .19, -.72, .38), (s * .19, -.56, .38), .016, ACIER())
    b = Piece(sc); b.tube((-.17, 0, 0), (.17, 0, 0), .048, CUIR(), 40); g = Piece(sc).ligne([(0, 0, 0)] * 2, .02, CADRE())
    def maj(i, t, q): a = (i["chevilleL"] + i["chevilleR"]) / 2; k = (i["genouL"] + i["genouR"]) / 2; d = norm(a - k); n = np.cross((1, 0, 0), d); b.mettre(a - d * .06 + n * .095); g.points([v3(-.27, k[1], .52), a - d * .06 + n * .095 + v3(-.27, 0, 0)])
    return maj
LC = lambda a: dict(bassin=v3(0, .02, .612), incline=90, nuque=-22, dos=-4, mains=deux((.19, -.64, .395), NEU, (1, .2, .1)), pieds={s: dict(pivot=v3(g * .11, .445, .585), r=.462, u=v3(*ARR), v=v3(*HAUT), ang=a, libre=-2, genou=v3(0, .5, -1)) for s, g in (("L", 1), ("R", -1))})
ex("leg_curl_allonge", ["ischios"], ["mollets"], [LC(3), LC(104)], banc_curl, (62, 1.15, (0, .1, .56), 4.8))
ex("leg_curl_assis", ["ischios"], ["mollets"], [LE(74), LE(-24)], bras_levier(.615, -.405, False), (58, 1.15, (0, -.25, .68), 4.5))
NO = lambda a: dict(bassin=v3(0, -.43 * math.sin(math.radians(a)), .055 + .43 * math.cos(math.radians(a))), incline=a, nuque=-8, pieds=pieds(.11, .46, .085, talon=170, genou=(0, -1, -1)), mains=deux((.13, -.30, 1.27), (-.5, 0, .9), (.5, .3, -1), tronc=True, doigts=(-.1, -.5, .9), plat=True, ferme=.1))
def cale(sc): p = Piece(sc); p.tube((-.26, .41, .165), (.26, .41, .165), .05, CUIR(), 40); [p.boite((s * .27, .41, .09), (.04, .06, .18), CADRE()) for s in (1, -1)]; p.boite((0, 0, .012), (.5, .30, .024), CUIR()); return p
ex("nordic_curl", ["ischios"], ["fessiers", "mollets"], [NO(4), NO(30), NO(60)], cale, (64, 1.1, (0, -.22, .62), 4.8))
# ---------------------------------------------------------------- Fessiers
PHT = pieds(.17, -.50, ouvre=14, genou=(.25, -1, 1))
HT = [dict(bassin=v3(0, .00, .255), incline=-58, dos=8, nuque=14, pieds=PHT, mains=deux((.33, -.105, .375), PRO, (1, .6, -.1))), dict(bassin=v3(0, .00, .495), incline=-91, dos=-2, nuque=22, pieds=PHT, mains=deux((.33, -.015, .640), PRO, (1, .6, -.1)))]
ex("hip_thrust", ["fessiers"], ["ischios", "quadriceps"], HT, ens(tenir_barre(charge=1), fixe(caisse, (0, .56, .19), (1.0, .40, .38))), (48, 1.35, (0, .0, .44), 4.7))
ex("pont_fessier", ["fessiers"], ["ischios", "lombaires"], [dict(bassin=v3(0, y, z), incline=i, dos=d, nuque=n, pieds=pieds(.13, -.40, ouvre=5, genou=(.15, -1, 1)), mains=deux((.30, .10, .0), PRO, (1, .3, .2), doigts=AVANT, plat=True)) for y, z, i, d, n in ((0, .118, -90, 0, 0), (.045, .375, -122, 4, 26))], fixe(tapis, (0, .15)), (62, .95, (0, .02, .28), 4.0))
def cable_cheville(haut, col, cote):
    def m(sc):
        poulie(sc, col); g = galet(sc); g.mettre(haut); Piece(sc).tube((col[0], col[1], haut[2]), haut, .018, CADRE()); c = cable(sc); s = Piece(sc); s.tore((0, 0, 0), .058, .014, ORANGE(), (0, 0, 0), (1, 1, 1.8)); h = Piece(sc)
        def maj(i, t, p): a = i["cheville" + cote]; k = i["genou" + cote]; d = norm(k - a); q = a + d * .055; x = norm(np.cross(d, (0, 1, 0))); s.mettre(q, x, np.cross(d, x)); c.points([haut, q + norm(np.array(haut) - q) * .06])
        return maj
    return m
KB = lambda a, i: dict(bassin=v3(0, .05, .955), incline=i, nuque=-i * .6, pieds={"L": un((.10, .02, .074), ouvre=4), "R": dict(pivot=v3(-.10, .05, .955), r=.87, u=v3(*BAS), v=v3(*ARR), ang=a, libre=4)}, mains=deux((.17, -.56, 1.20), HAUT, (.6, .5, -1)))
ex("kickback_poulie", ["fessiers"], ["ischios", "lombaires"], [KB(-12, 14), KB(36, 26)], cable_cheville((0, -.52, .14), (0, -.62), "R"), (-62, 1.25, (0, -.08, .86), 5.0))
AB = lambda a: dict(bassin=v3(-.02, 0, .958), roulis=-2 - a * .06, pieds={"R": un((-.10, 0, .074), ouvre=4), "L": dict(pivot=v3(.09, 0, .955), r=.868, u=v3(*BAS), v=v3(*COTE), ang=a, libre=0, genou=v3(.1, -1, 0))}, mains={"R": un((-.58, -.05, 1.17), axe=HAUT, coude=(-.2, .6, -1)), "L": un((.155, -.075, 1.06), axe=HAUT, coude=(1, .6, 0), doigts=AVANT, plat=True, tronc=True, ferme=.3)})
ex("abduction_hanche", ["fessiers"], ["obliques"], [AB(-5), AB(38)], cable_cheville((-.66, .0, .14), (-.76, 0), "L"), (12, 1.2, (-.08, 0, .88), 5.0))
ex("montee_banc", ["fessiers", "quadriceps"], ["ischios", "mollets"], [dict(bassin=v3(0, -.08, .925), incline=14, nuque=-6, pieds={"L": un((.10, -.42, .474), ouvre=2), "R": avant_pied(-.11, .02, .022, 14, 2)}, mains=HALT), dict(bassin=v3(0, -.41, 1.355), incline=3, pieds={"L": un((.10, -.42, .474), ouvre=2), "R": un((-.11, -.30, .56), talon=14, ouvre=2)}, mains=HALT)], ens(tenir_halteres(), fixe(caisse, (0, -.47, .195), (.75, .46, .39))), (62, 1.35, (0, -.25, 1.0), 5.7))
ex("souleve_sumo", ["fessiers", "adducteurs"], ["quadriceps", "ischios", "lombaires"], [dict(bassin=v3(0, .24, .56), incline=53, dos=-3, nuque=-28, pieds=pieds(.42, 0, ouvre=38, genou=(.9, -1, 0)), mains=deux((.16, -.09, .228), PRO, (.4, 1, .2))), dict(bassin=v3(0, .0, .90), incline=2, dos=-3, pieds=pieds(.42, 0, ouvre=38, genou=(.9, -1, 0)), mains=deux((.16, -.15, .775), PRO, (.4, 1, .2)))], tenir_barre(charge=3), (28, 1.2, (0, 0, .78), 5.3), duree=3.0)
# ---------------------------------------------------------------- Mollets
def machine_mollets(sc):
    p = Piece(sc); p.boite((0, -.20, .06), (.55, .22, .12), FONTE()); p.boite((0, -.55, .95), (.30, .10, 1.9), CADRE()); p.boite((0, -.3, .03), (.6, 1.0, .05), CADRE()); q = Piece(sc)
    for s in (1, -1): q.boite((s * .17, -.02, 0), (.11, .26, .07), CUIR(), (0, 0, 0), .03); q.boite((s * .17, -.33, 0), (.05, .48, .05), CADRE()); q.tube((s * .17, -.20, 0), (s * .17, -.20, -.16), .016, NOIR())
    return lambda i, t, pz: q.mettre(v3(0, 0, i["epauleL"][2] + .105))
MO = lambda t: (lambda P: dict(bassin=v3(0, P["L"]["pos"][1] - .01, P["L"]["pos"][2] + .886), pieds=P, mains=deux((.17, -.20, P["L"]["pos"][2] + 1.355), HAUT, (.5, .2, -1))))(sur_avant(.11, -.155, .142, t, ouvre=3))
ex("mollets_debout", ["mollets"], [], [MO(-20), MO(36)], machine_mollets, (132, 1.1, (0, -.1, .88), 5.0))
def mollets_assis_m(sc):
    p = assise(sc, .46, .08, .34); p.boite((0, -.50, .06), (.5, .18, .12), FONTE()); p.boite((0, -.2, .03), (.07, 1.0, .05), CADRE()); p.boite((0, -.78, .4), (.06, .06, .8), CADRE()); q = Piece(sc); q.tube((-.24, 0, 0), (.24, 0, 0), .055, CUIR(), 40)
    for s in (1, -1): q.tube((s * .24, 0, 0), (s * .44, 0, 0), .02, ACIER()); q.tube((s * .29, 0, 0), (s * .35, 0, 0), .16, FONTE(), 64)
    return lambda i, t, pz: q.mettre((i["genouL"] + i["genouR"]) / 2 + v3(0, .04, .115))
MA = lambda t: (lambda P: dict(bassin=v3(0, .04, .565), incline=6, pieds=P, mains=deux((.14, -.30, P["L"]["pos"][2] + .60), PRO, (.8, .5, -.5), doigts=(0, -1, -.1), plat=True, ferme=.3)))(sur_avant(.12, -.48, .142, t, ouvre=2))
ex("mollets_assis", ["mollets"], [], [MA(-18), MA(30)], mollets_assis_m, (62, 1.05, (0, -.18, .60), 4.1))
def MP(t): d = v3(0, -.707, .707); u = v3(0, .707, .707); a = math.radians(t); return dict(PRS(.84, -135 + t), pieds={s: dict(pos=v3(g * .13, 0, .44) + d * (.925 - .046 * math.cos(a) - .146 * math.sin(a)) + u * (.10 - .146 * math.cos(a) + .046 * math.sin(a)), talon=-135 + t, orteils=max(0, t), ouvre=-4, genou=v3(g * .2, 0, 1)) for s, g in (("L", 1), ("R", -1))})
def presse_fixe(sc): f = presse_m(sc); return lambda i, t, p: f({"chevilleL": v3(0, 0, .44) + v3(0, -.707, .707) * .832 - v3(0, .707, .707) * .0, "chevilleR": v3(0, 0, .44) + v3(0, -.707, .707) * .832}, t, p)
ex("mollets_presse", ["mollets"], [], [MP(-14), MP(32)], presse_fixe, (64, 1.25, (0, -.3, .78), 4.9))
UN = lambda t: (lambda P: dict(bassin=v3(0.02, P["pos"][1] - .01, P["pos"][2] + .884), pieds={"L": P, "R": un((-.09, .18, P["pos"][2] + .26), libre=30.)}, mains={"L": un((.26, -.50, 1.30), axe=(-.3, 0, 1), coude=(.6, .5, -1)), "R": un((-.315, -.02, .83), axe=NEU, coude=(-.1, 1, 0), tronc=True)}))(avant_pied(.07, -.155, .142, t, 2))
def poteau(sc): p = Piece(sc); p.boite((0, -.20, .06), (.5, .22, .12), FONTE()); p.boite((.26, -.53, 1.0), (.05, .05, 2.0), CADRE()); p.boite((.26, -.53, .025), (.3, .4, .05), CADRE()); return p
ex("mollets_unilateral", ["mollets"], [], [UN(-20), UN(36)], ens(poteau, tenir_halteres("R")), (126, 1.1, (0, -.1, .90), 5.0))
# ---------------------------------------------------------------- Avant-bras
def poignets(sens):
    def k(a): return dict(bassin=v3(0, .05, .55), incline=40, dos=8, nuque=-10, pieds=pieds(.15, -.40, ouvre=2), mains=deux((.155, -.475, .655), SUP if sens > 0 else PRO, (.5, .8, .2), doigts=(0, -math.cos(math.radians(a)), math.sin(math.radians(a))), poignet=True))
    return [k(-42), k(46)] if sens > 0 else [k(-50), k(32)]
def banc_plat(sc): return banc(sc, 0, -.08, L=.7, assise=.25)
CAMP = (52, 1.15, (0, -.22, .62), 3.3)
ex("curl_poignets", ["avantbras"], [], poignets(1), ens(tenir_barre(petite_barre, r=.10, L=.95), banc_plat), CAMP)
ex("extension_poignets", ["avantbras"], [], poignets(-1), ens(tenir_barre(petite_barre, r=.085, L=.95), banc_plat), CAMP)
ex("curl_inverse", ["avantbras"], ["biceps"], curl(PRO, 12, 126), tenir_barre(petite_barre, r=.10), CAMH)
ex("suspension_barre", ["avantbras"], ["dorsaux", "trapezes"], [dict(bassin=v3(0, .03, z), pieds=pieds(.06, .12, z - .865, libre=35), mains=deux((.29, 0, 2.31), PRO, (.9, .1, -1), leve=l), nuque=-6) for z, l in ((1.235, 8), (1.275, -8))], fixe(portique), (28, 1.6, (0, .05, 1.34), 5.6), duree=3.4)
def allure(course=False, charge=False, v=1.0):
    """Cycle complet de marche ou de course, les deux jambes en opposition."""
    def f(t):
        P, M = {}, {}; saut = .035 * abs(math.sin(2 * math.pi * t)) if course else .012 * math.cos(4 * math.pi * t)
        for s, g, ph in (("L", 1, t), ("R", -1, t + .5)):
            a = 2 * math.pi * ph; am = .36 if course else .25; y = -am * math.cos(a) + (.10 if course else 0); lev = max(0, math.sin(a + math.pi)); h = (.34 if course else .11) * lev ** 1.2
            P[s] = dict(pos=v3(g * .085, y + (.18 * lev if course else 0), .074 + h + (.05 if y > .18 and lev < .3 else 0)), talon=(62 if course else 38) * lev + (20 if y > .15 else 0) - 14 * max(0, math.cos(a)) * (1 - lev), ouvre=3, orteils=8)
            if charge: M[s] = un((g * .315, -.02 + .03 * math.cos(a), .83), axe=NEU, coude=(g * .1, 1, 0), tronc=True)
            else: b = -math.cos(a); M[s] = un((g * (.20 - .06 * max(0, b)), -.20 - .20 * b, 1.13 + .13 * max(0, b) - .03 * max(0, -b)), axe=(0, -.35, 1), coude=(g * .2, 1, -.35), tronc=True)
        return dict(bassin=v3(0, 0, (.925 if course else .94) + saut), incline=8 if course else 2, torsion=(-9 if course else -4) * math.cos(2 * math.pi * t), nuque=-5, pieds=P, mains=M)
    return f
ex("marche_du_fermier", ["avantbras", "trapezes"], ["abdominaux", "quadriceps"], allure(charge=True), tenir_halteres(r=.075, e=.08), (50, 1.3, (0, 0, .88), 4.9), cycle=True, duree=1.5)
# ---------------------------------------------------------------- Cardio
def tapis_course(sc):
    p = Piece(sc); p.boite((0, .02, -.055), (.62, 1.75, .11), CADRE(), biseau=.03); p.boite((0, .05, .001), (.50, 1.62, .006), CAOUT(), biseau=.002)
    for s in (1, -1): p.boite((s * .31, -.72, .55), (.06, .09, 1.20), CADRE(), (8, 0, 0)); p.boite((s * .31, .05, .012), (.07, 1.6, .03), FONTE()); p.tube((s * .31, -.72, .95), (s * .31, -.30, .93), .02, NOIR())
    p.boite((0, -.80, 1.13), (.66, .07, .26), FONTE(), (-20, 0, 0)); p.boite((0, -.765, 1.14), (.34, .03, .15), ORANGE(), (-20, 0, 0)); return p
ex("course_tapis", ["quadriceps", "mollets"], ["ischios", "fessiers"], allure(course=True), tapis_course, (62, 1.2, (0, -.1, .86), 5.2), cycle=True, duree=.95)
def pedalage(t):
    P = {}
    for s, g, ph in (("L", 1, t), ("R", -1, t + .5)): a = 2 * math.pi * ph; c = v3(g * .11, -.30 - .165 * math.sin(a), .37 + .165 * math.cos(a)); P[s] = dict(pos=c + v3(0, .125, .092), talon=10 - 12 * math.sin(a), genou=v3(g * .1, -1, .4))
    return dict(bassin=v3(0, .18, 1.005), incline=38, dos=14, nuque=-28, pieds=P, mains=deux((.17, -.50, 1.07), PRO, (.5, .5, -1)))
def velo(sc):
    p = Piece(sc); p.boite((0, .225, .895), (.20, .26, .06), CUIR(), (4, 0, 0), .028); p.tube((0, .20, .88), (0, .06, .40), .024, ACIER()); p.tube((0, .10, .55), (0, -.30, .37), .04, CADRE()); p.tube((0, -.30, .37), (0, -.62, .55), .04, CADRE()); p.tube((0, -.62, .45), (0, -.50, 1.06), .03, CADRE()); p.tube((-.22, -.50, 1.07), (.22, -.50, 1.07), .016, NOIR())
    for s in (1, -1): p.tube((s * .21, -.38, 1.085), (s * .21, -.60, 1.085), .0165, NOIR())
    p.tube((-.03, -.66, .42), (.03, -.66, .42), .25, FONTE(), 72); p.tube((-.032, -.66, .42), (.032, -.66, .42), .19, ORANGE(), 72); p.tube((-.035, -.66, .42), (.035, -.66, .42), .165, FONTE(), 72); p.boite((0, -.10, .03), (.08, 1.25, .06), CADRE())
    for y in (-.68, .48): p.boite((0, y, .03), (.5, .08, .06), CADRE())
    p.tube((0, .10, .50), (0, .30, .06), .035, CADRE()); p.tube((0, -.64, .45), (0, -.64, .06), .035, CADRE()); p.tube((-.05, -.30, .37), (.05, -.30, .37), .085, FONTE(), 48); m = {s: (Piece(sc).ligne([(0, 0, 0)] * 2, .014, ACIER()), Piece(sc)) for s in "LR"}
    for c, b in m.values(): b.boite((0, 0, 0), (.10, .11, .025), NOIR())
    def maj(i, t, q):
        for s, g, ph in (("L", 1, t), ("R", -1, t + .5)): a = 2 * math.pi * ph; c = v3(g * .11, -.30 - .165 * math.sin(a), .37 + .165 * math.cos(a)); m[s][0].points([(g * .055, -.30, .37), (g * .055, c[1], c[2])]); m[s][1].mettre(c)
    return maj
ex("velo", ["quadriceps"], ["mollets", "ischios", "fessiers"], pedalage, velo, (68, 1.25, (0, -.12, .80), 5.0), cycle=True, duree=1.1)
def rameur(sc):
    p = Piece(sc); p.boite((0, .35, .30), (.07, 2.0, .06), ACIER()); p.boite((0, 1.25, .14), (.4, .06, .28), CADRE()); p.boite((0, -.80, .17), (.5, .07, .34), CADRE()); p.tube((-.05, -.92, .46), (.05, -.92, .46), .26, FONTE(), 72); p.tube((-.054, -.92, .46), (.054, -.92, .46), .18, ORANGE(), 72); p.tube((-.058, -.92, .46), (.058, -.92, .46), .155, FONTE(), 72); p.boite((0, -.70, .85), (.04, .04, .5), CADRE(), (-12, 0, 0)); p.boite((0, -.64, 1.10), (.20, .03, .14), NOIR(), (-12, 0, 0))
    for s in (1, -1): p.boite((s * .13, -.565, .25), (.13, .31, .025), FONTE(), (-45, 0, 0))
    q = Piece(sc); q.boite((0, .03, 0), (.28, .24, .05), CUIR(), biseau=.024); q.boite((0, .02, -.04), (.10, .16, .04), NOIR()); c = cable(sc); b = Piece(sc); b.tube((-.24, 0, 0), (.24, 0, 0), .015, NOIR())
    def maj(i, t, z): q.mettre((0, z["bassin"][1], .385)); m = (i["priseL"] + i["priseR"]) / 2; b.mettre(m); c.points([(0, -.72, .58), m])
    return maj
RA = pieds(.13, -.475, .315, talon=-45, genou=(.15, -1, 1))
ex("rameur", ["dorsaux", "quadriceps"], ["biceps", "ischios", "lombaires"], [dict(bassin=v3(0, .05, .50), incline=24, dos=12, nuque=-22, pieds=RA, mains=deux((.18, -.60, .70), PRO, (.5, .5, -1), avance=12)), dict(bassin=v3(0, .36, .50), incline=-20, dos=2, nuque=4, pieds=RA, mains=deux((.18, .17, .73), PRO, (.4, 1, -.1), avance=-8))], rameur, (64, 1.1, (0, .05, .58), 5.1), duree=2.2)
def corde(t):
    s = max(0, math.sin(2 * math.pi * t)); z = .09 * s; P = sur_avant(.07, -.15, .02 + z, 22 + 16 * s, ouvre=2); a = 2 * math.pi * t
    return dict(bassin=v3(0, -.01, P["L"]["pos"][2] + .868 + .012 * s), pieds=P, mains=deux((.40, -.10 - .03 * math.cos(a), 1.03 + .03 * math.sin(a)), (1, -.15, .1), (.1, 1, -.5)))
def corde_m(sc):
    h = {s: Piece(sc) for s in "LR"}; n = 30; c = cable(sc, n, .006); c.courbe.data.materials.clear(); c.courbe.data.materials.append(ORANGE())
    for p in h.values(): p.tube((-.08, 0, 0), (.08, 0, 0), .014, NOIR())
    def maj(i, t, q):
        for s in "LR": h[s].mettre(i["prise" + s], i["axe" + s])
        A, B = (i["prise" + s] + i["axe" + s] * .08 for s in "LR"); a = 2 * math.pi * (t - .25); R = 1.03; d = v3(0, math.sin(a), -math.cos(a)); pts = []
        for k in range(n): u = k / (n - 1); e = math.sin(math.pi * u) ** .62; pts.append(A * (1 - u) + B * u + d * R * e + v3((1 - 2 * u) * .16 * e, 0, 0))
        c.points(pts)
    return maj
ex("corde_a_sauter", ["mollets"], ["quadriceps", "deltoides", "avantbras"], corde, corde_m, (28, 1.25, (0, 0, 1.0), 5.4), cycle=True, duree=.75)
MB = lambda p, **k: deux(p, PRO, (.5, 1, .1), doigts=AVANT, plat=True, **k)
bu = [(0, dict(bassin=v3(0, 0, .955), pieds=sur_avant(.13, -.15, .02, 0), mains=deux((.27, -.10, .86), NEU, (.2, 1, 0), ferme=.3, doigts=(0, -.1, -1)))), (.16, dict(bassin=v3(0, .16, .42), incline=52, dos=18, nuque=-20, pieds=sur_avant(.13, -.15, .02, 26), mains=deux((.24, -.50, .01), PRO, (.5, 1, .1), ferme=.0, doigts=AVANT))),
      (.32, dict(bassin=v3(0, .34, .445), incline=72, nuque=-16, pieds=sur_avant(.13, 1.14, .02, 68), mains=deux((.24, -.50, .01), PRO, (.5, 1, .1), ferme=.0, doigts=AVANT))), (.48, dict(bassin=v3(0, .34, .445), incline=72, nuque=-16, pieds=sur_avant(.13, 1.14, .02, 68), mains=deux((.24, -.50, .01), PRO, (.5, 1, .1), ferme=.0, doigts=AVANT))),
      (.63, dict(bassin=v3(0, .16, .42), incline=52, dos=18, nuque=-20, pieds=sur_avant(.13, -.15, .02, 26), mains=deux((.24, -.50, .01), PRO, (.5, 1, .1), ferme=.0, doigts=AVANT))), (.80, dict(bassin=v3(0, -.02, 1.20), pieds=sur_avant(.12, -.10, .26, 48), nuque=-6, mains=deux((.20, -.06, 2.22), NEU, (.8, -.3, 0), ferme=.1, doigts=(0, -.1, 1)))), (1, None)]
ex("burpees", ["quadriceps", "pectoraux"], ["triceps", "deltoides", "abdominaux", "mollets"], bu, None, (60, 1.25, (0, .15, 1.02), 7.0), cycle=True, duree=3.0)
ex("jumping_jacks", ["mollets", "deltoides"], ["quadriceps", "adducteurs"], [dict(bassin=v3(0, 0, .958), pieds=sur_avant(.07, -.15, .02, 8), mains=deux((.30, -.03, .86), NEU, (.3, 1, 0), ferme=.15)), dict(bassin=v3(0, 0, 1.01), pieds=sur_avant(.25, -.15, .09, 34), mains=deux((.66, -.02, 1.47), (-.1, -1, .2), (.1, 1, -.2), ferme=.15)), dict(bassin=v3(0, 0, .905), pieds=sur_avant(.42, -.15, .02, 14, ouvre=14), mains=deux((.13, -.02, 2.03), NEU, (1, .2, 0), ferme=.15))], None, (14, 1.3, (0, 0, 1.06), 5.6), duree=1.2)
GR = lambda s: dict(**planche(.60), nuque=-14, dos=6, mains=deux((.24, -.03, 0), PRO, (.3, 1, .1), doigts=AVANT, plat=True), pieds={"L" if s > 0 else "R": dict(avant_pied(.09 * s, .36, .06, 62, 0), genou=v3(0, -1, -.6)), "R" if s > 0 else "L": avant_pied(-.09 * s, 1.17, .02, 66, 0)})
ex("grimpeur", ["abdominaux", "quadriceps"], ["deltoides", "obliques"], [GR(1), GR(-1)], fixe(tapis, (0, .55), 2.1, .8), (60, .95, (0, .5, .36), 4.9), duree=1.0)
def genoux_hauts(t):
    c = math.cos(2 * math.pi * t); P = {}; M = {}
    for s, g, k in (("L", 1, c), ("R", -1, -c)):
        h = max(0, k); P[s] = dict(avant_pied(g * .09, -.15 - .12 * h, .02 + .46 * h, 20 + 14 * h, 2)); P[s]["genou"] = v3(0, -1, .2); b = -k; M[s] = un((g * .19, -.18 - .20 * b, 1.13 + .15 * max(0, b)), axe=(0, -.35, 1), coude=(g * .2, 1, -.35), tronc=True)
    return dict(bassin=v3(0, 0, .935 + .02 * abs(c)), incline=3, pieds=P, mains=M)
ex("montees_de_genoux", ["quadriceps", "abdominaux"], ["mollets", "fessiers"], genoux_hauts, None, (52, 1.3, (0, 0, .92), 4.9), cycle=True, duree=.9)
def kb_m(sc): k = kettlebell(sc); return lambda i, t, p: k.mettre((i["priseL"] + i["priseR"]) / 2, (1, 0, 0), -norm(np.cross((1, 0, 0), norm((i["poignetL"] + i["poignetR"]) / 2 - (i["epauleL"] + i["epauleR"]) / 2))) * -1)
ex("kettlebell_swing", ["fessiers", "ischios"], ["lombaires", "deltoides", "quadriceps"], [dict(bassin=v3(0, .26, .76), incline=60, dos=-3, nuque=-30, pieds=pieds(.24, 0, ouvre=18), mains=deux((.045, .06, .60), PRO, (.5, .4, .3))), dict(bassin=v3(0, .08, .90), incline=18, dos=-3, nuque=-8, pieds=pieds(.24, 0, ouvre=18), mains=deux((.045, -.42, .98), PRO, (.5, .5, -.3))), dict(bassin=v3(0, -.01, .935), incline=-3, dos=-4, pieds=pieds(.24, 0, ouvre=18), mains=deux((.045, -.60, 1.38), PRO, (.5, .4, -.8)))], kb_m, (62, 1.25, (0, -.1, .85), 5.0), duree=1.5)

ZERO = dict(incline=0., dos=0., nuque=0., torsion=0., tourne=0., lateral=0., roulis=0.)
def position(e, t): return resoudre({**ZERO, **_position(e, t)})
def _position(e, t):
    """t de 0 à 1 : du départ à la fin du mouvement, ou un cycle complet."""
    k = e["cles"]
    if callable(k): return k(t)
    k = [(a[0], a[1] and {**ZERO, **a[1]}) if isinstance(a, tuple) else {**ZERO, **a} for a in k]
    lis = lambda x: x * x * (3 - 2 * x)
    if isinstance(k[0], tuple):
        k = k[:-1] + [(1, k[0][1])]
        for (a, p), (b, q) in zip(k, k[1:]):
            if a <= t <= b: return mel(p, q, lis((t - a) / (b - a)))
    if len(k) == 3: # trajectoire courbe passant par la position intermédiaire
        t = lis(t); a, b, c = (k[0], k[1], k[2]); w = ((1-t)*(1-2*t), 4*t*(1-t), t*(2*t-1))
        def q(x, y, z):
            if isinstance(x, dict): return {n: q(x.get(n, y.get(n, z.get(n))), y.get(n, x.get(n, z.get(n))), z.get(n, y.get(n, x.get(n)))) for n in {**x, **y, **z}}
            return x if isinstance(x, (bool, str)) else w[0]*x + w[1]*y + w[2]*z
        return q(a, b, c)
    return mel(k[0], k[1], lis(t))
