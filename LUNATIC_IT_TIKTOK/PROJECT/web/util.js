export const W=1080,H=1920,CY='#22d3ee',CY2='#06b6d4',VI='#7c3aed',VI2='#a78bfa',BG='#0b1020',CARD='#111a33',LINE='#3a4a7d',TX='#ffffff',MU='#a3b0cf',AM='#fbbf24',GR='#34d399',RED='#fb7185';
export const cl=(x,a=0,b=1)=>Math.min(b,Math.max(a,x)),lerp=(a,b,k)=>a+(b-a)*k,seg=(t,a,b)=>cl((t-a)/(b-a));
export const out=x=>1-Math.pow(1-x,4),io=x=>x<.5?8*x**4:1-Math.pow(-2*x+2,4)/2,inn=x=>x**3,back=x=>1+2.4*Math.pow(x-1,3)+1.4*Math.pow(x-1,2);
export const rnd=i=>{const s=Math.sin(i*127.1+311.7)*43758.5453;return s-Math.floor(s)};
export function rr(c,x,y,w,h,r,f,s,lw=2){c.beginPath();c.roundRect(x,y,w,h,r);if(f){c.fillStyle=f;c.fill()}if(s){c.strokeStyle=s;c.lineWidth=lw;c.stroke()}}
export function tx(c,s,x,y,sz,o={}){c.font=`${o.w||600} ${sz}px ${o.m?'Mono':'Plex'}`;c.letterSpacing=(o.ls||0)+'px';c.textAlign=o.a||'left';c.textBaseline=o.b||'alphabetic';c.fillStyle=o.c||TX;c.fillText(s,x,y);const m=c.measureText(s).width;c.letterSpacing='0px';return m}
export const brand=(c,x0,y0,x1,y1,a='#8b5cf6',b=CY)=>{const g=c.createLinearGradient(x0,y0,x1,y1);g.addColorStop(0,a);g.addColorStop(1,b);return g};
// Titre : lignes revelees derriere un masque. "*" en tete de ligne = couleur de marque
export function title(c,lines,t,t0,t1,o={}){let sz=o.sz||88;c.font=`700 ${sz}px Plex`;c.letterSpacing=(-sz*.018)+'px';const mw=Math.max(...lines.map(l=>c.measureText(l.replace('*','')).width)),lim=o.lim||(o.a==='center'?900:860);if(mw>lim)sz*=lim/mw;c.letterSpacing='0px';const lh=sz*1.1,x=o.x??80,y=o.y??1240,n=lines.length;
 lines.forEach((l,i)=>{const a=out(seg(t,t0+i*.1,t0+i*.1+.6)),z=t1?inn(seg(t,t1-.28+i*.03,t1)):0;if(a<=0||z>=1)return;const by=y-(n-1-i)*lh;
  c.save();c.beginPath();c.rect(0,by-sz*1.02,W,sz*1.32);c.clip();c.globalAlpha=1-z;c.shadowColor='rgba(4,7,18,.7)';c.shadowBlur=28;const X=o.a==='center'?W/2:x;tx(c,l.replace('*',''),X,by+(1-a)*sz*1.25-z*sz*.5,sz,{w:700,ls:-sz*.018,c:l[0]==='*'?(o.g?brand(c,X-(o.a==='center'?430:0),0,X+(o.a==='center'?430:780),0,'#a78bfa','#22d3ee'):CY):TX,a:o.a});c.restore()})}
