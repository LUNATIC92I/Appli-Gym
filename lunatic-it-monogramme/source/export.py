"""Genere tous les SVG"""
import os
from monogrammes import *
from lettrage import wm,svg,WW,f
O=os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
K,B,S,W='#080B12','#1677FF','#C0C6D0','#FFFFFF'
G,FULL,_=cadre();GS,FS,_=cadre(**PETIT)
def sym(x,y,s,c,l,g=G,full=FULL):
    t=f'transform="translate({f(x)} {f(y)}) scale({s:.5g})"' 
    if c==l: return f'  <path id="monogramme" {t} fill="{c}" fill-rule="evenodd" d="{path(full)}"/>\n'
    return f'  <g id="monogramme" {t} fill-rule="evenodd">\n    <path id="cadre-U-A" fill="{c}" d="{path(g["cadre"])}"/>\n    <path id="T" fill="{l}" d="{path(g["t"])}"/>\n  </g>\n'
def symbole(c,l): return 96,96,sym(0,0,1,c,l)
def petit(c,l): return 96,96,sym(0,0,1,c,l,GS,FS)
def complet(c,l,cap=26): w=WW*cap/100; return w,136+34+cap,sym(w/2-68,0,136/96,c,l)+wm(0,170,cap,c,l)
def horizontal(c,l,cap=30): return 72+26+WW*cap/100,72,sym(0,0,.75,c,l)+wm(98,21,cap,c,l)
def app(c,l,p=26,g=G,full=FULL): return 96+2*p,96+2*p,sym(p,p,1,c,l,g,full)
V={'noir':(K,K),'blanc':(W,W),'argent':(S,S),'fond-clair':(K,B),'fond-sombre':(W,B)}
if __name__=='__main__':
    wr=lambda n,t:open(os.path.join(O,n),'w').write(t)
    for v,(c,l) in V.items():
        for n,fn in(('symbole',symbole),('logo-complet',complet),('logo-horizontal',horizontal)): wr(f'svg/{n}-{v}.svg',svg(*fn(c,l)))
    for v in('noir','blanc'): wr(f'svg/symbole-petite-taille-{v}.svg',svg(*petit(*V[v])))
    wr('svg/icone-application.svg',svg(*app(W,W),bg=K))
    wr('favicon.svg',svg(*app(W,W,14,GS,FS),bg=K).replace('id="background"','id="background" rx="20"'))
    wr('propositions/proposition-1-arche.svg',svg(96,96,f'  <g fill="{K}" fill-rule="evenodd">\n'+''.join(f'    <path d="{d}"/>\n' for d in ARCHE_SVG)+'  </g>\n'))
    wr('propositions/proposition-2-cadre.svg',svg(*symbole(K,K)))
    wr('propositions/proposition-3-plaque.svg',svg(96,96,f'  <path fill="{K}" fill-rule="evenodd" d="{path(bloc()[1])}"/>\n'))
