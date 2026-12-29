"""Narration : la voix de reference synthetique (reference.wav) est reprise pour chaque phrase. Usage : clone.py graines phrases"""
import torch,json,sys,time,soundfile as sf
from qwen_tts import Qwen3TTSModel
torch.set_num_threads(4)
m=Qwen3TTSModel.from_pretrained('mb',device_map='cpu',dtype=torch.bfloat16)
T=json.load(open('script.json'));P=m.create_voice_clone_prompt(ref_audio='reference.wav',ref_text=T[0])
for s in map(int,sys.argv[1].split(',')):
    for i in map(int,sys.argv[2].split(',')):
        torch.manual_seed(s*100+i);t=time.time();w,sr=m.generate_voice_clone(text=T[i],language='French',voice_clone_prompt=P,max_new_tokens=220)
        sf.write(f'k_{s}_{i}.wav',w[0],sr);print('OK',s,i,round(len(w[0])/sr,2),round(time.time()-t),flush=True)
