"""Assemble les prises de voix, cale les scenes sur la musique (120 BPM), ecrit web/tl.json, voix.wav et le SRT"""
import json,re,sys,subprocess,numpy as np,soundfile as sf
from faster_whisper import WhisperModel
from scipy.signal import resample_poly
import os
SR=48000;P=json.load(open('voix/phrases.json'));SC=[0,1,2,3,3,4,4,5,5]
W=WhisperModel(os.environ.get('WHISPER','small'),device='cpu',compute_type='int8',cpu_threads=4)
FX="rubberband=pitch=0.955:tempo=1.0:formant=preserved,highpass=f=65,equalizer=f=130:t=q:w=1:g=2.5,equalizer=f=350:t=q:w=1.2:g=-2,equalizer=f=3800:t=q:w=1.2:g=2.5,equalizer=f=9000:t=q:w=1:g=1.5,deesser=i=.35,acompressor=threshold=-22dB:ratio=3.2:attack=6:release=120:makeup=5dB,aresample=48000"
seg=[];words=[]
for i,p in enumerate(P):
    x,r=sf.read(f'voix/{i}.wav');on=np.where(np.convolve(np.abs(x),np.ones(480)/480,'same')>.006)[0];x=x[max(0,on[0]-int(.03*r)):on[-1]+int(.09*r)];n=int(.01*r);x[:n]*=np.linspace(0,1,n);x[-n:]*=np.linspace(1,0,n);x*=.11/np.sqrt((x[np.abs(x)>.02]**2).mean())
    sf.write('/tmp/_a.wav',x,r);subprocess.run(['ffmpeg','-v','error','-y','-i','/tmp/_a.wav','-af',FX,'-ac','1','/tmp/_b.wav'],check=True);y,_=sf.read('/tmp/_b.wav')
    s,_=W.transcribe(resample_poly(y,1,3).astype('float32'),language='fr',word_timestamps=True,initial_prompt=p);A=[]
    for w in(w for z in s for w in z.words):
        k=w.word.strip()
        if A and (k[0] in "'’-" or A[-1][0][-1] in "'’"):A[-1][0]+=k;A[-1][2]=float(w.end)
        else:A.append([k,float(w.start),float(w.end)])
    O=p.split()
    if len(A)!=len(O):print('ATTENTION',i,[a[0] for a in A],len(A),len(O));L=np.cumsum([0]+[len(o)+1 for o in O])/sum(len(o)+1 for o in O)*len(y)/SR;A=[[o,L[j],L[j+1]] for j,o in enumerate(O)]
    print(i,round(len(y)/SR,2),' '.join(a[0] for a in A));seg.append(y);words.append([[o,a[1],a[2]] for o,a in zip(O,A)])
LEAD=[1.0,.3,.55,.3,.3,.35];GAP=.36;t=0;S=[];pos=[]
for i in range(len(P)):
    if i==0 or SC[i]!=SC[i-1]:
        s=0 if i==0 else np.ceil((t+.12)/.5)*.5;S.append(float(s));t=s+LEAD[SC[i]]
    else:t+=GAP
    pos.append(t);t+=len(seg[i])/SR
END=float(np.ceil((t+2.0)/.5)*.5);v=np.zeros(int((END+.6)*SR))
for p,y in zip(pos,seg):a=int(p*SR);v[a:a+len(y)]+=y
sf.write('voix.wav',v,SR);WD=[[[w[0],round(w[1]+p,3),round(w[2]+p,3)] for w in g] for g,p in zip(words,pos)]
def at(i,k):return round((next(w[1] for w in WD[i] if w[0].lower().startswith(k))-.06)*4)/4
q=dict(h2=2.25,h3=3.75,p2=at(1,'professionnels'),p3=at(1,'neutraliser'),a2=at(2,'accompagne'),f1=S[3],f2=at(3,'threat'),f3=at(3,'investigation'),f4=at(3,'ethical'),f5=at(3,'pentesting'),t1=at(4,'maîtriser'),f6=at(4,'utilisés'),x2=at(6,'développez'),x3=at(6,'orientée'),url=at(8,'rejoignez'))
subs=[]
for g in WD:
    ch=[];cur=[]
    for w in g:
        cur.append(w);L=len(' '.join(x[0] for x in cur))
        if (L>=30 and w[0][-1] in ',.') or L>=46:ch.append(cur);cur=[]
    if cur:
        if ch and len(' '.join(x[0] for x in cur))<14:ch[-1]+=cur
        else:ch.append(cur)
    for k in ch:
        tot=len(' '.join(x[0] for x in k));ls=[k]
        if tot>30:
            j=min(range(1,len(k)),key=lambda j:abs(len(' '.join(x[0] for x in k[:j]))-tot/2)+(4 if len(k[j-1][0])<4 else 0));ls=[k[:j],k[j:]]
        subs.append(dict(s=k[0][1],e=k[-1][2]+.18,lines=ls))
for a,b in zip(subs,subs[1:]):a['e']=min(a['e'],b['s']-.05) if b['s']-a['e']<.3 else a['e'];
sh=[[S[1],0,'whip'],[q['p2'],0,'zoom'],[q['p3'],0,'whip'],[q['a2'],0,'zoom'],[S[3],0,'whip'],*[[q[k],0,'whip'] for k in('f2','f3','f4','f5','f6','x2','x3')],[q['t1'],0,'zoom'],[S[4],0,'zoom']]
json.dump(dict(scenes=S,end=END,cue=q,subs=subs,shots=sorted(sh)),open('web/tl.json','w'),ensure_ascii=False)
f=lambda t:'%02d:%02d:%02d,%03d'%(t//3600,t//60%60,t%60,round(t%1*1000)%1000)
open('../SUBTITLES_FR.srt','w',encoding='utf-8').write('\n'.join(f"{i}\n{f(s['s'])} --> {f(s['e'])}\n"+'\n'.join(' '.join(w[0] for w in l) for l in s['lines'])+'\n' for i,s in enumerate(subs,1)))
print('scenes',S,'fin',END);print(q)
