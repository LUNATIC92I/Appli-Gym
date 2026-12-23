"""Construit le manuel : python3 build.py  (sortie dans sortie/WIRESHARK_MASTERCLASS_ZERO_TO_HERO.pdf)"""
import os
import sys

ICI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(ICI, "src"))

import manuel  # noqa: E402

if __name__ == "__main__":
    sortie = os.path.join(ICI, "sortie", "WIRESHARK_MASTERCLASS_ZERO_TO_HERO.pdf")
    an = manuel.construire(sortie)
    for a in an.alertes:
        print("ALERTE", a)
    import json
    with open(os.path.join(ICI, "sortie", "elements_a_verifier.json"), "w", encoding="utf-8") as f:
        json.dump({"filtres": an.filtres, "codes": an.codes}, f, ensure_ascii=False, indent=1)
    from pypdf import PdfReader
    print(sortie, len(PdfReader(sortie).pages), "pages,", an.figure, "figures,", len(an.filtres), "filtres")
