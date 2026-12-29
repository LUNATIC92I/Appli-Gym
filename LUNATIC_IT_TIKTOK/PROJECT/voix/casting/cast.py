import torch,json,sys,time,glob,soundfile as sf
from qwen_tts import Qwen3TTSModel
torch.set_num_threads(4)
m=Qwen3TTSModel.from_pretrained('m',device_map='cpu',dtype=torch.bfloat16)
T=json.load(open('script.json'))
I={'a':"Voix masculine africaine francophone, accent léger d'Afrique de l'Ouest, quarante ans, grave, chaleureuse et rassurante. Diction professionnelle très nette. Présentateur de publicité, ton convaincant et souriant, débit dynamique et naturel.",
'b':"Male voice, about 40, native French speaker from Ivory Coast with a light West African French accent. Deep, warm, reassuring baritone. Professional commercial voice-over, crisp diction, lively natural pace, engaging and persuasive, smiling."}
for a in sys.argv[1:]:
    k,s=a.split(':');torch.manual_seed(int(s));t=time.time()
    w,sr=m.generate_voice_design(text=T[0],language='French',instruct=I[k],max_new_tokens=160)
    sf.write(f'c_{k}{s}.wav',w[0],sr);print(k,s,round(len(w[0])/sr,2),round(time.time()-t),flush=True)
