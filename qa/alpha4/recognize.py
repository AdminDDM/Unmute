import json,pathlib,numpy as np,sys
from scipy.io.wavfile import read,write
from scipy.signal import resample_poly
from vosk import Model,KaldiRecognizer,SetLogLevel
SetLogLevel(-1);m=Model('.tools/asr/vosk-model-small-ru-0.22')
words=["бо","ми","мя","му","не","ня","да","до","ну бо","ну ми","ми мя му","бо ми мя му не ня да до","а ну да","ну не знаю","мне пора","оля","оля привет","привет оля","оля ты тут","дурак","ты дурак","это дурак","нет","привет","как дела","я дома","да да да","иди сюда","я не знаю","что как","ну что","ок","огонь","пять","да нет наверное","бубух","бух","бабах","бу бух","мяу","мама","спасибо","здравствуйте","доброе утро","я тебя слышу","можно идти","не могу","а","ой","угу"]
grammar=json.dumps(words+['бобо','бубу','дура','поля','воля','ну','боу','мир','мы','мама','я','э','о','у','да да','не могу','[unk]'],ensure_ascii=False)
r0=KaldiRecognizer(m,16000);r1=KaldiRecognizer(m,16000,grammar)
def decode(y,r):
 r.Reset();a=resample_poly(y.astype(float)/32768,1,3)
 buf=np.concatenate([np.zeros(2400),a,np.zeros(4800)])
 r.AcceptWaveform((np.clip(buf,-1,1)*32767).astype('<i2').tobytes());return json.loads(r.FinalResult()).get('text','')
res={}
for name in ['baselineqa','finalqa']:
 rr=[]
 for v in [0,2]:
  for i,w in enumerate(words):
   p=pathlib.Path(f'.tools/{name}/{v}-{i}.wav')
   if not p.exists():continue
   rate,y=read(p)
   rr.append(dict(voice=v,i=i,word=w,recognized=decode(y,r0),restricted=decode(y,r1),duration=len(y)/rate))
 res[name]=rr
 print(name,len(rr),'unrestricted',sum(x['recognized']==x['word'] for x in rr),'restricted',sum(x['restricted']==x['word'] for x in rr),flush=True)
 for ix in [0,8,9,10,11,15,16,19,20,35,36,37,38]:
  print(ix,[(x['voice'],x['word'],x['recognized'],x['restricted']) for x in rr if x['i']==ix],flush=True)
pathlib.Path('qa/results/alpha4-asr.json').write_text(json.dumps(res,ensure_ascii=False,indent=2))
for v,n in [(0,'Masha'),(2,'Dima')]:
 clips=[]
 for i in [*range(12),15,16,19,20,35,37,38,43,44]:
  rate,y=read(f'.tools/finalqa/{v}-{i}.wav');clips.extend([y,np.zeros(4800,dtype=np.int16)])
 write(f'.tools/finalqa/Unmute-{n}-alpha4.wav',48000,np.concatenate(clips))
