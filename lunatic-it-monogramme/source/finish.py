from PIL import Image
from pypdf import PdfWriter
S=[16,32,48,64,128,256];im=[Image.open(f'../png/favicon-{s}.png').convert('RGBA') for s in S]
im[-1].save('../favicon.ico',sizes=[(s,s) for s in S],append_images=im[:-1])
w=PdfWriter(clone_from='../presentation.pdf')
for p in w.pages:
    x,y=float(p.mediabox.right),float(p.mediabox.top)
    for b in(p.mediabox,p.cropbox,p.trimbox,p.bleedbox,p.artbox): b.lower_left=(0,1.5);b.upper_right=(x-1,y)
w.add_metadata({'/Title':'Monogramme LUNATIC-IT'});w.write('../presentation.pdf')
