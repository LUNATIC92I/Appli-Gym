#!/bin/sh
# Reconstruction complete. Python : numpy scipy soundfile faster-whisper opencv-python-headless qrcode. Node : playwright, three.
set -e
npm install; ln -sfn ../node_modules/three web/three
sh rushes.sh rushes
(cd web && python3 -m http.server 8124 >/dev/null 2>&1 & echo $! > .srv); sleep 1
node incrust.js ecran 120; python3 incrust.py rushes/51602.mp4 ecran
python3 calage.py; python3 musique.py; sh mixage.sh; python3 verif_mix.py; python3 verif_son.py
for i in 0 1 2 3; do node rendu.js part $i 4 & done; wait
sh montage.sh images mix.wav SOC_ACADEMY_ANALYSTE_SOC
