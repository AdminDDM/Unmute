import json,pathlib,numpy as np
from scipy.io.wavfile import read
from scipy.signal import resample_poly
from vosk import Model,KaldiRecognizer,SetLogLevel
SetLogLevel(-1);m=Model('.tools/asr/vosk-model-small-ru-0.22')
words=['ма','ми','ня','не','а','о','да','нет','привет','пока','ладно','как дела','не знаю','я дома','иди сюда','доброе утро']
grammar=json.dumps(words+['мама','мимо','ну','на','а у','ау','ой','э','аэ','и','о да','да да','не могу','[unk]'],ensure_ascii=False)
r0=KaldiRecognizer(m,16000);r1=KaldiRecognizer(m,16000,grammar)
def decode(y,r):
 r.Reset();a=resample_poly(y.astype(float)/32768,1,3)
 buf=np.concatenate([np.zeros(4800),a,np.zeros(5600)])
 r.AcceptWaveform((np.clip(buf,-1,1)*32767).astype('<i2').tobytes());return json.loads(r.FinalResult()).get('text','')
rows=[]
for version in ['baseline','java']:
 for v in [0,2]:
  for i,w in enumerate(words):
   p=pathlib.Path(f'qa/short/{version}-{v}-{i}.wav')
   if not p.exists():continue
   rate,y=read(p);assert rate==48000
   rows.append(dict(version=version,voice=v,word=w,recognized=decode(y,r0),restricted=decode(y,r1),duration=len(y)/rate))
for version in ['baseline','java']:
 for subset in ['syllables','words','all']:
  rr=[x for x in rows if x['version']==version and (subset=='all' or (x['word'] in words[:6])==(subset=='syllables'))]
  print(version,subset,len(rr),'unrestricted exact',sum(x['recognized']==x['word'] for x in rr),'restricted exact',sum(x['restricted']==x['word'] for x in rr))
for v in [0,2]:
 for w in words:
  rr=[x for x in rows if x['voice']==v and x['word']==w]
  print(v,w,[(x['version'],x['recognized'],x['restricted'],round(x['duration'],2)) for x in rr])
pathlib.Path('qa/short/final-asr.json').write_text(json.dumps(rows,ensure_ascii=False,indent=2))
