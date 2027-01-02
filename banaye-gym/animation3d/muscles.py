"""Zones musculaires, décrites en pose de repos par des segments (a, b, rayon) du côté gauche, puis reportées à droite."""
import numpy as np
def masques(c):
    V = c.V; N = c._tangentes(V)[:, :, 0]; h = c.h; W = {n: np.asarray(c.P[:, i].todense()).ravel() for n, i in c.num.items()}
    S, E, K, H, A, P = h("upperarm01.L"), h("lowerarm01.L"), h("lowerleg01.L"), h("upperleg02.L"), h("foot.L"), h("wrist.L")
    out = {}
    dou = lambda a, b, x: (lambda t: t * t * (3 - 2 * t))(np.clip((x - a) / (b - a), 0, 1))
    def seg(Q, a, b):
        a, b = np.array(a, float), np.array(b, float); d = b - a; t = np.clip(((Q - a) @ d) / (d @ d), 0, 1); return np.linalg.norm(Q - a - t[:, None] * d, axis=1), t
    os_ = lambda *noms: sum(W[n] for n in W if any(n.startswith(k) for k in noms))
    bras, avant, jambe, tibia = os_("upperarm", "shoulder01"), os_("lowerarm"), os_("upperleg"), os_("lowerleg"); tete = os_("neck", "head", "jaw")
    def met(nom, f):
        g = np.zeros(len(V))
        for sg in (1, -1): Q = V * [sg, 1, 1]; M = N * [sg, 1, 1]; g = np.maximum(g, f(Q, M, Q[:, 0] > -.004))
        out[nom] = np.clip(c.L @ (c.L @ g), 0, 1)
    def zone(segs, garde, bord=.018):
        def f(Q, M, cote):
            g = np.zeros(len(V))
            for a, b, r in segs: g = np.maximum(g, 1 - dou(r - bord / 2, r + bord / 2, seg(Q, a, b)[0]))
            return g * garde(Q, M) * cote
        return f
    avt = lambda Q, M: dou(-.05, .3, -M[:, 1]); arr = lambda Q, M: dou(-.05, .3, M[:, 1])
    met("pectoraux", zone([((.055, -.14, 1.335), (.14, -.13, 1.37), .062), ((.045, -.13, 1.40), (.16, -.10, 1.405), .045), ((.05, -.15, 1.30), (.11, -.14, 1.305), .045)], lambda Q, M: avt(Q, M) * (1 - dou(.45, .8, bras))))
    met("trapezes", zone([((.0, .05, 1.20), (.0, .06, 1.46), .05), ((.02, .05, 1.42), (.15, .02, 1.48), .05), ((.0, .03, 1.50), (.05, .0, 1.53), .05)], lambda Q, M: np.maximum(arr(Q, M), dou(.2, .6, M[:, 2])) * (1 - dou(.5, .9, tete)) * (1 - dou(.5, .8, bras))))
    met("dorsaux", zone([((.06, .09, 1.14), (.14, .09, 1.29), .075), ((.04, .08, 1.07), (.10, .08, 1.16), .05), ((.15, .05, 1.20), (.17, .05, 1.31), .05)], lambda Q, M: dou(-.25, .15, M[:, 1]) * (1 - dou(.45, .8, bras))))
    met("lombaires", zone([((.03, .09, .99), (.035, .09, 1.15), .038)], arr))
    met("abdominaux", zone([((.03, -.13, .99), (.04, -.14, 1.235), .046)], avt)); met("obliques", zone([((.115, -.06, 1.01), (.125, -.07, 1.19), .055)], lambda Q, M: dou(.1, .5, M[:, 0]) * (1 - dou(.5, .8, bras)) * (1 - dou(.6, .9, jambe))))
    u = (E - S) / np.linalg.norm(E - S); n = (S + P) / 2 - E; n = n - (n @ u) * u; n /= np.linalg.norm(n) # n : vers l'avant du bras, côté biceps
    lat = np.cross(u, n); lat *= np.sign(lat @ np.array([1, 0, .5]))
    Lb = np.linalg.norm(E - S); t_ = lambda Q: ((Q - S) @ u) / Lb
    def deltoide(Q, M, cote): d, _ = seg(Q, S - .03 * u + .01 * lat, S + .45 * (E - S) + .03 * lat); dehors = (Q - S) @ lat; return (1 - dou(.42, .56, t_(Q) + .5 * np.clip(-dehors, 0, .06) / .06 * .5)) * dou(.25, .6, bras) * dou(-.015, .012, dehors + .5 * np.clip(Q[:, 2] - S[2], 0, .1)) * cote
    met("deltoides", deltoide)
    cot = lambda Q: (Q - S - ((Q - S) @ u)[:, None] * u)
    met("biceps", lambda Q, M, k: dou(.28, .40, t_(Q)) * (1 - dou(.88, .98, t_(Q))) * dou(.0, .35, M @ n) * dou(.5, .8, os_("upperarm")) * k)
    met("triceps", lambda Q, M, k: dou(.22, .36, t_(Q)) * (1 - dou(.86, .97, t_(Q))) * dou(.05, .35, -(M @ n)) * dou(.5, .8, os_("upperarm")) * k)
    w = (P - E) / np.linalg.norm(P - E); tf = lambda Q: ((Q - E) @ w) / np.linalg.norm(P - E); met("avantbras", lambda Q, M, k: dou(.02, .12, tf(Q)) * (1 - dou(.62, .86, tf(Q))) * dou(.5, .9, avant) * k)
    Lh = H[2] - K[2]; tc = lambda Q: (Q[:, 2] - K[2]) / Lh
    met("quadriceps", lambda Q, M, k: dou(.10, .2, tc(Q)) * (1 - dou(.86, .98, tc(Q))) * dou(-.15, .2, -M[:, 1] + .35 * M[:, 0]) * (1 - .0) * dou(.5, .8, jambe) * k)
    met("ischios", lambda Q, M, k: dou(.04, .16, tc(Q)) * (1 - dou(.76, .88, tc(Q))) * dou(.1, .4, M[:, 1]) * dou(.5, .8, jambe) * k)
    met("adducteurs", lambda Q, M, k: dou(.42, .56, tc(Q)) * (1 - dou(.9, 1, tc(Q))) * dou(.3, .6, -M[:, 0]) * dou(.5, .8, jambe) * k)
    met("fessiers", zone([((.075, .09, .90), (.10, .08, .96), .085)], lambda Q, M: dou(-.2, .2, M[:, 1])))
    Lt = K[2] - A[2]; tm = lambda Q: (Q[:, 2] - A[2]) / Lt; met("mollets", lambda Q, M, k: dou(.36, .5, tm(Q)) * (1 - dou(.88, .97, tm(Q))) * dou(-.1, .25, M[:, 1]) * k * dou(.5, .9, tibia))
    met("coeur", lambda Q, M, k: 0 * tm(Q)); return out
