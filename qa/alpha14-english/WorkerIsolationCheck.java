package io.github.adminddm.unmute;
import ai.onnxruntime.OrtEnvironment;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
public final class WorkerIsolationCheck{
 public static void main(String[] args)throws Exception{
  // Deliberately load the old Russian engine's native runtime in the parent JVM.
  OrtEnvironment env=OrtEnvironment.getEnvironment();System.out.println("Parent ORT "+env.getVersion());
  if(!env.getVersion().startsWith("1.20"))throw new AssertionError("Wrong parent runtime");
  VoicePacks packs=new VoicePacks(Path.of(args[0]));
  for(VoiceModel v:VoiceLanguage.ENGLISH.models){
   if(!v.chatterbox())continue;
   long start=System.nanoTime();try(SpeechEngine speech=EngineLoader.open(packs.get(v))){
    if(!(speech instanceof ChatterboxProcessEngine))throw new AssertionError("Not isolated");
    System.out.printf("%s worker loaded %.3f s%n",v,(System.nanoTime()-start)/1e9);
    speech.warmup();
    for(String line:List.of("Hey, wait!","Are you coming with us?","Hello, dear player! Thank you for downloading this mod.")){
     start=System.nanoTime();short[] pcm=speech.synthesize(line,new Settings.Voice(0,0,1,.75f,.5f,true,false,0));
     int count=0,first=-1;for(int i=0;i<pcm.length;i++)if(Math.abs((int)pcm[i])>300){count++;if(first<0)first=i;}
     if(count<5000)throw new AssertionError("No speech "+v+" "+line);
     System.out.printf("%s warm %.3f s first audio offset %.3f s, samples=%d: %s%n",v,(System.nanoTime()-start)/1e9,first/48000.0,pcm.length,line);
    }
    if(ProcessHandle.current().children().noneMatch(ProcessHandle::isAlive))throw new AssertionError("Worker missing while active");
   }
   long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(3);while(ProcessHandle.current().children().anyMatch(ProcessHandle::isAlive)&&System.nanoTime()<until)Thread.sleep(10);
   if(ProcessHandle.current().children().anyMatch(ProcessHandle::isAlive))throw new AssertionError("Orphan worker");
   System.out.println("PASS "+v+" worker exited cleanly");
  }
  if(!env.getVersion().startsWith("1.20"))throw new AssertionError("Parent runtime changed");
  System.out.println("ISOLATION_PASS four English voices with old ONNX loaded in parent");
 }
}
