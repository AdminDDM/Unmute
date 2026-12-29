package io.github.adminddm.unmute;

import ai.onnxruntime.*;
import java.nio.file.Path;
import java.io.IOException;
import java.util.*;

public final class DialogsEngine implements SpeechEngine {
 private final OrtEnvironment env=OrtEnvironment.getEnvironment();
 private final OrtSession.SessionOptions options=new OrtSession.SessionOptions();
 private final OrtSession voice;
 private final Path path;
 private RussianAccent accent;
 public DialogsEngine(Path path)throws OrtException,IOException{
  this.path=path;env.setTelemetry(false);
  options.setIntraOpNumThreads(2);options.setInterOpNumThreads(1);
  options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.BASIC_OPT);
  // Dynamic-length speech should not retain native arenas or per-shape patterns.
  options.setCPUArenaAllocator(false);
  options.setMemoryPatternOptimization(false);
  Path derived=AlignmentModel.derive(path.resolve("dialogs-ru.onnx"));
  try{voice=env.createSession(derived.toString(),options);}finally{AlignmentModel.dispose(derived);}
 }
 public short[] synthesize(String raw,Settings.Voice v)throws Exception{
  String text=TextPreparation.prepare(raw,v.normalize());if(text.isEmpty())return new short[0];
  if(v.autoStress()){if(accent==null)accent=new RussianAccent(path.resolve("accent"),env,options);text=accent.apply(text);}
  int letters=(int)text.codePoints().filter(Character::isLetter).count();
  String[] words=text.strip().split("\\s+");
  boolean shortPhrase=letters<=48&&words.length<=6;
  // Chains of very short syllables need small prosodic boundaries instead of
  // being collapsed into a single unfamiliar word. Keep explicit punctuation.
  boolean fragments=words.length>1&&Arrays.stream(words).allMatch(w->w.matches("[а-яё+]{1,4}[,.!?]*")&&w.codePoints().filter(Character::isLetter).count()<=2);
  if(fragments){
   StringJoiner separated=new StringJoiner(", ");
   for(String word:words)separated.add(v.autoStress()?TextPreparation.stressStandalone(word):word);
   // Do not add a second comma after existing punctuation.
   text=separated.toString().replaceAll("([,.!?]), ", "$1 ");
  }else if(shortPhrase&&v.autoStress())text=TextPreparation.stressStandalone(text);
  float[] wave;
  if(shortPhrase||fragments){
   // A vowel-ending anchor avoids consonant leakage from the former "вот:".
   // Preserve the model's actual punctuation and post-word silence. Ending the
   // generated sentence immediately at the target tended to swallow consonants.
   String prefix="ск+ажи: ";
   boolean noSpokenTail=fragments||letters<=2&&text.matches(".*[аеёиоуыэюя][.!?]*$");
   String punct=text.matches(".*[.!?]$")?"":noSpokenTail?".":",";
   String boundary=text+punct+(noSpokenTail?"":" ");
   String suffix=noSpokenTail?"":"и вс+ё.";
   float durationScale=letters<=2?1.25f:1.10f;
   try{wave=infer(prefix+boundary+suffix,v,v.variation()*.375f,durationScale,2*prefix.length(),2*(prefix.length()+boundary.length())+1);}
   catch(IllegalStateException badAlignment){wave=infer(text,v,v.variation()*.375f,durationScale,-1,-1);}
  }else wave=infer(text,v,v.variation(),1f,-1,-1);
  return AudioPcm.resample(PitchShift.shift(wave,v.pitch()),v.volume());
 }
 private float[] infer(String text,Settings.Voice v,float noise,float durationScale,int startToken,int endToken)throws Exception{
  Map<String,OnnxTensor> in=new LinkedHashMap<>();
  try{
   in.put("tokens",OnnxTensor.createTensor(env,TextPreparation.tokenize(text)));
   in.put("length",OnnxTensor.createTensor(env,new long[]{TextPreparation.actualLength(text)}));
   in.put("speaker",OnnxTensor.createTensor(env,new long[]{0}));in.put("emotion",OnnxTensor.createTensor(env,new long[]{0}));
   in.put("noise",OnnxTensor.createTensor(env,new float[]{noise}));in.put("speed",OnnxTensor.createTensor(env,new float[]{durationScale/v.speed()}));
   try(OrtSession.Result result=voice.run(in)){
    float[] wave=((float[][][])result.get(0).getValue())[0][0];
    if(startToken<0)return wave;
    float[] duration=((float[][][])result.get(1).getValue())[0][0];
    if(endToken>duration.length||startToken<0||startToken>=endToken)throw new IllegalStateException("Invalid token range");
    long begin=0,end=0,total=0;
    for(int i=0;i<duration.length;i++){
     float d=duration[i];
     if(!Float.isFinite(d)||d<0||d!=Math.rint(d))throw new IllegalStateException("Invalid duration");
     long samples=(long)d*256;
     if(i<startToken)begin+=samples;if(i<endToken)end+=samples;total+=samples;
    }
    if(total!=wave.length||end<=begin)throw new IllegalStateException("Model alignment does not match waveform");
    // 5.8 ms decoder guard around the target blanks; context words remain outside the interval.
    int a=(int)Math.max(0,begin-128),b=(int)Math.min(wave.length,end+128);
    return Arrays.copyOfRange(wave,a,b);
   }
  }finally{for(OnnxTensor t:in.values())t.close();}
 }
 @Override public void close(){if(accent!=null)accent.close();try{voice.close();options.close();}catch(OrtException ignored){}}
}
