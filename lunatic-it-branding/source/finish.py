"""favicon.ico multi-tailles, et rognage du filet d'arrondi au bord des PDF"""
from PIL import Image
from pypdf import PdfReader,PdfWriter
S=[16,32,48,64,128,256];im=[Image.open(f'../png/favicon-{s}.png').convert('RGBA') for s in S]
im[-1].save('../favicon.ico',sizes=[(s,s) for s in S],append_images=im[:-1])
for n,t in(('presentation','LUNATIC-IT, présentation de l\'identité visuelle'),('brand-guidelines','LUNATIC-IT, guide de marque')):
    w=PdfWriter(clone_from=f'../{n}.pdf')
    for p in w.pages:
        x1,y1=float(p.mediabox.right),float(p.mediabox.top)
        for b in(p.mediabox,p.cropbox,p.trimbox,p.bleedbox,p.artbox): b.lower_left=(0,1.5);b.upper_right=(x1-1,y1)
    w.add_metadata({'/Title':t});w.write(f'../{n}.pdf')
