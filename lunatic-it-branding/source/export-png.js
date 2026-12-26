const {chromium}=require('playwright'),fs=require('fs'),path=require('path');const O=path.join(__dirname,'..');
(async()=>{const b=await chromium.launch();const p=await b.newPage();
const r=async(s,o,w)=>{const t=fs.readFileSync(path.join(O,s),'utf8');const [,,,vw,vh]=t.match(/viewBox="(\S+) (\S+) (\S+) (\S+)"/);const h=Math.round(w*vh/vw);await p.setViewportSize({width:w,height:h});await p.setContent(`<style>*{margin:0}svg{display:block;width:${w}px;height:${h}px}</style>`+t);await p.screenshot({path:path.join(O,o),omitBackground:true})};
await r('logo.svg','logo.png',4000);await r('logo-dark.svg','png/logo-dark.png',4000);
for(const n of['horizontal','vertical'])for(const v of['light','dark'])await r(`svg/${n}-${v}.svg`,`png/${n}-${v}.png`,2400);
for(const v of['black','white'])await r(`svg/primary-${v}.svg`,`png/logo-${v}.png`,4000);
for(const v of['light','dark'])await r(`svg/icon-${v}.svg`,`png/icon-${v}.png`,2048);
await r('svg/app-icon.svg','png/app-icon-1024.png',1024);await r('svg/app-icon.svg','png/apple-touch-icon.png',180);
for(const s of[16,32,48,64,128,256])await r('favicon.svg',`png/favicon-${s}.png`,s);await b.close()})()
