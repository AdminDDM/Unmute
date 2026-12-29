#!/usr/bin/env python3
"""Export Dialogs-RU VITS2 into an offline ONNX graph and prove numerical parity.
Usage: python tools/export_dialogs.py PATH_TO_OFFICIAL_CHECKOUT OUTPUT_DIR
Upstream: https://huggingface.co/frappuccino/dialogs-ru-vits2 (OpenRAIL).
Checkpoint pin: 72b3253b8e3dabc75fcaf1efcce1b83c2b4c52bb.
"""
import argparse, pathlib, sys, json, time, hashlib
import numpy as np
import torch
from torch import nn
from torch.nn import functional as F

p=argparse.ArgumentParser(); p.add_argument('source',type=pathlib.Path); p.add_argument('output',type=pathlib.Path); a=p.parse_args(); source=a.source.resolve(); out=a.output.resolve(); out.mkdir(parents=True,exist_ok=True)
sys.path.insert(0,str(source))
from models import SynthesizerTrn
from text.symbols import symbols
from text import text_to_sequence
import commons
from scipy.io.wavfile import write
import onnxruntime as ort

torch.set_num_threads(2); torch.set_num_interop_threads(1)
cfg=json.loads((source/'config.json').read_text()); weights=source/'averaged_G_615000.pth'
assert hashlib.sha256(weights.read_bytes()).hexdigest()=='b565b7b5311bd29102f15d2700c69ea71569605bc756fb5bb49d98afdc5e1e43'
model=SynthesizerTrn(len(symbols),80,cfg['train']['segment_size']//cfg['data']['hop_length'],n_speakers=cfg['data']['n_speakers'],n_emotions=cfg['data']['n_emotions'],**cfg['model']).eval()
state=torch.load(weights,map_location='cpu',weights_only=True); saved=state.get('model',state)
missing,extra=model.load_state_dict(saved,strict=False)
assert not missing, missing
print('checkpoint loaded',len(saved),'extra',extra,flush=True)
# Equivalent real-valued overlap-add iSTFT (no unsupported complex ONNX ops).
# The squared-window envelope reproduces torch.istft center=True normalization.
class RealISTFT(nn.Module):
 def __init__(self,n,hop):
  super().__init__(); self.n=n; self.hop=hop
  t=np.arange(n); k=np.arange(n//2+1)[:,None]; angles=2*np.pi*k*t/n
  scale=np.full((n//2+1,1),2/n); scale[0]=scale[-1]=1/n
  win=np.hanning(n+1)[:-1]
  self.register_buffer('basis',torch.tensor(np.concatenate([scale*np.cos(angles),-scale*np.sin(angles)],axis=0)*win,dtype=torch.float32).unsqueeze(1))
  self.register_buffer('window_sq',torch.tensor(win**2,dtype=torch.float32).reshape(1,1,n))
 def inverse(self,magnitude,phase):
  data=torch.cat([magnitude*torch.cos(phase),magnitude*torch.sin(phase)],dim=1)
  y=F.conv_transpose1d(data,self.basis,stride=self.hop)
  env=F.conv_transpose1d(torch.ones_like(magnitude[:,:1]),self.window_sq,stride=self.hop)
  c=self.n//2
  return y[:,:,c:-c] / env[:,:,c:-c].clamp_min(1e-8)
class Wrapper(nn.Module):
 def __init__(self,model): super().__init__(); self.model=model
 def forward(self,tokens,length,speaker,emotion,noise,speed):
  return self.model.infer(tokens,length,sid=speaker,emotion=emotion,noise_scale=noise[0],length_scale=speed[0])[0]
wrap=Wrapper(model)
def args(text,spk,emo,speed=1.,noise=0.):
 ids=commons.intersperse(text_to_sequence(text,['basic_cleaners']),0)
 return (torch.tensor([ids],dtype=torch.long),torch.tensor([len(ids)]),torch.tensor([spk]),torch.tensor([emo]),torch.tensor([noise],dtype=torch.float32),torch.tensor([speed],dtype=torch.float32))
phrases=['прив+ет!', 'ты где сейч+ас? я в+озле порт+ала.', 'нет, не туд+а! подожд+и мен+я, пож+алуйста.']
original={}
with torch.inference_mode():
 for i in range(3):
  for emo in [0,1,7]:
   t=time.perf_counter(); v=wrap(*args(phrases[i],i,emo)).numpy(); original[i,emo]=v
   print('original',i,emo,v.shape,round(time.perf_counter()-t,3),'sec',flush=True)
model.dec.stft=RealISTFT(cfg['model']['gen_istft_n_fft'],cfg['model']['gen_istft_hop_size'])
with torch.inference_mode():
 for key,v in original.items():
  i,emo=key; new=wrap(*args(phrases[i],i,emo)).numpy(); rel=np.linalg.norm(v-new)/max(1e-8,np.linalg.norm(v)); print('real iSTFT parity',key,rel,flush=True); assert rel<1e-3
path=out/'dialogs-ru.onnx'
with torch.no_grad():
 torch.onnx.export(wrap,args(phrases[1],1,0),str(path),input_names=['tokens','length','speaker','emotion','noise','speed'],output_names=['audio'],dynamic_axes={'tokens':{1:'tokens'},'audio':{2:'samples'}},opset_version=17,do_constant_folding=True)
print('export bytes',path.stat().st_size,flush=True)
sopts=ort.SessionOptions(); sopts.intra_op_num_threads=2; sopts.inter_op_num_threads=1
session=ort.InferenceSession(str(path),sess_options=sopts,providers=['CPUExecutionProvider']); names=[x.name for x in session.get_inputs()]; print('inputs',names,flush=True)
for i in range(3):
 for emo in range(13):
  aa=args(phrases[i],i,emo,noise=0.); d=dict(zip(['tokens','length','speaker','emotion','noise','speed'],[x.numpy() for x in aa])); t=time.perf_counter(); got=session.run(None,{k:d[k] for k in names})[0]; elapsed=time.perf_counter()-t
  ref=original.get((i,emo)); assert got.size>1000 and np.isfinite(got).all() and np.max(np.abs(got))>1e-5
  if ref is not None:
   assert got.shape==ref.shape,(got.shape,ref.shape); rel=np.linalg.norm(got-ref)/np.linalg.norm(ref); assert rel<.01,rel
  pcm=np.int16(np.clip(got.ravel()/max(np.max(np.abs(got)),1e-8)*.95,-1,1)*32767); write(out/f'sample-{i}-{emo}.wav',22050,pcm)
  print('onnx',i,emo,'seconds',round(elapsed,3),'utterance',round(got.size/22050,3),flush=True)
(out/'symbols.txt').write_text(symbols,encoding='utf-8'); print('PASS 39 voices/emotions; 9 parity cases',flush=True)
