"""Planche de controle : planche.py dossier sortie.jpg debut fin pas colonnes"""
import sys
from PIL import Image,ImageDraw
d,o,a,b,p,c=sys.argv[1],sys.argv[2],*map(float,sys.argv[3:6]),int(sys.argv[6]);T=[];t=a
while t<b:T.append(t);t+=p
W=Image.new('RGB',(c*250,-(-len(T)//c)*444));D=ImageDraw.Draw(W)
for i,t in enumerate(T):
    im=Image.open(f'{d}/{round(t*30):05d}.jpg');im.thumbnail((248,442));x,y=i%c*250,i//c*444;W.paste(im,(x,y));D.text((x+5,y+4),f'{t:.1f}',fill=(255,255,0))
W.save(o,quality=88)
