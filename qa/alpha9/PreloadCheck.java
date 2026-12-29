package io.github.adminddm.unmute;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

public final class PreloadCheck {
 static void require(boolean b,String m){if(!b)throw new AssertionError(m);}
 public static void main(String[] args)throws Exception{
  Path root=Files.createTempDirectory("unmute-preload-");VoicePacks packs=new VoicePacks(root);ModelPack pack=packs.get(VoiceModel.VOSK);
  for(String name:List.of(".installed","model.onnx","bert/model.onnx")){Path p=pack.directory().resolve(name);Files.createDirectories(p.getParent());Files.writeString(p,"fixture");}
  Files.createDirectories(pack.runtime().getParent());try(var f=new java.io.RandomAccessFile(pack.runtime().toFile(),"rw")){f.setLength(ModelPack.RUNTIME_BYTES);}
  Settings s=new Settings();s.selectModel(VoiceModel.VOSK);require(!s.preload,"preload default must be off");
  AtomicInteger warms=new AtomicInteger(),synth=new AtomicInteger();AtomicReference<String> thread=new AtomicReference<>();CountDownLatch ready=new CountDownLatch(1),closed=new CountDownLatch(1);
  SpeechController c=new SpeechController(packs,()->s);
  try{
   var ef=SpeechController.class.getDeclaredField("engine");ef.setAccessible(true);ef.set(c,new SpeechEngine(){public void warmup(){thread.set(Thread.currentThread().getName());warms.incrementAndGet();ready.countDown();}public short[] synthesize(String raw,Settings.Voice v){synth.incrementAndGet();return new short[0];}public void close(){closed.countDown();}});
   var af=SpeechController.class.getDeclaredField("activeEngine");af.setAccessible(true);af.set(c,VoiceModel.VOSK);
   c.worldActive(true);Thread.sleep(150);require(warms.get()==0,"preload happened while off");
   s.preload=true;c.prewarm();require(ready.await(5,TimeUnit.SECONDS),"preload did not execute");require(thread.get().equals("Unmute synthesis")&&synth.get()==0,"preload generated speech or used wrong thread");
   for(int i=0;i<5;i++)c.prewarm();Thread.sleep(150);require(warms.get()==1,"duplicate preload");
   Path config=root.resolve("config/settings.json");s.save(config);require(Settings.load(config).preload,"setting not persisted");
   c.worldActive(false);require(closed.await(5,TimeUnit.SECONDS),"preloaded engine not released on leaving world");
   System.out.println("PASS optional preload disabled by default, worker thread, no speech synthesis, deduplicated, persisted, released on leaving world");
  }finally{c.close();try(var stream=Files.walk(root)){for(Path p:stream.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
 }
}
