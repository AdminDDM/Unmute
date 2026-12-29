import os,json,itertools,pathlib,time,re
import numpy as np
from scipy.signal import resample_poly
from scipy.io.wavfile import write
import onnxruntime as ort
from vosk import Model,KaldiRecognizer,SetLogLevel
SetLogLevel(-1)
session_options=ort.SessionOptions();session_options.intra_op_num_threads=2;session_options.inter_op_num_threads=1
session=ort.InferenceSession('.tools/model/dialogs-ru.onnx',sess_options=session_options,providers=['CPUExecutionProvider'])
model=Model('.tools/asr/vosk-model-small-ru-0.22')
symbols=pathlib.Path('.tools/model/symbols.txt').read_text()
# Actual user replicates plus short meaningful words/phrases.
samples=[('ма','м+а'),('ми','м+и'),('ня','н+я'),('не','н+е'),('а','+а'),('о','+о'),('да','д+а'),('нет','н+ет'),('привет','прив+ет'),('пока','пок+а'),('ладно','л+адно'),('как дела','к+ак дел+а'),('не знаю','не зн+аю'),('я дома','я д+ома'),('иди сюда','ид+и сюд+а'),('доброе утро','д+оброе +утро')]
grammar=json.dumps([s[0] for s in samples]+['мама','мимо','ну','на','а у','ау','ой','э','аэ','и','о да','да да','не знаю','не могу','[unk]'],ensure_ascii=False)
# Standard unrestricted ASR and restricted vocabulary are independent. Not a substitute for human listening.
def decode(y,restricted=False):
 r=KaldiRecognizer(model,16000,grammar) if restricted else KaldiRecognizer(model,16000)
 y=resample_poly(y,320,441)
 y=y/max(1e-8,np.max(np.abs(y)))*.85
 buf=np.concatenate([np.zeros(1600),y,np.zeros(5600)])
 r.AcceptWaveform((buf*32767).astype('<i2').tobytes())
 return json.loads(r.FinalResult()).get('text','')
def synth(text,voice,noise,mode):
 ids=[0]
 for c in text:
  i=symbols.find(c)
  if i>0:ids.extend([i,0])
 actual=len(ids)
 if mode=='unpad':pass
 elif mode=='pad':ids.extend([0]*max(0,17-len(ids)))
 elif mode=='fullpad':
  ids.extend([0]*max(0,17-len(ids)));actual=len(ids)
 elif mode=='extra':
  ids.extend([0]*max(0,33-len(ids)))
 data={'tokens':np.asarray([ids],dtype=np.int64),'length':np.asarray([actual],dtype=np.int64),'speaker':np.asarray([voice],dtype=np.int64),'emotion':np.asarray([0],dtype=np.int64),'noise':np.asarray([noise],dtype=np.float32),'speed':np.asarray([1.],dtype=np.float32)}
 return session.run(None,data)[0][0,0]
strategies=[
 ('raw',lambda raw,marked: raw,.667,'pad'),
 ('stress',lambda raw,marked: marked,.667,'pad'),
 ('stressperiod',lambda raw,marked: marked+'.',.667,'pad'),
 ('stresspunct',lambda raw,marked: ' '+marked+'. ',.667,'pad'),
 ('spacepad',lambda raw,marked: ' '+marked+' . . ',.667,'pad'),
 ('fullpad',lambda raw,marked: marked+'.',.667,'fullpad'),
 ('lowvar',lambda raw,marked: marked+'.',.25,'pad'),
 ('zero',lambda raw,marked: marked+'.',0.,'pad'),
 ('unpad',lambda raw,marked: marked+'.',.25,'unpad'),
]
with open('qa/short/compare.jsonl','w') as f:
 for name,transform,noise,mode in strategies:
  for voice in range(3):
   for j,(raw,marked) in enumerate(samples):
    text=transform(raw,marked)
    try:
     y=synth(text,voice,noise,mode)
     r={'strategy':name,'voice':voice,'raw':raw,'text':text,'duration':len(y)/22050,'recognition':decode(y),'restricted':decode(y,True),'peak':float(np.max(np.abs(y)))}
     # Save selected voice variations for waveform/listening comparison.
     if voice==0:write(f'qa/short/{name}-{j}.wav',22050,(y/max(1e-8,np.max(np.abs(y)))*.87*32767).astype('<i2'))
    except Exception as e:r={'strategy':name,'voice':voice,'raw':raw,'error':str(e)}
    f.write(json.dumps(r,ensure_ascii=False)+'\n');f.flush()
  print(name,'finished',flush=True)
