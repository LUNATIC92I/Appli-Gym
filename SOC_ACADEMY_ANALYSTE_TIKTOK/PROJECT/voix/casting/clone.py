"""Narration : la voix de reference synthetique (reference.wav) est reprise pour chaque phrase.
Usage : clone.py MODELE SORTIE graines phrases   (MODELE : Qwen/Qwen3-TTS-12Hz-1.7B-Base, Apache 2.0)"""
import torch,json,sys,time,os,soundfile as sf
from qwen_tts import Qwen3TTSModel
D=os.path.dirname(os.path.abspath(__file__));torch.set_num_threads(4)
m=Qwen3TTSModel.from_pretrained(sys.argv[1],device_map='cpu',dtype=torch.bfloat16)
T=json.load(open(D+'/../phrases.json'));P=m.create_voice_clone_prompt(ref_audio=D+'/reference.wav',ref_text="Chaque seconde, des cybermenaces ciblent les entreprises, les institutions et les infrastructures numériques.")
for s in map(int,sys.argv[3].split(',')):
    for i in (map(int,sys.argv[4].split(',')) if len(sys.argv)>4 else range(len(T))):
        torch.manual_seed(s*100+i);t=time.time();w,sr=m.generate_voice_clone(text=T[i],language='French',voice_clone_prompt=P,max_new_tokens=220)
        sf.write(f'{sys.argv[2]}/k_{s}_{i}.wav',w[0],sr);print('OK',s,i,round(len(w[0])/sr,2),round(time.time()-t),flush=True)
