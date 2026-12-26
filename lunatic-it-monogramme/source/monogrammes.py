"""Geometrie des trois monogrammes LUNATIC-IT, sur un carre de 96 unites. Chaque fonction renvoie (forme, {lettre: forme})."""
from shapely.geometry import Polygon,box,Point
from shapely.ops import unary_union as U
from shapely.affinity import scale,translate
F=lambda x:('%.2f'%x).rstrip('0').rstrip('.').replace('-0','0') if abs(x)<.005 else ('%.2f'%x).rstrip('0').rstrip('.')
def polys(g): return [p for p in (g.geoms if hasattr(g,'geoms') else [g]) if p.geom_type=='Polygon' and p.area>.05]
def path(g):
    return ''.join('M'+'L'.join(f'{F(x)} {F(y)}' for x,y in list(r.simplify(.004).coords)[:-1])+'Z' for p in polys(g) for r in [p.exterior,*p.interiors])
mir=lambda g:scale(g,-1,1,origin=(48,0))
def cadre(s=11,t=12,g=4,foot=76,xa=32,lw=12):
    q=g*2**-.5
    bar=Polygon([(q,0),(96-q,0),(96-s-q,s),(s+q,s)])
    u=Polygon([(0,q),(s,s+q),(s,96-s),(96-s,96-s),(96-s,s+q),(96,q),(96,96),(0,96)])
    stem=box(48-t/2,s,48+t/2,foot)
    lg=Polygon([(xa,s),(xa+lw,s),(s+lw,96-s),(s,96-s)]).intersection(box(0,s,48-t/2-g,96-s)); rg=mir(lg)
    left=u.intersection(box(0,0,s,96));right=mir(left);base=box(0,96-s,96,96)
    T=U([bar,stem.buffer(0)])
    L={'L':U([left,base]),'U':u,'N':U([stem,rg,right,box(96-s-lw,96-s,96,96)]),'A':U([lg,rg,box(s,96-s,96-s,96)]),'T':T,'I':stem,'C':U([bar,left,base])}
    return {'cadre':U([u,lg,rg]),'t':T},U([u,lg,rg,T]),L
def arche(s=10,ra=28,yc=46,yb=48):
    w=s;R=lambda r:Point(48,48).buffer(r,quad_segs=90)
    D=R(47.9);ring=R(48).difference(R(48-s))
    a=U([Point(48,yc).buffer(ra,quad_segs=90),box(48-ra,yc,48+ra,96)]).difference(U([Point(48,yc).buffer(ra-w,quad_segs=90),box(48-ra+w,yc,48+ra-w,97)])).intersection(D)
    bar=box(48-ra,yb,48+ra,yb+w);stem=box(48-w/2,yb,48+w/2,96).intersection(D)
    L={'L':U([stem,ring.intersection(Polygon([(48-w/2,97),(48-w/2,70),(97,70),(97,97)]))]),'U':ring.intersection(box(0,40,96,96)),'N':a,'A':U([a,bar]),'T':U([bar,stem]),'I':stem,
       'C':ring.difference(Polygon([(48,48),(130,2),(130,94)]))}
    return None,U([ring,a,bar,stem]),L
def bloc(c=88/3,g=4,b=10,p=8):
    h=(c-g)/2;f=box(0,0,c,c);i=h+g/2
    D={'U':f-box(h,-1,h+g,c-b),'N':f-box(h,b,h+g,c+1),'L':f-box(b,-1,c+1,c-b),'C':f-box(b,h,c+1,h+g),'T':f-box(-1,b,i-b/2,c+1)-box(i+b/2,b,c+1,c+1),
       'I':f-box(-1,h-1,i-b/2,h+g+1)-box(i+b/2,h-1,c+1,h+g+1),'A':f-box(h,c*.68,h+g,c+1)-box(h,c*.26,h+g,c*.42)}
    k=c+g;ls=[(ch,translate(D[ch],x*k,y*k)) for y,r in enumerate(('LUN','ATI','CIT')) for x,ch in enumerate(r)]
    e=.01
    V=lambda x,y0:box(x*k-g-e,y0,x*k+e,y0+p); H=lambda y,x0:box(x0,y*k-g-e,x0+p,y*k+e)
    br=[V(1,c-p),V(2,c-p),V(1,k),V(2,k),V(1,2*k+c-p),V(2,2*k),H(1,0),H(1,96-p),H(2,0),H(2,96-p-8)]
    return None,U([s for _,s in ls]+br).buffer(0),ls

# Version circulaire en vrais arcs, pour des SVG propres
ARCHE_SVG=['M48 0A48 48 0 1 1 48 96A48 48 0 1 1 48 0ZM48 10A38 38 0 1 0 48 86A38 38 0 1 0 48 10Z','M20 85V46A28 28 0 0 1 76 46V85H66V46A18 18 0 0 0 30 46V85Z','M25 48H71V58H25Z','M43 53H53V90H43Z']
PETIT=dict(s=12,t=14,g=7,foot=74,xa=30,lw=12)
