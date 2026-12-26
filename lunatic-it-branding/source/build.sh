#!/bin/sh
# Regenere tous les fichiers. Requis : Python 3 (Pillow, pypdf), Node.js et Playwright.
set -e
cd "$(dirname "$0")"
python3 export.py
node export-png.js
python3 documents.py
node export-pdf.js
python3 finish.py
rm -rf __pycache__
