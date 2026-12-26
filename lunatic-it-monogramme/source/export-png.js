const {chromium}=require('playwright'),fs=require('fs'),path=require('path');const O=path.join(__dirname,'..');
(async()=>{const b=await chromium.launch();const p=await b.newPage();
const r=async(s,o,w)=>{const t=fs.readFileSync(path.join(O,s),'utf8');const [,,,vw,vh]=t.match(/viewBox="(\S+) (\S+) (\S+) (\S+)"/);const h=Math.round(w*vh/vw);await p.setViewportSize({width:w,height:h});await p.setContent(`<style>*{margin:0}svg{display:block;width:${w}px;height:${h}px}</style>`+t);await p.screenshot({path:path.join(O,o),omitBackground:true})};
for(const v of['noir','blanc','argent','fond-clair','fond-sombre']){await r(`svg/symbole-${v}.svg`,`png/symbole-${v}.png`,2048);await r(`svg/logo-complet-${v}.svg`,`png/logo-complet-${v}.png`,3000);await r(`svg/logo-horizontal-${v}.svg`,`png/logo-horizontal-${v}.png`,3000)}
for(const n of['1-arche','2-cadre','3-plaque'])await r(`propositions/proposition-${n}.svg`,`propositions/proposition-${n}.png`,1600);
await r('svg/icone-application.svg','png/icone-application-1024.png',1024);for(const s of[16,32,48,64,128,256])await r('favicon.svg',`png/favicon-${s}.png`,s);await b.close()})()
