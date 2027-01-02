"""Athlète de démonstration : maillage, morphologie, squelette et déformation.
Les données viennent de MakeHuman (éléments graphiques sous licence CC0). Aucun code de MakeHuman n'est repris.
Repère : mètres, x vers la gauche du personnage, -y vers l'avant, z vers le haut."""
import json, os
import numpy as np
from scipy.sparse import csr_matrix, diags

MH = os.environ.get("MAKEHUMAN_DATA", "/home/user/makehumancommunity/makehuman/makehuman/data")
MORPHO = [("macrodetails/african-male-young", .5), ("macrodetails/caucasian-male-young", .5), ("macrodetails/universal-male-young-maxmuscle-averageweight", .95),
          ("macrodetails/proportions/male-young-maxmuscle-averageweight-idealproportions", .9), ("torso/torso-muscle-pectoral-incr", .35), ("torso/torso-muscle-dorsi-incr", .45), ("torso/torso-vshape-incr", .35)]

def lire_obj():
    v, faces, groupe = [], [], None
    for l in open(f"{MH}/3dobjs/base.obj"):
        if l.startswith("v "): v.append([float(x) for x in l.split()[1:4]])
        elif l.startswith("g "): groupe = l.split()[1]
        elif l.startswith("f "): faces.append((groupe, [int(x.split("/")[0]) - 1 for x in l.split()[1:]]))
    return np.array(v), faces

def norm(a): a = np.asarray(a, float); return a / (np.linalg.norm(a, axis=-1, keepdims=True) + 1e-12)
def rot(axe, deg):
    x, y, z = norm(axe); a = np.radians(deg); c, s = np.cos(a), np.sin(a); C = 1 - c
    return np.array([[c+x*x*C, x*y*C-z*s, x*z*C+y*s], [y*x*C+z*s, c+y*y*C, y*z*C-x*s], [z*x*C-y*s, z*y*C+x*s, c+z*z*C]])
def repere(d, n):
    """Base orthonormée dont le premier axe suit d et le deuxième est au plus près de n."""
    d = norm(d); n = norm(np.asarray(n) - np.dot(n, d) * d); return np.stack([d, n, np.cross(d, n)], 1)
def quat(R):
    w = np.sqrt(max(0, 1 + R[0,0] + R[1,1] + R[2,2])) / 2
    if w > 1e-3: return np.array([w, (R[2,1]-R[1,2])/(4*w), (R[0,2]-R[2,0])/(4*w), (R[1,0]-R[0,1])/(4*w)])
    i = int(np.argmax(np.diag(R))); j, k = (i+1) % 3, (i+2) % 3; q = np.zeros(4); s = np.sqrt(max(1e-12, 1 + R[i,i] - R[j,j] - R[k,k])) * 2
    q[0] = (R[k,j]-R[j,k])/s; q[1+i] = s/4; q[1+j] = (R[j,i]+R[i,j])/s; q[1+k] = (R[k,i]+R[i,k])/s; return q
def mat(q):
    w, x, y, z = q / np.linalg.norm(q)
    return np.array([[1-2*(y*y+z*z), 2*(x*y-z*w), 2*(x*z+y*w)], [2*(x*y+z*w), 1-2*(x*x+z*z), 2*(y*z-x*w)], [2*(x*z-y*w), 2*(y*z+x*w), 1-2*(x*x+y*y)]])
def melange(A, B, t):
    a, b = quat(A), quat(B)
    if np.dot(a, b) < 0: b = -b
    return mat(a * (1 - t) + b * t)
def minimal(a, b):
    """Plus petite rotation qui amène a sur b."""
    a, b = norm(a), norm(b); c = np.cross(a, b); s = np.linalg.norm(c)
    return np.eye(3) if s < 1e-8 else rot(c, np.degrees(np.arctan2(s, np.dot(a, b))))

class Corps:
    def __init__(self):
        V, faces = lire_obj()
        for nom, k in MORPHO:
            for l in open(f"{MH}/targets/{nom}.target"):
                if l[0] not in "#\n": i, x, y, z = l.split(); V[int(i)] += k * np.array([float(x), float(y), float(z)])
        V = np.stack([V[:, 0], -V[:, 2], V[:, 1]], 1) / 10
        r = json.load(open(f"{MH}/rigs/default.mhskel")); J = {k: V[i].mean(0) for k, i in r["joints"].items()}
        corps = [f for g, f in faces if g in ("body", "helper-l-eye", "helper-r-eye")]; collant = [f for g, f in faces if g == "helper-tights"]
        sol = V[np.unique(np.concatenate(corps))][:, 2].min(); V[:, 2] -= sol; J = {k: p - [0, 0, sol] for k, p in J.items()}
        self.V, self.corps, self.collant = V, corps, collant
        self.os = list(r["bones"]); self.num = {n: i for i, n in enumerate(self.os)}
        self.parent = [self.num.get(r["bones"][n]["parent"], -1) for n in self.os]
        self.tete = np.array([J[r["bones"][n]["head"]] for n in self.os]); self.bout = np.array([J[r["bones"][n]["tail"]] for n in self.os])
        W = json.load(open(f"{MH}/rigs/default_weights.mhw"))["weights"]; li, co, va = [], [], []
        for n, l in W.items():
            for i, w in l: li.append(i); co.append(self.num[n]); va.append(w)
        P = csr_matrix((va, (li, co)), shape=(len(V), len(self.os))); s = np.asarray(P.sum(1)).ravel(); s[s == 0] = 1; self.P = diags(1 / s) @ P
        self.ordre = []; fait = set()
        while len(self.ordre) < len(self.os):
            for i, p in enumerate(self.parent):
                if i not in fait and (p < 0 or p in fait): self.ordre.append(i); fait.add(i)
        # Voisinage pour le lissage qui conserve les détails (évite les plis aux épaules et aux hanches).
        a, b = [], []
        for f in corps + collant:
            for i in range(len(f)): a += [f[i], f[i-1]]; b += [f[i-1], f[i]]
        A = csr_matrix((np.ones(len(a)), (a, b)), shape=(len(V), len(V))); A.data[:] = 1; d = np.asarray(A.sum(1)).ravel(); d[d == 0] = 1; self.L = diags(1 / d) @ A
        self.tri = np.array([t for f in corps + collant for t in ([f[0], f[1], f[2]], [f[0], f[2], f[3]] if len(f) == 4 else [f[0], f[1], f[2]])])
        self.lisse0 = self._lisser(V); self.T0 = self._tangentes(self.lisse0); self.delta = np.einsum("nji,nj->ni", self.T0, V - self.lisse0)
    def _lisser(self, X, n=6):
        seul = np.asarray(self.L.sum(1)).ravel() == 0
        for _ in range(n): Y = .5 * X + .5 * (self.L @ X); Y[seul] = X[seul]; X = Y
        return X
    def _tangentes(self, X):
        t = self.tri; n = np.cross(X[t[:, 1]] - X[t[:, 0]], X[t[:, 2]] - X[t[:, 0]]); N = np.zeros_like(X)
        for k in range(3): np.add.at(N, t[:, k], n)
        N = norm(N)
        if not hasattr(self, "ref"): # une arête de référence par sommet
            self.ref = np.arange(len(X)); self.ref[t[:, 0]] = t[:, 1]; self.ref[t[:, 1]] = t[:, 2]; self.ref[t[:, 2]] = t[:, 0]
        e = X[self.ref] - X; e -= (e * N).sum(1, keepdims=True) * N; e = norm(e); return np.stack([N, e, np.cross(N, e)], 2)
    def h(self, n): return self.tete[self.num[n]]
    def deformer(self, G, pos):
        """G : rotation de chaque os depuis la pose de repos, pos : position de sa tête."""
        Q = np.array([quat(g) for g in G]); T = pos - np.einsum("bij,bj->bi", G, self.tete)
        ref = Q[self.num["spine02"]]; Q[(Q @ ref) < 0] *= -1
        # Quaternions duaux : les articulations gardent leur volume.
        tq = np.concatenate([np.zeros((len(T), 1)), T], 1); D = .5 * qmul(tq, Q)
        q = self.P @ Q; d = self.P @ D; n = np.linalg.norm(q, axis=1, keepdims=True); n[n == 0] = 1; q /= n; d /= n
        w, u = q[:, :1], q[:, 1:]; v = self.V; X = v + 2 * np.cross(u, np.cross(u, v) + w * v); X += 2 * (w * d[:, 1:] - d[:, :1] * u + np.cross(u, d[:, 1:]))
        Y = self._lisser(X); Z = Y + np.einsum("nij,nj->ni", self._tangentes(Y), self.delta)
        return np.where(self.main[:, None], X, Z) if hasattr(self, "main") else Z
def qmul(a, b):
    w1, x1, y1, z1 = a.T; w2, x2, y2, z2 = b.T
    return np.stack([w1*w2-x1*x2-y1*y2-z1*z2, w1*x2+x1*w2+y1*z2-z1*y2, w1*y2-x1*z2+y1*w2+z1*x2, w1*z2+x1*y2-y1*x2+z1*w2], 1)

if __name__ == "__main__":
    c = Corps()
    for n in "root spine05 spine04 spine03 spine02 spine01 neck01 head clavicle.L shoulder01.L upperarm01.L upperarm02.L lowerarm01.L lowerarm02.L wrist.L finger2-1.L finger3-1.L finger5-1.L finger1-1.L pelvis.L upperleg01.L upperleg02.L lowerleg01.L lowerleg02.L foot.L toe1-1.L toe3-1.L".split(): print(n, c.h(n).round(3), c.bout[c.num[n]].round(3))
    b = np.unique(np.concatenate(c.corps)); print(c.V[b].min(0), c.V[b].max(0), len(b)); print("poids manquants", (np.asarray(c.P.sum(1)).ravel()[b] == 0).sum())
