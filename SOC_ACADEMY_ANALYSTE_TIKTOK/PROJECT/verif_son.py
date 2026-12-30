"""Controle : le mixage final reste-t-il intelligible ? Transcription du mix complet et rapport voix / fond"""
import numpy as np,soundfile as sf,sys
from scipy.signal import resample_poly
from faster_whisper import WhisperModel
x,r=sf.read('mix.wav');y=resample_poly(x.mean(1),1,3).astype('float32')
for s in WhisperModel('small',compute_type='int8',cpu_threads=2).transcribe(y,language='fr')[0]:print(f'{s.start:5.1f} {s.end:5.1f}{s.text}',flush=True)
