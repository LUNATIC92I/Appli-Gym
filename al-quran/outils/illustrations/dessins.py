"""Usage : python3 dessins.py DOSSIER_DRAWABLE [DOSSIER_SVG]. Une fonction par illustration du guide pratique."""
import os, sys
from figures import *
D = {}
def dessin(fn): D[fn.__name__] = fn; return fn
def nouv(): return Dessin()

# Petites ablutions
@dessin
def w_water():
    d = nouv(); robinet(d, 150, 62, 1.5); filet(d, 136, 70, 76, 12); bassin(d, 136, 146, 150); aiguiere(d, 272, 140, 1.5); d.coche(66, 60, 14); d.goutte(84, 110, 7); d.goutte(196, 118, 6); return d
@dessin
def w_heart():
    d = nouv(); buste(d, 180, 78, 1.25); d.path("M180,196C150,174 152,152 168,152Q177,152 180,162Q183,152 192,152C208,152 210,174 180,196Z", OR, IV, 2)
    for a in ((106, 150, 122, 158), (100, 176, 118, 176), (254, 150, 238, 158), (260, 176, 242, 176)): d.line([a[:2], a[2:]], OR, 4)
    return d
@dessin
def w_bismillah():
    d = nouv(); profil(d, 116, 84, 1.25, True); d.rec(188, 44, 140, 62, VERT, 14).poly([(192, 84), (172, 98), (204, 100)], VERT)
    d.etoile(258, 75, 18, OR).etoile(258, 75, 9, IV).line([(206, 75), (228, 75)], IV, 4).line([(288, 75), (310, 75)], IV, 4)
    filet(d, 262, 128, 40, 8); main_(d, 226, 206, 50, .62, serre=True, bras=14); main_(d, 300, 206, -50, .62, True, serre=True, bras=14); return d
@dessin
def w_hands():
    d = nouv(); robinet(d, 194, 44, 1.35); filet(d, 182, 52, 50, 11); main_(d, 132, 158, 58, 1.25, serre=True); main_(d, 232, 158, -58, 1.25, True, serre=True)
    for x, y in ((150, 176), (180, 186), (214, 178)): d.goutte(x, y, 6)
    d.fleche(120, 86, 156, 88, 138, 72).fleche(246, 88, 210, 90, 228, 74); d.pastille(320, 40, 3); return d
@dessin
def w_mouth():
    d = nouv(); profil(d, 230, 78, 1.4); main_(d, 104, 168, 52, 1.15, serre=True); d.path("M134,122Q152,112 172,118Q170,136 150,138Q138,136 134,122Z", EAU).goutte(176, 146, 6).goutte(158, 158, 5)
    d.fleche(140, 96, 178, 104, 158, 88); d.pastille(320, 40, 3); return d
@dessin
def w_nose():
    d = nouv(); profil(d, 236, 82, 1.4); main_(d, 96, 160, 58, 1.1, serre=True); d.path("M124,112Q148,96 170,98Q166,114 146,122Q130,124 124,112Z", EAU)
    d.fleche(134, 82, 176, 84, 154, 68); d.path("M172,112Q158,134 164,158", None, EAU, 4).goutte(164, 176, 6).goutte(150, 150, 5); d.pastille(320, 40, 3); return d
@dessin
def w_face():
    d = nouv(); buste(d, 180, 88, 1.3, calotte=False); d.path("M150,60Q180,40 210,60Q222,100 208,122Q180,144 152,122Q138,100 150,60Z", EAU2, None, 0, .75)
    main_(d, 112, 144, 24, 1.05, serre=True); main_(d, 248, 144, -24, 1.05, True, serre=True)
    for x, y in ((166, 74), (192, 92), (174, 112), (200, 118), (180, 152), (158, 146)): d.goutte(x, y, 5)
    d.pastille(320, 40, 3); return d
@dessin
def w_arms():
    d = nouv(); d.g(60, 146, 80, 1.35)
    for c, w in ((PEAU2, 3), (PEAU, 0)): d.line([(0, -160), (0, -56)], c, 21 + w)
    d.fin()
    main_(d, 246, 114, 80, 1.3, bras=130, serre=True); d.line([(54, 148), (96, 140)], VERT, 40)
    filet(d, 214, 40, 60, 10); robinet(d, 224, 34, 1.1); main_(d, 150, 206, 10, 1.05, True, serre=True, bras=20)
    d.fleche(268, 166, 178, 182, 224, 184); d.goutte(206, 152, 6).goutte(232, 150, 5); d.path("M112,108V162", None, OR, 3); d.pastille(326, 40, 3); return d
@dessin
def w_head():
    d = nouv(); profil(d, 176, 104, 1.45, calotte=False); main_(d, 128, 74, 36, .85, serre=True, bras=20); main_(d, 252, 92, -58, .85, True, serre=True, bras=20)
    d.fleche(142, 34, 236, 52, 196, 14).fleche(222, 74, 156, 54, 192, 48, V2); d.goutte(116, 40, 5).goutte(262, 48, 5); d.pastille(326, 40, 1); return d
@dessin
def w_ears():
    d = nouv(); d.g(180, 108, 0, 1.2).path("M-6,-78C-62,-80 -66,-14 -38,14C-26,30 -34,52 -10,66C16,78 34,54 32,34C32,18 52,2 50,-28C48,-62 22,-78 -6,-78Z", PEAU, PEAU2, 2).path("M-32,-22C-34,-54 -6,-62 12,-52C34,-40 32,-8 16,6C6,16 12,28 2,38M-14,-14C-10,-34 10,-34 12,-18C14,-4 -4,0 -4,14", None, PEAU2, 5).fin()
    d.g(292, 176, -62, 1.2)
    for c, w in ((PEAU2, 3), (PEAU, 0)): d.line([(0, 60), (0, 0)], c, 30 + w).line([(-8, -4), (-8, -64)], c, 13 + w).line([(8, -2), (26, -28)], c, 13 + w)
    d.fin(); d.fleche(148, 30, 232, 84, 226, 26, V2).goutte(108, 150, 6); d.pastille(326, 40, 1); return d
@dessin
def w_feet():
    d = nouv(); d.path("M150,22V104Q150,120 128,128L78,146Q58,154 62,170H196Q208,170 206,148L204,22Z", PEAU, PEAU2, 2); d.path("M140,8H216V52Q178,62 140,52Z", VERT)
    for i, x in enumerate((70, 84, 97, 109)): d.path(f"M{x},{158-i*3}v8", None, PEAU2, 2)
    d.path("M150,112Q178,126 205,112", None, OR, 3).cir(182, 112, 6, None, PEAU2, 2)
    main_(d, 40, 118, 60, .9, serre=True, bras=10); aiguiere(d, 290, 70, 1.2); d.path("M242,46Q206,62 196,96", None, EAU, 8).path("M100,142Q92,160 60,174", None, EAU, 4)
    d.path("M40,186Q70,176 110,186T180,186T250,186", None, EAU, 5); d.goutte(236, 118, 6); d.pastille(326, 178, 3); return d
@dessin
def w_order():
    d = nouv(); X = (54, 138, 222, 306)
    for i, x in enumerate(X):
        d.cir(x, 100, 36, BL, OR, 2.5); d.pastille(x, 158, i + 1, 13)
        if i < 3: d.fleche(x + 40, 100, x + 47, 100, c=V2, w=3, t=7)
    d.ell(35, 100, 4, 6, PEAU2).ell(73, 100, 4, 6, PEAU2).ell(54, 100, 18, 23, PEAU, PEAU2, 1.5).path("M36,98Q35,75 54,75Q73,75 72,98Q68,87 54,87Q40,87 36,98Z", ENC).goutte(48, 104, 3.5).goutte(60, 108, 3.5); d.g(138, 110, 0, .5); main_(d, 0, 0, 0, 1, bras=6, serre=True); d.fin()
    d.ell(222, 102, 18, 22, PEAU, PEAU2, 1.5).path("M203,102Q202,76 222,76Q242,76 241,102Q236,90 222,90Q208,90 203,102Z", ENC); d.fleche(206, 72, 240, 74, 222, 58, OR, 3.5, 7)
    d.path("M302,74V98Q302,104 292,107Q282,110 282,120H326V74Z", PEAU, PEAU2, 1.5); d.path("M54,44Q180,14 306,44", None, V2, 3); return d
@dessin
def w_dua():
    d = nouv(); d.path("M180,6V26M130,14L138,32M230,14L222,32", None, OR, 4); main_(d, 138, 142, 10, 1.45, serre=True); main_(d, 222, 142, -10, 1.45, True, serre=True); d.etoile(180, 56, 14); return d
@dessin
def w_cancel():
    d = nouv(); d.croissant(82, 70, 24, V2); d.path("M112,50H126L112,66H126M134,36H144L134,48H144", None, V2, 4); d.rec(42, 118, 90, 46, V3, 10).rec(42, 146, 90, 18, VERT, 6).ell(66, 120, 18, 10, BL, GR, 1.5)
    d.rec(206, 44, 104, 120, BL, 8, GR, 2).ell(258, 126, 26, 18, V3, V2, 3).path("M232,126V90Q232,82 240,82H276Q284,82 284,90V126", V3, V2, 3).goutte(258, 70, 7)
    d.interdit(56, 34, 15).interdit(322, 44, 15); d.path("M60,190H300", None, OR, 3); return d
@dessin
def w_ok():
    d = nouv(); d.cir(82, 96, 46, BL, OR, 2.5).cir(180, 96, 46, BL, OR, 2.5).cir(278, 96, 46, BL, OR, 2.5)
    d.path("M64,86H100L96,120H68Z", V2).path("M100,92Q114,94 98,110", None, V2, 4).path("M74,78Q70,70 76,62M88,78Q84,70 90,62", None, GR, 3)
    d.g(180, 116, 0, .62); debout(d, 0, 26, 1.1, VERT, "bas"); d.fin(); d.path("M152,132H208", None, GR, 3); d.path("M258,120Q254,84 278,76Q304,84 298,120Z", PEAU, PEAU2, 1.5).rec(262, 96, 34, 12, BL, 3, GR, 1.5)
    for x in (82, 180, 278): d.cir(x, 164, 15, V2).coche(x, 164, 7, IV, 4)
    return d
@dessin
def w_check():
    d = nouv(); d.path("M108,20V104Q108,118 88,126L46,142Q30,148 33,162H152Q162,162 160,144L158,20Z", EAU2, EAU, 2); d.path("M128,126Q150,112 158,128Q160,146 150,158Q128,154 128,126Z", PEAU, ROU, 3); d.cir(143, 137, 32, None, OR, 5).line([(166, 160), (190, 186)], OR, 9)
    fiche(d, 220, 46, 116, 112, 3, (True, True, False)); return d
@dessin
def t_earth():
    d = nouv(); sol(d, 156); d.path("M0,156Q60,140 120,152T240,150T360,152V164H0Z", OR); main_(d, 86, 128, 180, 1.05, serre=True, bras=20); main_(d, 142, 128, 180, 1.05, True, serre=True, bras=20)
    for x, y in ((40, 176), (110, 186), (180, 178), (230, 192), (300, 180), (330, 196)): d.cir(x, y, 3, BRUN)
    buste(d, 268, 66, .78, calotte=False); main_(d, 238, 104, 26, .6, serre=True, bras=20); main_(d, 298, 104, -26, .6, True, serre=True, bras=20); d.fleche(174, 116, 210, 84, 184, 86)
    d.g(28, 40, 0, 1).goutte(0, 0, 10, GR).line([(-14, 14), (14, -18)], ROU, 4).fin(); return d

# Grandes ablutions
def douche(d, x, y, k=1): d.g(x, y, 0, k).path("M44,120V-20Q44,-40 24,-40H0V-26", None, GR, 7).path("M-26,-14Q-24,-28 0,-28Q24,-28 26,-14Z", GR, ENC, 1.5).fin(); return d
@dessin
def g_water():
    d = nouv(); douche(d, 176, 56, 1.3)
    for i, x in enumerate(range(148, 208, 10)): d.line([(x, 46), (x - 14 + i * 6, 172)], EAU, 3.4)
    d.rec(88, 178, 184, 14, GR, 7); d.rec(292, 60, 34, 96, VERT, 5).rec(292, 76, 34, 8, OR); aiguiere(d, 60, 152, 1.2); d.goutte(110, 80, 9).goutte(250, 104, 7); return d
@dessin
def g_when():
    d = nouv(); d.rec(48, 44, 118, 128, BL, 10, GR, 2).path("M48,72V54a10,10 0 0,1 10,-10H156a10,10 0 0,1 10,10V72Z", VERT)
    for j in range(3):
        for i in range(4): d.cir(68 + i * 26, 92 + j * 26, 7, OR if (i, j) in ((1, 1), (2, 1)) else V3)
    d.fleche(180, 108, 212, 108); d.g(276, 108, 0, 1).goutte(0, 6, 42, EAU).goutte(-10, 14, 15, EAU2).fin(); return d
@dessin
def g_check():
    d = nouv(); fiche(d, 52, 48, 140, 122, 3, (True, True, True), 30); d.goutte(268, 118, 40, EAU).goutte(258, 126, 14, EAU2); d.cir(306, 158, 18, V2).coche(306, 158, 8, IV, 4); return d
@dessin
def g_list():
    d = nouv(); d.rec(36, 40, 136, 140, BL, 10, VERT, 3).rec(188, 40, 136, 140, BL, 10, OR, 3).rec(36, 40, 136, 30, VERT, 8).rec(188, 40, 136, 30, OR, 8)
    d.etoile(104, 55, 10, IV).etoile(256, 55, 10, None, IV, 2.5)
    for i in range(3): d.cir(58, 94 + i * 28, 8, VERT).line([(78, 94 + i * 28), (150, 94 + i * 28)], GR, 5); d.cir(210, 94 + i * 28, 7, None, OR, 3).line([(230, 94 + i * 28), (302, 94 + i * 28)], GR, 5)
    return d
@dessin
def g_wash():
    d = nouv(); aiguiere(d, 230, 62, 1.35); d.path("M178,36Q150,60 148,104", None, EAU, 9); main_(d, 96, 178, 66, 1.1, True, serre=True, bras=30); bassin(d, 178, 164, 130)
    d.rec(278, 118, 56, 40, V3, 6, V2, 2).path("M278,132H334", None, V2, 2); d.goutte(168, 136, 6).goutte(130, 122, 5); return d
@dessin
def g_head():
    d = nouv(); profil(d, 186, 104, 1.35, calotte=False); aiguiere(d, 262, 48, 1.15, -28); d.path("M206,18Q178,22 170,48", None, EAU, 9).path("M150,58Q132,84 136,124M184,48Q236,60 234,122", None, EAU, 5)
    main_(d, 112, 106, 48, .9, serre=True, bras=20); d.goutte(130, 150, 6).goutte(242, 146, 6); d.pastille(326, 178, 3); return d
@dessin
def g_body():
    d = nouv(); douche(d, 176, 44, 1.1); d.path("M130,82Q180,62 230,82L236,200H124Z", V3).path("M130,82Q180,62 230,82", None, V2, 3)
    for x in (142, 160, 178, 196, 214): d.line([(x, 88), (x, 194)], V2, 1.6)
    d.cir(180, 58, 17, PEAU, PEAU2, 1.5).path("M163,56Q163,38 180,38Q197,38 197,56Q180,46 163,56Z", ENC)
    for x in (150, 168, 188, 206): d.goutte(x, 44 + (x % 5) * 3, 4)
    d.pastille(284, 104, 1).fleche(268, 126, 268, 166, c=OR); d.pastille(76, 104, 2, fond=OR).fleche(92, 126, 92, 166, c=OR); return d
@dessin
def g_calendar():
    d = nouv(); d.rec(110, 34, 140, 150, BL, 12, GR, 2).path("M110,66V46a12,12 0 0,1 12,-12H238a12,12 0 0,1 12,12V66Z", V2).rec(136, 24, 8, 20, ENC, 4).rec(216, 24, 8, 20, ENC, 4)
    for j in range(4):
        for i in range(5): d.cir(130 + i * 25, 86 + j * 24, 7.5, OR if 4 <= j * 5 + i <= 10 else V3)
    d.goutte(292, 116, 20).coche(292, 160, 9); d.croissant(66, 104, 22, V2); return d

# Lavage mortuaire
@dessin
def m_table():
    d = nouv(); d.path("M40,20H320", None, GR, 4).path("M44,22Q56,96 42,168H78Q70,96 82,22ZM316,22Q304,96 318,168H282Q290,96 278,22Z", V3); table(d, 180, 112, 180); d.rec(110, 98, 140, 14, BL, 5, GR, 1.5); aiguiere(d, 128, 176, .8); bassin(d, 208, 160, 60); return d
@dessin
def m_dignity():
    d = nouv(); table(d, 180, 136); corps(d, 180, 136, 1.05); d.path("M180,18C146,18 130,40 130,62Q154,84 180,92Q206,84 230,62C230,40 214,18 180,18Z", V3, V2, 2); d.path("M180,76C162,62 162,46 172,46Q178,46 180,52Q182,46 188,46C198,46 198,62 180,76Z", OR); return d
@dessin
def m_people():
    d = nouv(); d.line([(180, 34), (180, 186)], GR, 3); debout(d, 60, 178, 1.35, VERT); debout(d, 118, 178, 1.35, V2); debout(d, 242, 178, 1.35, VERT, femme=True); debout(d, 300, 178, 1.35, V2, femme=True); return d
@dessin
def m_cover():
    d = nouv(); table(d, 180, 140, 230); corps(d, 180, 140, 1.1, 180); d.path("M150,126Q190,102 236,122L240,146H146Z", V2).path("M158,132Q192,114 230,130", None, V3, 2.5); d.fleche(192, 56, 192, 106, c=OR); d.path("M150,40H236V54H150Z", V2); return d
@dessin
def m_water():
    d = nouv(); table(d, 170, 142, 230); corps(d, 170, 142, 1.1, 180); aiguiere(d, 286, 56, 1.25); d.path("M236,32Q214,56 212,112", None, EAU, 8); d.goutte(196, 104, 5).goutte(228, 110, 5); main_(d, 60, 78, 128, .85, serre=True, bras=14, peau=BL); return d
@dessin
def m_wash():
    d = nouv(); table(d, 180, 142, 230); corps(d, 180, 142, 1.1, 180); d.pastille(92, 78, 1).pastille(180, 70, 2).pastille(262, 78, 3); d.fleche(110, 72, 162, 66, 136, 58).fleche(198, 66, 244, 72, 222, 58); d.path("M80,192Q120,182 160,192T240,192T300,192", None, EAU, 5)
    for x in (92, 180, 262): d.goutte(x, 108, 5)
    return d
@dessin
def m_camphor():
    d = nouv(); bassin(d, 142, 128, 160); d.ell(142, 128, 50, 4, BL); aiguiere(d, 284, 128, 1.2)
    for x, y in ((112, 66), (134, 48), (154, 70), (172, 54)): d.poly([(x, y - 7), (x + 7, y), (x, y + 7), (x - 7, y)], BL, V2, 2)
    d.fleche(142, 84, 142, 114, c=OR); d.path("M232,40Q250,20 262,46Q250,58 232,40Z", V2).path("M240,42L268,58", None, V2, 2.5); return d
@dessin
def m_towel():
    d = nouv(); table(d, 180, 142, 230); corps(d, 180, 142, 1.1, 180); d.path("M118,100Q150,84 184,98L190,126Q150,112 114,126Z", OR2, OR, 2); main_(d, 140, 66, 172, .8, serre=True, bras=16); d.rec(262, 44, 62, 40, OR2, 6, OR, 2).path("M262,56H324M262,68H324", None, OR, 2); d.fleche(200, 88, 236, 98, 220, 84); return d
@dessin
def m_shroud():
    d = nouv()
    for i, c in enumerate((BL, "#F1EBDB", BL)): d.poly([(60 + i * 18, 60 + i * 20), (284 + i * 8, 48 + i * 20), (310 - i * 6, 134 + i * 12), (44 + i * 20, 146 + i * 12)], c, GR, 2)
    d.pastille(84, 48, 1, 12).pastille(180, 40, 2, 12).pastille(276, 34, 3, 12); d.path("M112,178H270", None, OR, 4); return d
@dessin
def m_wrap():
    d = nouv(); d.path("M52,130Q48,92 92,90Q110,90 120,98Q180,82 236,96Q286,94 306,106Q318,130 304,144Q180,164 74,150Q54,146 52,130Z", BL, GR, 2)
    for x in (112, 182, 262): d.path(f"M{x},92Q{x+8},122 {x-2},154", None, OR, 5).path(f"M{x},92q-10,-12 -4,-16M{x},92q8,-12 12,-8", None, OR, 3.5)
    d.path("M130,112Q180,104 240,114", None, GR, 2); d.path("M40,176H320", None, GR, 3); return d

# Prière funéraire
def cercueil(d, x, y, k=1): return d.g(x, y, 0, k).rec(-52, -6, 104, 6, BRUN, 2).path("M-48,-6V-20Q0,-34 48,-20V-6Z", VERT).path("M-48,-14H48", None, OR, 2.5).fin()
@dessin
def j_rows():
    d = nouv(); cercueil(d, 180, 54, 1.05); debout(d, 180, 116, .72, BL, "croises", dos=True)
    for j, (y, n, k) in enumerate(((156, 7, .62), (184, 8, .66), (212, 9, .7))):
        for i in range(n): debout(d, 180 + (i - (n - 1) / 2) * 38, y, k * .8, (VERT, V2, BL)[(i + j) % 3], "croises", dos=True)
    return d
@dessin
def j_check():
    d = nouv(); fiche(d, 48, 46, 130, 122, 3, (True, True, True), 30); d.path("M212,150H328V160H212Z", OR); d.path("M222,150V96Q222,60 270,50Q318,60 318,96V150Z", V3, V2, 3).path("M246,150V108Q246,86 270,78Q294,86 294,108V150Z", VERT); d.goutte(236, 184, 7).goutte(256, 184, 7).goutte(276, 184, 7); return d
@dessin
def j_imam():
    d = nouv(); d.line([(180, 26), (180, 196)], GR, 3)
    for x, off, fem in ((92, -34, False), (268, 0, True)):
        d.g(x, 82, 0, .92); corps(d, 0, 0, 1, 140, BL if not fem else V3); d.fin(); d.rec(x - 70, 82, 140, 6, BRUN, 2); debout(d, x + off, 188, 1.05, VERT, "croises", dos=True); d.path(f"M{x+off},{96}V{88}", None, OR, 3)
    d.pastille(92, 40, 1, 12).pastille(268, 40, 2, 12, OR); return d
def takbir(n, pose, extra=None):
    d = nouv(); cercueil(d, 270, 178, 1.1); debout(d, 128, 192, 1.75, VERT, pose); d.pastille(48, 48, n, 24)
    for i in range(4): d.cir(228 + i * 26, 54, 9, OR if i < n else None, OR, 2.5)
    if extra: extra(d)
    return d
@dessin
def j_t1(): return takbir(1, "leves", lambda d: (d.fleche(82, 122, 86, 78, 74, 100), d.fleche(174, 122, 170, 78, 182, 100), d.path("M238,88H302V126H238Z", BL, GR, 2), d.line([(270, 88), (270, 126)], GR, 2), d.path("M246,100H262M246,110H262M278,100H294M278,110H294", None, V2, 3)))
@dessin
def j_t2(): return takbir(2, "croises", lambda d: (d.rec(220, 82, 104, 46, V3, 12), d.etoile(272, 105, 15, OR), d.path("M232,105H246M298,105H312", None, V2, 3)))
@dessin
def j_t3(): return takbir(3, "croises", lambda d: (d.g(272, 112, 0, .5), main_(d, -26, 0, 24, 1, serre=True, bras=4), main_(d, 26, 0, -24, 1, True, serre=True, bras=4), d.fin()))
@dessin
def j_t4(): return takbir(4, "croises", lambda d: (d.path("M224,92H318M238,108H304M254,124H288", None, V2, 5),))
@dessin
def j_salam():
    d = nouv(); profil(d, 180, 82, 1.35, True, calotte=True); d.fleche(150, 26, 252, 38, 206, 2).fleche(130, 32, 78, 64, 92, 32, V2); d.pastille(300, 66, 1).pastille(52, 92, 2, fond=V2); return d
@dessin
def j_child():
    d = nouv(); d.g(180, 92, 0, .62); cercueil(d, 0, 0, 1.2); d.fin(); d.path("M150,40Q180,22 210,40", None, OR, 3).etoile(180, 26, 9)
    for i in range(3): debout(d, 104 + i * 76, 194, 1.05, (VERT, BL, V2)[i], "croises", dos=True)
    return d
@dessin
def j_absent():
    d = nouv(); d.cir(180, 214, 120, V3).path("M96,130Q180,88 264,130M66,176Q180,128 294,176M180,94V214", None, V2, 2.5); cercueil(d, 296, 74, .7)
    for i in range(4): debout(d, 48 + i * 30, 186 - i * 10, .72, (VERT, BL)[i % 2], "croises", dos=True)
    d.path("M156,96Q206,40 250,54", None, OR, 3.5).path("M150,104l10,-2l-4,-9Z", OR, OR, 2); return d
@dessin
def j_late():
    d = nouv(); cercueil(d, 100, 52, .85)
    for i in range(4): debout(d, 40 + i * 40, 140, .85, (VERT, BL)[i % 2], "croises", dos=True)
    debout(d, 296, 186, 1.15, V2, "bas"); d.fleche(268, 150, 206, 128, 232, 128); d.cir(300, 48, 24, BL, OR, 3).path("M300,34V48L310,54", None, VERT, 3.5)
    for i in range(4): d.cir(56 + i * 28, 178, 9, OR if i < 2 else None, OR, 2.5)
    return d
@dessin
def j_burial():
    d = nouv(); sol(d, 128, V3); d.path("M124,128V184H252V128Z", BRUN).rec(138, 160, 100, 14, BL, 6, GR, 1.5); d.path("M252,128Q286,92 320,128Z", BRUN); debout(d, 60, 128, 1.05, VERT, "dua"); debout(d, 100, 128, 1.05, BL, "dua"); d.path("M300,40V24M280,46L270,34M320,46L330,34", None, OR, 3).cir(300, 58, 13, OR); return d

# Hajj et Oumrah
@dessin
def h_bag():
    d = nouv(); d.path("M150,64V50Q150,36 164,36H196Q210,36 210,50V64", None, ENC, 6).rec(104, 64, 152, 112, VERT, 14).rec(104, 92, 152, 10, OR).rec(168, 86, 24, 22, OR2, 4, ENC, 1.5).rec(126, 176, 16, 9, ENC, 3).rec(218, 176, 16, 9, ENC, 3)
    d.rec(276, 98, 52, 70, V2, 6).cir(302, 128, 13, None, OR2, 2.5).path("M289,128H315M302,115V141", None, OR2, 1.8); d.rec(36, 112, 46, 56, BL, 5, GR, 2).path("M46,126H72M46,138H72M46,150H64", None, GR, 3); return d
@dessin
def h_check():
    d = nouv(); fiche(d, 44, 42, 136, 130, 3, (True, True, True), 32); kaaba(d, 262, 170, 1.15); return d
@dessin
def h_types():
    d = nouv()
    for i, x in enumerate((66, 180, 294)): d.rec(x - 48, 40, 96, 138, BL, 10, (VERT, OR, V2)[i], 3).pastille(x, 40, i + 1, 13, (VERT, OR, V2)[i])
    kaaba(d, 296, 140, .62); kaaba(d, 160, 118, .4); kaaba(d, 202, 118, .4); d.path("M148,134Q180,150 212,134", None, OR, 4); kaaba(d, 46, 118, .4); kaaba(d, 88, 118, .4); d.fleche(48, 136, 86, 136, c=VERT, w=3.5)
    for x, n in ((66, 2), (180, 2), (294, 1)): [d.cir(x - (n - 1) * 8 + j * 16, 162, 5, OR) for j in range(n)]
    return d
@dessin
def h_miqat():
    d = nouv(); kaaba(d, 182, 130, .62); d.cir(180, 106, 80, None, V2, 2.5)
    for x, y in ((180, 26), (252, 72), (248, 148), (180, 186), (104, 80)): d.path(f"M{x},{y+9}C{x-17},{y-8} {x-9},{y-24} {x},{y-24}C{x+9},{y-24} {x+17},{y-8} {x},{y+9}Z", OR, IV, 2).cir(x, y - 11, 4, IV)
    ihram(d, 316, 184, 1.05); ihram(d, 44, 184, 1.05); d.fleche(292, 142, 262, 130).fleche(66, 140, 92, 128); return d
@dessin
def h_ihram():
    d = nouv(); d.rec(44, 52, 92, 46, BL, 4, GR, 2).path("M52,64H128M52,76H128", None, GR, 1.5).rec(44, 114, 92, 46, BL, 4, GR, 2).path("M52,126H128M52,138H128", None, GR, 1.5); d.path("M56,180q12,-10 30,0ZM96,180q12,-10 30,0Z", BRUN); d.fleche(146, 108, 178, 108); ihram(d, 226, 190, 1.75); debout(d, 306, 190, 1.7, V3, femme=True); return d
@dessin
def h_forbidden():
    d = nouv()
    for x, y in ((74, 72), (180, 72), (286, 72), (127, 158), (233, 158)): d.cir(x, y, 36, BL, ROU, 3)
    d.path("M60,60L88,86M88,60L60,86", None, ENC, 4).cir(58, 90, 6, None, ENC, 3).cir(90, 90, 6, None, ENC, 3)
    d.rec(168, 66, 24, 30, V2, 5).rec(174, 54, 12, 12, OR, 2).path("M196,50l8,-5M198,58h9", None, V2, 2.5)
    d.path("M262,60L276,50Q286,58 296,50L310,60L302,72L298,69V96H274V69L270,72Z", V2); d.path("M106,166Q108,144 128,140Q150,146 148,166Q160,170 146,174H108Q94,170 106,166Z", V2)
    betail(d, 228, 178, .85, ENC, True)
    for x, y in ((74, 72), (180, 72), (286, 72), (127, 158), (233, 158)): d.line([(x - 25, y + 25), (x + 25, y - 25)], ROU, 3)
    return d
@dessin
def h_talbiya():
    d = nouv(); ihram(d, 88, 196, 1.75, "dua"); ihram(d, 150, 200, 1.4, "dua", False); debout(d, 34, 200, 1.4, V3, "dua", True)
    for r in (26, 44, 62): d.path(f"M{176+r*.72:.1f},{86-r*.7:.1f}Q{176+r*1.25:.1f},{86} {176+r*.72:.1f},{86+r*.7:.1f}", None, OR, 4.5)
    kaaba(d, 292, 172, .8); return d
def cour(d, y=120):
    ciel(d, V3, y); sol(d, y, OR2)
    for i in range(12): d.path(f"M{i*32-8},{y}V{y-26}Q{i*32+6},{y-44} {i*32+20},{y-26}V{y}Z", BL, GR, 1.3)
    return d
@dessin
def h_mosque():
    d = nouv(); ciel(d, V3, 128); sol(d, 128); minaret(d, 40, 128, .85, BL); minaret(d, 320, 128, .85, BL); minaret(d, 92, 128, .68, BL); minaret(d, 268, 128, .68, BL)
    for i in range(9): d.path(f"M{58+i*28},128V104Q{70+i*28},90 {82+i*28},104V128Z", BL, GR, 1.3)
    kaaba(d, 182, 162, 1); ihram(d, 90, 206, .8); ihram(d, 122, 210, .8); ihram(d, 270, 208, .8); debout(d, 240, 210, .78, VERT, femme=True); return d
@dessin
def h_road():
    d = nouv(); ciel(d, V3, 118); d.path("M0,118Q50,72 110,104Q170,60 240,102Q300,74 360,112V124H0Z", OR); sol(d, 118); d.path("M130,220L170,122H190L232,220Z", GR).path("M180,130V144M181,158V176M182,190V212", None, BL, 3.5); minaret(d, 150, 122, .5, BL); minaret(d, 212, 122, .5, BL); kaaba(d, 182, 126, .42)
    ihram(d, 92, 202, 1.1); debout(d, 268, 202, 1.05, VERT, femme=True); d.fleche(56, 166, 72, 134, 58, 146); return d
@dessin
def h_tawaf():
    """Vue de dessus : la Kaaba reste à gauche de celui qui tourne, donc sens contraire des aiguilles d'une montre."""
    d = nouv(); sol(d, 0) if False else None
    for r, a in ((96, .5), (74, .75), (52, 1)): d.ell(168, 110, r * 1.42, r, None, OR2, 7)
    d.g(168, 110, 0, 1).poly([(-24, -24), (24, -24), (24, 24), (-24, 24)], ENC, OR, 3).path("M-24,-24A24,20 0 0,1 24,-24", None, GR, 4).cir(24, 24, 6, GR, BL, 2).line([(24, 24), (150, 82)], V2, 2.5).fin()
    import math as m
    for r, n in ((74, 9), (96, 12)):
        for i in range(n):
            t = 2 * m.pi * i / n + (.2 if r == 74 else .05); x, y = 168 + r * 1.42 * m.cos(t), 110 + r * .98 * m.sin(t); d.cir(x, y, 6.5, BL, GR, 1.5).cir(x, y, 3, ENC)
    d.fleche(262, 128, 226, 48, 270, 74, VERT, 5, 12).fleche(112, 58, 90, 142, 72, 98, VERT, 5, 12); d.pastille(330, 36, 7, 17); return d
@dessin
def h_maqam():
    d = nouv(); kaaba(d, 180, 118, 1.05); d.path("M168,176V146Q168,130 180,124Q192,130 192,146V176Z", OR2, OR, 3).path("M180,124V116", None, OR, 3).rec(162, 176, 36, 7, OR, 2)
    ihram(d, 88, 204, 1.25, "croises"); d.g(268, 204, 0, 1.2).path("M-30,0Q-30,-22 -8,-24Q14,-26 18,-10L28,0Z", BL, GR, 1.4).cir(27, -7, 8.5, ENC).path("M-34,2H40", None, V2, 4).fin(); d.path("M60,206H116", None, V2, 4); d.pastille(326, 40, 2, 16); return d
@dessin
def h_sai():
    d = nouv(); d.path("M0,150Q8,84 48,82Q92,88 96,150Z", OR).path("M264,150Q270,88 312,82Q352,86 360,150Z", OR); sol(d, 150); d.path("M52,138H308", None, GR, 14).path("M136,138H224", None, V2, 14)
    ihram(d, 116, 140, .72); ihram(d, 180, 140, .78); ihram(d, 248, 140, .72); ihram(d, 48, 84, .7, "dua"); ihram(d, 312, 84, .7, "dua")
    d.fleche(74, 170, 286, 170, c=VERT, w=4).fleche(286, 194, 74, 194, c=OR, w=4); d.pastille(48, 182, 1, 13).pastille(312, 182, 7, 13, OR); d.path("M136,56V66M224,56V66", None, V2, 0); return d
@dessin
def h_mina():
    d = nouv(); ciel(d, V3, 110); d.path("M0,110Q60,40 130,96Q190,34 250,92Q310,50 360,100V126H0Z", OR); sol(d, 116)
    for x, y, k in ((40, 150, .8), (106, 146, .8), (172, 150, .8), (238, 146, .8), (304, 150, .8), (74, 196, 1.05), (160, 200, 1.05), (252, 196, 1.05)): tente(d, x, y, k)
    d.cir(312, 34, 12, OR); ihram(d, 322, 206, .85); return d
@dessin
def h_arafat():
    d = nouv(); ciel(d, V3, 130); d.cir(286, 40, 17, OR); d.path("M80,150Q118,64 180,54Q246,66 288,150Z", OR).rec(174, 26, 12, 32, BL, 2, GR, 1.5); sol(d, 146)
    for x, y, k in ((120, 128, .5), (146, 104, .48), (214, 102, .48), (242, 128, .5)): ihram(d, x, y, k, "dua")
    for i in range(6): ihram(d, 36 + i * 58, 206 - (i % 2) * 8, .92, "dua")
    return d
@dessin
def h_muzdalifa():
    d = nouv(); nuit(d); d.croissant(292, 46, 20)
    for x, y in ((40, 34), (92, 60), (150, 28), (206, 56), (248, 24), (330, 84), (64, 96)): d.etoile(x, y, 4.5, OR2)
    d.path("M0,130Q90,84 180,122T360,116V160H0Z", "#24493C"); d.path(f"M0,150H{L}V{H-14}a14,14 0 0,1 -14,14H14a14,14 0 0,1 -14,-14Z", "#8C7A55")
    for x, y in ((64, 178), (150, 170), (300, 184)): d.path(f"M{x-34},{y}Q{x-30},{y-15} {x-8},{y-14}Q{x+20},{y-16} {x+30},{y}Z", BL).cir(x - 38, y - 6, 7, ENC)
    ihram(d, 224, 194, .95, "croises")
    for x, y in ((196, 206), (206, 210), (186, 211), (201, 201)): d.ell(x, y, 4, 3, GR)
    return d
@dessin
def h_jamarat():
    d = nouv(); sol(d, 166); d.path("M190,166V60Q190,44 206,44H292Q308,44 308,60V166Z", GR, ENC, 1.6).path("M206,60H292M206,82H292M206,104H292M206,126H292", None, BL, 2); d.path("M168,166Q250,146 332,166Q330,184 250,186Q170,184 168,166Z", BRUN)
    ihram(d, 78, 192, 1.55, "bas"); d.path("M94,102L116,80", None, BL, 11).cir(118, 77, 6, PEAU)
    for i in range(7): d.ell(134 + (i % 4) * 14, 66 + (i // 4) * 16 - (i % 4) * 2, 4.5, 3.6, ENC)
    d.fleche(136, 100, 182, 104, 160, 90); d.pastille(330, 36, 7, 16); return d
@dessin
def h_sacrifice():
    d = nouv(); ciel(d, V3, 140); sol(d, 140); d.cir(66, 44, 16, OR)
    d.g(182, 150, 0, 1.15).path("M-46,-22Q-62,-54 -30,-58Q-20,-72 0,-64Q22,-72 32,-56Q54,-50 46,-22Q30,-10 0,-14Q-30,-10 -46,-22Z", BL, GR, 1.6)
    for x in (-32, -18, 20, 34): d.line([(x, -16), (x, 8)], ENC, 6)
    d.path("M36,-58Q40,-82 60,-80Q78,-72 76,-60Q62,-54 52,-44Z", ENC).path("M46,-74Q34,-86 26,-74Q26,-64 36,-66", None, OR, 5).fin()
    d.path("M276,150H330V162Q303,170 276,162Z", BRUN).path("M282,150Q292,136 300,148Q310,134 324,150Z", V2); return d
@dessin
def h_hair():
    d = nouv(); profil(d, 156, 88, 1.4, calotte=False); d.g(252, 74, -20, 1.3).line([(-46, -12), (14, 8)], GR, 7).line([(-46, 12), (14, -8)], GR, 7).cir(26, 13, 10, None, VERT, 5).cir(26, -13, 10, None, VERT, 5).cir(-4, 0, 3, ENC).fin()
    for x, y, r in ((214, 128, 20), (226, 146, -30), (206, 158, 50), (236, 166, 10)): d.g(x, y, r).path("M-8,0Q0,-6 8,0", None, ENC, 3.5).fin()
    return d
@dessin
def h_home():
    d = nouv(); ciel(d, V3, 150); sol(d, 150); d.path("M216,150V96L262,62L308,96V150Z", BL, GR, 2).path("M206,102L262,58L318,102", None, VERT, 7).rec(250, 114, 24, 36, V2, 3); d.path("M130,220Q150,180 214,164Q250,158 256,150H272Q270,166 236,174Q190,186 190,220Z", GR); debout(d, 98, 200, 1.4, VERT); d.rec(122, 170, 30, 26, BRUN, 4).path("M130,170V163H144V170", None, BRUN, 3.5); kaaba(d, 52, 112, .46); d.fleche(70, 74, 200, 74, 136, 30); return d

# Zakat
def balance(d, x, y, k=1, inc=0):
    d.g(x, y, 0, k).line([(0, -62), (0, 60)], OR, 6).rec(-34, 58, 68, 9, OR, 4).cir(0, -64, 7, OR).line([(-70, -50 + inc), (70, -50 - inc)], OR, 5)
    for s, i in ((-70, inc), (70, -inc)): d.path(f"M{s},{-50+i}L{s-26},{4+i}H{s+26}Z", None, OR, 2).path(f"M{s-30},{4+i}H{s+30}Q{s+22},{22+i} {s},{22+i}Q{s-22},{22+i} {s-30},{4+i}Z", OR2, OR, 2.5)
    return d.fin()
@dessin
def z_scale(): d = nouv(); balance(d, 180, 116, 1.25); pile(d, 92, 118, 3, 16); d.path("M268,118C246,102 248,82 259,82Q266,82 268,90Q270,82 277,82C288,82 290,102 268,118Z", V2); return d
@dessin
def z_person(): d = nouv(); debout(d, 90, 190, 1.7, VERT); pile(d, 148, 188, 5, 16); pile(d, 178, 188, 3, 16); fiche(d, 220, 50, 112, 116, 3, (True, True, True), 28); return d
@dessin
def z_two():
    d = nouv(); d.line([(180, 30), (180, 190)], GR, 3); d.rec(36, 44, 112, 26, VERT, 8).rec(212, 44, 112, 26, OR, 8); pile(d, 66, 160, 6, 17); pile(d, 104, 160, 4, 17); d.croissant(92, 57, 8, IV); d.etoile(268, 57, 9, IV)
    d.path("M236,162Q226,116 268,112Q310,116 300,162Z", OR2, OR, 2.5).path("M254,112Q268,98 282,112", None, OR, 4)
    for x, y in ((250, 176), (264, 180), (278, 176), (290, 181)): d.ell(x, y, 5, 3, BRUN)
    return d
@dessin
def z_gold():
    d = nouv()
    for x, y in ((66, 160), (126, 160), (96, 128)): d.g(x, y).poly([(-28, 0), (-20, -26), (20, -26), (28, 0)], OR, "#8F7038", 1.6).line([(-14, -13), (14, -13)], OR2, 3).fin()
    for x, y in ((236, 160), (296, 160), (266, 128)): d.g(x, y).poly([(-28, 0), (-20, -26), (20, -26), (28, 0)], "#D5D8D3", "#8C938E", 1.6).line([(-14, -13), (14, -13)], BL, 3).fin()
    d.path("M30,176H330", None, V2, 4).path("M30,78H330", None, ROU, 3); d.fleche(180, 160, 180, 90, c=V2, w=5, t=12); piece(d, 96, 50, 15); piece(d, 266, 50, 15, "#C3C8C3"); return d
@dessin
def z_hawl():
    d = nouv(); import math as m
    d.cir(180, 110, 78, None, OR2, 10)
    for i in range(12):
        t = 2 * m.pi * i / 12 - m.pi / 2; x, y = 180 + 78 * m.cos(t), 110 + 78 * m.sin(t); d.cir(x, y, 13, VERT)
        (d.cir(x, y, 8, OR2) if i == 0 else d.croissant(x, y, 7, OR2))
    d.path("M150,84H210Q208,104 186,110Q208,116 210,136H150Q152,116 174,110Q152,104 150,84Z", BL, OR, 3).path("M160,94H200Q196,104 180,106Q164,104 160,94ZM158,130Q168,118 180,118Q192,118 202,130Z", OR); return d
@dessin
def z_list():
    d = nouv()
    for x, y in ((74, 66), (180, 66), (286, 66), (74, 156), (180, 156), (286, 156)): d.rec(x - 44, y - 34, 88, 68, BL, 10, GR, 1.8)
    pile(d, 74, 84, 4, 17); d.rec(150, 50, 60, 34, V2, 4).cir(180, 67, 10, None, IV, 2.5); d.path("M262,78V56H310V78Z", OR, "#8F7038", 1.5).path("M262,56L272,46H300L310,56", OR2, "#8F7038", 1.5)
    d.path("M74,174V146M74,160Q60,158 58,144Q72,144 74,160Q88,152 90,138Q76,140 74,152", None, V2, 4.5); betail(d, 172, 178, .95); d.path("M262,172V152L286,136L310,152V172Z", V3, V2, 2.5).path("M280,172V160H292V172", None, V2, 2.5); return d
@dessin
def z_bank():
    d = nouv(); d.path("M54,84L118,46L182,84Z", VERT).rec(52, 84, 132, 9, OR)
    for x in (68, 98, 128, 158): d.rec(x - 6, 96, 14, 54, V3, 2, V2, 1.5)
    d.rec(46, 152, 144, 12, VERT, 2); d.rec(216, 66, 112, 70, V2, 10).rec(216, 82, 112, 14, ENC).rec(228, 112, 34, 8, OR2, 3); d.rec(228, 150, 88, 30, V3, 4, V2, 2).cir(272, 165, 9, None, V2, 2.5); return d
@dessin
def z_invest():
    d = nouv(); d.path("M56,40V172H312", None, ENC, 4)
    for i, h in enumerate((34, 52, 46, 76, 98)): d.rec(80 + i * 46, 170 - h, 28, h, OR if i == 4 else V2, 3)
    d.path("M84,118L132,98L178,104L224,72L276,46", None, ROU, 0); d.fleche(84, 112, 292, 38, 190, 100, VERT, 4, 11); return d
@dessin
def z_goods():
    d = nouv(); d.path("M52,64H308L322,98H38Z", V2)
    for i in range(6): d.path(f"M{38+i*47.3:.1f},98a23.6,16 0 0,0 47.3,0Z", BL if i % 2 else VERT, GR, 1.2)
    d.rec(52, 104, 256, 76, BL, 0, GR, 2)
    for x, y, c in ((90, 178, OR), (138, 178, BRUN), (114, 142, OR2)): d.rec(x - 21, y - 34, 42, 34, c, 3, ENC, 1.5).line([(x, y - 34), (x, y - 22)], ENC, 1.5)
    for i, c in enumerate((VERT, OR, V2)): d.rec(206 + i * 28, 124, 20, 56, c, 4)
    return d
@dessin
def z_debt():
    d = nouv(); debout(d, 66, 188, 1.4, VERT); debout(d, 294, 188, 1.4, V2); d.fleche(100, 92, 260, 92, 180, 60, OR, 5, 12).fleche(260, 140, 100, 140, 180, 172, V2, 5, 12); piece(d, 180, 74, 14); d.rec(164, 134, 32, 42, BL, 4, GR, 2).path("M171,146H189M171,155H189M171,164H182", None, GR, 2.6); return d
@dessin
def z_people():
    d = nouv(); piece(d, 180, 108, 24); import math as m
    for i in range(8):
        t = 2 * m.pi * i / 8 - m.pi / 2; x, y = 180 + 124 * m.cos(t), 112 + 72 * m.sin(t); d.line([(180 + 36 * m.cos(t), 108 + 32 * m.sin(t)), (180 + 88 * m.cos(t), 112 + 48 * m.sin(t))], OR, 3); debout(d, x, y + 24, .56, (VERT, V2, OR, BRUN)[i % 4], femme=i % 3 == 1)
    return d
@dessin
def z_give():
    d = nouv(); main_(d, 92, 90, 100, 1.15, serre=True, bras=44); main_(d, 262, 160, -84, 1.15, serre=True, bras=44, manche=OR); piece(d, 178, 114, 13); piece(d, 196, 92, 13); d.fleche(206, 56, 214, 126, 232, 86, c=V2, w=4); return d
@dessin
def z_fitr():
    d = nouv(); d.croissant(66, 52, 20).etoile(94, 44, 6); d.path("M150,176Q132,108 176,98Q220,108 204,176Z", OR2, OR, 3).path("M160,98Q176,80 192,98", None, OR, 5).path("M166,128H188M164,140H190", None, OR, 3)
    for x, y in ((222, 176), (236, 180), (228, 168), (248, 175), (242, 166)): d.ell(x, y, 6, 3.5, BRUN)
    debout(d, 62, 188, 1.15, VERT); debout(d, 100, 188, 1.1, V2, femme=True); debout(d, 128, 188, .62, OR); d.path("M276,60H330V160H276Z", BL, GR, 2).path("M286,76H320M286,90H320M286,104H308", None, GR, 4).coche(303, 136, 10); return d

# Piliers de l'islam et de la foi
@dessin
def p_shahada():
    d = nouv(); poing(d, 180, 132, 0, 1.5, bras=30); d.g(180, 132, 0, 1.5)
    for c, w in ((PEAU2, 3), (PEAU, 0)): d.line([(-7, -22), (-7, -62)], c, 9 + w)
    d.fin()
    for a in ((168, 24, 168, 10), (140, 34, 130, 22), (198, 34, 208, 22)): d.line([a[:2], a[2:]], OR, 4)
    return d
@dessin
def p_prayer():
    d = nouv(); d.path("M30,186H330", None, V2, 5); debout(d, 62, 184, 1.2, VERT, "croises")
    d.g(142, 184, 0, 1.2).path("M8,0Q14,-30 10,-50L-26,-54Q-34,-50 -28,-44L-6,-38L-8,0Z", VERT).line([(-22, -46), (-12, -24)], V2, 5).cir(-36, -50, 8.5, PEAU).path("M-41,-57Q-30,-62 -28,-48Z", ENC).fin()
    d.g(222, 184, 0, 1.2).path("M-24,-2Q-20,-10 -4,-30Q8,-36 20,-22Q28,-10 26,0H-6Z", VERT).cir(-24, -8, 8.5, PEAU).path("M-32,-10Q-24,-20 -16,-10Z", ENC).fin()
    d.g(304, 184, 0, 1.2).path("M-14,0H20Q22,-12 8,-14L8,-34Q-2,-46 -12,-34L-14,-10Z", VERT).cir(-2, -48, 8.5, PEAU).path("M-10.5,-49Q-10,-58 -1,-58Q8,-57 6.6,-48Q-2,-55 -10.5,-49Z", ENC).fin()
    d.croissant(180, 44, 16).etoile(202, 36, 5); return d
@dessin
def p_fast():
    d = nouv(); nuit(d); d.croissant(82, 62, 26); d.path("M0,150Q180,96 360,150V206a14,14 0 0,1 -14,14H14a14,14 0 0,1 -14,-14Z", OR).cir(284, 112, 22, OR2); d.ell(180, 176, 66, 15, BL, GR, 2)
    for x, y in ((152, 170), (174, 164), (196, 170), (214, 176), (166, 178), (188, 180)): d.ell(x, y, 11, 7, BRUN, "#5F452A", 1.3)
    d.etoile(140, 40, 5, OR2).etoile(214, 58, 4, OR2).rec(264, 152, 24, 34, EAU2, 4, EAU, 2); return d
@dessin
def f_light():
    d = nouv(); import math as m
    for i in range(16): t = i * m.pi / 8; d.line([(180 + 58 * m.cos(t), 110 + 58 * m.sin(t)), (180 + (88 if i % 2 else 100) * m.cos(t), 110 + (80 if i % 2 else 92) * m.sin(t))], OR2 if i % 2 else OR, 4)
    d.etoile(180, 110, 46, VERT).etoile(180, 110, 34, None, OR, 2.5).etoile(180, 110, 16, OR); return d
@dessin
def f_wings():
    """Lumière seule : aucun ange n'est représenté."""
    d = nouv(); nuit(d)
    for r, a in ((92, .1), (66, .14), (42, .22)): d.cir(180, 104, r, OR2, None, 0, a)
    d.etoile(180, 104, 22, OR2)
    for x, y, r in ((70, 60, 7), (110, 130, 5), (290, 70, 7), (258, 150, 5), (52, 160, 4), (320, 140, 4), (140, 34, 4), (226, 30, 5)): d.etoile(x, y, r, OR)
    return d
@dessin
def f_books():
    d = nouv()
    for i, (c, w) in enumerate(((BRUN, 150), (V2, 136), (OR, 144), (ENC, 128))): d.rec(180 - w / 2, 170 - i * 20, w, 18, c, 4).rec(180 - w / 2 + 8, 174 - i * 20, w - 16, 3, IV, 1)
    d.path("M180,100Q150,80 112,88V38Q150,32 180,50Q210,32 248,38V88Q210,80 180,100Z", BL, VERT, 3).line([(180, 50), (180, 98)], VERT, 3).path("M126,52Q150,48 168,58M126,64Q150,60 168,70M192,58Q210,48 234,52M192,70Q210,60 234,64", None, GR, 3); return d
@dessin
def f_lamps():
    d = nouv(); d.path("M30,24H330", None, OR, 3)
    for i, (x, y) in enumerate(((60, 70), (120, 86), (180, 104), (240, 86), (300, 70))):
        d.line([(x, 24), (x, y - 26)], OR, 2).cir(x, y + 8, 34, OR2, None, 0, .45).path(f"M{x-8},{y-26}H{x+8}L{x+18},{y-4}Q{x+16},{y+22} {x},{y+28}Q{x-16},{y+22} {x-18},{y-4}Z", VERT if i != 2 else OR, "#8F7038", 1.5).path(f"M{x},{y+16}q-8,-8 0,-20q8,12 0,20Z", OR2)
    d.path("M40,180H320", None, V2, 3); return d
@dessin
def f_scale(): d = nouv(); balance(d, 180, 116, 1.3, 14); d.rec(74, 116, 32, 22, BL, 3, GR, 1.5).path("M80,123H100M80,130H94", None, GR, 2); d.etoile(271, 84, 10, V2); d.path("M30,206Q180,180 330,206", None, OR2, 5); return d
@dessin
def f_pen(): 
    d = nouv(); d.path("M64,52H262Q246,60 250,76V166H80Q56,164 60,146Q74,140 72,120Z", BL, GR, 2).path("M92,80H222M92,100H222M92,120H196M92,140H170", None, V3, 6); d.path("M206,146L286,44Q300,34 306,46L226,158L200,166Z", VERT, ENC, 1.5).path("M206,146L226,158L200,166Z", OR); return d

# Icônes des modules, 24 x 24, une seule couleur
ICONES = {
    "wudu": "M12,3Q5.5,10.5 5.5,15a6.5,6.5 0 0,0 13,0Q18.5,10.5 12,3ZM9,15a3,3 0 0,0 3,3",
    "ghusl": "M19,21V7a4,4 0 0,0 -8,0V8M6,12a5,4 0 0,1 10,0ZM8,15V17M11,15V20M14,15V17",
    "shroud": "M4,8L15,4L20,6V16L9,20L4,18ZM4,8L9,10V20M9,10L20,6M12,15.5L17,13.7",
    "rows": "M12,4a1.8,1.8 0 1,0 0.1,0ZM5.5,10a1.6,1.6 0 1,0 0.1,0ZM18.5,10a1.6,1.6 0 1,0 0.1,0ZM9.5,14V11a2.5,2.5 0 0,1 5,0V14M3,20V17.5a2.5,2.5 0 0,1 5,0V20M16,20V17.5a2.5,2.5 0 0,1 5,0V20",
    "kaaba": "M4,7L12,4L20,7V17L12,20.5L4,17ZM4,7L12,10L20,7M12,10V20.5M4,10L12,13L20,10M15,18.5V14.5",
    "sai": "M2,18Q5,8 8,18M16,18Q19,8 22,18M2,21H22M10,11H15M13,9L15,11L13,13M14,15.5H10",
    "scale": "M12,4V20M8,20H16M5,7H19M5,7L2.5,14H7.5ZM19,7L16.5,14H21.5ZM2.5,14a2.5,2 0 0,0 5,0M16.5,14a2.5,2 0 0,0 5,0",
    "pillars": "M3,8L12,3.5L21,8ZM4.5,11V18M8.3,11V18M12,11V18M15.7,11V18M19.5,11V18M3,20.5H21",
    "light": "M12,7.5L13.3,9.9L16,9L15,11.7L17,13.5L14.4,14.2L14,17L12,15.2L10,17L9.6,14.2L7,13.5L9,11.7L8,9L10.7,9.9ZM12,2V4.5M4.5,5L6.2,6.7M19.5,5L17.8,6.7M2,13H4M20,13H22M5.5,20L7,18.5M18.5,20L17,18.5M12,20V22",
}
KOTLIN = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../android/app/src/main/java/com/alquran/app/ui/Illustrations.kt")

if __name__ == "__main__":
    out = sys.argv[1]; svg = sys.argv[2] if len(sys.argv) > 2 else None
    guide = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../pipeline/editorial/guide"); util = set()
    for n in os.listdir(guide):
        for l in open(os.path.join(guide, n), encoding="utf-8"):
            if l.startswith("@") and not l.startswith("@@"): util.add(l.strip().split("|")[3])
    assert util == set(D), (util - set(D), set(D) - util)
    for n, fn in sorted(D.items()):
        d = fn(); open(os.path.join(out, f"guide_{n}.xml"), "w").write(d.xml())
        if svg: open(os.path.join(svg, f"{n}.svg"), "w").write(d.svg())
    for n, p in ICONES.items():
        open(os.path.join(out, f"ic_g_{n}.xml"), "w").write(f'''<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24" android:tint="?attr/colorControlNormal">
  <path android:strokeColor="@android:color/white" android:strokeWidth="1.7" android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="{p}"/>
</vector>
''')
    # Références directes : la réduction des ressources les conserverait mal si elles étaient cherchées par leur nom.
    cas = lambda pre, l: "".join(f'    "{n}" -> R.drawable.{pre}{n}\n' for n in sorted(l))
    open(KOTLIN, "w").write("package com.alquran.app.ui\n\nimport com.alquran.app.R\n\n// Fichier généré par outils/illustrations/dessins.py\nfun illustration(name: String): Int = when (name) {\n" + cas("guide_", D) + '    else -> error("Illustration inconnue : $name")\n}\n\nfun guideIcon(name: String): Int = when (name) {\n' + cas("ic_g_", ICONES) + '    else -> R.drawable.ic_auto_stories\n}\n')
    print(len(D), "illustrations,", len(ICONES), "icônes")
