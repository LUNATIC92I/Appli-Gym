import torch,json,sys,time,soundfile as sf
from qwen_tts import Qwen3TTSModel
torch.set_num_threads(4)
m=Qwen3TTSModel.from_pretrained('m',device_map='cpu',dtype=torch.bfloat16)
T=json.load(open('script.json'))
I=json.load(open('inst.json'))
for a in sys.argv[2:]:
    k,s=a.split(':');torch.manual_seed(int(s));t=time.time()
    w,sr=m.generate_voice_design(text=' '.join(T) if sys.argv[1]=='full' else T[0],language='French',instruct=I[k],max_new_tokens=900 if sys.argv[1]=='full' else 150)
    sf.write(f'{sys.argv[1]}_{k}{s}.wav',w[0],sr);print(k,s,len(w[0])/sr,time.time()-t,flush=True)
