#!/bin/sh
# Reconstruit la video. Requis : FFmpeg, Node.js, Python 3 (numpy, scipy, soundfile, faster-whisper)
set -e
cd "$(dirname "$0")"
[ -d node_modules/three ] || npm install
ln -sfn ../node_modules/three web/three
[ -d web/ft ] || sh rushes.sh rushes
python3 calage.py && python3 musique.py && sh mixage.sh
python3 -m http.server 8123 --directory web >/dev/null 2>&1 & SRV=$!
trap 'kill $SRV' EXIT; sleep 1
rm -rf images; (for i in 0 1 2 3; do node rendu.js part $i 4 & done; wait)
sh montage.sh images
