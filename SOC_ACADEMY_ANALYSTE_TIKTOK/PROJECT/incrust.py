"""Remplace l'ecran vert du plan 51602 par le tableau de bord, puis etalonne en bleu nuit. Usage : incrust.py rushes/51602.mp4 images_ecran"""
import sys,os,cv2,numpy as np
from scipy.ndimage import gaussian_filter1d
c=cv2.VideoCapture(sys.argv[1]);F=[];Q=[]
while len(F)<120:
    ok,f=c.read()
    if not ok:break
    b,g,r=[f[...,i].astype(int) for i in range(3)];m=(((g-np.maximum(r,b))>70)&(g>110)).astype('uint8')*255;k,_=cv2.findContours(cv2.morphologyEx(m,cv2.MORPH_OPEN,np.ones((5,5))),cv2.RETR_EXTERNAL,cv2.CHAIN_APPROX_NONE);k=max(k,key=cv2.contourArea).reshape(-1,2).astype(float)
    x0,y0,w,h=cv2.boundingRect(k.astype('int32'));cx=x0+w/2
    # droites ajustees sur chaque bord, puis intersections
    def fit(P,axe):
        u,v=(P[:,0],P[:,1]) if axe=='h' else (P[:,1],P[:,0])
        for _ in range(4):a=np.polyfit(u,v,1);e=np.abs(np.polyval(a,u)-v);s=e<max(1.5,np.percentile(e,80));u,v=u[s],v[s]
        return a
    I=(k[:,0]>x0+w*.12)&(k[:,0]<x0+w*.9);my=np.interp(k[:,0],[x0,x0+w],[y0+h*.5,y0+h*.44]);T=fit(k[I&(k[:,1]<my)],'h');B=fit(k[I&(k[:,1]>my)],'h');J=(k[:,1]>y0+h*.28)&(k[:,1]<y0+h*.68);Lf=fit(k[J&(k[:,0]<cx)],'v');R=fit(k[J&(k[:,0]>cx)],'v')
    X=lambda H,V:(lambda y:(V[0]*y+V[1],y))((H[0]*V[1]+H[1])/(1-H[0]*V[0]))
    Q.append([X(T,Lf),X(T,R),X(B,R),X(B,Lf)]);F.append(f)
Q=gaussian_filter1d(np.array(Q),2.5,axis=0);os.makedirs('web/ft/poste',exist_ok=True)
for i,(f,q) in enumerate(zip(F,Q)):
    e=cv2.imread(f'{sys.argv[2]}/{i:03d}.jpg');h,w=e.shape[:2];M=cv2.getPerspectiveTransform(np.float32([[0,0],[w,0],[w,h],[0,h]]),np.float32(q));W=cv2.warpPerspective(e,M,(1920,1080),flags=cv2.INTER_AREA,borderMode=cv2.BORDER_REPLICATE).astype('float32')/255
    x=f.astype('float32')/255;b,g,r=x[...,0],x[...,1],x[...,2];a=np.clip((g-np.maximum(r,b)*1.02-.10)/.22,0,1);z=np.zeros((1080,1920),'float32');cv2.fillConvexPoly(z,np.int32(q.round()),1);a=a*cv2.GaussianBlur(cv2.dilate(z,np.ones((9,9))),(0,0),2);a=cv2.GaussianBlur(a,(0,0),.9)
    # la lumiere verte de la piece devient bleue
    sp=np.maximum(0,g-(r*.55+b*.45));G=g-sp*.78;Bl=b+sp*.62;y=np.stack([Bl,G,r],-1);lu=(y@np.float32([.11,.59,.30]))[...,None];y=lu+(y-lu)*.80;y*=np.float32([1.10,1.0,.90])
    gl=cv2.GaussianBlur((W*a[...,None]),(0,0),38)*.30;o=y*(1-a[...,None])+W*a[...,None]*1.06+gl;o=np.clip((o-.012)*1.38,0,1)**.95;cv2.imwrite(f'web/ft/poste/{i+1:03d}.jpg',(o*255).astype('uint8'),[1,95])
print(len(F))
