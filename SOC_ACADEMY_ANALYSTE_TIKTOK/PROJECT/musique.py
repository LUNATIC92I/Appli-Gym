"""Musique et effets sonores originaux, synthetises a partir de web/tl.json. Sorties : musique.wav, effets.wav
Ambiance de salle, claviers et alertes sont des sons de synthese, sans echantillon tiers."""
import json,numpy as np,soundfile as sf
from scipy.signal import butter,sosfilt,fftconvolve
SR=48000;T=json.load(open('web/tl.json'));END=T['end'];N=int((END+.6)*SR);q=T['cue'];S=T['scenes'];rg=np.random.default_rng(11)
def flt(x,f,k='low',o=2):return sosfilt(butter(o,f,k,fs=SR,output='sos'),x,axis=0)
def tt(d):return np.arange(int(d*SR))/SR
def env(n,a,d):t=np.arange(n)/SR;return np.minimum(1,t/max(a,1e-4))*np.exp(-np.maximum(0,t-a)/d)
def put(b,x,t,g=1.,pan=0.):
    i=int(t*SR)
    if i>=len(b):return
    if i<0:x=x[-i:];i=0
    x=x[:len(b)-i];L,R=np.cos((pan+1)*np.pi/4)*1.414,np.sin((pan+1)*np.pi/4)*1.414
    if x.ndim==1:x=np.stack([x*L,x*R],1)
    b[i:i+len(x)]+=x*g
def saw(f,d,det=0.,ph=0):t=tt(d);p=(f*(1+det)*t+ph)%1;return 2*p-1
hz=lambda m:440*2**((m-69)/12)
def verb(x,d=2.2,lo=5000,mix=1.):
    n=int(d*SR);i=rg.standard_normal((n,2))*np.exp(-np.arange(n)/SR/(d/5))[:,None];i=flt(flt(i,lo),180,'high');i/=np.sqrt((i**2).sum(0));return np.stack([fftconvolve(x[:,k],i[:,k])[:len(x)] for k in(0,1)],1)*mix
def Z():return np.zeros((N,2))
k_=tt(.42);KICK=np.sin(2*np.pi*(46*k_+120*.035*(1-np.exp(-k_/.035))))*np.exp(-k_/.13);KICK[:200]+=rg.standard_normal(200)*.25*np.linspace(1,0,200)
h=tt(.05);HAT=flt(rg.standard_normal(len(h)),8000,'high')*np.exp(-h/.014);h=tt(.28);OH=flt(rg.standard_normal(len(h)),7500,'high')*np.exp(-h/.07)
c=tt(.35);CLAP=flt(flt(rg.standard_normal(len(c)),900,'high'),7000)*np.exp(-c/.075)+.5*np.sin(2*np.pi*185*c)*np.exp(-c/.05)
t=tt(1.1);TOM=np.sin(2*np.pi*(62*t+50*.05*(1-np.exp(-t/.05))))*np.exp(-t/.28)+flt(rg.standard_normal(len(t)),900)*np.exp(-t/.05)*.5
def impact(d=3.2):t=tt(d);x=np.sin(2*np.pi*(34*t+70*.09*(1-np.exp(-t/.09))))*np.exp(-t/.75)*1.1;n=flt(rg.standard_normal(len(t)),1800)*np.exp(-t/.22)*.8;return np.tanh((x+n)*1.4)
def braam(m,d=2.6):t=tt(d);x=sum(saw(hz(m+o),d,dt,rg.random()) for o in(0,-12,7) for dt in(-.006,0,.005));return np.tanh((flt(x,260)+flt(x,1500)*np.clip(t/.18,0,1)*np.exp(-t/.8)*.8)*.55)*np.minimum(1,t/.02)*np.exp(-np.maximum(0,t-.9)/.55)
def riser(d):t=tt(d);k=t/d;x=rg.standard_normal(len(t));return (flt(x,[400,1600],'band')*(1-k)+flt(x,[2000,9000],'band')*k)*k**2.2*.7+np.sin(2*np.pi*np.cumsum(180*2**(k*2.6))/SR)*k**3*.18
def whoosh(d=.5):t=tt(d);k=t/d;e=np.sin(np.pi*k**.7)**2;x=rg.standard_normal(len(t));m=flt(x,[300,1200],'band')*(1-k)+flt(x,[1500,6000],'band')*k;y=m*e;return np.stack([y*np.cos(k*1.57),y*np.sin(k*1.57)],1)
def corde(m,d,co):x=sum(saw(hz(m),d,dt,rg.random()) for dt in(-.006,-.002,.002,.007));return flt(x,co)
BT=.5;s2,s3,s4,s5,s6=S[1:];A1=q['a1']
MIN=[[38,50,57,60,65],[34,46,58,62,65],[41,53,57,60,65],[36,48,55,60,64]]   # re mineur, si bemol, fa, do
MAJ=[[34,46,58,62,65],[36,48,55,60,64],[41,53,57,60,65],[38,50,57,62,65]]   # si bemol, do, fa, re : ouverture finale
def sec(t):return 1 if t<s2 else 2 if t<s3 else 3 if t<s4 else 4 if t<s5 else 5 if t<A1 else 6 if t<s6 else 7
mont=lambda t:float(np.clip((t-s3)/(s4-s3),0,1))   # montee pendant l'investigation
pad,arp,bas,dr,fx=Z(),Z(),Z(),Z(),Z();duck=np.ones(N)
def accord(t0,d):
    n=int((t0+.01)//2);C=(MAJ if t0>=A1-.01 else MIN)[n%4];k=sec(t0+.01);m=mont(t0)
    co={1:420,2:700,3:700+1700*m,4:2000,5:900,6:2600,7:3000}[k];w=d+.5
    for i,x in enumerate(C[1:]):put(pad,corde(x,w,co)*np.minimum(1,tt(w)/.25)*np.clip((w-tt(w))/.5,0,1),t0,.026,[-.6,.5,-.3,.7][i])
    if k>=6:
        for i,x in enumerate(C[2:]):put(pad,corde(x+12,w,3200)*np.minimum(1,tt(w)/.4)*np.clip((w-tt(w))/.5,0,1),t0,.011,[-.8,.8,0][i])
    return C
t0=0.
while t0<END-2.4:
    nx=min([x for x in[(np.floor(t0/2+1e-6)+1)*2]+S[1:]+[A1] if x>t0+.01]);C=accord(t0,nx-t0);k=sec(t0+.01)
    if k in(6,7):
        for x,d in((C[2]+12,0),(C[3]+12,.75),(C[4]+12,1.25)):
            if t0+d<nx:y=tt(1.6);put(arp,(np.sin(2*np.pi*hz(x)*y)+.4*np.sin(4*np.pi*hz(x)*y)*np.exp(-y/.25))*env(len(y),.004,.5),t0+d,.08,rg.random()*.8-.4)
    for s in range(int(round((nx-t0)/.125))):
        t=t0+s*.125;kk=sec(t+.001);g=int(round(t/.125))%16;m=mont(t)
        if t>END-2.4:break
        if kk>=2 and kk!=5 or(kk==1 and t>=2 and g%2==0):
            f=hz(C[0] if C[0]>=34 else C[0]+12);x=saw(f,.13)+saw(f,.13,.004)+np.sin(2*np.pi*f*tt(.13))*1.4;co={1:190,2:330,3:360+700*m,4:900,6:850,7:750}[kk]*(1+.5*(g%4==2));put(bas,flt(x,co)*env(len(x),.004,.075),t,.09 if kk==1 else .13)
        if kk in(3,4) or(kk==2 and g%2==0) or kk>=6:
            m_=C[1+[0,2,1,3,2,1,3,2][g%8]]+12+(12 if g in(6,14) else 0);x=saw(hz(m_),.3)*.5+np.sin(2*np.pi*hz(m_)*tt(.3));put(arp,flt(x,1200+2200*(m if kk==3 else .7))*env(len(x),.003,.07),t,{2:.024,3:.028+.022*m,4:.046,6:.042,7:.034}[kk],(-1)**g*.55)
        kick={1:False,2:t>=q['d1']-.01 and g in(0,8),3:g%8==0 if m<.33 else g%4==0,4:g%4==0,5:False,6:g%4==0,7:g%4==0}[kk]
        if any(abs(t-(x-j*.125))<.01 for x in(s4,A1,s6) for j in(1,2,3)):kick=False
        if kick:put(dr,KICK,t,.60);i=int(t*SR);n=int(.22*SR);duck[i:i+n]=np.minimum(duck[i:i+n],np.linspace(.38,1,n)[:len(duck[i:i+n])])
        if kk==1 and g==0 and t>=2 or kk==2 and g==0:put(dr,TOM,t,.30)
        if(kk==3 and m>.33 or kk in(4,6,7)) and g in(4,12):put(dr,CLAP,t,.10+.08*m if kk==3 else .17)
        if kk==3 and m>.78 and g%2==0:put(dr,CLAP,t,.03+.09*(m-.78)/.22)
        if kk>=2 and kk!=5 and(kk>2 or g%4==2):put(dr,HAT,t,.09 if g%4==2 else .035+.02*m*(kk==3),.3 if g%2 else -.3)
        if kk in(4,6,7) and g%4==2:put(dr,OH,t,.045,-.2)
    t0=nx
# bourdon grave d'ouverture et notes d'alerte lointaines
y=tt(s2);put(pad,np.stack([flt(saw(hz(38),s2,d)+saw(hz(26),s2,-d),190) for d in(.003,-.004)],1)*np.minimum(1,y/.5)[:,None],0,.15)
for m_,u in((69,1.),(65,3.),(67,5.),(64,7.)):y=tt(2.2);put(fx,np.sin(2*np.pi*hz(m_)*y)*env(len(y),.01,.6),u,.06,rg.random()-.5)
put(fx,impact(),.05,.42);put(fx,braam(26,3.),.05,.16);put(fx,impact(2.6),q['q1'],.30)
put(fx,riser(1.8),s2-1.8,.30);put(fx,impact(),s2,.46);put(fx,riser(1.2),q['d3']-1.2,.30);put(fx,impact(3.),q['d3'],.66);put(fx,braam(38,2.6),q['d3'],.26)
put(fx,riser(1.),s3-1.,.18);put(fx,riser(3.5),s4-3.5,.42);put(fx,impact(3.4),s4,.66);put(fx,braam(38,3.),s4,.20)
put(fx,impact(2.6),s5,.34);put(fx,riser(2.6),A1-2.6,.40);put(fx,impact(3.6),A1,.70);put(fx,riser(2.),s6-2.,.34);put(fx,impact(3.4),s6,.62)
# grand accord a l'apparition du logo, puis conclusion
for t1,d,g in((A1,4.,.034),(s6,4.5,.038)):
    for i,m_ in enumerate((41,53,60,65,69,72,77)):x=corde(m_,d,2600);put(fx,x*np.minimum(1,tt(d)/.06)*np.exp(-tt(d)/1.5),t1,g,[-.7,.6,-.4,.4,-.2,.2,0][i])
e=END-2.4
for i,m_ in enumerate([65,69,72,77]):y=tt(2.8);put(fx,(np.sin(2*np.pi*hz(m_)*y)+.35*np.sin(4*np.pi*hz(m_)*y)+.12*np.sin(6*np.pi*hz(m_)*y))*env(len(y),.004,.8),e+i*.125,.15,[-.4,.3,-.1,.4][i])
for m_ in(29,41,53,60,65,69,72):put(fx,flt(saw(hz(m_),2.8)+saw(hz(m_),2.8,.004),1700)*np.minimum(1,tt(2.8)/.03)*np.exp(-tt(2.8)/.95),e+.375,.05)
put(fx,impact(2.8),e+.375,.55)
d=int(.375*SR);dl=np.zeros_like(arp)
for r in range(1,4):dl[d*r:]+=arp[:-d*r][:,::-1]*.42**r
arp+=dl
mus=(pad+verb(pad,2.8,4200,.4))*duck[:,None]*1.2+bas*duck[:,None]+(arp+verb(arp,2.2,6000,.4))*(.5+.5*duck[:,None])+dr+verb(dr*.25,1.2,5000,.4)+fx+verb(fx,3.2,4500,.34)
fo=np.clip((END-np.arange(N)/SR)/.3,0,1)[:,None];sf.write('musique.wav',np.tanh(mus*1.2*fo)*.8,SR)
# EFFETS SONORES
E=Z();A=Z()
def beep(f,d=.11):x=np.sin(2*np.pi*f*tt(d))+.3*np.sin(4*np.pi*f*tt(d));return x*np.minimum(1,tt(d)/.004)*np.clip((d-tt(d))/.02,0,1)
def tick(f=1900):return beep(f,.045)*np.exp(-tt(.045)/.015)
def ping(m_,d=.5):return beep(hz(m_),d)*np.exp(-tt(d)/(d*.32))
def key():n=int(.045*SR);x=rg.standard_normal(n)*np.exp(-np.arange(n)/SR/.006);return flt(flt(x,5200+rg.random()*1500),700,'high')+.35*np.sin(2*np.pi*(150+rg.random()*60)*np.arange(n)/SR)*np.exp(-np.arange(n)/SR/.01)
def typ(B,a,b,g=.16,pan=0.):
    t=a
    while t<b:put(B,key(),t,g*(.6+.6*rg.random()),pan+rg.random()*.3-.15);t+=.06+rg.random()*.08+(.2 if rg.random()<.12 else 0)
# ambiance d'une salle informatique : ventilation, serveurs, claviers eloignes, notifications discretes
w=rg.standard_normal((N,2));u=np.arange(N)/SR;air=flt(flt(w,520),90,'high')*.9+flt(w,[1800,3200],'band')*.10;ron=(np.sin(2*np.pi*100*u)*.05+np.sin(2*np.pi*200.4*u)*.03+np.sin(2*np.pi*1180*u)*.004)[:,None]
niv=np.interp(u,[0,.4,s2,s2+.5,s5-.3,s5+.3,A1-.2,A1+.2,END],[.0,1,1,.65,.65,.5,.4,.0,.0]);A+=(air*.10+ron)*niv[:,None]
for a,b,p in((.4,s2,-.8),(1.2,s2,.75),(s2+.5,s3,-.8),(s3,s4,.8),(s4,s5,-.7)):typ(A,a,b,.028,p)
for x in np.arange(1.3,s5,2.7):put(A,ping([81,84,79,88][int(x*7)%4],.3),x+rg.random(),.012,rg.random()*1.6-.8)
A=A+verb(A,1.4,3500,.35)
typ(E,q['b2'],q['b3'],.12);typ(E,q['d1']+.1,q['d2']-.1,.13);typ(E,q['i2'],q['i2']+1.15,.15);typ(E,s5+.4,q['a1']-.5,.07);typ(E,q['a4']+.2,q['a5'],.07)
L=q['d3']-q['d2'];ps=L*.155
for i in range(5):
    x=q['d2']+i*ps+.1
    for j,m_ in enumerate((76,82) if i<2 else (81,87,81)):put(E,ping(m_,.28),x+j*.085,.075 if i<2 else .09,-.2+.1*i)
def alarme(t,g):
    for r in range(3):
        for j,f in enumerate((880,660)):put(E,flt(beep(f,.16)+.25*saw(f,.16),3200),t+r*.44+j*.18,g*(1-.22*r),(-1)**r*.25)
put(E,ping(88,.4),q['q1']+.55,.05);alarme(q['d3']+.06,.13)
sc=3./max(3.,q['i1']-s3)
for i in range(5):put(E,tick(1500 if i%2 else 900),s3+(.35+i*.42)/sc,.15);put(E,ping(72 if i%2==0 else 79,.25),s3+(.4+i*.42)/sc,.06)
for i in range(6):put(E,tick(1300+i*110),q['i1']+i*.27+.05,.14,(-1)**i*.4)
put(E,ping(84,.4),q['i2']+1.22,.09)
for i in range(4):put(E,tick(1000),q['i3']+(.55+i*.36)/1.2,.13);put(E,ping(77+i*2,.35),q['i3']+(.55+i*.36)/1.2,.08)
for i in range(16):put(E,tick(700+i*70),q['i4']+.35+i*.08,.06)
put(E,ping(70,.6),q['i4']+1.7,.12)
D=q['r2']-q['r1'];st=D*.215
for i in range(4):
    x=q['r1']+.15+i*st+st*.85;y=tt(st*.8);put(E,np.sin(2*np.pi*np.cumsum(300+500*y/st)/SR)*np.sin(np.pi*y/(st*.8)),x-st*.8,.025)
    for j,m_ in enumerate((79,86)):put(E,ping(m_,.4),x+j*.07,.10)
k=min(2.6,(s5-q['r2'])*.5);typ(E,q['r2']+k+.1,q['r2']+k+.9,.10);x=np.sin(2*np.pi*75*tt(.2))*np.exp(-tt(.2)/.04)+flt(rg.standard_normal(int(.2*SR)),1500)*np.exp(-tt(.2)/.02);put(E,x,q['r2']+k+1.08,.36)
for i in range(7):put(E,tick(1200+i*130),q['a3']+.14+i*min(.24,(q['a4']-q['a3']-.9)/7),.11,-.3+.1*i)
for i,k_ in enumerate(('c1','c2','c3')):put(E,ping(77+[0,4,7][i],.6),q[k_],.09,[-.4,0,.4][i])
for i,m_ in enumerate((81,84,89)):put(E,ping(m_,.5),q['c4']+.55+i*.08,.07)
for i,m_ in enumerate((77,84)):put(E,ping(m_,.5),q['c5']+i*.09,.09)
for z in(q['b2'],q['d1'],q['i1'],q['i3'],q['r1'],q['a3'],q['a4']):put(E,whoosh(.42),z-.2,.34)
for z in(q['q1'],q['d2'],s3,q['i4'],s5,q['a2']):put(E,whoosh(.5),z-.28,.28)
for z in(s2,s4,A1,s6):put(E,whoosh(.8),z-.35,.26)
E=E+verb(E,1.3,6000,.18);fo=np.clip((END-u)/.3,0,1)[:,None];sf.write('effets.wav',np.tanh((E+A)*fo),SR);print('ok',END,abs(mus).max(),abs(E).max(),abs(A).max())
