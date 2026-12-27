export const W=1080,H=1920,CY='#22d3ee',BL='#1f7bff',BG='#04060b',CARD='#0a1322',LINE='#17465a',TX='#eef4fa',MU='#8fa6bf',RED='#ff4a5c',GR='#2ee6a6';
export const cl=(x,a=0,b=1)=>Math.min(b,Math.max(a,x)),lerp=(a,b,k)=>a+(b-a)*k,seg=(t,a,b)=>cl((t-a)/(b-a));
export const out=x=>1-Math.pow(1-x,4),io=x=>x<.5?8*x**4:1-Math.pow(-2*x+2,4)/2,inn=x=>x**3;
export const rnd=i=>{const s=Math.sin(i*127.1+311.7)*43758.5453;return s-Math.floor(s)};
export function rr(c,x,y,w,h,r,f,s,lw=2){c.beginPath();c.roundRect(x,y,w,h,r);if(f){c.fillStyle=f;c.fill()}if(s){c.strokeStyle=s;c.lineWidth=lw;c.stroke()}}
export function tx(c,s,x,y,sz,o={}){c.font=`${o.w||600} ${sz}px ${o.m?'Mono':'Plex'}`;c.letterSpacing=(o.ls||0)+'px';c.textAlign=o.a||'left';c.textBaseline=o.b||'alphabetic';c.fillStyle=o.c||TX;c.fillText(s,x,y);const m=c.measureText(s).width;c.letterSpacing='0px';return m}
// Titre : lignes révélées derrière un masque
export function title(c,lines,t,t0,t1,o={}){let sz=o.sz||88;c.font=`700 ${sz}px Plex`;c.letterSpacing=(-sz*.018)+'px';const mw=Math.max(...lines.map(l=>c.measureText(l.replace('*','')).width)),lim=o.a==='center'?880:850;if(mw>lim)sz*=lim/mw;const lh=sz*1.1,x=o.x??80,y=o.y??1240;const n=lines.length;
 lines.forEach((l,i)=>{const a=out(seg(t,t0+i*.09,t0+i*.09+.55)),z=t1?inn(seg(t,t1-.28+i*.03,t1)):0;if(a<=0||z>=1)return;const by=y-(n-1-i)*lh;
  c.save();c.beginPath();c.rect(0,by-sz*1.02,W,sz*1.3);c.clip();c.globalAlpha=(1-z);
  c.shadowColor='rgba(0,0,0,.55)';c.shadowBlur=26;tx(c,l.replace('*',''),o.a==='center'?W/2:x,by+(1-a)*sz*1.25-z*sz*.5,sz,{w:700,ls:-sz*.018,c:l[0]==='*'?CY:TX,a:o.a});c.restore()})}
export function typed(s,t,t0,cps=45){return s.slice(0,Math.max(0,Math.floor((t-t0)*cps)))}
// Tableau de bord SIEM (1600 x 1000)
const AL=[['CRITIQUE','Connexion depuis un pays inhabituel','203.0.113.45'],['ÉLEVÉE','Exécution PowerShell encodée','PC-COMPTA-015'],['ÉLEVÉE','Échecs d\'authentification répétés','srv-ad-01'],['MOYENNE','Requêtes DNS anormales','10.10.20.15'],['CRITIQUE','Transfert de données sortant','198.51.100.23'],['MOYENNE','Nouveau service installé','srv-web-02'],['ÉLEVÉE','Mouvement latéral possible','10.10.30.20'],['FAIBLE','Balayage de ports','10.10.20.66']];
export function siem(c,t,o={}){const spike=o.spike??99,sel=o.sel??-1,done=o.done||0;c.fillStyle='#060b15';c.fillRect(0,0,1600,1000);
 c.fillStyle='#0a1220';c.fillRect(0,0,1600,74);tx(c,'SUPERVISION',36,48,26,{w:700,ls:2});['Alertes','Recherche','Incidents','Actifs'].forEach((s,i)=>tx(c,s,330+i*170,48,24,{w:500,c:i?MU:CY}));c.fillStyle=CY;c.fillRect(330,70,82,4);
 rr(c,1420,28,14,14,7,GR);tx(c,'En direct',1446,47,22,{w:500,c:MU});
 const k=t>spike?out(seg(t,spike,spike+1)):0;
 [['Événements / s',(12480+Math.floor(t*37)%90+k*9200).toFixed(0).replace(/(\d)(?=(\d{3})$)/,'$1 '),TX],['Alertes ouvertes',String(27+Math.floor(k*31)),k>.1?RED:TX],['Sources actives','148',TX],['Délai de tri','4 min',CY]].forEach((a,i)=>{const x=36+i*386;rr(c,x,100,368,132,10,'#0b1526','#142c40');tx(c,a[0],x+24,140,22,{w:500,c:MU});tx(c,a[1],x+24,206,54,{w:700,c:a[2],ls:-1})});
 rr(c,36,254,1012,300,10,'#0b1526','#142c40');tx(c,'Volume d\'événements',60,296,22,{w:500,c:MU});
 for(let i=0;i<56;i++){const ph=i+Math.floor(t*4);let v=.25+.2*rnd(ph)+.12*Math.sin(ph*.35);const hot=k>0&&i>43;if(hot)v+=k*(.35+.25*rnd(ph+9));const h=v*220;c.fillStyle=hot?RED:i%2?'#1a84c9':'#22b9dc';c.globalAlpha=hot?1:.85;c.fillRect(60+i*17.3,536-h,11,h);c.globalAlpha=1}
 rr(c,1066,254,498,300,10,'#0b1526','#142c40');tx(c,'Répartition',1090,296,22,{w:500,c:MU});let a0=-1.57;[[.42,'#1f7bff'],[.27,CY],[.19,'#0e5f86'],[.12,RED]].forEach(([p,co])=>{c.beginPath();c.arc(1200,428,84,a0,a0+p*6.283-.04);c.strokeStyle=co;c.lineWidth=28;c.stroke();a0+=p*6.283});['Réseau','Postes','Identités','Critique'].forEach((s,i)=>{rr(c,1330,360+i*44,16,16,4,['#1f7bff',CY,'#0e5f86',RED][i]);tx(c,s,1360,376+i*44,22,{w:500,c:MU})});
 rr(c,36,576,1528,396,10,'#0b1526','#142c40');const sh=(t*1.1)%1,b=Math.floor(t*1.1);
 for(let i=0;i<5;i++){const r=o.fix?AL[i]:AL[((i-b)%8+8)%8],y=600+(i+(o.fix?0:out(sh)))*72;if(y>930)continue;const co=r[0]==='CRITIQUE'?RED:r[0]==='ÉLEVÉE'?'#ffb020':r[0]==='MOYENNE'?CY:MU;const ok=i===sel&&done>0;
  if(i===sel){rr(c,48,y-6,1504,66,8,ok?'rgba(46,230,166,.14)':'rgba(34,211,238,.13)',ok?GR:CY,3)}
  rr(c,64,y+8,150,40,6,co+'26');tx(c,r[0],139,y+36,20,{w:700,c:co,a:'center'});tx(c,r[1],244,y+38,27,{w:500});tx(c,r[2],1010,y+37,24,{m:1,w:500,c:MU});tx(c,ok?'Résolu':i===sel?'En analyse':'Nouveau',1524,y+37,24,{w:600,c:ok?GR:i===sel?CY:MU,a:'right'})}}
// Repère de visée
export function reticle(c,x,y,r,a,co=CY,rot=0){c.save();c.translate(x,y);c.rotate(rot);c.globalAlpha=a;c.strokeStyle=co;c.lineWidth=4;for(let i=0;i<4;i++){c.beginPath();c.arc(0,0,r,i*1.5708+.35,i*1.5708+1.22);c.stroke()}c.rotate(-rot);c.lineWidth=2;for(let i=0;i<4;i++){c.rotate(1.5708);c.beginPath();c.moveTo(r*.72,0);c.lineTo(r*1.18,0);c.stroke()}c.restore()}
