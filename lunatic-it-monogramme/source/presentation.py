import re
from export import *
from lettrage import WD
D='#121824';LN='#DDE1E7';GR='#5B6472'
def I(t,w,css=''): a,b,c=t; c=re.sub(r' id="[^"]*"','',c); return f'<svg viewBox="0 0 {f(a)} {f(b)}" style="display:block;width:{w}px;{css}">{c}</svg>'
Sy=lambda w,c=K,l=None:I(symbole(c,l or c),w);Co=lambda w,c=K,l=None:I(complet(c,l or c),w);Ho=lambda w,c=K,l=None:I(horizontal(c,l or c),w)
_,A1,L1=arche();_,B1,L3=bloc();_,_,L2=cadre()
Ar=lambda w,c=K:I((96,96,f'<g fill="{c}" fill-rule="evenodd">'+''.join(f'<path d="{d}"/>' for d in ARCHE_SVG)+'</g>'),w)
Bl=lambda w,c=K:I((96,96,f'<path fill="{c}" fill-rule="evenodd" d="{path(B1)}"/>'),w)
def reveal(full,l,w,base='#D5DAE1',hi=B): return I((96,96,f'<path fill="{base}" fill-rule="evenodd" d="{path(full)}"/><path fill="{hi}" fill-rule="evenodd" d="{path(l)}"/>'),w)
def strip(full,L,w,gap,base='#D5DAE1',col=K):
    it=[(c,L[c]) for c in 'LUNATIC'] if isinstance(L,dict) else L
    return f'<div style="display:flex;gap:{gap}px">'+''.join(f'<div>{reveal(full,l,w,base)}<div style="text-align:center;font-weight:700;font-size:22px;margin-top:12px;color:{col}">{c}</div></div>' for c,l in it)+'</div>'
CSS='''@font-face{font-family:M;src:url(fonts/manrope-latin-wght-normal.woff2);font-weight:200 800}
@page{size:1600px 900px;margin:0}*{box-sizing:border-box;margin:0;padding:0}
body{font-family:M;color:#080B12;-webkit-print-color-adjust:exact;font-size:21px;line-height:1.55}
.p{width:1600px;height:900px;position:relative;overflow:hidden;break-after:page;background:#fff}.p:last-child{break-after:auto}.k{background:#080B12;color:#fff}.m{background:#F1F3F6}.g{background:#C0C6D0}
h1{font-size:64px;line-height:1.1;font-weight:600;letter-spacing:-.025em}h2{font-size:46px;line-height:1.15;font-weight:600;letter-spacing:-.02em}h3{font-size:22px;font-weight:700;line-height:1.35;margin-bottom:6px}
.t{color:#5B6472}.k .t{color:#C0C6D0}.s{font-size:17px;line-height:1.5}.a{position:absolute}.c{display:flex;align-items:center;justify-content:center}p+p{margin-top:14px}
td,th{text-align:left;padding:17px 24px 17px 0;border-bottom:1px solid #DDE1E7;font-size:19px;vertical-align:top}th{font-weight:700}'''
at=lambda x,y,w,b,css='':f'<div class="a" style="left:{x}px;top:{y}px;width:{w}px;{css}">{b}</div>'
tile=lambda x,y,w,h,bg,i,cap='':f'<div class="a c" style="left:{x}px;top:{y}px;width:{w}px;height:{h}px;background:{bg};{"border:1px solid "+LN if bg==W else ""}">{i}</div>'+(at(x,y+h+9,w,cap,f'font-size:16px;color:{GR}') if cap else '')
def prop(n,t,sy,full,L,txt,w,gap): return ('',f'<div class="a c m" style="left:0;top:0;width:560px;height:900px">{sy}</div>'+at(660,110,840,f'<div class="t">Proposition {n}</div><h2>{t}</h2><div style="margin-top:22px">{txt}</div>')+at(660,560,900,strip(full,L,w,gap)))
def constr():
    g='#2A3344';o=''.join(f'<path d="M{i} -5V101M-5 {i}H101" stroke="{g}" stroke-width=".25"/>' for i in range(0,97,8))+f'<path fill="#fff" fill-opacity=".94" fill-rule="evenodd" d="{path(FULL)}"/>'
    o+='<g stroke="#FF6B6B" stroke-width=".4" fill="none"><path d="M48 -8V104M-6 -6L22 22M102 -6L74 22M34.3 3L8.2 95M61.7 3L87.8 95"/></g>'
    l=lambda x,y,s,a='middle':f'<text x="{x}" y="{y}" font-size="3" text-anchor="{a}" fill="{S}" font-family="M" font-weight="600">{s}</text>'
    o+=l(48,-10,'axe de symétrie')+l(103,92,'11','start')+l(48,82,'12')+l(-7,-7,'45°','end')+l(103,-7,'45°','start')+l(103,6,'11','start')
    return f'<svg viewBox="-18 -16 134 124" style="width:780px;display:block">{o}</svg>'
def siem():
    bars=[22,28,25,31,38,30,27,35,44,61,86,72,49,40,36,33,29,34,41,37,30,26,24,28]
    ch=''.join(f'<rect x="{i*31}" y="{100-b}" width="19" height="{b}" fill="{B if b>60 else "#3A4558"}"/>' for i,b in enumerate(bars))
    kp=''.join(f'<div style="flex:1;background:{D};padding:16px 20px"><div style="font-size:14px;color:{S}">{a}</div><div style="font-size:32px;font-weight:600;line-height:1.3">{b}</div></div>' for a,b in(('Événements, 24 h','1 284 310'),('Alertes ouvertes','27'),('Critiques','3')))
    nav=''.join(f'<div style="padding:9px 24px;font-size:16px;color:{W if i==0 else S};font-weight:{700 if i==0 else 400}">{x}</div>' for i,x in enumerate(["Vue d'ensemble",'Alertes','Investigations','Règles','Actifs','Rapports']))
    return f'''<div class="a" style="left:100px;top:190px;width:960px;height:600px;background:{K};color:#fff;overflow:hidden"><div class="a" style="left:0;top:0;width:220px;height:100%;border-right:1px solid #222B3A"><div style="padding:26px 24px 30px">{Ho(170,W)}</div>{nav}</div>
<div class="a" style="left:246px;top:26px;right:26px"><div style="font-size:22px;font-weight:700;margin-bottom:16px">Vue d'ensemble</div><div style="display:flex;gap:12px">{kp}</div><div style="background:{D};padding:20px;margin-top:12px"><div style="font-size:14px;color:{S};margin-bottom:16px">Alertes par heure</div><svg viewBox="0 0 732 100" preserveAspectRatio="none" style="width:100%;height:290px;display:block">{ch}</svg></div></div></div>
<div class="a" style="left:1150px;top:150px;width:330px;height:680px;border-radius:44px;background:{K};padding:10px"><div style="height:100%;border-radius:35px;background:#1B2230;padding:150px 30px 0;color:#fff"><div class="c">{Co(190,W)}</div><div style="margin-top:60px;height:48px;border:1px solid #3A4558;border-radius:8px;padding:0 16px;line-height:46px;font-size:15px;color:{S}">Identifiant</div><div style="margin-top:12px;height:48px;border:1px solid #3A4558;border-radius:8px;padding:0 16px;line-height:46px;font-size:15px;color:{S}">Mot de passe</div><div class="c" style="margin-top:12px;height:50px;border-radius:8px;background:{B};font-weight:700;font-size:18px">Se connecter</div></div></div>'''
def g_(x,y,s,c): return f'<path transform="translate({x} {y}) scale({s})" fill="{c}" fill-rule="evenodd" d="{path(FULL)}"/>'
def shirt(x,c,line,ins):
    return f'<g transform="translate({x} 150)"><path d="M150 20C175 48 245 48 270 20L330 42L415 150L345 205L318 172V580H102V172L75 205L5 150L90 42Z" fill="{c}"/><path d="M150 20C175 48 245 48 270 20M138 24C168 64 252 64 282 24" fill="none" stroke="{line}" stroke-width="2.5"/><path d="M102 172V130M318 172V130" stroke="{line}" stroke-width="2.5"/>{ins}</g>'
def merch():
    a=shirt(100,K,'#2A3344',g_(228,165,.5,W)); b=shirt(560,'#E9ECF0','#BCC3CE',g_(147,170,1.3,K))
    t=re.sub(r' id="[^"]*"','',complet(W,W)[2])
    p=f'<rect x="1080" y="170" width="420" height="560" fill="{K}"/><g transform="translate(1179 330) scale(1)">{t}</g><rect x="1080" y="170" width="420" height="560" fill="none" stroke="#5B6472" stroke-width="6"/><path d="M1290 733V800" stroke="#5B6472" stroke-width="16"/>'
    return f'<svg class="a" style="left:0;top:0" width="1600" height="900" viewBox="0 0 1600 900">{a}{b}{p}</svg>'
card=f'<div class="a c" style="left:140px;top:230px;width:620px;height:400px;background:{K}">{Co(250,W)}</div><div class="a" style="left:840px;top:230px;width:620px;height:400px;background:#fff">{at(48,46,70,Sy(66))}<div class="a" style="left:48px;bottom:44px"><div style="font-size:25px;font-weight:700;line-height:1.3">Prénom Nom</div><div style="font-size:17px;color:{GR}">Consultant cybersécurité</div></div><div class="a" style="right:48px;bottom:44px;font-size:15px;line-height:1.65;text-align:right">Téléphone<br>Adresse électronique<br>Site web</div></div>'
pc=lambda w,c:I(petit(c,c),w)
sizes=''.join(f'<div style="text-align:center"><div style="height:200px;display:flex;align-items:flex-end;justify-content:center">{x}</div><div class="s t" style="margin-top:16px">{n}</div></div>' for x,n in((Sy(200),'200 px'),(Sy(96),'96 px'),(Sy(48),'48 px'),(pc(32,K),'32 px, dessin adapté'),(pc(24,K),'24 px, dessin adapté'),(pc(16,K),'16 px, dessin adapté')))
pages=[
('k',at(100,100,700,'<h1>Neuf lettres, une seule forme</h1><p class="t" style="margin-top:24px">Présentation du monogramme LUNATIC-IT</p>')+at(860,150,600,Sy(600,W))+at(100,750,400,I((WW,102,wm(0,0,100,W,W)),330))),
('',at(100,100,1300,'<h2>Trois observations avant de dessiner</h2>')+at(100,250,1400,I((WW,102,wm(0,0,100,K,K).replace(f'translate(299)" d',f'translate(299)" fill="{B}" d')),1400))+
 at(100,560,420,'<h3>Le A est le centre exact</h3><div class="s t">LUN, A, TIC : trois lettres de chaque côté. Le A donne l\'axe de la composition.</div>')+at(590,560,420,'<h3>Quatre lettres sont symétriques</h3><div class="s t">U, A, T et I se replient sur elles-mêmes. Elles forment naturellement une figure équilibrée.</div>')+at(1080,560,420,'<h3>I et T reviennent deux fois</h3><div class="s t">Neuf lettres, mais sept dessins différents. Le I et le T du symbole servent donc à la fois LUNATIC et IT.</div>')),
prop(1,'L\'arche',Ar(330),A1,L1,'<p>Un anneau contient une arche. L\'arche devient A dès que la barre du T la traverse, et N lorsqu\'on l\'ignore.</p><p class="t">Forces : des courbes douces, une forme compacte. Limite : on voit surtout un A dans un cercle, et le L est difficile à trouver.</p>',100,20),
prop(2,'Le cadre',Sy(330),FULL,L2,'<p>Un U tient un A, qui tient un T. Deux coupes à 45 degrés détachent la barre du T des bras du U, comme l\'assemblage d\'un cadre.</p><p class="t">Forces : symétrie parfaite, silhouette nette, lettres découvertes une à une. Limite : le N se trouve en dernier, dans la moitié droite.</p>',100,20),
prop(3,'La plaque',Bl(330),B1,L3,'<p>Une seule pièce, comme découpée dans une tôle. Les neuf lettres occupent une grille de trois sur trois et restent reliées par des ponts.</p><p class="t">Forces : les neuf lettres sont réellement présentes. Limites : aucune symétrie, et le dessin se brouille en petite taille.</p>',80,15),
('',at(100,80,1300,'<h2>Comparaison</h2><p class="t" style="margin-top:8px">Appréciation de direction artistique, de 1 à 5.</p>')+at(100,220,1400,'<table style="width:100%;border-collapse:collapse"><tr><th style="width:34%"></th>'+''.join(f'<th>{x}<div style="margin-bottom:10px">{n}</div></th>' for x,n in((Ar(90),'1. L\'arche'),(Sy(90),'2. Le cadre'),(Bl(90),'3. La plaque')))+'</tr>'+''.join('<tr><td>'+a+'</td>'+''.join(f'<td style="font-weight:{700 if i==1 else 400}">{v}</td>' for i,v in enumerate(b))+'</tr>' for a,b in(('Lisibilité des lettres',(3,4,5)),('Originalité',(3,5,3)),('Reconnaissance immédiate',(4,5,2)),('Symétrie',(5,5,1)),('Tenue en petite taille',(5,4,2)),('Total sur 25',(20,23,13))))+'</table>')+at(100,790,1400,'<p>Le cadre est retenu : c\'est la seule piste qui réunit une silhouette mémorable et une vraie découverte des lettres.</p>')),
('k',at(100,90,1300,'<h2>Où se cachent les lettres</h2><p class="t" style="margin-top:12px">Chaque trait appartient à au moins une lettre. Aucun n\'est décoratif.</p>')+at(100,290,1400,strip(FULL,L2,172,32.6,'#2A3344',W))+
 at(100,600,420,'<h3>Le contour</h3><div class="s t">L, U et C partagent le côté gauche et la base. Le C se referme avec la barre supérieure.</div>')+at(590,600,420,'<h3>Le centre</h3><div class="s t">Les jambes du A descendent vers les angles. Le T reste libre au milieu, et sa tige est le I.</div>')+at(1080,600,420,'<h3>La moitié droite</h3><div class="s t">La tige, la jambe droite et le bras du U composent le N. C\'est la dernière lettre que l\'on trouve.</div>')),
('k',at(100,250,520,'<h2>Construction</h2><p class="t" style="margin-top:26px">La figure tient dans un carré de 96 unités, autour d\'un axe vertical.</p><p class="t">Le cadre mesure 11 unités d\'épaisseur, la tige 12. Toutes les coupes ont la même largeur : 4 unités. Le bord extérieur de chaque jambe aboutit exactement à l\'angle intérieur du cadre.</p>')+at(760,50,800,constr())),
('',f'<div class="a c" style="left:0;top:0;width:800px;height:900px">{Co(470)}</div><div class="a c k" style="left:800px;top:0;width:800px;height:900px">{Co(470,W)}</div>'),
('m',at(100,60,1300,'<h2>Versions</h2>')+''.join(tile(x,y,440,270,bg,i,c) for x,y,bg,i,c in((100,160,W,Co(215),'Noire'),(580,160,K,Co(215,W),'Blanche'),(1060,160,K,Co(215,S),'Argentée, sur fond sombre'),(100,500,W,Co(215,K,B),'Couleur, fond clair'),(580,500,K,Co(215,W,B),'Couleur, fond sombre'),(1060,500,W,Ho(330),'Horizontale')))),
('',at(100,250,560,'<h2>La couleur vient après la forme</h2><p style="margin-top:26px">Le monogramme a été validé en noir seul. La version noire ou blanche reste la référence.</p><p>Dans la version couleur, le bleu isole le T et le I. Les deux lettres de IT apparaissent alors dans le symbole, comme dans le nom.</p>')+''.join(f'<div class="a" style="left:800px;top:{y}px;width:800px;height:{h}px;background:{c};color:{t};padding:28px 40px"><h3>{n}</h3><div class="s">{c}</div></div>' for y,h,c,t,n in((0,340,K,W,'Noir profond'),(340,230,W,K,'Blanc'),(570,190,S,K,'Argent métallique'),(760,140,B,W,'Bleu électrique')))),
('',at(100,90,1300,'<h2>Lisible à toutes les tailles</h2><p class="t" style="margin-top:12px">Sous 40 pixels, un dessin adapté élargit les coupes pour que les lettres restent séparées.</p>')+f'<div class="a" style="left:100px;top:270px;width:1400px;display:flex;justify-content:space-between">{sizes}</div>'+
 at(100,630,420,'<h3>Zone de protection</h3><div class="s t">Laissez autour du logo un espace égal au quart de la hauteur du symbole.</div>')+at(590,630,420,'<h3>Broderie et gravure</h3><div class="s t">Prévoyez un symbole d\'au moins 30 mm : les coupes mesurent alors environ 1,2 mm. Validez avec un échantillon.</div>')+at(1080,630,420,'<h3>À éviter</h3><div class="s t">Ne pas étirer, incliner, ombrer ni redessiner. Ne pas employer l\'argent sur fond blanc.</div>')),
('g',card+at(140,90,900,'<h2>Carte de visite</h2>')),
('m',at(100,70,1300,'<h2>Logiciel SIEM et application</h2><p class="s t">Maquettes de démonstration, données fictives.</p>')+siem()),
('g',at(100,50,1300,'<h2>Vêtements et affichage</h2>')+merch()),
]
def pg(i,c,b): 
    dk=c=='k'; return f'<section class="p {c}">{b}'+(f'<div class="a" style="right:100px;bottom:34px;font-size:15px;color:{S if dk or i==9 else W if i==11 else GR}">{i}</div>' if i>1 else '')+'</section>'
open('presentation.html','w').write(f'<!DOCTYPE html><html lang="fr"><meta charset="utf-8"><title>Monogramme LUNATIC-IT</title><style>{CSS}</style><body>'+''.join(pg(i,c,b) for i,(c,b) in enumerate(pages,1))+'</body></html>')
