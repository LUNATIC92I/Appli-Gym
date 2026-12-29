// Captures du vrai site www.lunatic-it.com
const {chromium}=require('playwright');(async()=>{const b=await chromium.launch();
for(const [n,w,h,m] of [['mobile',390,844,true],['ordi',1280,800,false]]){const p=await b.newPage({viewport:{width:w,height:h},deviceScaleFactor:m?2.5:1.5,locale:'fr-FR',isMobile:m});
 for(const [k,u] of [['accueil','/'],['inscription','/register']]){let css=0;p.on('response',r=>{if(r.url().includes('style.css'))css=r.status()});await p.goto('https://lunatic-it.com'+u,{waitUntil:'networkidle',timeout:45000}).catch(e=>console.log(e.message.slice(0,80)));await p.evaluate(()=>document.fonts.ready);await p.waitForTimeout(400);console.log(n,k,'css',css,await p.evaluate(()=>getComputedStyle(document.body).fontFamily.slice(0,20)));
 await p.screenshot({path:`web/img/site-${n}-${k}.png`,fullPage:m&&k=='accueil',clip:m&&k=='accueil'?{x:0,y:0,width:w,height:2600}:undefined});
 if(k=='accueil'){const e=await p.$('.ordre-mission');if(e)await e.screenshot({path:`web/img/mission-${n}.png`});const l=await p.$('.brand-logo');if(l)await l.screenshot({path:`web/img/logo-${n}.png`})}}}
await b.close()})()
