"""Musique et bruitages originaux, synthetises a partir de tl.json. Sorties : musique.wav, effets.wav"""
import json,numpy as np,soundfile as sf
from scipy.signal import butter,sosfilt,fftconvolve
SR=48000;T=json.load(open('web/tl.json'));END=T['end'];N=int((END+.6)*SR);q=T['cue'];S=T['scenes'];rg=np.random.default_rng(7)
def flt(x,f,k='low',o=2):return sosfilt(butter(o,f,k,fs=SR,output='sos'),x,axis=0)
def tt(d):return np.arange(int(d*SR))/SR
def env(n,a,d,p=1.):t=np.arange(n)/SR;return np.minimum(1,t/max(a,1e-4))*np.exp(-np.maximum(0,t-a)/d)**p
def put(b,x,t,g=1.,pan=0.):
    i=int(t*SR);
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
kick_t=tt(.42);KICK=np.sin(2*np.pi*(46*kick_t+ 120*.035*(1-np.exp(-kick_t/.035))))*np.exp(-kick_t/.13);KICK[:200]+=rg.standard_normal(200)*.25*np.linspace(1,0,200)
h=tt(.05);HAT=flt(rg.standard_normal(len(h)),8000,'high')*np.exp(-h/.014);h=tt(.28);OH=flt(rg.standard_normal(len(h)),7500,'high')*np.exp(-h/.07)
c=tt(.35);CLAP=flt(flt(rg.standard_normal(len(c)),900,'high'),7000)*np.exp(-c/.075)+.5*np.sin(2*np.pi*185*c)*np.exp(-c/.05)
def impact(d=3.2):
    t=tt(d);x=np.sin(2*np.pi*(34*t+70*.09*(1-np.exp(-t/.09))))*np.exp(-t/.75)*1.1;n=flt(rg.standard_normal(len(t)),1800)*np.exp(-t/.22)*.8;return np.tanh((x+n)*1.4)
def braam(m,d=2.6):
    t=tt(d);x=sum(saw(hz(m+o),d,dt,rg.random()) for o in(0,-12,7) for dt in(-.006,0,.005));y=np.zeros_like(x);n=len(x);k=1024
    for i in range(0,n,k):  # ouverture progressive du filtre
        pass
    a=flt(x,260,o=2);b=flt(x,1500,o=2);w=np.clip(t/.18,0,1)*np.exp(-t/.8);y=a+b*w*.8;return np.tanh(y*.55)*np.minimum(1,t/.02)*np.exp(-np.maximum(0,t-.9)/.55)
def riser(d):
    t=tt(d);k=t/d;x=rg.standard_normal(len(t));a=flt(x,[400,1600],'band');b=flt(x,[2000,9000],'band');s=np.sin(2*np.pi*np.cumsum(180*2**(k*2.6))/SR);return (a*(1-k)+b*k)*k**2.2*.7+s*k**3*.18
def whoosh(d=.5):
    t=tt(d);k=t/d;e=np.sin(np.pi*k**.7)**2;x=rg.standard_normal(len(t));m=flt(x,[300,1200],'band')*(1-k)+flt(x,[1500,6000],'band')*k;y=m*e;return np.stack([y*np.cos(k*1.57),y*np.sin(k*1.57)],1)
BT=.5;CH=[[35,47,54,62,66],[31,43,55,62,66],[38,50,57,62,66],[33,45,57,61,64]]  # Si mineur, Sol, Re, La
PX=q['px'];SM=[0,S[1],S[2],PX,S[4]]
sec=lambda t:sum(t>=s-1e-6 for s in SM)  # 1 intrigue, 2 ouverture, 3 rythme, 4 prix, 5 conclusion
CR=lambda t:S[3]-1e-6<=t<PX-1e-6         # suspension avant le prix
pad,arp,bas,dr,fx=Z(),Z(),Z(),Z(),Z();duck=np.ones(N)
for b in range(int(END/2)+1):
    t0=b*2.;k=sec(t0+.01);ch=CH[b%4]
    if t0>END-2.4:break
    for i,m in enumerate(ch[1:]):
        x=sum(saw(hz(m),2.5,dt,rg.random()) for dt in(-.005,-.0015,.002,.006));x=flt(x,{1:380,2:1000,3:1400,4:2500,5:2200}[k])*np.minimum(1,tt(2.5)/.25)*np.clip((2.5-tt(2.5))/.5,0,1);put(pad,x,t0,.028,[-.6,.5,-.3,.7][i])
    # piano clair a partir de la solution
    if k>=2:
        for j,(m,d) in enumerate([(ch[2]+12,0),(ch[3]+12,.75),(ch[4]+12,1.25)]):
            y=tt(1.6);x=(np.sin(2*np.pi*hz(m)*y)+.4*np.sin(4*np.pi*hz(m)*y)*np.exp(-y/.25)+.15*np.sin(6*np.pi*hz(m)*y)*np.exp(-y/.12))*env(len(y),.004,.5);put(arp,x,t0+d,.075,[-.3,.1,.35][j])
    for s in range(16):
        t=t0+s*BT/4;kk=sec(t+.001);cr=CR(t+.001)
        if t>END-2.2:break
        if kk>=2 and not cr:
            f=hz(ch[0]);x=saw(f,.13)+saw(f,.13,.004)+np.sin(2*np.pi*f*tt(.13))*1.4;co={2:300,3:520,4:950,5:800}[kk]*(1+.5*(s%4==2));put(bas,flt(x,co)*env(len(x),.004,.075),t,.13)
        if kk>=3 or cr:
            seq=[0,2,1,3,2,1,3,2];m=ch[1+seq[s%8]]+12+(12 if s%16 in(6,14) else 0);x=saw(hz(m),.3)*.5+np.sin(2*np.pi*hz(m)*tt(.3));put(arp,flt(x,2600)*env(len(x),.003,.07),t,.030 if cr else .046,(-1)**s*.55)
        kick=not cr and ((kk==2 and t>=S[1]+2 and s in(0,8)) or (kk>=3 and s%4==0))
        if any(abs(t-(x-j*.125))<.01 for x in(S[2],PX,S[4]) for j in range(1,4)):kick=False
        if kick:
            put(dr,KICK,t,.62);i=int(t*SR);n=int(.22*SR);duck[i:i+n]=np.minimum(duck[i:i+n],np.linspace(.35,1,n)[:len(duck[i:i+n])])
        if kk>=3 and not cr and s in(4,12):put(dr,CLAP,t,.13 if kk==3 else .2)
        if cr and t>=PX-1.:put(dr,CLAP,t,.05+.10*(1-(PX-t)))   # roulement
        if kk==2 and s%4==2:put(dr,HAT,t,.08,.3)
        if kk>=3 and not cr:put(dr,HAT,t,.10 if s%4==2 else .045,.3 if s%2 else -.3)
        if kk>=4 and s%4==2:put(dr,OH,t,.05,-.2)
# nappe grave d'ouverture
t=tt(S[1]);dro=np.stack([flt(saw(hz(23+12),S[1],d)+saw(hz(23),S[1],-d),190) for d in(.003,-.004)],1)*np.minimum(1,t/.4)[:,None];put(pad,dro,0,.15)
for i,(m,u) in enumerate([(66,.5),(61,2.5),(62,4.5),(59,5.75)]):y=tt(2.);put(fx,np.sin(2*np.pi*hz(m)*y)*env(len(y),.01,.6),u,.07,[-.3,.3,0,.2][i])
# accents
put(fx,impact(),.05,.30);put(fx,impact(2.4),q['a3'],.26)
put(fx,riser(1.7),S[1]-1.7,.34);put(fx,impact(),S[1],.55);put(fx,riser(1.4),S[2]-1.4,.22);put(fx,impact(2.),S[2],.34)
put(fx,riser(2.4),PX-2.4,.44);put(fx,impact(3.4),PX,.80);put(fx,braam(35,3.),PX,.30);put(fx,impact(2.2),q['d5'],.30)
put(fx,riser(1.5),S[4]-1.5,.28);put(fx,impact(3.),S[4],.55)
# signature sonore finale
e=END-2.4
for i,m in enumerate([62,69,74,78]):
    x=np.sin(2*np.pi*hz(m)*tt(2.6))+.35*np.sin(4*np.pi*hz(m)*tt(2.6))+.12*np.sin(6*np.pi*hz(m)*tt(2.6));put(fx,x*env(len(x),.004,.75),e+i*.125,.15,[-.4,.3,-.1,.4][i])
for m in(26,38,50,57,62,66):put(fx,flt(saw(hz(m),2.6)+saw(hz(m),2.6,.004),1300)*np.minimum(1,tt(2.6)/.03)*np.exp(-tt(2.6)/.9),e+.375,.045)
put(fx,impact(2.6),e+.375,.5)
d=int(.375*SR);dl=np.zeros_like(arp);
for r in range(1,4):dl[d*r:]+=arp[:-d*r][:,::-1]*.42**r
arp+=dl
mus=(pad+verb(pad,2.6,4000,.35))*duck[:,None]*1.15+bas*duck[:,None]+(arp+verb(arp,2.2,6000,.4))*(.5+.5*duck[:,None])+dr+verb(dr*.25,1.,5000,.35)+fx+verb(fx,3.,4500,.32)
fo=np.clip((END-np.arange(N)/SR)/.25,0,1)[:,None];mus=np.tanh(mus*1.25*fo)*.8
# BRUITAGES
E=Z()
def beep(f,d=.11):x=np.sin(2*np.pi*f*tt(d))+.3*np.sin(4*np.pi*f*tt(d));return x*np.minimum(1,tt(d)/.004)*np.clip((d-tt(d))/.02,0,1)
def tick(f=1900):return beep(f,.045)*np.exp(-tt(.045)/.015)
def key():
    n=int(.045*SR);x=rg.standard_normal(n)*np.exp(-np.arange(n)/SR/.006);return flt(flt(x,5200+rg.random()*1500),700,'high')+.35*np.sin(2*np.pi*(150+rg.random()*60)*np.arange(n)/SR)*np.exp(-np.arange(n)/SR/.01)
def typ(a,b,g=.16):
    t=a
    while t<b:put(E,key(),t,g*(.6+.6*rg.random()),rg.random()*.6-.3);t+=.055+rg.random()*.07+(.12 if rg.random()<.12 else 0)
for t in(.15,.55):put(E,tick(1500),t,.16)
typ(.05,1.3,.12)
for i in range(5):put(E,tick(1300+i*90),q['a2']+.05+i*.11,.13)
x=np.sin(2*np.pi*70*tt(.2))*np.exp(-tt(.2)/.04)+flt(rg.standard_normal(int(.2*SR)),1500)*np.exp(-tt(.2)/.02);put(E,x,S[1]-.42,.34)  # fermeture du portable
W_=[q[k] for k in('a2','a4','b2','c2','c4','c5','d2','d5')]+[S[2]];Z_=[q[k] for k in('a3','b3','c3','e2')]+[S[3]]
for t in W_:put(E,whoosh(.42),t-.2,.40)
for t in Z_:put(E,whoosh(.5),t-.28,.32)
for t in(S[1],S[4],q['e4']):put(E,whoosh(.8),t-.35,.26)
for i,m in enumerate((74,78,81)):x=beep(hz(m),.5)*np.exp(-tt(.5)/.16);put(E,x,q['lo']+i*.09,.11)
c0,c1=S[2]+.25,q['sx']+.1
for i in range(20):put(E,tick(1500+i*40),c0+(c1-c0)*(1-(1-i/20)**.4),.07)
put(E,beep(hz(86),.4)*np.exp(-tt(.4)/.13),c1,.12)
typ(q['c2']+.05,q['c3']-.15,.15);put(E,tick(2200),q['c3']+.8,.13)
for i,m in enumerate((81,86)):x=beep(hz(m),.4)*np.exp(-tt(.4)/.12);put(E,x,q['c4']+.15+i*.12,.10)
def coin(t,g):
    for f in(2637,3520,5274):y=tt(.9);put(E,np.sin(2*np.pi*f*y)*np.exp(-y/.22),t,g,rg.random()-.5)
coin(PX+.45,.045);coin(PX+.58,.035);coin(q['d5']+.1,.03)
for i,m in enumerate((81,86,90)):x=beep(hz(m),.45)*np.exp(-tt(.45)/.14);put(E,x,q['e3']+i*.08,.10)
put(E,tick(2000),q['e2']+.5,.14)
E=E+verb(E,1.3,6000,.18);sf.write('musique.wav',mus,SR);sf.write('effets.wav',np.tanh(E),SR);print('ok',END,abs(mus).max(),abs(E).max())
