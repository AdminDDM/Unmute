package io.github.adminddm.unmute;
import java.nio.file.*;
import java.util.concurrent.*;
import java.util.*;
public class LoadingMonitorCheck {
 static int n;
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);n++;System.out.println("PASS "+m);}
 static void field(SpeechController c,String name,Object value)throws Exception{var f=SpeechController.class.getDeclaredField(name);f.setAccessible(true);f.set(c,value);}
 public static void main(String[] args)throws Exception{
  Path root=Files.createTempDirectory("unmute-loading-");
  Settings s=new Settings();check(s.monitor&&!s.preload,"new configs monitor on, preload off");Path cfg=root.resolve("settings.json");Files.writeString(cfg,"{\"monitor\":false}");check(!Settings.load(cfg).monitor,"existing monitor off retained");
  VoicePacks packs=new VoicePacks(root);ModelPack pack=packs.get(VoiceModel.VOSK);
  for(String name:List.of(".installed","model.onnx","bert/model.onnx")){Path p=pack.directory().resolve(name);Files.createDirectories(p.getParent());Files.writeString(p,"fixture");}
  Files.createDirectories(pack.runtime().getParent());try(var f=new java.io.RandomAccessFile(pack.runtime().toFile(),"rw")){f.setLength(ModelPack.RUNTIME_BYTES);}
  s.selectModel(VoiceModel.VOSK);s.preload=true;
  SpeechController c=new SpeechController(packs,()->s);CountDownLatch entered=new CountDownLatch(1),proceed=new CountDownLatch(1),cl=new CountDownLatch(1);
  try{
   field(c,"engine",new SpeechEngine(){public void warmup()throws Exception{entered.countDown();proceed.await(5,TimeUnit.SECONDS);}public short[] synthesize(String x,Settings.Voice v){throw new AssertionError("Preload synthesizes audio");}public void close(){cl.countDown();}});
   field(c,"activeEngine",VoiceModel.VOSK);
   check(c.loadingModel()==null,"not shown out of world");
   c.worldActive(true);check(entered.await(5,TimeUnit.SECONDS),"worker entered load");check(c.loadingModel()==VoiceModel.VOSK,"visible during real worker task");
   s.selectModel(VoiceModel.DIALOGS);check(c.loadingModel()==null,"old model hidden after switch");s.selectModel(VoiceModel.VOSK);
   c.worldActive(false);check(c.loadingModel()==null,"hidden on disconnect before worker finishes");
   proceed.countDown();check(cl.await(5,TimeUnit.SECONDS),"preload engine released");check(c.loadingModel()==null,"hidden after completion");
   c.worldActive(true);
   // Corrupt fixture triggers actual EngineLoader verification failure, which must clear the indicator.
   Thread.sleep(400);check(c.loadingModel()==null,"hidden after failed model initialization");
   check(VoiceLanguage.RUSSIAN.models.equals(List.of(VoiceModel.DIALOGS,VoiceModel.VOSK)),"two choices only");
  }finally{proceed.countDown();c.close();Thread.sleep(150);ModelPack.deleteTree(root);}
  System.out.println("LOADING_MONITOR_PASS "+n);
 }
}
