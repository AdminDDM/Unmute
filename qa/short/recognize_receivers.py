import json,pathlib,numpy as np
from scipy.signal import resample_poly
from vosk import Model,KaldiRecognizer,SetLogLevel
SetLogLevel(-1);m=Model('.tools/asr/vosk-model-small-ru-0.22')
for client in ['receiver','outsider']:
 for p in sorted(pathlib.Path(f'run/{client}').glob('decoded-entity-*.pcm')):
  x=np.fromfile(p,dtype='<i2').astype(float)/32768
  r=KaldiRecognizer(m,16000);y=resample_poly(x,1,3)
  a=np.concatenate([np.zeros(4800),y,np.zeros(5600)])
  r.AcceptWaveform((np.clip(a,-1,1)*32767).astype('<i2').tobytes())
  print(client,p.name,round(len(x)/48000,3),json.loads(r.FinalResult())['text'])
