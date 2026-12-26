"""Compose presentation.html et brand-guidelines.html, convertis en PDF par export-pdf.js"""
import re,os
from geometry import *
from geometry import WD
D='#121824';LN='#DDE1E7';G='#5B6472'
def I(t,css='',w=None,h=None):
    a,b,c=t; c=re.sub(r' id="[^"]*"','',c); s=(f'width:{w}px;' if w else '')+(f'height:{h}px;' if h else '')
    return f'<svg viewBox="0 0 {f(a)} {f(b)}" style="display:block;{s}{css}">{c}</svg>'
P=lambda c=K,l=B,**k:I(primary(c,l),**k)
Hz=lambda c=K,l=B,**k:I(horizontal(c,l),**k)
Ve=lambda c=K,l=B,**k:I(vertical(c,l),**k)
Ic=lambda c=K,l=B,**k:I(icon(c,l),**k)
CSS='''@font-face{font-family:M;src:url(fonts/manrope-latin-wght-normal.woff2);font-weight:200 800}
@page{size:1600px 900px;margin:0}*{box-sizing:border-box;margin:0;padding:0}
body{font-family:M;color:#080B12;-webkit-print-color-adjust:exact;font-size:21px;line-height:1.55}
.p{width:1600px;height:900px;position:relative;overflow:hidden;break-after:page;background:#fff;padding:90px 100px}
.p:last-child{break-after:auto}.k{background:#080B12;color:#fff}.m{background:#F1F3F6}
h1{font-size:64px;line-height:1.1;font-weight:600;letter-spacing:-.025em}h2{font-size:46px;line-height:1.15;font-weight:600;letter-spacing:-.02em}
h3{font-size:22px;font-weight:700;line-height:1.35;margin-bottom:6px}.t{color:#5B6472}.k .t{color:#C0C6D0}.s{font-size:17px;line-height:1.5}
.a{position:absolute}.r{display:flex}.c{display:flex;align-items:center;justify-content:center}.n{position:absolute;right:100px;bottom:44px;font-size:15px;color:#5B6472}.k .n{color:#C0C6D0}
.mk{position:absolute;left:100px;bottom:40px}p+p{margin-top:14px}td,th{text-align:left;padding:14px 20px 14px 0;border-bottom:1px solid #DDE1E7;font-size:18px;vertical-align:top}th{font-weight:700}'''
def page(cls,body,n=0):
    dk='k' in cls.split()
    return f'<section class="p {cls}">{body}'+(f'<div class="mk">{Ic(W if dk else K,B,w=26)}</div><div class="n">{n}</div>' if n else '')+'</section>'
def doc(name,title,pages):
    open(name,'w').write(f'<!DOCTYPE html><html lang="fr"><meta charset="utf-8"><title>{title}</title><style>{CSS}</style><body>'+''.join(page(c,b,i+1 if i else 0) for i,(c,b) in enumerate(pages))+'</body></html>')
def at(x,y,w,b,css=''): return f'<div class="a" style="left:{x}px;top:{y}px;width:{w}px;{css}">{b}</div>'
def tile(x,y,w,h,bg,inner,cap='',cc=G):
    return f'<div class="a c" style="left:{x}px;top:{y}px;width:{w}px;height:{h}px;background:{bg};{"border:1px solid "+LN if bg==W else ""}">{inner}</div>'+(at(x,y+h+10,w,cap,f'font-size:16px;color:{cc}') if cap else '')
# ---- construction
def constr(sz,dark=False):
    c=W if dark else K;g='#2A3344' if dark else '#D5DAE1';t='#C0C6D0' if dark else G
    o=''.join(f'<path d="M{i} -8V104M-8 {i}H104" stroke="{g}" stroke-width=".25"/>' for i in range(0,97,8))
    o+=f'<path d="{SHELL}" fill="{c}" fill-opacity=".9"/><path d="{LIGHT}" fill="{B}"/>'
    o+=f'<g fill="none" stroke="#E0484D" stroke-width=".4"><circle cx="52" cy="44" r="32"/><circle cx="56" cy="40" r="40"/><path d="M-6 58L44 108M52 42.5V45.5M50.5 44H53.5"/></g>'
    lab=lambda x,y,s,a='middle':f'<text x="{x}" y="{y}" font-size="3" text-anchor="{a}" fill="{t}" font-family="M" font-weight="600">{s}</text>'
    o+=lab(18,-10,'36')+lab(40,-10,'8')+lab(70,-10,'52')+lab(107,79,'36','start')+lab(107,57,'8','start')+lab(107,27,'52','start')+lab(52,51,'r = 32')+lab(104,-3,'r = 40','start')+lab(-3,92,'45°')
    return f'<svg viewBox="-16 -16 136 126" style="width:{sz}px;display:block">{o}</svg>'
# ---- mockups
def card():
    fr=f'<div class="a c" style="left:140px;top:200px;width:620px;height:400px;background:{K}">{Ve(W,B,w=290)}</div>'
    bk=f'''<div class="a" style="left:840px;top:200px;width:620px;height:400px;background:#fff;padding:46px 48px">{Ic(w=64)}
<div class="a" style="left:48px;bottom:44px"><div style="font-size:25px;font-weight:700;line-height:1.3">Prénom Nom</div><div style="font-size:17px;color:{G}">Consultant cybersécurité</div></div>
<div class="a" style="right:48px;bottom:44px;font-size:15px;line-height:1.65;color:{K};text-align:right">Téléphone<br>Adresse électronique<br>Site web</div>
<div class="a" style="right:0;top:0;width:10px;height:100%;background:{B}"></div></div>'''
    return fr+bk
def phone():
    apps=''.join(f'<div><div style="width:84px;height:84px;border-radius:19px;background:#D9DDE3"></div></div>' for _ in range(7))
    mine=f'<div><div class="c" style="width:84px;height:84px;border-radius:19px;background:{K}">{Ic(W,B,w=46)}</div><div style="font-size:12px;text-align:center;line-height:1.9;font-weight:600">LUNATIC-IT</div></div>'
    shell=lambda x,bg,inn:f'<div class="a" style="left:{x}px;top:90px;width:350px;height:720px;border-radius:46px;background:{K};padding:10px"><div style="position:relative;width:100%;height:100%;border-radius:37px;overflow:hidden;background:{bg}">{inn}</div></div>'
    home=f'<div style="padding:90px 34px;display:grid;grid-template-columns:repeat(3,84px);gap:26px 5px">{apps[:0]}'+''.join(('<div style="width:84px;height:84px;border-radius:19px;background:#D9DDE3"></div>') if i!=4 else mine for i in range(12))+'</div>'
    inp=lambda s:f'<div style="border:1px solid #3A4558;border-radius:8px;height:50px;padding:0 16px;line-height:48px;font-size:15px;color:{S};margin-bottom:14px">{s}</div>'
    login=f'<div class="c" style="padding-top:150px">{Ve(W,B,w=200)}</div><div style="padding:70px 30px 0">{inp("Identifiant")}{inp("Mot de passe")}<div class="c" style="height:52px;border-radius:8px;background:{B};color:#fff;font-weight:700;font-size:18px">Se connecter</div></div>'
    return shell(760,'#F1F3F6',home)+shell(1150,K,login)
def siem():
    bars=[22,28,25,31,38,30,27,35,44,61,86,72,49,40,36,33,29,34,41,37,30,26,24,28]
    ch=''.join(f'<rect x="{i*31}" y="{100-b}" width="19" height="{b}" fill="{B if b>60 else "#3A4558"}"/>' for i,b in enumerate(bars))
    kp=lambda a,b:f'<div style="flex:1;background:{D};padding:18px 22px"><div style="font-size:14px;color:{S}">{a}</div><div style="font-size:34px;font-weight:600;line-height:1.3">{b}</div></div>'
    sev=lambda s,c:f'<span style="color:{c};font-weight:700">{s}</span>'
    rows=[('10:42','Connexions échouées répétées puis réussite','srv-vpn-01',sev('Critique','#FF7A7A')),('10:38','Création d\'un compte à privilèges','dc-01',sev('Élevée','#FFB35C')),('10:31','Exécution PowerShell encodée','wks-114',sev('Élevée','#FFB35C')),('10:17','Volume sortant inhabituel','srv-web-02',sev('Moyenne',S))]
    tr=''.join('<div class="r" style="padding:11px 22px;border-top:1px solid #222B3A;font-size:15px">'+''.join(f'<div style="width:{w}">{v}</div>' for w,v in zip(('10%','52%','22%','16%'),r))+'</div>' for r in rows)
    nav=''.join(f'<div style="padding:10px 24px;font-size:16px;{"color:#fff;font-weight:700;border-left:3px solid "+B+";padding-left:21px" if i==0 else "color:"+S}">{x}</div>' for i,x in enumerate(['Vue d\'ensemble','Alertes','Investigations','Règles','Actifs','Rapports']))
    return f'''<div class="a" style="left:100px;top:150px;width:1400px;height:660px;background:{K};color:#fff;overflow:hidden">
<div class="a" style="left:0;top:0;width:230px;height:100%;border-right:1px solid #222B3A"><div style="padding:26px 24px 34px">{Hz(W,B,w=176)}</div>{nav}</div>
<div class="a" style="left:258px;top:24px;right:28px"><div style="font-size:23px;font-weight:700;margin-bottom:16px">Vue d'ensemble</div>
<div class="r" style="gap:14px">{kp('Événements, 24 h','1 284 310')}{kp('Alertes ouvertes','27')}{kp('Critiques','3')}{kp('Actifs surveillés','412')}</div>
<div style="background:{D};padding:18px 22px;margin-top:14px"><div style="font-size:14px;color:{S};margin-bottom:12px">Alertes par heure</div><svg viewBox="0 0 732 100" style="width:100%;height:135px;display:block" preserveAspectRatio="none">{ch}</svg></div>
<div style="background:{D};margin-top:14px"><div style="padding:14px 22px;font-size:14px;color:{S}">Alertes récentes</div>{tr}</div></div></div>'''
def building():
    o='<rect width="1600" height="900" fill="#DDE1E7"/><rect y="800" width="1600" height="100" fill="#A9B0BC"/><rect x="180" y="130" width="1240" height="670" fill="#1B2230"/>'
    o+='<rect x="180" y="130" width="1240" height="190" fill="#080B12"/>'
    for r in range(4):
        for c in range(14): o+=f'<rect x="{196+c*87.4:.1f}" y="{336+r*92}" width="77" height="80" fill="{"#8FA0B8" if (c*5+r*3)%7 else "#C0C6D0"}"/>'
    o+='<rect x="180" y="704" width="1240" height="96" fill="#080B12"/><rect x="700" y="712" width="96" height="88" fill="#8FA0B8"/><rect x="804" y="712" width="96" height="88" fill="#8FA0B8"/>'
    t=primary(W,B);o+=f'<g transform="translate(565 178)">{re.sub(chr(32)+"id=.[^ >]*.(?=[ >])","",t[2])}</g>'
    o+='<rect x="1462" y="560" width="96" height="240" fill="#080B12"/>'+f'<g transform="translate(1482 584) scale(.58)"><path d="{SHELL}" fill="#fff"/><path d="{LIGHT}" fill="{B}"/></g>'
    return f'<svg class="a" style="left:0;top:0" width="1600" height="900" viewBox="0 0 1600 900">{o}</svg>'
def swatch(x,y,w,h,c,nm,vals,role,fg=W):
    return f'<div class="a" style="left:{x}px;top:{y}px;width:{w}px;height:{h}px;background:{c};color:{fg};padding:26px 28px;{"border:1px solid "+LN if c==W else ""}"><h3 style="font-size:25px">{nm}</h3><div class="s">{vals}</div><div class="a s" style="left:28px;right:28px;bottom:24px">{role}</div></div>'
def colors(y=250,h=460):
    return swatch(100,y,500,h,K,'Noir profond','#080B12<br>RVB 8, 11, 18','La nuit, donc le contexte. C\'est la couleur de l\'autorité et le fond naturel de la marque.')+swatch(600,y,330,h,W,'Blanc','#FFFFFF<br>RVB 255, 255, 255','La clarté. Il donne au symbole tout son contraste.',K)+swatch(930,y,300,h,S,'Argent métallique','#C0C6D0<br>RVB 192, 198, 208','La surface lunaire. Textes secondaires sur fond sombre, supports et finitions.',K)+swatch(1230,y,270,h,B,'Bleu électrique','#1677FF<br>RVB 22, 119, 255','La lumière qui révèle. Toujours rare, toujours utile.')
def step(x,svgp,h,t): return at(x,300,300,f'<svg viewBox="-2 -2 100 100" style="width:230px;display:block;margin-bottom:34px">{svgp}</svg><h3>{h}</h3><div class="s t">{t}</div>')
def wordmark(c,l,w):
    return f'<svg viewBox="0 -2 {f(WW)} 104" style="width:{w}px;display:block">{re.sub(" id=.[a-z]*.(?=[ >])","",wm(0,0,100,c,l))}</svg>'
pres=[
('k',at(100,90,600,P(W,B,w=420))+at(100,560,760,'<h1>Une identité révélée par la lumière</h1><p class="t" style="margin-top:24px">Présentation de l\'identité visuelle LUNATIC-IT</p>')+f'<div class="a" style="left:920px;top:110px">{Ic(W,B,w=860)}</div>'),
('',at(100,250,640,'<h2>La lune que l\'on ne dessine pas</h2><p style="margin-top:28px">Pendant une éclipse, la lune est invisible. On la devine parce que la lumière dessine son contour.</p><p>La cybersécurité fonctionne de la même façon. Une menace se cache, et c\'est l\'analyse qui la fait apparaître.</p><p>Le symbole traduit cette idée. La lune n\'y est jamais tracée : elle existe dans le vide laissé entre une forme solide et un arc de lumière.</p>')+tile(860,0,740,900,'#F1F3F6',Ic(w=400))),
('',at(100,90,1100,'<h2>Quatre idées dans une seule forme</h2>')+
 step(100,f'<path d="{SHELL}" fill="{K}"/>','L\'initiale','La forme noire est le L de LUNATIC. Le symbole reste lié au nom, même lorsqu\'il apparaît seul.')+
 step(467,f'<path d="{SHELL}M44 1.842A40 40 0 0 1 94.158 52H82.984A32 32 0 0 0 44 13.016Z" fill="{LN}"/><circle cx="52" cy="44" r="32" fill="{K}"/>','L\'éclipse','Le cercle vide est la lune occultée. Il constitue le centre du signe et son élément le plus reconnaissable.')+
 step(834,f'<path d="{SHELL}" fill="{LN}"/><path d="M0 64L32 96" stroke="{B}" stroke-width="5"/><path d="M0 0V64M32 96H96" stroke="{K}" stroke-width="2"/>','L\'angle à 45 degrés','Les pistes d\'un circuit imprimé tournent souvent à 45 degrés. L\'angle coupé reprend cette règle, sans décor.')+
 step(1201,f'<path d="{SHELL}" fill="{LN}"/><path d="{LIGHT}" fill="{B}"/>','La protection','Le L et l\'arc bleu entourent le centre. Deux ouvertures étroites évoquent des accès maîtrisés.')),
('k',at(100,250,520,'<h2>Une construction exacte</h2><p class="t" style="margin-top:28px">Le symbole tient dans un carré de 96 unités. Les cercles, les coupes et les ouvertures suivent des valeurs entières, toutes multiples de 4.</p><p class="t">La lune a un rayon de 32 unités, soit un tiers du carré. L\'arc de lumière utilise un second cercle de rayon 40, légèrement décalé. Ce décalage lui donne son épaisseur variable.</p>')+at(760,60,760,constr(760,True))),
('',at(100,90,1100,'<h2>Un lettrage dessiné pour la marque</h2>')+at(100,300,1400,wordmark(K,B,1400))+
 at(100,600,400,'<h3>Neuf lettres, un seul trait</h3><div class="s t">Chaque lettre a été construite pour ce logo. Les barres horizontales sont un peu plus fines que les verticales pour paraître égales à l\'œil.</div>')+at(600,600,400,'<h3>Des espaces réglés un par un</h3><div class="s t">L\'approche est corrigée paire par paire, afin que le rythme reste régulier entre lettres droites, rondes et diagonales.</div>')+at(1100,600,400,'<h3>IT, le mot en lumière</h3><div class="s t">Même graisse et même hauteur que LUNATIC. Seule la couleur les distingue, en écho à l\'arc du symbole.</div>')),
('',at(100,90,1100,'<h2>Quatre couleurs, un seul accent</h2><p class="t" style="margin-top:12px">Dans une mise en page, le bleu occupe au plus un dixième de la surface. C\'est ce qui lui donne sa force.</p>')+colors()),
('m',at(100,60,1100,'<h2>Un système complet</h2>')+''.join(tile(x,y,335,270,bg,i,cap) for x,y,bg,i,cap in[
 (100,160,W,P(w=265),'Logo principal, fond clair'),(455,160,K,P(W,B,w=265),'Logo principal, fond sombre'),(810,160,W,Hz(w=265),'Version horizontale'),(1165,160,K,Ve(W,B,w=205),'Version verticale'),
 (100,485,W,P(K,K,w=265),'Monochrome noire'),(455,485,K,P(W,W,w=265),'Monochrome blanche'),(810,485,W,Ic(w=130),'Symbole seul'),(1165,485,'#E3E7EC',f'<div class="c" style="width:150px;height:150px;border-radius:34px;background:{K}">{Ic(W,B,w=82)}</div>','Icône d\'application')])),
('" style="background:#C0C6D0',card()+at(140,660,900,'<h3>Carte de visite</h3><div class="s">Recto : version verticale sur noir profond. Verso : symbole, informations et un filet bleu.</div>')),
('',at(100,290,560,'<h2>Application mobile</h2><p class="t" style="margin-top:24px">Le symbole reste identifiable à la taille d\'une icône, sur l\'écran d\'accueil. À l\'ouverture, la version verticale installe la marque avant la connexion.</p>')+phone()),
('m',at(100,50,1400,'<h2>Interface de cybersécurité</h2><p class="s t" style="margin-top:4px">Le bleu signale uniquement ce qui demande l\'attention. Maquette de démonstration, données fictives.</p>')+siem()),
('',building()+at(180,36,1200,'<h2>Enseigne et signalétique</h2>')),
]
bad=lambda x,y,i,c,bg=W:tile(x,y,430,230,bg,i,c)
from geometry import primary as _p
gl=[
('k',at(100,90,600,P(W,B,w=420))+at(100,610,900,'<h1>Guide de marque</h1><p class="t" style="margin-top:20px">Couleurs, typographie, proportions et règles d\'utilisation</p>')),
('',at(100,90,1100,'<h2>Les versions du logo</h2>')+tile(100,200,840,330,W,P(w=620),'Principale : à utiliser en priorité')+tile(980,200,520,330,K,Ve(W,B,w=260),'Verticale : formats carrés ou étroits')+tile(100,600,840,150,W,Hz(w=360),'Horizontale : en-têtes de site, barres de navigation, signatures')+tile(980,600,520,150,W,Ic(w=84),'Symbole : favicon, application, réseaux sociaux')),
('',at(100,90,1100,'<h2>Zone de protection et taille minimale</h2>')+
 f'<div class="a" style="left:100px;top:220px;border:1px dashed {B};padding:45px"><div style="outline:1px solid {LN}">{P(w=899)}</div></div>'+at(1150,220,350,'<h3>Zone de protection</h3><div class="s t">Laissez autour du logo un espace libre égal au quart de la hauteur du symbole. Aucun texte ni bord ne doit y entrer.</div>')+
 at(100,560,400,f'<div style="height:80px;display:flex;align-items:center">{P(w=140)}</div><h3>Principale</h3><div class="s t">140 px de large à l\'écran<br>35 mm à l\'impression</div>')+at(500,560,400,f'<div style="height:80px;display:flex;align-items:center">{Hz(w=110)}</div><h3>Horizontale</h3><div class="s t">110 px de large à l\'écran<br>28 mm à l\'impression</div>')+at(900,560,300,f'<div style="height:80px;display:flex;align-items:center">{Ve(w=90)}</div><h3>Verticale</h3><div class="s t">90 px de large à l\'écran<br>24 mm à l\'impression</div>')+at(1230,560,300,f'<div style="height:80px;display:flex;align-items:center">{Ic(w=16)}</div><h3>Symbole</h3><div class="s t">16 px à l\'écran<br>5 mm à l\'impression</div>')),
('',at(100,250,520,'<h2>Proportions</h2><p class="t" style="margin-top:24px">Le symbole est construit dans un carré de 96 unités. Ne le redessinez pas : partez toujours des fichiers fournis.</p><p class="t">Dans la version principale, les lettres mesurent 42 unités de haut et le nom commence à 30 unités du symbole.</p>')+at(760,70,740,constr(740))),
('',at(100,90,1100,'<h2>Couleurs</h2>')+colors(190,330)+at(100,560,1400,'<table style="width:100%;border-collapse:collapse"><tr><th>Association</th><th>Contraste</th><th>Usage</th></tr><tr><td>Noir profond et blanc</td><td>19,7 : 1</td><td>Tous les textes</td></tr><tr><td>Argent sur noir profond</td><td>11,5 : 1</td><td>Textes secondaires sur fond sombre. À éviter sur blanc (1,7 : 1).</td></tr><tr><td>Bleu et noir profond, bleu et blanc</td><td>4,8 : 1 et 4,1 : 1</td><td>Sur blanc, réserver le bleu aux grands textes, aux boutons et aux éléments graphiques.</td></tr></table>')),
('',at(100,90,700,'<h2>Typographie</h2><p class="t" style="margin-top:14px">Manrope accompagne le logo dans tous les documents. Elle est gratuite et sous licence libre SIL Open Font.</p>')+at(100,330,700,'<div style="font-size:150px;line-height:1;font-weight:600;letter-spacing:-.03em">Manrope</div><div style="font-size:27px;margin-top:34px;line-height:1.6">ABCDEFGHIJKLMNOPQRSTUVWXYZ<br>abcdefghijklmnopqrstuvwxyz<br>0123456789 éèàçùô</div>')+
 at(920,120,580,f'<div class="s t">Titre, SemiBold 600</div><div style="font-size:46px;font-weight:600;line-height:1.15;letter-spacing:-.02em;margin-bottom:42px">Voir ce que les autres ne voient pas</div><div class="s t">Intertitre, Bold 700</div><div style="font-size:24px;font-weight:700;margin-bottom:42px">Supervision et détection</div><div class="s t">Texte courant, Regular 400</div><div style="margin-bottom:42px">Nos équipes conçoivent, surveillent et testent les infrastructures numériques de nos clients.</div><div class="s t">Solution de remplacement</div><div style="font-family:Arial,sans-serif">Arial, lorsque Manrope n\'est pas disponible.</div>')+at(100,740,1200,'<div class="s t">Le nom LUNATIC-IT dans le logo est un dessin original. Ne le recomposez jamais avec Manrope ou une autre police.</div>')),
('m',at(100,90,1100,'<h2>Choisir la bonne version selon le fond</h2>')+tile(100,220,450,240,W,P(w=330),'Fond clair : logo-light.svg')+tile(575,220,450,240,K,P(W,B,w=330),'Fond sombre : logo-dark.svg')+tile(1050,220,450,240,S,P(K,K,w=330),'Argent : version noire')+tile(100,530,450,240,B,P(W,W,w=330),'Bleu : version blanche')+tile(575,530,450,240,'#6E7787',P(W,W,w=330),'Couleur moyenne ou photo : version blanche')+tile(1050,530,450,240,W,P(K,K,w=330),'Gravure, tampon, fax : version noire')),
('',at(100,90,1100,'<h2>À ne pas faire</h2>')+bad(100,200,I(primary(K,B),css='transform:scaleY(1.7)',w=280),'Étirer ou comprimer')+bad(585,200,P('#8B2FC9','#F2A900',w=300),'Changer les couleurs')+bad(1070,200,P(w=300,css='transform:rotate(-12deg)'),'Incliner')+
 bad(100,520,f'<div class="r" style="align-items:center;gap:16px">{Ic(w=62)}<span style="font-family:Georgia,serif;font-size:34px">Lunatic-IT</span></div>','Recomposer le nom')+bad(585,520,P(K,B,w=300),'Utiliser la version claire sur un fond sombre','#1B2230')+bad(1070,520,P(w=300,css='filter:drop-shadow(5px 6px 0 #9aa3b0)'),'Ajouter une ombre ou un effet')),
('',at(100,90,1100,'<h2>Quel fichier utiliser</h2>')+at(100,200,1400,'<table style="width:100%;border-collapse:collapse"><tr><th>Besoin</th><th>Fichier</th></tr>'+''.join(f'<tr><td>{a}</td><td>{b}</td></tr>' for a,b in[('Site web, fond clair','logo.svg ou logo-light.svg'),('Site web ou application, fond sombre','logo-dark.svg'),('Présentation, document bureautique','logo.png, ou png/logo-dark.png sur fond sombre'),('Onglet du navigateur','favicon.ico et favicon.svg'),('Application mobile et réseaux sociaux','png/app-icon-1024.png'),('Versions horizontales et verticales','dossiers svg/ et png/'),('Une seule couleur, gravure, marquage','logo-monochrome.svg ou logo-monochrome-white.svg'),('Impression professionnelle','fichiers SVG. Demander à l\'imprimeur une épreuve pour valider le bleu, difficile à reproduire en quadrichromie.')])+'</table>')),
]
doc('presentation.html','LUNATIC-IT, présentation de l\'identité visuelle',pres)
doc('brand-guidelines.html','LUNATIC-IT, guide de marque',gl)
