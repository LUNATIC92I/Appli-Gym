"""Cinématique : à partir de la position du bassin, des mains et des pieds, calcule la rotation de chaque os."""
import numpy as np
from corps import norm, rot, repere, melange, minimal
X, Y, Z = np.eye(3); MIR = np.diag([-1., 1, 1])
pas = lambda a, b, x: (lambda t: t * t * (3 - 2 * t))(np.clip((x - a) / (b - a), 0, 1))

def torsion(R, axe):
    """Angle de la rotation R autour de axe."""
    p = norm(np.cross(axe, X if abs(axe[0]) < .8 else Y)); q = R @ p; q = q - np.dot(q, axe) * axe; return np.degrees(np.arctan2(np.dot(np.cross(p, q), axe), np.dot(p, q)))
def deux_os(a, cible, l1, l2, pole):
    d = cible - a; D = np.linalg.norm(d); u = d / D; D = min(D, (l1 + l2) * .9985); D = max(D, abs(l1 - l2) * 1.05)
    x = (l1*l1 - l2*l2 + D*D) / (2*D); h = np.sqrt(max(0, l1*l1 - x*x)); p = norm(np.asarray(pole, float) - np.dot(pole, u) * u); return a + u * x + p * h, a + u * D, p

class Poseur:
    def __init__(self, c):
        self.c = c; h = c.h; self.main = {}
        for s in "LR":
            S, E, W = h(f"upperarm01.{s}"), h(f"lowerarm01.{s}"), h(f"wrist.{s}"); m = h(f"finger3-1.{s}"); ax = norm(h(f"finger2-1.{s}") - h(f"finger5-1.{s}")); d = norm(m - W)
            paume = norm(np.cross(ax, d)) * (-1 if s == "L" else 1)
            self.main[s] = dict(ax=ax, d=d, paume=paume, prise=m - .012 * d + .030 * paume - W)
        self.hanche = (h("upperleg01.L") + h("upperleg01.R")) / 2
    def __call__(self, p):
        """p : bassin, incline, lacet, roulis, dos, torsion, lateral, nuque, mains {L,R}, pieds {L,R}. Renvoie (G, positions, repères utiles)."""
        c = self.c; n = len(c.os); G = [None] * n; pos = np.zeros((n, 3)); num = c.num
        B = rot(Z, p.get("lacet", 0)) @ rot(Y, p.get("roulis", 0)) @ rot(X, p.get("incline", 0))
        H = np.asarray(p["bassin"], float); infos = {}
        def place(nom, g):
            i = num[nom]; G[i] = g; j = c.parent[i]
            pos[i] = (H + g @ (c.tete[i] - self.hanche)) if j < 0 else pos[j] + G[j] @ (c.tete[i] - c.tete[j])
        place("root", B); cur = B; rep = dict(spine05=.16, spine04=.22, spine03=.24, spine02=.22, spine01=.16)
        for nom, k in rep.items():
            cur = cur @ rot(X, p.get("dos", 0) * k) @ rot(Z, p.get("torsion", 0) * k) @ rot(Y, p.get("lateral", 0) * k); place(nom, cur)
        T = cur; i1 = num["spine01"]; infos["tronc"] = T
        monde = lambda q: pos[i1] + T @ (np.asarray(q, float) - c.tete[i1])
        for nom in ("neck01", "neck02", "neck03", "head"): cur = cur @ rot(X, p.get("nuque", 0) / 4) @ rot(Z, p.get("tourne", 0) / 4); place(nom, cur)
        for s in "LR":
            sg = 1 if s == "L" else -1; M = p["mains"][s]; info = self.main[s]; rel = M.get("tronc")
            cible = monde(M["pos"]) if rel else np.asarray(M["pos"], float); axe = norm(T @ np.asarray(M["axe"], float) if rel else np.asarray(M["axe"], float)); pole = T @ np.asarray(M["coude"], float) if rel else np.asarray(M["coude"], float)
            S0, E0, W0 = c.h(f"upperarm01.{s}"), c.h(f"lowerarm01.{s}"), c.h(f"wrist.{s}"); l1, l2 = np.linalg.norm(E0 - S0), np.linalg.norm(W0 - E0); pole0 = E0 - (S0 + W0) / 2
            clav = T; W = cible; Gh = T
            for _ in range(5):
                place(f"clavicle.{s}", clav); S = pos[num[f"clavicle.{s}"]] + clav @ (S0 - c.h(f"clavicle.{s}")); E, W1, hp = deux_os(S, W, l1, l2, pole)
                loc = T.T @ norm(E - S); ang = np.degrees(np.arccos(np.clip(-loc[2], -1, 1))); lev = 26 * pas(35, 175, ang) + M.get("leve", 0) ; av = M.get("avance", 0) + 9 * np.clip(-loc[1], -1, 1)
                clav = T @ rot(Z, -sg * av) @ rot(Y, -sg * lev)
                fd = norm(W1 - E); dd = np.asarray(M["doigts"], float) if "doigts" in M else fd
                if "doigts" in M and rel: dd = T @ dd
                dd = norm(dd - np.dot(dd, axe) * axe); Gh = repere(axe, dd) @ repere(info["ax"], info["d"]).T
                W = cible if M.get("poignet") else cible - Gh @ info["prise"] if not M.get("plat") else cible - Gh @ (info["d"] * .075 + info["paume"] * .022)
            W = W1; n1 = hp; Ru = repere(E - S, n1) @ repere(E0 - S0, pole0).T; Rf = repere(W - E, n1) @ repere(W0 - E0, pole0).T
            # bras : le balancement part de l'épaule, la torsion se répartit
            sw = minimal(T @ (E0 - S0), E - S) @ T; u = norm(E - S); tw = torsion(Ru @ sw.T, u)
            place(f"shoulder01.{s}", melange(clav, sw, .35)); i = num[f"upperarm01.{s}"]; place(f"upperarm01.{s}", rot(u, tw * .4) @ sw); pos[i] = S
            place(f"upperarm02.{s}", Ru); f = norm(W - E); th = torsion(Gh @ Rf.T, f) 
            place(f"lowerarm01.{s}", rot(f, th * .2) @ Rf); pos[num[f"lowerarm01.{s}"]] = E; place(f"lowerarm02.{s}", rot(f, th * .65) @ Rf); place(f"wrist.{s}", Gh)
            infos[f"prise{s}"] = W + Gh @ info["prise"]; infos[f"axe{s}"] = axe; infos[f"coude{s}"] = E; infos[f"epaule{s}"] = S; infos[f"poignet{s}"] = W; infos[f"main{s}"] = Gh
            infos[f"manque{s}"] = float(np.linalg.norm(infos[f"prise{s}"] - cible)) if not M.get("plat") and not M.get("poignet") else 0. if M.get("poignet") else float(np.linalg.norm(W1 + Gh @ (info["d"] * .075 + info["paume"] * .022) - cible))
            ferme = M.get("ferme", 0 if M.get("plat") else 1)
            for k in range(1, 6):
                if k > 1: place(f"metacarpal{k-1}.{s}", Gh)
                g = Gh
                for j, a in zip((1, 2, 3), (62, 62, 40) if k > 1 else (20, 30, 35)):
                    ax = np.cross(info["d"], info["paume"]) if k > 1 else norm(info["d"] * .8 + info["paume"] * .5) * (1 if s == "L" else -1)
                    a0 = -14 if k > 1 else 0; g = g @ rot(ax, (a if k > 1 else a) * ferme + (1 - ferme) * a0 * (1 if k > 1 else 0)); place(f"finger{k}-{j}.{s}", g)
        for s in "LR":
            sg = 1 if s == "L" else -1; F = p["pieds"][s]; H0, K0, A0 = c.h(f"upperleg01.{s}"), c.h(f"lowerleg01.{s}"), c.h(f"foot.{s}"); l1, l2 = np.linalg.norm(K0 - H0), np.linalg.norm(A0 - K0)
            place(f"pelvis.{s}", B); Hi = pos[num[f"pelvis.{s}"]] + B @ (H0 - c.h(f"pelvis.{s}")); pole = np.asarray(F.get("genou", B @ np.array([sg * .15, -1, 0])), float)
            K, A, hp = deux_os(Hi, np.asarray(F["pos"], float), l1, l2, pole); R1 = repere(K - Hi, hp) @ repere(K0 - H0, -Y).T; R2 = repere(A - K, hp) @ repere(A0 - K0, -Y).T
            sw = minimal(B @ (K0 - H0), K - Hi) @ B; u = norm(K - Hi); tw = torsion(R1 @ sw.T, u)
            place(f"upperleg01.{s}", rot(u, tw * .3) @ sw); place(f"upperleg02.{s}", R1); pos[num[f"upperleg01.{s}"]] = Hi
            place(f"lowerleg01.{s}", R2); pos[num[f"lowerleg01.{s}"]] = K; place(f"lowerleg02.{s}", R2)
            if F.get("libre") is not None: Gp = R2 @ rot(X, F["libre"])
            else: Gp = rot(Z, F.get("ouvre", 0) * sg + F.get("cap", 0)) @ rot(X, F.get("talon", 0))
            place(f"foot.{s}", Gp); infos[f"genou{s}"] = K; infos[f"cheville{s}"] = A; infos[f"pied{s}"] = Gp; infos[f"hanche{s}"] = Hi; infos[f"manqueP{s}"] = float(np.linalg.norm(A - F["pos"]))
            for i in c.ordre:
                if c.os[i].startswith("toe") and c.os[i].endswith("." + s): place(c.os[i], Gp @ rot(X, -F.get("orteils", 0)) if c.os[i].split("-")[1][0] == "1" else G[c.parent[i]])
        for i in c.ordre:
            if G[i] is None: place(c.os[i], G[c.parent[i]])
        infos["pos"] = pos; infos["monde"] = monde; return np.array(G), pos, infos
