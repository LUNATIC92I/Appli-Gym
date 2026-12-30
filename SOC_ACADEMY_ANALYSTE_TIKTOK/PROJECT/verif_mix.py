"""Rapport voix / fond dans la bande de la parole (250 a 4500 Hz), par tranches de 0,4 s ou la voix parle"""
import soundfile as sf,numpy as np
from scipy.signal import butter,sosfilt
m,r=sf.read('brut.wav');f,_=sf.read('fond.wav');v,_=sf.read('voix.wav');n=min(map(len,(m,f,v)));s=butter(3,[250,4500],'band',fs=r,output='sos');F=sosfilt(s,f[:n].mean(1));V=sosfilt(s,(m[:n]-f[:n]).mean(1));w=int(.4*r);R=[]
for a in range(0,n-w,w):
    if np.sqrt((v[a:a+w]**2).mean())>.03:R.append((round(20*np.log10(np.sqrt((V[a:a+w]**2).mean())/np.sqrt((F[a:a+w]**2).mean())),1),round(a/r,1)))
R.sort();print('mediane',np.median([x[0] for x in R]),'dB ; plus faibles',R[:6])
