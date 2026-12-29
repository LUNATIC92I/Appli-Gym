#!/bin/sh
# Telecharge les rushes Mixkit (Stock Video Free License), les recadre en 9:16, les etalonne et en extrait les images.
# Une image source = une image a 30 i/s : leger accelere, sans a-coup.
SRC=${1:-rushes}; OUT=web/ft; mkdir -p $SRC
for i in 41169 41170 41171 41176 42644 42651 50601 50602 50611 42661 42655 1730 42643 42666 41208 52196 28287 41816; do [ -f $SRC/$i.mp4 ] || curl -fsSL -o $SRC/$i.mp4 https://assets.mixkit.co/videos/$i/$i-1080.mp4; done
[ -f $SRC/28302.mp4 ] || curl -fsSL -o $SRC/28302.mp4 https://assets.mixkit.co/videos/28302/28302-2160.mp4
FROID="eq=contrast=1.10:brightness=-.01:saturation=.66,colorbalance=rs=-.05:bs=.10:rm=-.04:bm=.06"
CLAIR="eq=contrast=1.07:brightness=.01:saturation=1.10,colorbalance=bs=.05:rs=.01:rh=.02"
H(){ echo "crop=608:1080:$1:0,scale=1080:1920:flags=lanczos,unsharp=5:5:.55"; }
g(){ mkdir -p $OUT/$1; rm -f $OUT/$1/*; ffmpeg -v error -y -ss $3 -i $SRC/$2.mp4 -frames:v $4 -vf "$5" -q:v 2 $OUT/$1/%03d.${6:-jpg}; }
# 1. Le probleme
g doute 41169 3.1 130 "$(H 640),$FROID" & g ecran 41171 0.2 90 "$(H 250),$FROID" & g regard 41170 5.6 110 "$(H 700),$FROID" & g ferme 41176 1.2 72 "scale=1080:1920,$FROID" & wait
# 2. La solution
g equipe 42644 1 150 "$(H 0),$CLAIR" & g bureau 42651 1 150 "$(H 790),$CLAIR" & g poste 50601 1 130 "$(H 716),$CLAIR" & wait
# 3. L'experience
g stage 50602 4.5 130 "$(H 1040),$CLAIR" & g visage 50611 2 120 "$(H 930),$CLAIR" & g elle 42661 1 130 "$(H 740),$CLAIR" & g carnet 42655 0.5 120 "$(H 640),$CLAIR" & wait
g code 1730 1 130 "$(H 900),$CLAIR" & g sourire 41208 4.7 200 "$(H 740),$CLAIR" & wait
# Vignettes de la reunion virtuelle
V="scale=960:540,$CLAIR"; g v1 41208 4 160 "$V" & g v2 52196 0 160 "$V" & g v3 41816 9.6 100 "$V" & wait
# Plans d'equipe en pleine largeur (panoramiques et triptyque)
L="$CLAIR,unsharp=5:5:.4"; g l1 42666 0.5 170 "$L" & g l2 42644 0.8 170 "$L" & g l3 42643 0.5 170 "$L" & wait
KEY="chromakey=0x62DB08:0.17:0.07,despill=type=green:mix=.6:expand=.1"
g v4 28287 2 320 "fps=30,scale=960:540,$KEY" png &
# Personnage detoure de la conclusion (source 4K)
g heros 28302 3.2 180 "scale=-2:1500,$KEY,crop=1180:1500:900:0" png & wait
