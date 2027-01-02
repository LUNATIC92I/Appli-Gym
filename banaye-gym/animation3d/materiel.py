"""Matériel de salle, construit à partir de formes simples. Chaque pièce est un objet déplacé image par image."""
import bpy, math, numpy as np
from mathutils import Matrix, Vector
from scene import matiere
ACIER = lambda: matiere("acier", "c4c7cb", .28, 1); NOIR = lambda: matiere("noir", "1d1e21", .45, .3); FONTE = lambda: matiere("fonte", "26282c", .5, .2); CUIR = lambda: matiere("mousse", "202124", .6); ORANGE = lambda: matiere("orange", "ff6b00", .42); CADRE = lambda: matiere("cadre", "4b4f55", .4, .5); CABLE = lambda: matiere("cable", "8c9096", .4, .6); CAOUT = lambda: matiere("caoutchouc", "151517", .8)

class Piece:
    mobile = False
    def etendue(self): return [np.array(o.matrix_world @ Vector(b)) for o in self.o for b in o.bound_box]
    def __init__(self, sc): sc.pieces.append(self); self.sc = sc; self.o = []; self.e = bpy.data.objects.new("piece", None); sc.s.collection.objects.link(self.e); sc.objs.append(self.e)
    def _mis(self, o, mat): o.data.materials.append(mat); o.parent = self.e; self.o.append(o); self.sc.objs.append(o); return self
    def tube(self, a, b, r, mat, n=24, biseau=0):
        a, b = Vector(a), Vector(b); d = b - a; bpy.ops.mesh.primitive_cylinder_add(radius=r, depth=d.length, vertices=n); o = bpy.context.object; o.matrix_world = Matrix.Translation((a + b) / 2) @ d.to_track_quat("Z", "Y").to_matrix().to_4x4()
        o.data.polygons.foreach_set("use_smooth", [True] * len(o.data.polygons)); m = o.modifiers.new("b", "BEVEL"); m.width = biseau or min(r * .2, d.length * .2, .006); m.segments = 2; m.limit_method = "ANGLE"; w = o.modifiers.new("n", "WEIGHTED_NORMAL"); return self._mis(o, mat)
    def boite(self, c, t, mat, rot=(0, 0, 0), biseau=.012):
        bpy.ops.mesh.primitive_cube_add(size=1); o = bpy.context.object; o.scale = t; bpy.ops.object.transform_apply(location=False, rotation=False, scale=True); o.rotation_euler = [math.radians(x) for x in rot]; o.location = c
        m = o.modifiers.new("b", "BEVEL"); m.width = min(biseau, min(t) * .45); m.segments = 4; o.data.polygons.foreach_set("use_smooth", [True] * 6); o.modifiers.new("n", "WEIGHTED_NORMAL"); return self._mis(o, mat)
    def sphere(self, c, r, mat, e=(1, 1, 1)): bpy.ops.mesh.primitive_uv_sphere_add(radius=r, segments=32, ring_count=16); o = bpy.context.object; o.location = c; o.scale = e; o.data.polygons.foreach_set("use_smooth", [True] * len(o.data.polygons)); return self._mis(o, mat)
    def tore(self, c, R, r, mat, rot=(0, 0, 0), e=(1, 1, 1)): bpy.ops.mesh.primitive_torus_add(major_radius=R, minor_radius=r, major_segments=40, minor_segments=14); o = bpy.context.object; o.location = c; o.rotation_euler = [math.radians(x) for x in rot]; o.scale = e; o.data.polygons.foreach_set("use_smooth", [True] * len(o.data.polygons)); return self._mis(o, mat)
    def ligne(self, pts, r, mat):
        cu = bpy.data.curves.new("c", "CURVE"); cu.dimensions = "3D"; cu.bevel_depth = r; cu.bevel_resolution = 5; cu.use_fill_caps = True; s = cu.splines.new("POLY"); s.points.add(len(pts) - 1)
        for p, q in zip(s.points, pts): p.co = (*q, 1)
        o = bpy.data.objects.new("c", cu); self.sc.s.collection.objects.link(o); self.courbe = o; return self._mis(o, mat)
    def points(self, pts):
        for p, q in zip(self.courbe.data.splines[0].points, pts): p.co = (*q, 1)
    def mettre(self, pos, x=(1, 0, 0), y=None):
        """x : direction de l'axe de la pièce. y : direction approchée de son avant."""
        x = np.array(x, float); x /= np.linalg.norm(x); y = np.array((0, 1, 0) if y is None else y, float)
        if abs(x @ y) > .95 * np.linalg.norm(y): y = np.array((0, 0, 1.))
        y = y - (y @ x) * x; y /= np.linalg.norm(y); z = np.cross(x, y); self.mobile = True; self.e.matrix_world = Matrix([[x[i], y[i], z[i], pos[i]] for i in range(3)] + [[0, 0, 0, 1]])

def disques(p, x0, tailles):
    for s in (1, -1):
        x = x0
        for r, e, m in tailles: p.tube((s * x, 0, 0), (s * (x + e), 0, 0), r, m, 64, .006); p.tube((s * x, 0, 0), (s * (x + e + .002), 0, 0), .035, ACIER(), 32); x += e + .004
        p.tube((s * (x + .005), 0, 0), (s * (x + .03), 0, 0), .034, ORANGE(), 32)
def barre(sc, charge=2, L=2.1):
    p = Piece(sc); p.tube((-L/2 + .38, 0, 0), (L/2 - .38, 0, 0), .0145, ACIER()); m = L/2 - .40
    for s in (1, -1): p.tube((s * m, 0, 0), (s * (L/2), 0, 0), .025, ACIER()); p.tube((s * (m - .012), 0, 0), (s * (m + .012), 0, 0), .038, ACIER())
    t = {0: [], 1: [(.16, .03, FONTE())], 2: [(.225, .035, FONTE()), (.17, .028, FONTE())], 3: [(.225, .035, FONTE()), (.225, .035, FONTE()), (.17, .028, FONTE())]}[charge]; disques(p, m + .015, t); return p
def petite_barre(sc, r=.11, L=1.15): p = Piece(sc); p.tube((-L/2, 0, 0), (L/2, 0, 0), .0145, ACIER()); disques(p, L/2 - .16, [(r, .03, FONTE())] * 2); return p
def haltere(sc, r=.058, e=.055):
    p = Piece(sc); p.tube((-.075, 0, 0), (.075, 0, 0), .0155, ACIER())
    for s in (1, -1): p.tube((s * .07, 0, 0), (s * (.07 + e), 0, 0), r, FONTE(), 48, .01); p.tube((s * (.07 + e), 0, 0), (s * (.073 + e), 0, 0), r * .62, ORANGE(), 48)
    return p
def kettlebell(sc): p = Piece(sc); p.sphere((0, 0, -.145), .095, FONTE()); p.boite((0, 0, -.232), (.11, .11, .02), FONTE()); p.tore((0, 0, -.045), .052, .0165, ACIER(), (90, 0, 0), (1.25, 1.0, 1)); return p
def banc(sc, dossier=0, y=0, h=.44, assise=.42, L=.80, x=0):
    """Banc dont le dossier part vers +y. y : charnière entre l'assise et le dossier."""
    p = Piece(sc); a = math.radians(dossier); ep = .07; d = Vector((0, math.cos(a), math.sin(a))); n = Vector((0, -math.sin(a), math.cos(a))); c0 = Vector((x, y, h))
    p.boite(c0 + d * (L/2 + .01) - n * ep/2, (.29, L, ep), CUIR(), (dossier, 0, 0), .028); p.boite((x, y - assise/2 - .005, h - ep/2), (.31, assise, ep), CUIR(), (0, 0, 0), .028)
    p.boite((x, y - .02, h - ep - .03), (.06, .95, .05), CADRE()); p.boite((x, y - assise + .06, (h - ep) / 2), (.06, .06, h - ep), CADRE()); p.boite((x, y - assise + .06, .025), (.50, .07, .05), CADRE()); p.boite((x, y + .40, (h - ep) / 2), (.06, .06, h - ep), CADRE()); p.boite((x, y + .40, .025), (.50, .07, .05), CADRE())
    if dossier > 10: q = c0 + d * (L * .6) - n * (ep + .01); p.tube(q, (x, y + .40, h - ep - .03), .018, ACIER())
    return p
def supports(sc, x, y, h, L=.0):
    p = Piece(sc)
    for s in (1, -1): p.boite((s * x, y, h / 2), (.06, .06, h), CADRE()); p.boite((s * x, y, .025), (.07, .5, .05), CADRE()); p.boite((s * x, y - .05, h - .07), (.035, .09, .03), ORANGE()); p.boite((s * x, y - .09, h - .045), (.035, .018, .07), ORANGE())
    return p
def portique(sc, h=2.35, l=.75, y=0):
    p = Piece(sc)
    for s in (1, -1): p.boite((s * l, y + .25, h / 2), (.07, .07, h), CADRE()); p.boite((s * l, y + .1, .025), (.08, 1.0, .05), CADRE()); p.boite((s * l, y + .12, h - .04), (.05, .32, .06), CADRE())
    p.tube((-l, y, h - .04), (l, y, h - .04), .0165, ACIER()); return p
def poulie(sc, pos, h=2.15, cote=0):
    """Colonne de poulie : pile de charges visible et poulie mobile."""
    x, y = pos; p = Piece(sc); a = .17
    for s in (1, -1): p.boite((x + s * a, y, h / 2), (.05, .07, h), CADRE())
    p.boite((x, y, h - .03), (2 * a + .05, .10, .06), CADRE()); p.boite((x, y, .03), (2 * a + .10, .5, .06), CADRE())
    for i in range(9): p.boite((x, y, .10 + i * .052), (.24, .10, .046), FONTE() if i != 5 else ORANGE(), biseau=.005)
    for s in (1, -1): p.tube((x + s * .09, y, .06), (x + s * .09, y, h - .06), .008, ACIER())
    return p
def galet(sc, r=.05): p = Piece(sc); p.tube((-.014, 0, 0), (.014, 0, 0), r, NOIR(), 40); p.tube((-.02, 0, 0), (.02, 0, 0), .012, ACIER()); return p
def cable(sc, n=2, r=.0045): return Piece(sc).ligne([(0, 0, 0)] * n, r, CABLE())
def tapis(sc, c=(0, 0), L=1.8, l=.65): p = Piece(sc); p.boite((c[0], c[1], .006), (l, L, .012), matiere("tapis", "3a2a1e", .85), biseau=.006); return p
def caisse(sc, c, t): p = Piece(sc); p.boite(c, t, matiere("bois", "3b3c40", .6), biseau=.015); p.boite((c[0], c[1] , c[2] + t[2] / 2 + .004), (t[0], t[1], .012), CAOUT()); return p
