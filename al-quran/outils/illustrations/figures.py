"""Éléments communs : mains, visages sans traits, silhouettes, lieux. Aucun visage n'est détaillé."""
from trait import *

def main_(d, x, y, r=0, k=1, m=False, manche=VERT, peau=PEAU, serre=False, bras=52):
    """Main ouverte, doigts vers le haut, poignet en (x, y). m : main opposée. serre : doigts joints."""
    d.g(x, y, r, k, -k if m else k)
    e = .35 if serre else 1; dg = [((-9, -26), (-9 - 5 * e, -47)), ((-3, -28), (-3 - 1.5 * e, -54)), ((3.5, -28), (3.5 + 1.5 * e, -52)), ((10, -25), (10 + 5 * e, -44))]
    po = ((-11, -10), (-23 if not serre else -17, -26))
    for c, w in ((PEAU2, 3), (peau, 0)):
        d.line([(0, 4), (0, bras)], c, 19 + w)
        d.path("M-11,-4Q-14,-26 -9,-28H10Q15,-24 11,-4Q8,8 0,8Q-8,8 -11,-4Z", c, c, 2 + w)
        for a, b in dg: d.line([a, b], c, 7.6 + w)
        d.line(po, c, 8 + w)
    d.line([(-1, -6), (6, -12)], PEAU2, 1.2)
    d.line([(0, bras), (0, bras + 34)], manche, 28); return d.fin()

def poing(d, x, y, r=0, k=1, m=False, manche=VERT, bras=48):
    d.g(x, y, r, k, -k if m else k)
    for c, w in ((PEAU2, 3), (PEAU, 0)): d.line([(0, 4), (0, bras)], c, 19 + w).path("M-13,-22Q-14,2 0,6Q14,2 13,-22Q0,-30 -13,-22Z", c, c, 2 + w)
    for i in (-6, 0, 6): d.line([(i, -23), (i, -12)], PEAU2, 1.2)
    d.line([(0, bras), (0, bras + 34)], manche, 28); return d.fin()

def buste(d, x, y, k=1, femme=False, habit=VERT, calotte=True):
    """Buste de face, visage sans traits. (x, y) : centre du visage."""
    d.g(x, y, 0, k)
    d.path("M-72,110Q-72,62 -22,52H22Q72,62 72,110Z", habit)
    if femme: d.path("M0,-46C-44,-46 -44,6 -40,34Q-42,58 -52,72Q0,92 52,72Q42,58 40,34C44,6 44,-46 0,-46Z", V2)
    else:
        d.path("M-12,26V50Q0,62 12,50V26Z", PEAU2).ell(-30, 2, 5, 9, PEAU2).ell(30, 2, 5, 9, PEAU2)
    d.ell(0, 0, 28, 36, PEAU, PEAU2, 1.5)
    if femme: d.path("M-29,-4Q-26,-38 0,-38Q26,-38 29,-4Q22,-26 0,-27Q-22,-26 -29,-4Z", V2)
    else:
        d.path("M-29,-4Q-30,-38 0,-39Q30,-38 29,-4Q26,-20 18,-22H-18Q-26,-20 -29,-4Z", ENC)
        if calotte: d.path("M-28,-18Q-26,-44 0,-44Q26,-44 28,-18Q0,-26 -28,-18Z", BL, GR, 1.5)
    return d.fin()

def profil(d, x, y, k=1, m=False, habit=VERT, calotte=True):
    """Tête de profil tournée vers la gauche."""
    d.g(x, y, 0, k, -k if m else k)
    d.path("M-26,112Q-30,66 4,52L34,50Q62,62 64,112Z", habit).path("M0,22L4,58Q18,66 34,54L30,14Z", PEAU2)
    d.path("M-22,-26Q-31,-10 -29,-4L-37,8Q-37,12 -30,13L-31,20L-28,24L-29,33Q-26,40 -12,38Q6,36 14,20Q34,14 30,-14Q24,-44 -4,-42Q-18,-40 -22,-26Z", PEAU, PEAU2, 1.5)
    d.path("M-22,-26Q-16,-44 4,-43Q34,-38 32,-6Q30,12 20,20L14,4Q14,-14 2,-20Q-10,-24 -22,-26Z", ENC)
    if calotte: d.path("M-24,-24Q-16,-50 6,-48Q30,-44 33,-20Q6,-34 -24,-24Z", BL, GR, 1.5)
    return d.ell(12, 2, 5, 8, PEAU, PEAU2, 1.5).fin()

def filet(d, x, y, h, w=9): return d.line([(x, y), (x, y + h)], EAU, w).line([(x - w * .2, y + 3), (x - w * .2, y + h - 6)], EAU2, w * .25)
def robinet(d, x, y, k=1): return d.g(x, y, 0, k).path("M40,-22H0Q-16,-22 -16,-6V4H-2V-6H40Z", GR, ENC, 1.5).rec(10, -34, 8, 12, GR, 2, ENC, 1.5).rec(0, -40, 28, 7, OR, 3).fin()
def aiguiere(d, x, y, k=1, r=0, m=False): return d.g(x, y, r, k, -k if m else k).path("M-16,-20Q-26,6 -14,26H14Q26,6 16,-20Z", OR).path("M-16,-4L-38,-22L-42,-18L-17,12Z", OR).path("M16,-12Q40,-12 32,8Q28,18 16,16", None, OR, 5).rec(-12, -32, 24, 12, OR, 3).cir(0, -36, 5, OR).line([(-15, 4), (15, 4)], OR2, 2).fin()
def bassin(d, x, y, w=90, c=GR): return d.path(f"M{x-w/2},{y}H{x+w/2}Q{x+w*.42},{y+30} {x+w*.2},{y+32}H{x-w*.2}Q{x-w*.42},{y+30} {x-w/2},{y}Z", c, ENC, 1.5).ell(x, y, w / 2, 7, EAU2, ENC, 1.5)

def debout(d, x, y, k=1, c=BL, pose="bas", femme=False, dos=False, tete=ENC):
    """Silhouette debout, pieds en (x, y). pose : bas, croises, leves, dua."""
    d.g(x, y, 0, k); b = GR if c == BL else c
    d.path("M-11,-64Q-17,-30 -15,-2H15Q17,-30 11,-64Q0,-70 -11,-64Z", c, b if c == BL else None, 1.3 if c == BL else 0)
    ombre = GR if c == BL else (V2 if c == VERT else VERT)
    if pose == "bas": d.line([(-12, -60), (-17, -34)], c, 7).line([(12, -60), (17, -34)], c, 7).cir(-17, -31, 3, PEAU).cir(17, -31, 3, PEAU)
    if pose == "croises": d.path("M-12,-60L-14,-46L3,-44M12,-60L14,-46L-3,-42", None, ombre, 5).cir(0, -44, 3.6, PEAU)
    if pose == "leves": d.path("M-12,-60L-19,-52L-15,-76M12,-60L19,-52L15,-76", None, ombre, 5).cir(-14.5, -79, 3.6, PEAU).cir(14.5, -79, 3.6, PEAU)
    if pose == "dua": d.path("M-12,-60L-15,-48L-6,-56M12,-60L15,-48L6,-56", None, ombre, 5).cir(-5, -58, 3.4, PEAU).cir(5, -58, 3.4, PEAU)
    if femme: d.path("M0,-92C-14,-92 -12,-74 -15,-58Q0,-50 15,-58C12,-74 14,-92 0,-92Z", V2 if c != V2 else VERT); 
    d.cir(0, -78, 8.5 if not femme else 7, tete if dos else PEAU)
    if not femme and not dos: d.path("M-8.6,-78Q-9,-88 0,-88Q9,-88 8.6,-78Q4,-83 0,-83Q-4,-83 -8.6,-78Z", tete)
    return d.fin()
def ihram(d, x, y, k=1, pose="bas", droite=False):
    debout(d, x, y, k, BL, pose); d.g(x, y, 0, k).path("M-11,-34H11", None, GR, 1.3)
    if droite: d.path("M11,-64Q4,-50 -12,-46L-11,-64Z", PEAU).path("M11,-64Q4,-50 -12,-46", None, GR, 1.3)
    else: d.path("M-10,-62Q2,-50 12,-48", None, GR, 1.3)
    return d.fin()

def kaaba(d, x, y, k=1):
    """Base centrée en (x, y). Pierre noire à l'angle avant, porte sur la face de droite."""
    d.g(x, y, 0, k).poly([(-46, -8), (6, 0), (6, -84), (-46, -80)], ENC).poly([(6, 0), (42, -12), (42, -82), (6, -84)], "#1B2621").poly([(-46, -80), (-8, -88), (42, -82), (6, -84)], "#3B4A44")
    d.poly([(-46, -66), (6, -69), (6, -58), (-46, -56)], OR).poly([(6, -69), (42, -68), (42, -59), (6, -58)], "#9A7C48").poly([(15, -13), (25, -16), (25, -46), (15, -45)], OR)
    return d.cir(5, -22, 5, GR, BL, 1.5).fin()
def coupole(d, x, y, k=1, c=V3, c2=V2):
    d.g(x, y, 0, k).rec(-40, -40, 80, 40, c).path("M-26,-40Q-30,-72 0,-86Q30,-72 26,-40Z", c2).line([(0, -86), (0, -96)], OR, 2.5).croissant(0, -101, 5)
    for i in (-26, 0, 26): d.path(f"M{i-7},0V-18Q{i-7},-26 {i},-30Q{i+7},-26 {i+7},-18V0Z", VERT)
    return d.fin()
def minaret(d, x, y, k=1, c=V3): return d.g(x, y, 0, k).rec(-8, -110, 16, 110, c).rec(-12, -82, 24, 6, V2, 1).rec(-12, -114, 24, 6, V2, 1).path("M-8,-114Q-9,-126 0,-136Q9,-126 8,-114Z", V2).line([(0, -136), (0, -143)], OR, 2).fin()
def tente(d, x, y, k=1): return d.g(x, y, 0, k).poly([(-34, 0), (-28, -26), (0, -52), (28, -26), (34, 0)], BL, GR, 1.5).poly([(-28, -26), (0, -52), (28, -26)], V3).poly([(-8, 0), (0, -24), (8, 0)], V2).fin()
def colline(d, pts, c=OR2): return d.path(pts, c)
def sol(d, y, c=OR2): return d.path(f"M0,{y}H{L}V{H-14}a14,14 0 0,1 -14,14H14a14,14 0 0,1 -14,-14Z", c)
def ciel(d, c=V3, h=H): return d.path(f"M14,0H{L-14}a14,14 0 0,1 14,14V{h}H0V14a14,14 0 0,1 14,-14Z", c)
def nuit(d): return d.path(f"M14,0H{L-14}a14,14 0 0,1 14,14V{H-14}a14,14 0 0,1 -14,14H14a14,14 0 0,1 -14,-14V14a14,14 0 0,1 14,-14Z", "#16352B")
def corps(d, x, y, k=1, w=170, tissu=BL):
    """Défunt entièrement couvert d'un tissu, sans aucun détail du corps."""
    return d.g(x, y, 0, k).path(f"M{-w/2},0Q{-w/2-2},-20 {-w/2+20},-21Q{-w/2+36},-22 {-w/2+44},-15Q{-w*.1},-27 {w*.2},-18Q{w/2-14},-16 {w/2-10},-22Q{w/2},-24 {w/2},0Z", tissu, GR, 1.6).path(f"M{-w*.2},-12Q0,-16 {w*.18},-8", None, GR, 1.3).fin()
def table(d, x, y, w=210): return d.rec(x - w / 2, y, w, 9, BRUN, 3).rec(x - w / 2 + 14, y + 9, 8, 38, BRUN).rec(x + w / 2 - 22, y + 9, 8, 38, BRUN)
def piece(d, x, y, r=13, c=OR): return d.cir(x, y, r, c, "#8F7038", 1.5).cir(x, y, r * .68, None, IV, 1.3).etoile(x, y, r * .38, IV)
def pile(d, x, y, n, r=14, c=OR):
    for i in range(n): d.path(f"M{x-r},{y-i*7}v-6h{2*r}v6a{r},{f(r*.32)} 0 0,1 {-2*r},0Z", c, "#8F7038", 1.2).ell(x, y - i * 7 - 6, r, r * .32, OR2 if c == OR else IV, "#8F7038", 1.2)
    return d
def fiche(d, x, y, w, h, n=3, ok=(True, True, True), pas=26):
    d.rec(x, y, w, h, BL, 8, GR, 1.6).rec(x + w / 2 - 20, y - 7, 40, 14, OR, 5)
    for i in range(n):
        yy = y + 28 + i * pas
        d.coche(x + 22, yy, 7, V2, 4) if ok[i] else d.croix(x + 22, yy, 5.5, ROU, 4)
        d.line([(x + 42, yy), (x + w - 18 - (i % 2) * 14, yy)], GR, 5)
    return d
def main_paume(d, x, y, r=0, k=1, m=False): return main_(d, x, y, r, k, m)
def betail(d, x, y, k=1, c=ENC, cornes=False):
    d.g(x, y, 0, k).path("M-20,-18Q-22,-32 -8,-32H14L20,-46Q22,-52 30,-48L40,-42Q42,-36 34,-35L28,-34L24,-20V0H18V-14H-10V0H-16V-14Q-20,-14 -20,-18Z", c)
    if cornes: d.path("M22,-49Q14,-58 20,-66M27,-50Q24,-60 32,-66", None, c, 3)
    return d.fin()
