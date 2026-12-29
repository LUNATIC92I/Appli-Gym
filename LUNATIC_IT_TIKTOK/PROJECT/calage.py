"""Assemble les prises de voix, cale les scenes sur la musique (120 BPM), ecrit web/tl.json, voix.wav et le SRT.
Les sous-titres affichent l'orthographe (LUNATIC-IT, 15 000 FCFA) ; phrases.json donne aussi la forme prononcee."""
import json,re,os,subprocess,tempfile,unicodedata,difflib,numpy as np,soundfile as sf
from faster_whisper import WhisperModel
from scipy.signal import resample_poly
SR=48000;P=[[w if isinstance(w,list) else [w,w] for w in p] for p in json.load(open('voix/phrases.json'))];SC=[0,1,2,3,3,3,4,4,4,4];TMP=tempfile.mkdtemp()
W=WhisperModel(os.environ.get('WHISPER','small'),device='cpu',compute_type='int8',cpu_threads=4)
FX="rubberband=pitch=0.955:tempo=%s:formant=preserved,highpass=f=65,equalizer=f=130:t=q:w=1:g=2.5,equalizer=f=350:t=q:w=1.2:g=-2,equalizer=f=3800:t=q:w=1.2:g=2.5,equalizer=f=9000:t=q:w=1:g=1.5,deesser=i=.35,acompressor=threshold=-22dB:ratio=3.2:attack=6:release=120:makeup=5dB,aresample=48000"%os.environ.get('TEMPO','1.0')
def nz(s):
    s=re.sub(r'15[\s\u202f\xa0.]?000','quinzemille',s.lower());s=re.sub(r'\b60\b','soixante',s);s=re.sub(r'\b2\b','deux',s);s=s.replace('œ','oe');return re.sub('[^a-z]','',unicodedata.normalize('NFD',s))
seg=[];words=[]
for i,p in enumerate(P):
    x,r=sf.read(f'voix/{i}.wav');on=np.where(np.convolve(np.abs(x),np.ones(480)/480,'same')>.006)[0];x=x[max(0,on[0]-int(.03*r)):on[-1]+int(.09*r)];n=int(.01*r);x[:n]*=np.linspace(0,1,n);x[-n:]*=np.linspace(1,0,n);x*=.11/np.sqrt((x[np.abs(x)>.02]**2).mean())
    sf.write(TMP+'/a.wav',x,r);subprocess.run(['ffmpeg','-v','error','-y','-i',TMP+'/a.wav','-af',FX,'-ac','1',TMP+'/b.wav'],check=True);y,_=sf.read(TMP+'/b.wav')
    s,_=W.transcribe(resample_poly(y,1,3).astype('float32'),language='fr',word_timestamps=True);ws=[w for z in s for w in z.words]
    # alignement lettre a lettre entre la forme prononcee et la transcription horodatee
    hs='';ht=[]
    k=0
    while k<len(ws):
        w=ws[k].word;e=ws[k].end
        if w.strip()=='15' and k+1<len(ws):k+=1;w+=ws[k].word;e=ws[k].end;st=ws[k-1].start
        else:st=ws[k].start
        z=nz(w);hs+=z;ht+=[(st+(e-st)*j/len(z),st+(e-st)*(j+1)/len(z)) for j in range(len(z))];k+=1
    ref=''.join(nz(w[1]) for w in p);mp={}
    for a,b,n in difflib.SequenceMatcher(None,ref,hs,autojunk=False).get_matching_blocks():
        for j in range(n):mp[a+j]=ht[b+j]
    ks=sorted(mp);A=[];pos=0;D=len(y)/SR
    g=lambda j,e:float(np.interp(j,[-1]+ks+[len(ref)],[0]+[mp[k][e] for k in ks]+[D]))
    for w in p:n=len(nz(w[1]));A.append([w[0],g(pos,0),g(pos+n-1,1)]);pos+=n
    print(i,round(D,2),f'accord {len(ks)/len(ref):.0%}',''.join(w.word for w in ws));seg.append(y);words.append(A)
LEAD=[.7,.35,.35,.3,.45];t=0;S=[];pos=[];GAP={4:.4,5:.75,7:.6,8:.45,9:.7}
for i in range(len(P)):
    if i==0 or SC[i]!=SC[i-1]:
        s=0 if i==0 else np.ceil((t+{1:1.45,2:.15,3:.2,4:.5}[SC[i]])/.5)*.5;S.append(float(s));t=s+LEAD[SC[i]]
    else:t+=GAP[i]
    pos.append(t);t+=len(seg[i])/SR
END=float(np.ceil((t+2.1)/.5)*.5);v=np.zeros(int((END+.6)*SR))
for p,y in zip(pos,seg):a=int(p*SR);v[a:a+len(y)]+=y
sf.write('voix.wav',v,SR);WD=[[[w[0],round(w[1]+p,3),round(w[2]+p,3)] for w in g] for g,p in zip(words,pos)]
at=lambda i,k,n=0:[w[1] for w in WD[i] if w[0].lower().startswith(k)][n]
q4=lambda x:round((x-.06)*4)/4
q=dict(a2=q4(at(0,'mais')),a3=q4(at(0,'pour')),a4=q4(pos[0]+len(seg[0])/SR+.15),lo=at(1,'lunatic')-.1,b2=q4(at(1,'conçue')),b3=q4(at(1,'compétences')),sx=at(2,'60'),c2=q4(at(2,'développez')),c3=q4(at(2,'travers')),c4=q4(at(2,'familiarisez')),c5=q4(at(2,'réalités')),me=at(3,'meilleur'),d2=q4(pos[4]),px=round(at(4,'15')*2)/2,d5=q4(pos[5]),e2=q4(pos[7]),e3=q4(pos[8]),e4=q4(pos[9]-.15))
subs=[]
for g in WD:
    ch=[];cur=[]
    for w in g:
        cur.append(w);L=len(' '.join(x[0] for x in cur))
        if (L>=26 and w[0][-1] in ',.') or L>=44:ch.append(cur);cur=[]
    if cur:
        if ch and len(' '.join(x[0] for x in cur))<20:ch[-1]+=cur
        else:ch.append(cur)
    for k in ch:
        tot=len(' '.join(x[0] for x in k));ls=[k]
        if tot>28 and len(k)>1:
            j=min(range(1,len(k)),key=lambda j:abs(len(' '.join(x[0] for x in k[:j]))-tot/2)+(5 if len(k[j-1][0])<4 or k[j-1][0].startswith('15') else 0));ls=[k[:j],k[j:]]
        subs.append(dict(s=k[0][1],e=k[-1][2]+.2,lines=ls))
for a,b in zip(subs,subs[1:]):a['e']=min(a['e'],b['s']-.05) if b['s']-a['e']<.3 else a['e']
json.dump(dict(scenes=S,end=END,cue={k:round(float(x),3) for k,x in q.items()},subs=subs),open('web/tl.json','w'),ensure_ascii=False)
f=lambda t:'%02d:%02d:%02d,%03d'%(t//3600,t//60%60,t%60,round(t%1*1000)%1000)
open('../SOUS_TITRES_FR.srt','w',encoding='utf-8').write('\n'.join(f"{i}\n{f(s['s'])} --> {f(s['e'])}\n"+'\n'.join(' '.join(w[0] for w in l) for l in s['lines'])+'\n' for i,s in enumerate(subs,1)))
print('scenes',S,'fin',END);print(q)
