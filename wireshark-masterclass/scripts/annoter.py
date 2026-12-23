"""Ajoute des cadres et des repères numérotés aux captures d'écran brutes.

Entrée : images/brutes/*.png ; sortie : images/captures/*.png
Les images sans annotation sont simplement copiées. Coordonnées en pixels de l'image brute.
"""
import os
import shutil

from PIL import Image, ImageDraw, ImageFont

ICI = os.path.dirname(os.path.abspath(__file__))
BRUTES = os.path.join(ICI, "..", "images", "brutes")
SORTIE = os.path.join(ICI, "..", "images", "captures")
POLICE = os.path.join(ICI, "..", "ressources", "polices", "IBMPlexSans-Bold.ttf")
ORANGE = (232, 113, 10)

# nom : liste de (rectangle x1, y1, x2, y2, numéro, position du repère)
ANNOTATIONS = {
    "fenetre_principale": [
        ((2, 1, 560, 19), 1, "d"), ((2, 22, 700, 58), 2, "d"), ((2, 62, 1264, 85), 3, "d"),
        ((1, 89, 1236, 309), 4, "d"), ((1, 312, 1266, 532), 5, "d"), ((1, 536, 1266, 758), 6, "d"),
        ((1, 760, 1279, 779), 7, "g")],
    "tls_client_hello": [
        ((2, 62, 1180, 85), 1, "d"), ((570, 106, 842, 121), 2, "d"), ((0, 121, 662, 135), 3, "d"),
        ((60, 481, 410, 496), 4, "d"), ((416, 696, 544, 717), 5, "d")],
    "arp_spoofing": [
        ((568, 121, 822, 135), 1, "d"), ((0, 135, 822, 163), 2, "d"), ((0, 191, 822, 276), 2, "d"),
        ((40, 425, 446, 440), 3, "d"), ((20, 481, 826, 496), 4, "d")],
    "beaconing": [((164, 105, 239, 308), 1, "d"), ((640, 105, 905, 308), 2, "d")],
    "tcp_anomalies": [
        ((568, 106, 900, 121), 1, "d"), ((568, 121, 1010, 136), 2, "d"), ((568, 136, 905, 275), 3, "d"),
        ((568, 275, 1010, 290), 4, "d")],
    "follow_http": [
        ((12, 12, 876, 101), 1, "d"), ((12, 112, 332, 128), 2, "d"), ((12, 127, 338, 213), 3, "d"),
        ((8, 526, 310, 552), 4, "b"), ((432, 526, 619, 552), 5, "b"), ((804, 526, 890, 552), 6, "h"),
        ((302, 584, 458, 608), 7, "g")],
}


def repere(d, x, y, n, police):
    r = 13
    d.ellipse((x - r, y - r, x + r, y + r), fill=ORANGE, outline=(255, 255, 255), width=2)
    t = str(n)
    l, h = d.textbbox((0, 0), t, font=police)[2:]
    d.text((x - l / 2, y - h / 2 - 3), t, fill=(255, 255, 255), font=police)


def annoter(nom, specs):
    im = Image.open(os.path.join(BRUTES, nom + ".png")).convert("RGB")
    d = ImageDraw.Draw(im)
    police = ImageFont.truetype(POLICE, 16)
    W, H = im.size
    places = []
    for (x1, y1, x2, y2), n, pos in specs:
        d.rectangle((x1, y1, x2, y2), outline=ORANGE, width=3)
    for (x1, y1, x2, y2), n, pos in specs:
        if pos == "d":
            cx, cy = min(x2 + 16, W - 15), (y1 + y2) / 2
        elif pos == "g":
            cx, cy = max(x1 - 16, 15), (y1 + y2) / 2
        elif pos == "b":
            cx, cy = (x1 + x2) / 2, min(y2 + 15, H - 15)
        else:
            cx, cy = (x1 + x2) / 2, max(y1 - 15, 15)
        if pos == "d" and x2 + 16 > W - 15:
            cx = x2 - 18
        if (cx, cy) in places:
            continue
        places.append((cx, cy))
        repere(d, cx, cy, n, police)
    im.save(os.path.join(SORTIE, nom + ".png"))


if __name__ == "__main__":
    os.makedirs(SORTIE, exist_ok=True)
    for f in sorted(os.listdir(BRUTES)):
        nom = f[:-4]
        if nom in ANNOTATIONS:
            annoter(nom, ANNOTATIONS[nom])
        else:
            shutil.copy(os.path.join(BRUTES, f), os.path.join(SORTIE, f))
    print(len(os.listdir(SORTIE)), "images dans", os.path.abspath(SORTIE))
