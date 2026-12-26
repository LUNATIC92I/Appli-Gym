"""Genere tous les SVG. Usage : python3 export.py"""
import os
from geometry import *
O=os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
def wr(n,t): open(os.path.join(O,n),'w').write(t)
V={'light':(K,B),'dark':(W,B),'black':(K,K),'white':(W,W)}
for v,(c,l) in V.items():
    for n,fn in(('primary',primary),('horizontal',horizontal),('vertical',vertical),('icon',icon)):
        wr(f'svg/{n}-{v}.svg',svg(*fn(c,l)))
wr('logo.svg',svg(*primary(K,B)));wr('logo-light.svg',svg(*primary(K,B)));wr('logo-dark.svg',svg(*primary(W,B)))
wr('logo-icon.svg',svg(*icon(K,B)));wr('logo-monochrome.svg',svg(*primary(K,K)));wr('logo-monochrome-white.svg',svg(*primary(W,W)))
wr('svg/app-icon.svg',svg(*icon(W,B,40),bg=K))
s=svg(*icon(W,B,14),bg=K).replace('<rect id="background"','<rect id="background" rx="22"')
wr('favicon.svg',s)
