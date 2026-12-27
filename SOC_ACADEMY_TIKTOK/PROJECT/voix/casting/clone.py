import torch,json,sys,time,soundfile as sf
from qwen_tts import Qwen3TTSModel
torch.set_num_threads(4)
m=Qwen3TTSModel.from_pretrained('mb',device_map='cpu',dtype=torch.bfloat16)
T=json.load(open('script.json'))
T=[T[0],T[1],T[2],*[x+('' if x[-1]=='.' else '.') for x in T[3].split('. ')],*[x+('' if x[-1]=='.' else '.') for x in T[4].split('. ')],*[x+('' if x[-1]=='.' else '.') for x in T[5].split('. ')]]
json.dump(T,open('phr.json','w'),ensure_ascii=False)
for r in sys.argv[1].split(','):
    P=m.create_voice_clone_prompt(ref_audio=f'c_{r}.wav',ref_text=T[0])
    for s in sys.argv[2].split(','):
        for i in (map(int,sys.argv[3].split(',')) if len(sys.argv)>3 else range(len(T))):
            torch.manual_seed(int(s)*100+i);t=time.time()
            w,sr=m.generate_voice_clone(text=T[i],language='French',voice_clone_prompt=P,max_new_tokens=220)
            sf.write(f'k_{r}_{s}_{i}.wav',w[0],sr);print('OK',r,s,i,round(len(w[0])/sr,2),round(time.time()-t),flush=True)
