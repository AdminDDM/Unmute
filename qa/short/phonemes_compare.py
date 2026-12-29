import json,pathlib,numpy as np,onnxruntime as ort
from scipy.signal import resample_poly
from scipy.io.wavfile import write
from vosk import Model,KaldiRecognizer,SetLogLevel
SetLogLevel(-1);o=ort.SessionOptions();o.intra_op_num_threads=2;o.inter_op_num_threads=1
s=ort.InferenceSession('.tools/model-alignment.onnx',sess_options=o,providers=['CPUExecutionProvider'])
m=Model('.tools/asr/vosk-model-small-ru-0.22');symbols=pathlib.Path('.tools/model/symbols.txt').read_text()
samples=[('ма','м+а'),('ми','м+и'),('ня','н+я'),('не','н+е'),('а','+а'),('о','+о'),('да','д+а'),('нет','н+ет'),('привет','прив+ет'),('пока','пок+а'),('ладно','л+адно'),('как дела','к+ак дел+а'),('не знаю','не зн+аю'),('я дома','я д+ома'),('иди сюда','ид+и сюд+а'),('доброе утро','д+оброе +утро')]
grammar=json.dumps([s[0] for s in samples]+['мама','мимо','ну','на','а у','ау','ой','э','аэ','и','о да','да да','не знаю','не могу','[unk]'],ensure_ascii=False)
r0=KaldiRecognizer(m,16000);r1=KaldiRecognizer(m,16000,grammar)
def decode(y,r):
 r.Reset();a=resample_poly(y,320,441);a=a/max(1e-8,np.max(np.abs(a)))*.85
 buf=np.concatenate([np.zeros(4800),a,np.zeros(5600)])
 r.AcceptWaveform((buf*32767).astype('<i2').tobytes());return json.loads(r.FinalResult()).get('text','')
def synth(prefix,target,suffix,voice,scale):
 text=prefix+target+suffix
 ids=[0]
 for c in text:
  i=symbols.find(c)
  if i>0:ids.extend([i,0])
 data={'tokens':np.asarray([ids],dtype=np.int64),'length':np.asarray([len(ids)],dtype=np.int64),'speaker':np.asarray([voice],dtype=np.int64),'emotion':np.asarray([0],dtype=np.int64),'noise':np.asarray([.25],dtype=np.float32),'speed':np.asarray([scale],dtype=np.float32)}
 wave,du=s.run(None,data);y=wave[0,0];d=du.ravel().astype(int)
 assert d.sum()*256==len(y),(d.sum(),len(y))
 start=2*len(prefix);end=2*(len(prefix)+len(target))+1
 # Use the exact duration path for both edge blanks, with a small guard around the decoder's receptive field.
 a=max(0,d[:start].sum()*256-128);b=min(len(y),d[:end].sum()*256+128)
 return y[a:b],(int(a),int(b),len(y)),d.tolist()
samples=samples[:8]
contexts=[
 ('say-slow','ск+ажи: ','.',1.25),
 ('say-paused','ск+ажи: ... ','.',1.25),
 ('word','сл+ово: ','. вс+ё.',1.2),
 ('repeatme','повтор+и: ','.',1.2),
 ('quote-slow','в+от: ','. вс+ё.',1.25),
 ('first-vowel','+а: ','.',1.2),
 ('say-long','ск+ажи: ','.',1.5),
 ('shortword','+это: ','.',1.25),
]
with open('qa/short/phonemes.jsonl','w') as f:
 for name,prefix,suffix,scale in contexts:
  for voice in (0,2):
   for j,(raw,t) in enumerate(samples):
    if name=='repeat':prefix=t+'. ';suffix='. '+t+'.'
    y,edges,d=synth(prefix,t,suffix,voice,scale)
    a={'strategy':name,'voice':voice,'raw':raw,'recognition':decode(y,r0),'restricted':decode(y,r1),'duration':len(y)/22050,'edges':edges}
    f.write(json.dumps(a,ensure_ascii=False)+'\n');f.flush()
    if voice==0:write(f'qa/short/phoneme-{name}-{j}.wav',22050,(y/max(1e-8,np.max(np.abs(y)))*.9*32767).astype('<i2'))
  print(name,'finished',flush=True)
