import math
K,B,S,W='#080B12','#1677FF','#C0C6D0','#FFFFFF'
SHELL='M0 0H36V16.287A32 32 0 1 0 79.713 60H96V96H32L0 64Z'
LIGHT='M44 1.842A40 40 0 0 1 94.158 52H82.984A32 32 0 0 0 44 13.016Z'
def f(x): return ('%.2f'%x).rstrip('0').rstrip('.')
a=math.radians(43);ca,sa=math.cos(a),math.sin(a);R=51.5;rx,ry=33.5,35
C=f'M{f(R+R*ca)} {f(50-R*sa)}A{R} {R} 0 1 0 {f(R+R*ca)} {f(50+R*sa)}L{f(R+rx*ca)} {f(50+ry*sa)}A{rx} {ry} 0 1 1 {f(R+rx*ca)} {f(50-ry*sa)}Z'
G={'L':('M0 0H18V84H58V100H0Z',58),
'U':('M0 0H18V61.5A22 23.5 0 0 0 62 61.5V0H80V61.5A40 40 0 0 1 0 61.5Z',80),
'N':('M0 0H19L64 71.43V0H82V100H63L18 28.57V100H0Z',82),
'A':('M39 0H59L98 100H78.5L69.53 77H28.47L19.5 100H0ZM49 24.4L34.32 62H63.68Z',98),
'T':('M0 0H74V16H46V100H28V16H0Z',74),'I':('M0 0H18V100H0Z',18),
'C':(C,R+R*ca),'-':('M0 43H36V59H0Z',36)}
KERN={'LU':24,'UN':34,'NA':21,'AT':9,'TI':25,'IC':28,'C-':22,'-I':26,'IT':25}
def word():
    x=0;out=[];w='LUNATIC-IT'
    for i,ch in enumerate(w):
        d,wd=G[ch];out.append((ch,x,d,i>=7));x+=wd
        if i<len(w)-1:x+=KERN[ch+w[i+1]]
    return out,x
WD,WW=word()
def sym(x,y,s,c,l,ind='  '):
    return f'{ind}<g id="symbol" transform="translate({f(x)} {f(y)}) scale({s:.5g})">\n{ind}  <path id="shell" fill="{c}" d="{SHELL}"/>\n{ind}  <path id="light" fill="{l}" d="{LIGHT}"/>\n{ind}</g>\n'
def wm(x,y,cap,c,l,ind='  '):
    o=f'{ind}<g id="wordmark" transform="translate({f(x)} {f(y)}) scale({cap/100:.5g})">\n'
    for nm,sel,col in(('lunatic',False,c),('it',True,l)):
        o+=f'{ind}  <g id="{nm}" fill="{col}" fill-rule="evenodd">\n'+''.join(f'{ind}    <path transform="translate({f(gx)})" d="{d}"/>\n' for ch,gx,d,t in WD if t==sel)+f'{ind}  </g>\n'
    return o+f'{ind}</g>\n'
def svg(w,h,body,title='LUNATIC-IT',bg=None):
    r=f'  <rect id="background" width="{f(w)}" height="{f(h)}" fill="{bg}"/>\n' if bg else ''
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {f(w)} {f(h)}" width="{f(w)}" height="{f(h)}" role="img" aria-label="{title}">\n  <title>{title}</title>\n{r}{body}</svg>\n'
# lockups: return (w,h,body) with optional pad p
def primary(c,l,p=0):
    cap=42; return 96+30+WW*cap/100+2*p,96+2*p,sym(p,p,1,c,l)+wm(p+126,p+27,cap,c,l)
def horizontal(c,l,p=0):
    s=60/96;cap=36; return 60+20+WW*cap/100+2*p,60+2*p,sym(p,p,s,c,l)+wm(p+80,p+12,cap,c,l)
def vertical(c,l,p=0):
    cap=34;w=WW*cap/100;s=1.25; return w+2*p,120+38+cap+2*p,sym(p+w/2-60,p,s,c,l)+wm(p,p+158,cap,c,l)
def icon(c,l,p=0): return 96+2*p,96+2*p,sym(p,p,1,c,l)
