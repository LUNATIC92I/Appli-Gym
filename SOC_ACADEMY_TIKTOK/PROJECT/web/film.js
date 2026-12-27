import {W,H,CY,BL,BG,TX,MU,RED,GR,cl,lerp,seg,out,io,inn,rnd,rr,tx,title,typed,siem,reticle} from './util.js';
import * as GL from './gl.js';
export const cv=document.createElement('canvas');cv.width=W;cv.height=H;const c=cv.getContext('2d'),tmp=document.createElement('canvas');tmp.width=W;tmp.height=H;const tc=tmp.getContext('2d');
const sm=document.createElement('canvas');sm.width=1600;sm.height=1000;let T,logo,IM={};const cache=new Map();
const load=async u=>{const i=new Image();i.src=u;await i.decode();return i};
export async function init(){T=await (await fetch('tl.json')).json();await GL.init();logo=await load('img/logo.png');for(const n of ['scan_syn','beaconing','fenetre_principale','io_graph'])IM[n]=await load(`img/ws_${n}.png`);build();return T}
const N={code:120,back:120,face:160,kb:130,learn:160,learn2:150,focus:120,room:100};
async function ft(name,t,o={}){const n=Math.min(N[name],Math.max(1,1+Math.floor((o.from||0)+t*30*(o.sp||1)))),u=`ft/${name}/${String(n).padStart(3,'0')}.jpg`;let i=cache.get(u);if(!i){i=await load(u);cache.set(u,i);if(cache.size>6)cache.delete(cache.keys().next().value)}
 const s=(o.z0||1.02)+(o.dz||.05)*t;c.save();c.translate(W/2+(o.x||0),H/2+(o.y||0));c.scale(s,s);c.drawImage(i,-W/2,-H/2,W,H);c.restore()}
const DY={globe:-150,net:-330,disk:-170,layers:-330,steps:-260,phone:-150,wall:-60},DS={};
const gl=(n,...a)=>{const k=DS[n]||1;c.drawImage(GL.render(n,...a),W/2*(1-k),H/2*(1-k)+(DY[n]||0),W*k,H*k)};
const pj=(n,v)=>{const k=DS[n]||1,[x,y]=GL.proj(n,v);return[W/2+(x-W/2)*k,H/2+(y-H/2)*k+(DY[n]||0)]};
function grad(y0,y1,a=.85){const g=c.createLinearGradient(0,y0,0,y1);g.addColorStop(0,'rgba(3,6,12,0)');g.addColorStop(1,`rgba(3,6,12,${a})`);c.fillStyle=g;c.fillRect(0,Math.min(y0,y1),W,Math.abs(y1-y0));}
const foot=(a=.92)=>{grad(780,1330,a);c.fillStyle=`rgba(3,6,12,${a})`;c.fillRect(0,1330,W,H-1330)};
function alertCard(t,x,y,w,o){const a=out(seg(t,0,.4));if(a<=0)return;c.save();c.globalAlpha=a;c.translate(x+(1-a)*90,y);const h=o.h||150;c.shadowColor='rgba(0,0,0,.6)';c.shadowBlur=40;rr(c,0,0,w,h,14,'rgba(8,15,28,.93)');c.shadowBlur=0;rr(c,0,0,w,h,14,null,(o.co||RED)+'88',2);rr(c,0,18,6,h-36,3,o.co||RED);tx(c,o.t,34,58,34,{w:700});tx(c,o.s,34,108,27,{m:1,w:500,c:MU});if(o.r)tx(c,o.r,w-28,58,25,{w:700,c:o.co||RED,a:'right'});c.restore()}
function win(x,y,w,h,name){c.save();c.shadowColor='rgba(0,0,0,.7)';c.shadowBlur=60;rr(c,x,y,w,h,16,'rgba(6,11,21,.95)');c.restore();rr(c,x,y,w,h,16,null,'#1b4a63',2);c.fillStyle='#12304a';c.fillRect(x+1,y+58,w-2,2);['#ff5f57','#febc2e','#28c840'].forEach((k,i)=>rr(c,x+24+i*30,y+22,16,16,8,k));tx(c,name,x+w/2,y+39,24,{w:500,c:MU,a:'center'})}
// Bandeau de spécialité : numéro et intitulé
function spec(t,d,n,lines){foot(.97);title(c,lines,t,.04,d+.4,{sz:lines.some(l=>l.length>11)?92:108,y:1240});const a=out(seg(t,.05,.45)),lh=lines.length*(lines.some(l=>l.length>11)?101:119);c.globalAlpha=a;for(let i=0;i<6;i++)rr(c,82+i*56,1240-lh-34,44,7,3.5,i<n?CY:'rgba(255,255,255,.22)');c.globalAlpha=1}
function count(v){return Math.round(v)}
let SH=[];
function build(){const [s1,s2,s3,s4,s5,s6]=T.scenes,q=T.cue;
 const add=(a,tr,f)=>SH.push({a,tr,f});
 // 1. ACCROCHE
 add(0,'cut',async(t)=>{c.fillStyle='#000';c.fillRect(0,0,W,H);if(t>.12){await ft('code',t,{sp:1.4,z0:1.25,dz:.12});c.fillStyle='rgba(2,4,10,.45)';c.fillRect(0,0,W,H)}
  const k=out(seg(t,.1,.36));if(k>0){const p=.5+.5*Math.sin(t*17),s=lerp(1.6,1,k),sh=(1-seg(t,.1,.75))*22;c.save();c.translate(W/2+Math.sin(t*90)*sh,840+Math.cos(t*77)*sh);c.scale(s,s);c.globalAlpha=k;c.shadowColor=RED;c.shadowBlur=70+50*p;rr(c,-460,-230,920,460,22,'rgba(20,5,12,.95)',RED,5);c.shadowBlur=0;rr(c,-460,-230,920,92,[22,22,0,0],RED);tx(c,'ALERTE CRITIQUE',0,-166,54,{w:700,a:'center',c:'#fff',ls:5});tx(c,'Intrusion en cours',0,-30,76,{w:700,a:'center',ls:-1});tx(c,typed('203.0.113.45  >  srv-ad-01',t,.35,48),-390,62,40,{m:1,w:500,c:'#ffb9c0'});rr(c,-390,120,780,14,7,'rgba(255,255,255,.14)');rr(c,-390,120,780*out(seg(t,.4,1.9)),14,7,RED);tx(c,'Accès aux comptes administrateurs',-390,184,32,{w:500,c:'#e7bcc3'});c.restore()}});
 add(q.h2,'glitch',async(t)=>{await ft('room',t,{z0:1.05,dz:.10});c.fillStyle='rgba(255,40,60,'+(.10+.08*Math.sin(t*14))+')';c.fillRect(0,0,W,H);foot(.6);alertCard(t-.1,90,560,820,{t:'Serveur compromis',s:'srv-web-02',r:'CRITIQUE'});alertCard(t-.35,90,736,820,{t:'Comptes verrouillés',s:'corp.example, 214 comptes',r:'CRITIQUE'});alertCard(t-.6,90,912,820,{t:'Fichiers chiffrés',s:'10.10.30.25/partage',r:'CRITIQUE'})});
 add(q.h3,'flash',(t,d)=>{gl('globe',t);foot(.8);title(c,['LE MONDE','NUMÉRIQUE A BESOIN','*DE NOUVEAUX','*EXPERTS.'],t,.15,d+.4,{sz:88,y:1270})});
 // 2. PROBLEME
 add(s2,'whip',async(t)=>{await ft('back',t,{z0:1.04,dz:.05});foot(.75);title(c,['LES CYBERMENACES','*ÉVOLUENT.'],t,.2,q.p2-s2+.1,{sz:96,y:1240})});
 add(q.p2,'zoom',async(t)=>{await ft('face',t,{from:55,z0:1.02,dz:.03,y:-60});foot(.8);alertCard(t-.35,80,1010,830,{t:'Activité suspecte détectée',s:'PC-COMPTA-015',r:'ÉLEVÉE',co:'#ffb020'});alertCard(t-.8,80,1176,830,{t:'Analyse du poste en cours',s:'processus, réseau, journaux',co:CY})});
 add(q.p3,'whip',(t,d)=>{gl('wall',t,{d:d+.3,spike:.7});foot(.88);title(c,['ET LES COMPÉTENCES','*DOIVENT SUIVRE.'],t,.15,d+.4,{sz:88,y:1240})});
 // 3. SOC ACADEMY
 add(s3,'flash',(t)=>{gl('logo',t,{y:1.0});const a=out(seg(t,.75,1.3));c.globalAlpha=a;tx(c,'BIENVENUE CHEZ',W/2,1130,42,{w:600,a:'center',c:CY,ls:lerp(26,9,a)});c.globalAlpha=1;title(c,['SOC ACADEMY'],t,.9,0,{sz:134,y:1262,a:'center'})});
 add(q.a2,'zoom',(t,d)=>{gl('phone',t,d+.6);grad(900,1160,1);c.fillStyle='rgb(3,6,12)';c.fillRect(0,1160,W,240);c.fillRect(0,1400,W,520);[[92,'modules'],[11,'niveaux'],[15,'scénarios SOC']].forEach(([n,l],i)=>{const a=out(seg(t,.7+i*.16,1.25+i*.16)),x=[215,500,800][i];c.globalAlpha=a;tx(c,String(count(n*out(seg(t,.7+i*.16,1.7+i*.16)))),x,1290+(1-a)*50,104,{w:700,a:'center',ls:-3});tx(c,l,x,1340+(1-a)*50,34,{w:500,a:'center',c:CY});c.globalAlpha=1})});
 // 4. FORMATIONS
 add(s4,'whip',(t,d)=>{gl('wall',t+1.6,{d:d+2.4,spike:2.6});spec(t,d,1,['SOC','ANALYSIS'])});
 add(q.f2,'whip',(t,d)=>{gl('net',t);const p=pj('net',GL.sc.net.w),a=out(seg(t,.3,.8));reticle(c,p[0],p[1],lerp(420,150,a),a,'#fff',t);spec(t,d,2,['THREAT','HUNTING'])});
 add(q.f3,'whip',(t,d)=>{gl('disk',t+.2);spec(t,d,3,['DIGITAL','FORENSICS'])});
 add(q.f4,'whip',async(t,d)=>{await ft('kb',t,{from:20,z0:1.1,dz:.05});c.fillStyle='rgba(3,8,18,.35)';c.fillRect(0,0,W,H);win(70,330,940,520,'labo-10.10.20.0');['$ nmap -sV 10.10.20.40','PORT     ÉTAT     SERVICE','22/tcp   ouvert   ssh','80/tcp   ouvert   http','445/tcp  ouvert   smb'].forEach((l,i)=>tx(c,typed(l,t,.1+i*.16,90),110,460+i*78,42,{m:1,w:500,c:i===0?'#fff':i===1?MU:CY}));spec(t,d,4,['ETHICAL','HACKING'])});
 add(q.f5,'whip',(t,d)=>{gl('layers',t,d);['Internet','Zone exposée','Réseau interne'].forEach((s,i)=>{const p=pj('layers',new GL.THREE.Vector3(-2.5,GL.sc.layers.Y[i]+.1,2.5).applyEuler(GL.sc.layers.pl[0].parent.rotation)),a=out(seg(t,.3+i*.1,.7+i*.1));c.globalAlpha=a;tx(c,s,p[0]-70,p[1]-16,32,{w:600,c:'#cfe6f5'});c.globalAlpha=1});spec(t,d,5,['PENETRATION','TESTING'])});
 add(q.t1,'zoom',(t,d)=>{const bg=c.createRadialGradient(W/2,700,50,W/2,700,1100);bg.addColorStop(0,'#0b2f63');bg.addColorStop(1,BG);c.fillStyle=bg;c.fillRect(0,0,W,H);['fenetre_principale','beaconing','scan_syn'].forEach((n,i)=>{const im=IM[n],a=out(seg(t,i*.28,i*.28+.55));if(a<=0)return;const w=[1000,940,960][i],h=w*im.height/im.width,x=[-60,150,-10][i],y=[250,700,960][i];c.save();c.globalAlpha=a;c.translate(x+w/2+lerp(500*(i%2?1:-1),0,a)+t*(i%2?-14:14),y+h/2);c.rotate([-.035,.03,-.02][i]);c.shadowColor='rgba(0,0,0,.75)';c.shadowBlur=60;c.shadowOffsetY=24;c.filter='brightness(.8) saturate(.75)';c.drawImage(im,-w/2,-h/2,w,h);c.filter='none';c.shadowColor='transparent';c.fillStyle='rgba(20,90,170,.16)';c.fillRect(-w/2,-h/2,w,h);c.strokeStyle='#2a7ea0';c.lineWidth=2;c.strokeRect(-w/2,-h/2,w,h);c.restore()});});
 add(q.f6,'whip',(t,d)=>{gl('steps',t,d);foot(.86);spec(t,d,6,['CERTIFICATION','PREPARATION'])});
 // 5. TRANSFORMATION
 add(s5,'zoom',async(t,d)=>{await ft('learn',t,{z0:1.03,dz:.035});foot(.8);title(c,['*APPRENEZ.'],t,.15,d+.4,{sz:140,y:1250})});
 const lab=(t,t0,d)=>{const x=60,y=300,w=960,h=600;c.save();c.shadowColor='rgba(0,0,0,.8)';c.shadowBlur=70;rr(c,x,y,w,h,16,'#060b15');c.restore();const dn=seg(t,t0,t0+.3);siem(sm.getContext('2d'),t,{fix:1,sel:1,done:dn});c.save();c.beginPath();c.roundRect(x,y,w,h,16);c.clip();const z=lerp(1,1.42,io(seg(t,.3,1.5)));const cx=x+w*.4,cy=y+h*.92;c.translate(cx,cy);c.scale(z,z);c.translate(-cx,-cy);c.drawImage(sm,x,y,w,h);c.restore();rr(c,x,y,w,h,16,null,dn?GR:'#2a7ea0',3)};
 add(q.x2,'whip',async(t,d)=>{await ft('kb',t,{from:30,z0:1.03,dz:.04});c.fillStyle='rgba(3,8,18,.28)';c.fillRect(0,0,W,H);lab(t,99,d);foot(.8);title(c,['*PRATIQUEZ.'],t,.15,d+.4,{sz:140,y:1250})});
 add(q.x3,'whip',async(t,d)=>{await ft('learn2',t,{from:80,z0:1.03,dz:.02});foot(.84);const a=out(seg(t,.15,.6)),g=io(seg(t,.35,1.5));c.globalAlpha=a;const ok=g>.98;rr(c,80,880,820,190,16,'rgba(8,15,28,.92)',ok?GR:'#2a7ea0',3);tx(c,ok?'Incident résolu':'Confinement du poste',116,946,42,{w:700,c:ok?GR:TX});tx(c,Math.round(g*100)+' %',864,946,42,{w:700,a:'right',c:ok?GR:CY});rr(c,116,990,748,18,9,'rgba(255,255,255,.14)');rr(c,116,990,Math.max(18,748*g),18,9,ok?GR:CY);tx(c,'Menace identifiée, périmètre isolé',116,1046,28,{w:500,c:MU});c.globalAlpha=1;title(c,['*PROGRESSEZ.'],t,.15,d+.4,{sz:140,y:1250})});
 // 6. APPEL A L'ACTION
 add(s6,'flash',(t,d)=>{gl('logo',t*.8+.5,{y:4.5,z:31});title(c,['VOTRE AVENIR','DANS LA CYBERSÉCURITÉ','*COMMENCE ICI.'],t,.35,0,{sz:78,y:1045,a:'center'});const e=q.url-s6,a=out(seg(t,e,e+.5));if(a>0){c.save();c.globalAlpha=a;tx(c,'REJOIGNEZ SOC ACADEMY',W/2,1160,42,{w:600,a:'center',ls:4});c.translate(W/2,1256);const s=lerp(.8,1,a)*(1+.012*Math.sin(t*5));c.scale(s,s);c.shadowColor=CY;c.shadowBlur=46+16*Math.sin(t*5);rr(c,-400,-58,800,116,16,CY);c.shadowBlur=0;tx(c,'cybersecurity-soc.com',0,20,58,{w:700,a:'center',c:'#04101a',ls:-.5});const p=(t*.45)%1;c.beginPath();c.roundRect(-400,-58,800,116,16);c.clip();const g=c.createLinearGradient(-600+p*1700,0,-420+p*1700,40);g.addColorStop(0,'rgba(255,255,255,0)');g.addColorStop(.5,'rgba(255,255,255,.55)');g.addColorStop(1,'rgba(255,255,255,0)');c.fillStyle=g;c.fillRect(-430,-58,860,116);c.restore()}});
 SH.sort((a,b)=>a.a-b.a);SH.forEach((s,i)=>s.d=(SH[i+1]?.a??T.end)-s.a)}
function subs(t){const s=T.subs.find(s=>t>=s.s-.04&&t<s.e);if(!s)return;const a=out(seg(t,s.s-.04,s.s+.14));c.save();c.globalAlpha=a;c.font='600 46px Plex';const lh=62,y0=1420;s.lines.forEach((l,i)=>{const full=l.map(w=>w[0]).join(' '),w=c.measureText(full).width;let x=W/2-w/2;const y=y0+i*lh;c.shadowColor='rgba(0,0,0,.95)';c.shadowBlur=14;c.textAlign='left';l.forEach(k=>{c.fillStyle=t>=k[1]-.05?'#ffffff':'rgba(200,215,232,.55)';c.fillText(k[0],x,y);x+=c.measureText(k[0]+' ').width})});c.restore()}
function vign(){const g=c.createRadialGradient(W/2,H*.46,500,W/2,H*.46,1250);g.addColorStop(0,'rgba(0,0,0,0)');g.addColorStop(1,'rgba(0,0,0,.55)');c.fillStyle=g;c.fillRect(0,0,W,H)}
export async function frame(t){const i=SH.findLastIndex(s=>t>=s.a-1e-6),s=SH[i],l=t-s.a;c.setTransform(1,0,0,1,0,0);c.globalAlpha=1;c.globalCompositeOperation='source-over';c.fillStyle=BG;c.fillRect(0,0,W,H);
 await s.f(l,s.d);vign();
 // raccords : entree du plan et sortie du precedent
 const nx=SH[i+1],rem=s.d-l;let dx=0,bl=0,z=1;
 if(s.tr==='whip'&&l<.24){const k=Math.pow(1-l/.24,3);dx=k*620;bl=k}else if(nx?.tr==='whip'&&rem<.12){const k=Math.pow(1-rem/.12,2);dx=-k*420;bl=k}
 if(s.tr==='zoom'&&l<.28){z=1+.45*Math.pow(1-l/.28,3)}else if(nx?.tr==='zoom'&&rem<.13)z=1+.5*Math.pow(1-rem/.13,2);
 if(bl>.02){tc.drawImage(cv,0,0);c.fillStyle=BG;c.fillRect(0,0,W,H);const n=14;for(let j=0;j<n;j++){c.globalAlpha=1/(j+1);const o=dx+(j/n-.5)*bl*420;c.drawImage(tmp,o,0);c.drawImage(tmp,o+(dx>0?-W:W),0)}c.globalAlpha=1}
 if(z>1.004){tc.drawImage(cv,0,0);const n=12;for(let j=0;j<n;j++){c.globalAlpha=1/(j+1);const q=1+(z-1)*(.55+.6*j/n);c.drawImage(tmp,W/2-W/2*q,H*.44-H*.44*q,W*q,H*q)}c.globalAlpha=1}
 if(s.tr==='glitch'&&l<.22||i===0&&l>.1&&l<.42){tc.drawImage(cv,0,0);const f=Math.floor(t*30);for(let j=0;j<16;j++){const y=rnd(f*31+j)*H,h=16+rnd(f+j*7)*110,o=(rnd(f*3+j*5)-.5)*200;c.drawImage(tmp,0,y,W,h,o,y,W,h)}c.globalCompositeOperation='screen';c.globalAlpha=.35;c.drawImage(tmp,18,0);c.globalAlpha=1;c.globalCompositeOperation='source-over'}
 if(s.tr==='flash'&&l<.35){c.fillStyle=`rgba(190,240,255,${.85*Math.pow(1-l/.35,2.2)})`;c.fillRect(0,0,W,H)}
 subs(t);const fo=seg(t,T.end-.35,T.end-.04);if(fo>0){c.fillStyle=`rgba(0,0,0,${fo})`;c.fillRect(0,0,W,H)}
 return cv}
export const shots=()=>SH.map(s=>[s.a,s.d,s.tr]);
