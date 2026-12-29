import json,pathlib,numpy as np
from scipy.io.wavfile import read,write
from scipy.signal import resample_poly
from vosk import Model,KaldiRecognizer,SetLogLevel
SetLogLevel(-1);m=Model('.tools/asr/vosk-model-small-ru-0.22')
words=['бо','ми','мя','му','не','ня','да','до','ма','ба','бу','бе','ха','хи','ой','а','о','ну','нет','ага','привет','ладно','как дела','не знаю']
grammar=json.dumps(words+['мама','мимо','мы','мир','боу','была','на','а у','ау','ой','э','аэ','и','о да','да да','не могу','[unk]'],ensure_ascii=False)
r0=KaldiRecognizer(m,16000);r1=KaldiRecognizer(m,16000,grammar)
def decode(y,r):
 r.Reset();a=resample_poly(y.astype(float)/32768,1,3)
 buf=np.concatenate([np.zeros(4800),a,np.zeros(5600)])
 r.AcceptWaveform((np.clip(buf,-1,1)*32767).astype('<i2').tobytes());return json.loads(r.FinalResult()).get('text','')
rows=[]
for v in [0,2]:
 for i,w in enumerate(words):
  p=pathlib.Path(f'qa/short/user-{v}-{i}.wav')
  rate,y=read(p);assert rate==48000
  rows.append(dict(voice=v,word=w,recognized=decode(y,r0),restricted=decode(y,r1),duration=len(y)/rate))
for row in rows:print(row)
for v in [0,2]:
 rr=[x for x in rows if x['voice']==v and x['word'] in words[:8]]
 print('requested',v,len(rr),sum(x['recognized']==x['word'] for x in rr),sum(x['restricted']==x['word'] for x in rr))
pathlib.Path('qa/results/alpha3-extra-syllables.json').write_text(json.dumps(rows,ensure_ascii=False,indent=2))
# Exact generated PCM, no processing except concatenation of separate utterances and a short pause.
for v,name in [(0,'Masha'),(2,'Dima')]:
 clips=[]
 for i in [*range(8),18,20,22,23]:
  rate,y=read(f'qa/short/user-{v}-{i}.wav');clips.extend([y,np.zeros(9600,dtype=np.int16)])
 write(f'qa/short/Unmute-{name}-short-phrases.wav',48000,np.concatenate(clips))
