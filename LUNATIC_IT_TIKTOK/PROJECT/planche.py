import glob,sys
from PIL import Image,ImageDraw
fs=sorted(glob.glob(sys.argv[1]));n=int(sys.argv[3]) if len(sys.argv)>3 else 6;w=1980//n;h=w*16//9
o=Image.new('RGB',(w*n,(h+4)*-(-len(fs)//n)));d=ImageDraw.Draw(o)
for i,f in enumerate(fs):o.paste(Image.open(f).resize((w-4,h)),(i%n*w,i//n*(h+4)));d.text((i%n*w+6,i//n*(h+4)+4),f.split('/')[-1][:-4],fill='yellow')
o.save(sys.argv[2])
