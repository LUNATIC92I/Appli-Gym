#!/bin/sh
# Construction complete : calage, son, images, montage
set -e
python3 calage.py; python3 musique.py; sh mixage.sh
(cd web && exec python3 -m http.server 8124 >/dev/null 2>&1) & SRV=$!; trap 'kill $SRV' EXIT; sleep 1
rm -rf images; for i in 0 1 2; do node rendu.js part $i 3 & P="$P $!"; done; wait $P
sh montage.sh images mix.wav LUNATIC_IT_TIKTOK_FINAL; sh declinaisons.sh
OUT=stills node rendu.js stills -1; ffmpeg -v error -y -i stills/s_-1.00.jpg ../MINIATURE_TIKTOK.png
