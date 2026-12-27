#!/bin/sh
# Etalonne les rushes et en extrait les images (une image source = une image a 30 i/s, leger accelere x1,25)
SRC=${1:-rushes}; OUT=web/ft
CY="colorchannelmixer=bb=.6:bg=.78:gg=.9,eq=contrast=1.12:brightness=-.03:saturation=1.05"
BL="colorbalance=rs=-.08:bs=.10:rm=-.10:bm=.10,eq=contrast=1.10:brightness=-.03:saturation=.92"
mkdir -p $SRC; for i in 41658 50812 50811 41656 39839 39838 41650 50742; do [ -f $SRC/$i-1080.mp4 ] || curl -fsSL -o $SRC/$i-1080.mp4 https://assets.mixkit.co/videos/$i/$i-1080.mp4; done
V="scale=1080:1920"
g(){ mkdir -p $OUT/$1; rm -f $OUT/$1/*; ffmpeg -v error -y -ss $3 -i $SRC/$2-1080.mp4 -frames:v $4 -vf "$5" -q:v 2 $OUT/$1/%03d.jpg & }
g code 41658 0.2 100 "$V,$CY"; g back 50812 0.5 120 "$V,$CY"; g face 50811 1 160 "$V,$CY"; g kb 41656 0.5 130 "$V,$BL"; wait
H(){ echo "crop=608:1080:$1:0,scale=1080:1920:flags=lanczos,unsharp=5:5:.5"; }
g learn 39839 1 160 "$(H 330),$BL"; g learn2 39838 1 150 "$(H 380),$BL"; g focus 41650 1 120 "$(H 380),$BL"; g room 50742 1 100 "$(H 640),$CY"; wait
