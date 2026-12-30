#!/bin/sh
# Telecharge les rushes Mixkit (Stock Video Free License), les etalonne et en extrait les images.
# Une image source = une image a 30 i/s : leger accelere (x1,25), sans a-coup.
SRC=${1:-rushes}; OUT=web/ft; mkdir -p $SRC $OUT
for i in 41643 41645 41641 41650 50810 50812 51602 51607 49878 4531 39838 39839 42644 42643 44787; do [ -s $SRC/$i.mp4 ] || curl -fsSL -o $SRC/$i.mp4 https://assets.mixkit.co/videos/$i/$i-1080.mp4; done
NUIT="colorbalance=rs=-.06:bs=.10:rm=-.08:bm=.10,eq=contrast=1.10:brightness=-.02:saturation=.9"
CYAN="colorchannelmixer=bb=.75:bg=.75:gg=.72:gb=.05,eq=contrast=1.12:brightness=-.03:saturation=1.0"
JOUR="eq=contrast=1.16:brightness=-.13:saturation=.55,colorbalance=rs=-.12:bs=.16:rm=-.10:bm=.12:rh=-.04:bh=.05"
LUMI="eq=contrast=1.08:brightness=-.03:saturation=.8,colorbalance=bs=.08:rm=-.03:bm=.05"
g(){ mkdir -p $OUT/$1; rm -f $OUT/$1/*; ffmpeg -v error -y -ss $3 -i $SRC/$2.mp4 -frames:v $4 -vf "$5" -q:v 2 $OUT/$1/%03d.jpg; }
g dos 41643 0.1 118 "$NUIT" & g profil 41645 0.2 200 "$NUIT" & g mains 41641 0.1 160 "$NUIT" & g regard 41650 1.6 150 "$NUIT" & wait
g orbite 50810 3.6 170 "$CYAN" & g chaise 50812 0.4 165 "$CYAN" & g ville 49878 1 150 "eq=brightness=.02:contrast=1.15,colorbalance=bs=.08:bm=.08" & g livres 4531 6 170 "$LUMI" & wait
g nuit 39838 2.8 210 "$NUIT" & g nuit2 39839 0.5 170 "$NUIT" & g equipe 42644 1.0 200 "$JOUR" & g equipe2 42643 0.4 190 "$JOUR" & wait
g eleve 44787 1 170 "$LUMI" & g casque 51607 4 200 "colorchannelmixer=rr=1:gg=.35:gb=.65:bb=.25:bg=.85,eq=contrast=1.1:brightness=-.02:saturation=.72" & wait
