"""Assemble les images rendues en boucles vidéo et en vignettes.
usage : video.py IMAGES SORTIE [exercice...]   (les boucles déjà produites sont conservées)"""
import glob, os, subprocess, sys, tempfile
from concurrent.futures import ThreadPoolExecutor
from PIL import Image
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import re
SRC = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "exercices.py"), encoding="utf8").read()
def duree(nom):
    bloc = re.search(r'ex\("%s".*?(?=\nex\("|\Z)' % nom, SRC, re.S).group(0); m = re.search(r"duree=([\d.]+)\)\s*$", bloc.split("\n# ")[0].strip()) or re.search(r"duree=([\d.]+)", bloc); return float(m.group(1)) if m else 2.6
def ordre(n):
    """Aller, courte tenue, retour, courte tenue ; la boucle démarre au milieu du mouvement, sur l'image de la vignette."""
    if n == 24: return list(range(24))
    a = list(range(16)) + [15] * 2 + list(range(14, 0, -1)) + [0] * 2; return a[7:] + a[:7]
def un(nom, src, dst):
    im = sorted(glob.glob(f"{src}/{nom}_[0-9][0-9].png")); mp4 = f"{dst}/mouvements/{nom}.mp4"
    if len(im) not in (16, 24): return f"{nom} : {len(im)} images, ignoré"
    if os.path.exists(mp4): return None
    o = ordre(len(im)); d = duree(nom); ips = len(o) / d
    with tempfile.TemporaryDirectory() as t:
        # Une image de recouvrement de chaque côté pour que l'interpolation boucle sans à-coup.
        for k, i in enumerate([o[-1]] + o + [o[0], o[1]]): os.symlink(os.path.abspath(im[i]), f"{t}/{k:03d}.png")
        r = subprocess.run(["ffmpeg", "-v", "error", "-y", "-framerate", f"{ips:.4f}", "-i", f"{t}/%03d.png", "-vf", f"minterpolate=fps=30:mi_mode=mci:mc_mode=aobmc:me_mode=bidir:vsbmc=1:scd=none,trim=start={1/ips:.4f}:duration={d:.4f},setpts=PTS-STARTPTS,format=yuv420p", "-c:v", "libx264", "-preset", "slow", "-crf", "19", "-profile:v", "main", "-g", "30", "-movflags", "+faststart", "-an", "-threads", "1", mp4 + ".tmp.mp4"], capture_output=True, text=True)
    if r.returncode: return f"{nom} : {r.stderr[-300:]}"
    os.replace(mp4 + ".tmp.mp4", mp4); Image.open(im[o[0]]).convert("RGB").resize((400, 400), Image.LANCZOS).save(f"{dst}/mouvements/{nom}.webp", quality=80, method=6); return f"{nom} : {os.path.getsize(mp4)//1024} Ko"
if __name__ == "__main__":
    src, dst, *noms = sys.argv[1:]; os.makedirs(f"{dst}/mouvements", exist_ok=True); os.makedirs(f"{dst}/groupes", exist_ok=True)
    for c in glob.glob(f"{src}/carte_*.png"): Image.open(c).convert("RGB").save(f"{dst}/groupes/{os.path.basename(c)[6:-4]}.webp", quality=82, method=6)
    noms = noms or sorted({os.path.basename(f)[:-7] for f in glob.glob(f"{src}/*_[0-9][0-9].png")})
    with ThreadPoolExecutor(2) as p:
        for r in p.map(lambda n: un(n, src, dst), noms):
            if r: print(r)
