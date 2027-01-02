"""Scène Blender : athlète, tenue, lumière et rendu."""
import bpy, numpy as np, math
from mathutils import Vector, Matrix
from corps import Corps
from posture import Poseur
import muscles

def lin(h): return tuple(((int(h[i:i+2], 16) / 255 + .055) / 1.055) ** 2.4 if int(h[i:i+2], 16) > 10 else int(h[i:i+2], 16) / 255 / 12.92 for i in (0, 2, 4)) + (1,)
def matiere(nom, coul, rug=.5, metal=0, **k):
    m = bpy.data.materials.get(nom)
    if m: return m
    m = bpy.data.materials.new(nom); m.use_nodes = True; b = m.node_tree.nodes["Principled BSDF"]; b.inputs["Base Color"].default_value = lin(coul) if isinstance(coul, str) else coul; b.inputs["Roughness"].default_value = rug; b.inputs["Metallic"].default_value = metal
    for a, v in k.items(): b.inputs[a].default_value = v
    return m

FOND = (.0262, .0262, .0266, 1)
class Scene:
    def __init__(self, taille=720, ech=24):
        bpy.ops.wm.read_factory_settings(use_empty=True); s = self.s = bpy.context.scene; s.render.engine = "CYCLES"; s.cycles.device = "CPU"; s.cycles.samples = ech; s.cycles.use_denoising = True; s.cycles.max_bounces = 4; s.cycles.diffuse_bounces = 2; s.cycles.glossy_bounces = 2; s.cycles.use_adaptive_sampling = True
        s.render.resolution_x = s.render.resolution_y = taille; s.render.use_persistent_data = True; s.render.image_settings.file_format = "PNG"; s.view_settings.view_transform = "AgX"; s.view_settings.look = "AgX - Punchy"
        self.c = Corps(); self.poser = Poseur(self.c); self.objs = []; self.pieces = []; self._corps(); self._decor()
    def _mesh(self, nom, V, F, mat, sub=1, lisse=True):
        me = bpy.data.meshes.new(nom); me.from_pydata(V.tolist(), [], F); me.update(); o = bpy.data.objects.new(nom, me); self.s.collection.objects.link(o); o.data.materials.append(mat)
        if lisse: me.polygons.foreach_set("use_smooth", [True] * len(F))
        if sub: m = o.modifiers.new("s", "SUBSURF"); m.levels = m.render_levels = sub
        return o
    def _corps(self):
        c = self.c; V = c.V; haut = lambda i: V[i]
        # Le corps sous le short et les chaussures n'est pas dessiné : il les traverserait pendant les mouvements.
        z = V[:, 2]; taille, ourlet, chev = 1.005, .735, .10
        cuisse = lambda f: np.mean(z[f])
        corps = [f for f in c.corps if not (cuisse(f) < chev - .008) and not (ourlet + .05 < cuisse(f) < taille - .03 and abs(np.mean(V[f, 0])) < .30)]
        short = [f for f in c.collant if ourlet < cuisse(f) < taille and abs(np.mean(V[f, 0])) < .30]; chaus = [f for f in c.collant if cuisse(f) < chev + .03]
        mu = self.mu = muscles.masques(c); self._relief()
        V = c.V; self._ourlets(short, chaus)
        self.iC, FC = self._extrait(corps); self.iS, FS = self._extrait(short); self.iP, FP = self._extrait(chaus)
        peau = self._peau("peau", "827c77", "b3643a", "ff5a00", .46, .35); tissu = self._peau("tissu", "17181a", "5a2c12", "d94c00", .8, .22)
        self.corps = self._mesh("corps", V[self.iC], FC, peau); self.corps.data.color_attributes.new("m", "FLOAT_COLOR", "POINT")
        self.short = self._mesh("short", V[self.iS], FS, tissu); self.short.data.color_attributes.new("m", "FLOAT_COLOR", "POINT"); self.pied = self._mesh("chaussures", V[self.iP], FP, self._chaussure())
        sol = self.short.modifiers.new("e", "SOLIDIFY"); sol.thickness = .006; sol.offset = 1
        # Semelle orange : limite nette à hauteur constante, quelle que soit la forme des facettes.
        self.pied.data.attributes.new("haut", "FLOAT", "POINT").data.foreach_set("value", self._lisse_haut(V)[self.iP])
    def _peau(self, nom, base, second, prim, rug, emi):
        """Matière dont la teinte suit les masques : rouge pour les muscles principaux, vert pour les secondaires."""
        m = bpy.data.materials.new(nom); m.use_nodes = True; nt = m.node_tree; b = nt.nodes["Principled BSDF"]; b.inputs["Roughness"].default_value = rug; b.inputs["Specular IOR Level"].default_value = .45 if rug < .6 else .25
        at = nt.nodes.new("ShaderNodeVertexColor"); at.layer_name = "m"; sep = nt.nodes.new("ShaderNodeSeparateColor"); nt.links.new(at.outputs["Color"], sep.inputs[0]); prev = None
        for canal, coul in (("Green", second), ("Red", prim)):
            mx = nt.nodes.new("ShaderNodeMix"); mx.data_type = "RGBA"; nt.links.new(sep.outputs[canal], mx.inputs["Factor"]); mx.inputs[7].default_value = lin(coul)
            if prev is None: mx.inputs[6].default_value = lin(base)
            else: nt.links.new(prev, mx.inputs[6])
            prev = mx.outputs[2]
        nt.links.new(prev, b.inputs["Base Color"]); nt.links.new(prev, b.inputs["Emission Color"]); k = nt.nodes.new("ShaderNodeMath"); k.operation = "MULTIPLY"; k.inputs[1].default_value = emi; nt.links.new(sep.outputs["Red"], k.inputs[0]); nt.links.new(k.outputs[0], b.inputs["Emission Strength"]); return m
    def _lisse_haut(self, V):
        h = V[:, 2].copy()
        for _ in range(9): h = .3 * h + .7 * (self.c.L @ h)
        return h
    def _chaussure(self):
        m = bpy.data.materials.new("chaussure"); m.use_nodes = True; nt = m.node_tree; b = nt.nodes["Principled BSDF"]; b.inputs["Roughness"].default_value = .55
        at = nt.nodes.new("ShaderNodeAttribute"); at.attribute_name = "haut"; r = nt.nodes.new("ShaderNodeValToRGB"); r.color_ramp.interpolation = "CONSTANT"; e = r.color_ramp.elements; e[0].color = lin("ff6b00"); e[1].position = .0175; e[1].color = lin("25262a"); nt.links.new(at.outputs["Fac"], r.inputs[0]); nt.links.new(r.outputs[0], b.inputs["Base Color"]); return m
    def _relief(self):
        """Accentue le volume de chaque muscle : les sillons entre les masses apparaissent à la lumière."""
        c, mu = self.c, self.mu; N = c._tangentes(c.V)[:, :, 0]; g = np.zeros(len(c.V))
        for m, k in dict(pectoraux=8, deltoides=6, biceps=7, triceps=6, avantbras=3, quadriceps=6, mollets=5, dorsaux=5, trapezes=4, ischios=4, obliques=2).items(): g += k / 1000 * mu[m]
        # Abdominaux : trois rangées séparées par des sillons et par la ligne médiane.
        x, z = np.abs(c.V[:, 0]), c.V[:, 2]; r = np.clip(np.abs(np.sin((z - 1.005) / .078 * np.pi)) * 1.7, 0, 1) * np.clip((x - .004) / .018, 0, 1); g += mu["abdominaux"] * (.0075 * r - .002)
        c.V = c.V + N * (c.L @ g)[:, None] * 1.0; c.lisse0 = c._lisser(c.V); c.T0 = c._tangentes(c.lisse0); c.delta = np.einsum("nji,nj->ni", c.T0, c.V - c.lisse0)
    def _ourlets(self, short, chaus):
        """Bords nets : les sommets du contour sont ramenés sur une ligne. Chaussures lissées pour effacer la forme des orteils."""
        V = self.c.V; z = V[:, 2]
        for F, bas, haut in ((short, .755, 1.0), (chaus, None, .118)):
            n = {}
            for f in F:
                for i in range(len(f)): a = tuple(sorted((f[i], f[i-1]))); n[a] = n.get(a, 0) + 1
            b = np.unique([i for a, k in n.items() if k == 1 for i in a]); m = z[b].mean() if bas is None else (bas + haut) / 2
            for i in b:
                if haut and (bas is None or z[i] > m): V[i, 2] = haut
                elif bas: V[i, 2] = bas
        i = np.unique(np.concatenate(chaus)); i = i[V[i, 2] < .085]
        for _ in range(7): X = self.c.L @ V; V[i] = .35 * V[i] + .65 * X[i]
        V[i, 2] = np.where(V[i, 2] < .03, .004 + V[i, 2] * .25, V[i, 2]); self.c.delta *= 1
        self.c.lisse0 = self.c._lisser(V); self.c.T0 = self.c._tangentes(self.c.lisse0); self.c.delta = np.einsum("nji,nj->ni", self.c.T0, V - self.c.lisse0)
    def _extrait(self, F):
        i = np.unique(np.concatenate(F)); inv = {a: k for k, a in enumerate(i)}; return i, [[inv[a] for a in f] for f in F]
    def muscles(self, prim, sec=()):
        n = len(self.c.V); a = np.zeros(n); b = np.zeros(n)
        for m in prim: a = np.maximum(a, self.mu[m])
        for m in sec: b = np.maximum(b, self.mu[m])
        col = np.stack([a, b, 0 * a, 0 * a + 1], 1)
        for o, i in ((self.corps, self.iC), (self.short, self.iS)): o.data.color_attributes["m"].data.foreach_set("color", col[i].ravel())
    def pose(self, p):
        G, pos, infos = self.poser(p); X = self.c.deformer(G, pos); N = self.c._tangentes(X)[:, :, 0]
        Xs = X + N * .007; Xp = X + N * .009
        for o, i, x in ((self.corps, self.iC, X), (self.short, self.iS, Xs), (self.pied, self.iP, Xp)): o.data.vertices.foreach_set("co", x[i].ravel()); o.data.update()
        self.X = X; return infos
    def _decor(self):
        s = self.s; w = bpy.data.worlds.new("w"); s.world = w; w.use_nodes = True; w.node_tree.nodes["Background"].inputs[0].default_value = FOND; w.node_tree.nodes["Background"].inputs[1].default_value = 1
        bpy.ops.mesh.primitive_plane_add(size=60); sol = bpy.context.object; sol.data.materials.append(self._sol()); self.sol = sol
        def aire(pos, vers, e, t, c): l = bpy.data.lights.new("l", "AREA"); l.energy = e; l.size = t; l.color = c; o = bpy.data.objects.new("l", l); s.collection.objects.link(o); o.location = pos; o.rotation_euler = (Vector(vers) - Vector(pos)).to_track_quat("-Z", "Y").to_euler(); return o
        self.lum = [(3.0, -3.2, 3.6, 400, 1.6, (1, .96, .91)), (-3.6, -1.8, 2.0, 130, 2.5, (.80, .88, 1)), (-2.2, 3.0, 3.0, 330, 1.2, (1, .62, .35)), (2.6, 3.0, 2.6, 210, 1.2, (.85, .92, 1))]
        self.ol = [aire(l[:3], (0, 0, 1), *l[3:]) for l in self.lum]
        cam = bpy.data.cameras.new("c"); self.cam = bpy.data.objects.new("c", cam); s.collection.objects.link(self.cam); s.camera = self.cam; cam.lens = 70
    def _sol(self):
        """Sol de studio : il se fond dans le décor avec la distance."""
        m = bpy.data.materials.new("sol"); m.use_nodes = True; nt = m.node_tree; b = nt.nodes["Principled BSDF"]; b.inputs["Base Color"].default_value = lin("1e1e1f"); b.inputs["Roughness"].default_value = .75; b.inputs["Specular IOR Level"].default_value = .2
        e = nt.nodes.new("ShaderNodeEmission"); e.inputs[0].default_value = FOND; mx = nt.nodes.new("ShaderNodeMixShader"); g = nt.nodes.new("ShaderNodeNewGeometry"); l = nt.nodes.new("ShaderNodeVectorMath"); l.operation = "LENGTH"; r = nt.nodes.new("ShaderNodeMapRange"); r.interpolation_type = "SMOOTHSTEP"; r.inputs[1].default_value = .9; r.inputs[2].default_value = 2.6
        nt.links.new(g.outputs["Position"], l.inputs[0]); nt.links.new(l.outputs["Value"], r.inputs[0]); nt.links.new(r.outputs[0], mx.inputs[0]); nt.links.new(b.outputs[0], mx.inputs[1]); nt.links.new(e.outputs[0], mx.inputs[2]); nt.links.new(mx.outputs[0], nt.nodes["Material Output"].inputs[0]); return m
    def camera(self, az, haut, vers, dist):
        """az : 0 de face, 90 côté gauche du personnage, 180 de dos."""
        a = math.radians(az); v = Vector(vers); p = v + Vector((math.sin(a) * dist, -math.cos(a) * dist, 0)); p.z = haut; self.cam.location = p; self.cam.rotation_euler = (v - p).to_track_quat("-Z", "Y").to_euler()
        R = Matrix.Rotation(a, 4, "Z")
        for o, l in zip(self.ol, self.lum): q = R @ Vector(l[:3]); q += Vector((v.x, v.y, 0)); o.location = q; o.rotation_euler = (Vector((v.x, v.y, v.z * .9)) - q).to_track_quat("-Z", "Y").to_euler()
    def cadrer(self, az, haut, points, marge=1.10):
        """Place la caméra pour que tous les points tiennent dans l'image, sans changer l'angle de vue."""
        P = np.asarray(points); c = (P.min(0) + P.max(0)) / 2; d = 5.0; dz = haut - c[2]
        for _ in range(14):
            self.camera(az, c[2] + dz, c, d); bpy.context.view_layer.update(); M = np.array(self.cam.matrix_world.inverted()); q = P @ M[:3, :3].T + M[:3, 3]; u = q[:, :2] / -q[:, 2:3]; lo, hi = u.min(0), u.max(0)
            m = (lo + hi) / 2; R = np.array(self.cam.matrix_world)[:3, :3]; c = c + (R[:, 0] * m[0] + R[:, 1] * m[1]) * d; d *= max(hi - lo) * marge / (36 / 70)
    def rendre(self, chemin): self.s.render.filepath = chemin; bpy.ops.render.render(write_still=True)
