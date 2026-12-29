package io.github.adminddm.unmute;

import ai.onnxruntime.*;
import java.nio.file.Path;
import java.util.*;

public final class DialogsEngine implements SpeechEngine {
 private final OrtEnvironment env=OrtEnvironment.getEnvironment();
 private final OrtSession.SessionOptions options=new OrtSession.SessionOptions();
 private final OrtSession voice;
 private final Path path;
 private RussianAccent accent;
 public DialogsEngine(Path path)throws OrtException{this.path=path;env.setTelemetry(false);options.setIntraOpNumThreads(2);options.setInterOpNumThreads(1);options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.BASIC_OPT);voice=env.createSession(path.resolve("dialogs-ru.onnx").toString(),options);}
 public short[] synthesize(String raw,Settings.Voice v)throws Exception{
  String text=TextPreparation.prepare(raw,v.normalize());if(text.isEmpty())return new short[0];
  if(v.autoStress()){if(accent==null)accent=new RussianAccent(path.resolve("accent"),env,options);text=accent.apply(text);}
  Map<String,OnnxTensor> in=new LinkedHashMap<>();try{
   in.put("tokens",OnnxTensor.createTensor(env,TextPreparation.tokenize(text)));
   in.put("length",OnnxTensor.createTensor(env,new long[]{TextPreparation.actualLength(text)}));
   in.put("speaker",OnnxTensor.createTensor(env,new long[]{v.speaker()}));in.put("emotion",OnnxTensor.createTensor(env,new long[]{v.emotion()}));
   in.put("noise",OnnxTensor.createTensor(env,new float[]{v.variation()}));in.put("speed",OnnxTensor.createTensor(env,new float[]{1/v.speed()}));
   try(OrtSession.Result result=voice.run(in)){float[] wave=((float[][][])result.get(0).getValue())[0][0];return AudioPcm.resample(wave,v.volume());}
  }finally{for(OnnxTensor t:in.values())t.close();}
 }
 @Override public void close(){if(accent!=null)accent.close();try{voice.close();options.close();}catch(OrtException ignored){}}
}
