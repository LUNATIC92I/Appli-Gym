#!/bin/sh
# Requis : Python 3 (shapely, Pillow, pypdf), Node.js, Playwright
set -e
cd "$(dirname "$0")"
python3 export.py
node export-png.js
python3 presentation.py
node finish.js
python3 finish.py
rm -rf __pycache__
