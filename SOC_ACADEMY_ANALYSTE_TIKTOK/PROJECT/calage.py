"""Assemble les prises de voix, cale les scenes sur la musique (120 BPM), ecrit web/tl.json, voix.wav et le SRT"""
import json,subprocess,os,sys,numpy as np,soundfile as sf
from faster_whisper import WhisperModel
from scipy.signal import resample_poly
SR=48000;P=json.load(open('voix/phrases.json'));SC=[0,0,1,2,2,3,4,4,4,5,5,5]
FX="rubberband=pitch=%.3f:tempo=0.97:formant=preserved,highpass=f=65,equalizer=f=130:t=q:w=1:g=2.5,equalizer=f=350:t=q:w=1.2:g=-2,equalizer=f=3800:t=q:w=1.2:g=2.5,equalizer=f=9000:t=q:w=1:g=1.5,deesser=i=.35,acompressor=threshold=-22dB:ratio=3:attack=6:release=120:makeup=5dB,aresample=48000"
def hauteur(x,r):
    """Rapproche chaque phrase d'une hauteur mediane grave et constante (114 Hz), formants preserves"""
    x=resample_poly(x,1,3);r//=3;n=int(.05*r);F=[]
    for a in range(0,len(x)-n,int(.02*r)):
        w=x[a:a+n]*np.hanning(n)
        if np.sqrt((w**2).mean())<.015:continue
        c=np.correlate(w,w,'full')[n-1:];l=r//260;k=l+c[l:r//65].argmax()
        if c[k]/c[0]>.5:F.append(r/k)
    f=float(np.median(F));p=float(np.clip(114/f,.87,.99));print('  hauteur %.0f Hz, facteur %.2f'%(f,p));return p
W=WhisperModel(os.environ.get('WHISPER','small'),device='cpu',compute_type='int8',cpu_threads=4)
seg=[];words=[]
for i,p in enumerate(P):
    x,r=sf.read(f'voix/{i}.wav');on=np.where(np.convolve(np.abs(x),np.ones(480)/480,'same')>.006)[0];x=x[max(0,on[0]-int(.03*r)):on[-1]+int(.12*r)];n=int(.01*r);x[:n]*=np.linspace(0,1,n);x[-n:]*=np.linspace(1,0,n);x*=.11/np.sqrt((x[np.abs(x)>.02]**2).mean())
    sf.write('/tmp/_a.wav',x,r);subprocess.run(['ffmpeg','-v','error','-y','-i','/tmp/_a.wav','-af',FX%hauteur(x,r),'-ac','1','/tmp/_b.wav'],check=True);y,_=sf.read('/tmp/_b.wav')
    s,_=W.transcribe(resample_poly(y,1,3).astype('float32'),language='fr',word_timestamps=True,initial_prompt=p);A=[]
    for w in(w for z in s for w in z.words):
        k=w.word.strip()
        if A and (k[0] in "'’-" or A[-1][0][-1] in "'’" or k in '?!'):A[-1][0]+=k;A[-1][2]=float(w.end)
        else:A.append([k,float(w.start),float(w.end)])
    O=p.replace(' ?','\u00a0?').split(' ')
    if len(A)!=len(O):print('ATTENTION',i,[a[0] for a in A],len(A),len(O));L=np.cumsum([0]+[len(o)+1 for o in O])/sum(len(o)+1 for o in O)*len(y)/SR;A=[[o,L[j],L[j+1]] for j,o in enumerate(O)]
    print(i,round(len(y)/SR,2),' '.join(a[0] for a in A));seg.append(y);words.append([[o,a[1],a[2]] for o,a in zip(O,A)])
# L'adresse est epelee a l'oral, ecrite normalement a l'ecran
for g in words:
    for w in g:
        if w[0].startswith('Academy'):w[0]=w[0].replace('Academy','ACADEMY')
u=words[-1];words[-1]=u[:4]+[['www.cybersecurity-soc.com.',u[4][1],u[-1][2]]]
LEAD=[1.1,.6,.5,.7,.5,1.1];TAIL=[.25,2.3,1.5,1.7,.3,0];GAP={1:.55,4:.5,7:.95,8:.5,10:.4,11:.45};t=0;S=[];pos=[]
for i in range(len(P)):
    if i==0 or SC[i]!=SC[i-1]:
        s=0 if i==0 else np.ceil((t+TAIL[SC[i-1]])/.5)*.5;S.append(float(s));t=s+LEAD[SC[i]]
    else:t+=GAP[i]
    pos.append(t);t+=len(seg[i])/SR
END=float(np.ceil((t+2.6)/.5)*.5);v=np.zeros(int((END+.6)*SR))
for p,y in zip(pos,seg):a=int(p*SR);v[a:a+len(y)]+=y
sf.write('voix.wav',v,SR);WD=[[[w[0],round(w[1]+p,3),round(w[2]+p,3)] for w in g] for g,p in zip(words,pos)]
def at(i,k):return round((next(w[1] for w in WD[i] if w[0].lower().startswith(k))-.08)*4)/4
def fin(i):return WD[i][-1][2]
q=dict(b1=at(0,'milliers'),b2=at(0,'compromettre'),b3=at(0,'informatiques'),q1=round((pos[1]-.2)*4)/4,
 d1=at(2,'surveille'),d1b=at(2,'détecte'),d1c=at(2,'identifie'),d2=at(2,'comportements'),d3=round((fin(2)+.1)*4)/4,
 i1=round((pos[4]-.15)*4)/4,i2=at(4,'analyser'),i3=at(4,'identifier'),i4=at(4,'déterminer'),
 r1=at(5,"l'analyste"),r2=at(5,'protéger'),
 a1=round((pos[7]-.45)*2)/2,a2=at(7,'votre'),a3=round((pos[8]-.1)*4)/4,a4=at(8,'entraînez'),a5=at(8,'préparez'),
 c1=at(9,'apprenez'),c2=at(9,'analysez'),c3=at(9,'protégez'),c4=round(pos[10],2),c5=round(pos[11],2),c6=round(WD[11][4][1],2))
CLE={'cyberattaques','sécurité','défense','surveille','détecte','identifie','suspects','cybersécurité','alertes','comprendre','preuves','techniques','risque','menace','réponse','incident','protéger','critiques','analyste','academy','soc','formation','compétences','analyser','réalités','terrain','apprenez','analysez','protégez','www','security','operations','center'}
def cle(w):
    k=w.lower().replace('\u00a0','').strip('.,?!');k=k.split("'")[-1];return int(k in CLE or k.startswith('www') or k.endswith('-vous') is False and k.split('-')[0] in CLE)
subs=[]
for g in WD:
    ch=[];cur=[]
    for w in g:
        cur.append(w);L=len(' '.join(x[0] for x in cur))
        if (L>=24 and w[0][-1] in ',.?') or L>=42:
            r=[cur.pop()] if cur[-1][0].lower() in('et','de','à','les','la','le','des','du','aux',"d'un",'un','une') and len(cur)>1 else []
            ch.append(cur);cur=r
    if cur:
        if ch and len(' '.join(x[0] for x in cur))<15:ch[-1]+=cur
        else:ch.append(cur)
    for k in ch:
        tot=len(' '.join(x[0] for x in k));ls=[k]
        if tot>28 and len(k)>1:
            j=min(range(1,len(k)),key=lambda j:abs(len(' '.join(x[0] for x in k[:j]))-tot/2)+(5 if len(k[j-1][0])<4 else 0));ls=[k[:j],k[j:]]
        subs.append(dict(s=k[0][1],e=k[-1][2]+.2,lines=[[[*w,cle(w[0])] for w in l] for l in ls]))
for a,b in zip(subs,subs[1:]):a['e']=min(a['e'],b['s']-.05) if b['s']-a['e']<.3 else a['e']
json.dump(dict(scenes=S,end=END,cue={k:float(x) for k,x in q.items()},subs=subs),open('web/tl.json','w'),ensure_ascii=False)
f=lambda t:'%02d:%02d:%02d,%03d'%(t//3600,t//60%60,t%60,round(t%1*1000)%1000)
open('../SOUS_TITRES_FR.srt','w',encoding='utf-8').write('\n'.join(f"{i}\n{f(s['s'])} --> {f(s['e'])}\n"+'\n'.join(' '.join(w[0] for w in l) for l in s['lines'])+'\n' for i,s in enumerate(subs,1)))
print('scenes',S,'fin',END);print(q)
