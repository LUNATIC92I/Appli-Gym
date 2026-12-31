"""Petit moteur de dessin vectoriel : un même tracé donne un SVG de contrôle et un VectorDrawable Android."""
import math
L, H = 360, 220
IV, VERT, V2, V3, OR, OR2 = "#F8F4E9", "#0F5B43", "#3E8468", "#CFE0D3", "#B9975B", "#E6D6B4"
EAU, EAU2, PEAU, PEAU2, BL, GR, ENC, BRUN, ROU = "#4F9BB8", "#BFDDE6", "#D9A77C", "#A8774F", "#FFFDF7", "#C9C2B0", "#2B3A34", "#8A6A45", "#A8452F"
f = lambda v: f"{v:.1f}".rstrip("0").rstrip(".") if abs(v) > .05 else "0"

class Dessin:
    def __init__(s, fond=True):
        s.o = []; s.p = 0
        if fond: s.o.append(("path", f"M14,0H{L-14}a14,14 0 0,1 14,14V{H-14}a14,14 0 0,1 -14,14H14a14,14 0 0,1 -14,-14V14a14,14 0 0,1 14,-14Z", IV, None, 0, 1))
    def path(s, d, fill=None, stroke=None, w=0, a=1): s.o.append(("path", d, fill, stroke, w, a)); return s
    def g(s, x=0, y=0, r=0, k=1, kx=None): s.o.append(("g", x, y, r, kx if kx is not None else k, k)); s.p += 1; return s
    def fin(s): s.o.append(("/g",)); s.p -= 1; return s
    # Formes
    def line(s, pts, c, w, a=1): return s.path("M" + "L".join(f"{f(x)},{f(y)}" for x, y in pts), None, c, w, a)
    def poly(s, pts, fill, c=None, w=0, a=1): return s.path("M" + "L".join(f"{f(x)},{f(y)}" for x, y in pts) + "Z", fill, c, w, a)
    def ell(s, x, y, rx, ry, fill=None, c=None, w=0, a=1): return s.path(f"M{f(x-rx)},{f(y)}a{f(rx)},{f(ry)} 0 1,0 {f(2*rx)},0a{f(rx)},{f(ry)} 0 1,0 {f(-2*rx)},0Z", fill, c, w, a)
    def cir(s, x, y, r, fill=None, c=None, w=0, a=1): return s.ell(x, y, r, r, fill, c, w, a)
    def rec(s, x, y, w, h, fill=None, r=0, c=None, sw=0, a=1):
        r = min(r, w / 2, h / 2)
        return s.path(f"M{f(x+r)},{f(y)}h{f(w-2*r)}a{f(r)},{f(r)} 0 0,1 {f(r)},{f(r)}v{f(h-2*r)}a{f(r)},{f(r)} 0 0,1 {f(-r)},{f(r)}h{f(-(w-2*r))}a{f(r)},{f(r)} 0 0,1 {f(-r)},{f(-r)}v{f(-(h-2*r))}a{f(r)},{f(r)} 0 0,1 {f(r)},{f(-r)}Z", fill, c, sw, a)
    def goutte(s, x, y, t=6, c=EAU): return s.path(f"M{f(x)},{f(y-t*1.5)}C{f(x+t*.3)},{f(y-t*.7)} {f(x+t)},{f(y-t*.1)} {f(x+t)},{f(y+t*.5)}a{f(t)},{f(t)} 0 0,1 {f(-2*t)},0C{f(x-t)},{f(y-t*.1)} {f(x-t*.3)},{f(y-t*.7)} {f(x)},{f(y-t*1.5)}Z", c)
    def fleche(s, x1, y1, x2, y2, cx=None, cy=None, c=OR, w=4, t=9):
        cx, cy = (cx, cy) if cx is not None else ((x1 + x2) / 2, (y1 + y2) / 2)
        a = math.atan2(y2 - cy, x2 - cx); bx, by = x2 - t * .8 * math.cos(a), y2 - t * .8 * math.sin(a)
        s.path(f"M{f(x1)},{f(y1)}Q{f(cx)},{f(cy)} {f(bx)},{f(by)}", None, c, w)
        p = lambda d, e: (x2 - d * math.cos(a) + e * math.sin(a), y2 - d * math.sin(a) - e * math.cos(a))
        return s.poly([(x2, y2), p(t * 1.4, t * .75), p(t * 1.4, -t * .75)], c)
    def etoile(s, x, y, r, fill=OR, c=None, w=0):
        q = r * math.cos(math.pi / 4) / math.cos(math.pi / 8)
        return s.poly([(x + (r if i % 2 == 0 else q) * math.cos(i * math.pi / 8 - math.pi / 2), y + (r if i % 2 == 0 else q) * math.sin(i * math.pi / 8 - math.pi / 2)) for i in range(16)], fill, c, w)
    def croissant(s, x, y, r, c=OR): return s.path(f"M{f(x+r*.35)},{f(y-r*.94)}A{f(r)},{f(r)} 0 1,0 {f(x+r*.35)},{f(y+r*.94)}A{f(r*.8)},{f(r*.8)} 0 1,1 {f(x+r*.35)},{f(y-r*.94)}Z", c)
    def coche(s, x, y, t=10, c=V2, w=5): return s.line([(x - t, y), (x - t * .25, y + t * .75), (x + t, y - t * .75)], c, w)
    def croix(s, x, y, t=8, c=ROU, w=5): return s.line([(x - t, y - t), (x + t, y + t)], c, w).line([(x + t, y - t), (x - t, y + t)], c, w)
    def interdit(s, x, y, r=17): return s.cir(x, y, r, None, ROU, 4).line([(x - r * .7, y + r * .7), (x + r * .7, y - r * .7)], ROU, 4)
    def num(s, x, y, n, c=VERT, t=1):
        """Chiffres dessinés au trait, sans police."""
        T = {1: "M-3,-5L1,-8V8", 2: "M-5,-4Q-5,-8 0,-8Q5,-8 5,-4Q5,0 -5,8H5", 3: "M-5,-8H5L-1,-1Q5,-1 5,4Q5,8 0,8Q-4,8 -5,5", 4: "M3,8V-8L-6,3H6", 5: "M5,-8H-4L-5,-1Q5,-3 5,3Q5,8 0,8Q-4,8 -5,6", 6: "M4,-8Q-5,-4 -5,3Q-5,8 0,8Q5,8 5,3Q5,-1 0,-1Q-4,-1 -5,3", 7: "M-5,-8H5L-1,8", 0: "M0,-8Q-5,-8 -5,0Q-5,8 0,8Q5,8 5,0Q5,-8 0,-8Z", 8: "M0,-8Q-4,-8 -4,-4Q-4,-1 0,-1Q5,0 5,4Q5,8 0,8Q-5,8 -5,4Q-5,0 0,-1Q4,-1 4,-4Q4,-8 0,-8Z", 9: "M5,-3Q5,1 0,1Q-5,1 -5,-3Q-5,-8 0,-8Q5,-8 5,-3Q5,4 -3,8"}
        ch = [int(k) for k in str(n)]
        for i, k in enumerate(ch): s.g(x + (i - (len(ch) - 1) / 2) * 13 * t, y, 0, t).path(T[k], None, c, 2.6).fin()
        return s
    def pastille(s, x, y, n, r=14, fond=VERT, c=IV): return s.cir(x, y, r, fond).num(x, y, n, c, r / 17)
    # Sorties
    def svg(s):
        o = []
        for e in s.o:
            if e[0] == "path":
                _, d, fi, st, w, a = e; o.append(f'<path d="{d}" fill="{fi or "none"}"' + (f' stroke="{st}" stroke-width="{f(w)}" stroke-linecap="round" stroke-linejoin="round"' if st else "") + (f' opacity="{a}"' if a != 1 else "") + "/>")
            elif e[0] == "g": o.append(f'<g transform="translate({f(e[1])} {f(e[2])}) rotate({f(e[3])}) scale({e[4]:.3g} {e[5]:.3g})">')
            else: o.append("</g>")
        return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {L} {H}">' + "".join(o) + "</svg>"
    def xml(s):
        assert s.p == 0; h = lambda c, a: c if a == 1 else "#" + f"{round(a*255):02X}" + c[1:]
        o = [f'<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="{L}dp" android:height="{H}dp" android:viewportWidth="{L}" android:viewportHeight="{H}">']
        for e in s.o:
            if e[0] == "path":
                _, d, fi, st, w, a = e; o.append("<path" + (f' android:fillColor="{h(fi, a)}"' if fi else "") + (f' android:strokeColor="{h(st, a)}" android:strokeWidth="{f(w)}" android:strokeLineCap="round" android:strokeLineJoin="round"' if st else "") + f' android:pathData="{d}"/>')
            elif e[0] == "g":
                z = "" if e[4] == e[5] == 1 else f' android:scaleX="{e[4]:.3g}" android:scaleY="{e[5]:.3g}"'
                o.append(f'<group android:translateX="{f(e[1])}" android:translateY="{f(e[2])}"' + (f' android:rotation="{f(e[3])}"' if e[3] else "") + z + ">")
            else: o.append("</group>")
        return "\n".join(o + ["</vector>\n"])
