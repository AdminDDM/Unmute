package io.github.adminddm.unmute;
import ai.onnxruntime.OrtEnvironment;
import java.nio.file.*;
import java.util.concurrent.TimeUnit;
public final class WorkerRouteCheck {
 public static void main(String[] args)throws Exception{
  if(!OrtEnvironment.getEnvironment().getVersion().startsWith("1.20"))throw new AssertionError("Wrong parent runtime");
  VoicePacks packs=new VoicePacks(Path.of(args[0]));Settings s=new Settings();s.selectModel(VoiceModel.EN_BALANCED_22);s.monitor=false;s.preload=true;
  try(SpeechController sc=new SpeechController(packs,()->s)){
   sc.setRoute(new SpeechController.Route(){public boolean connected(){return true;}public boolean muted(){return true;}public boolean disabled(){return false;}});
   sc.worldActive(true);if(sc.loadingModel()!=s.model())throw new AssertionError("No requested loading HUD");
   long limit=System.nanoTime()+TimeUnit.SECONDS.toNanos(30);
   while(sc.loadingModel()!=null&&System.nanoTime()<limit)Thread.sleep(20);
   if(sc.loadingModel()!=null)throw new AssertionError("Preload never completed");
   long start=System.nanoTime();double first=-1;int frames=0,audible=0;
   sc.submit("Hey, wait! Are you coming with us? I found something really cool near the village.",false);
   limit=start+TimeUnit.SECONDS.toNanos(15);
   while(System.nanoTime()<limit){
    short[] f=sc.networkFrame();if(f!=null){if(f.length!=960)throw new AssertionError("Wrong SVC PCM frame size");frames++;for(short x:f)if(Math.abs((int)x)>300){audible++;if(first<0)first=(System.nanoTime()-start)/1e9;break;}}
    Thread.sleep(20);
   }
   if(first<0||first>3||frames<100||audible<10)throw new AssertionError("Bad PCM first="+first+" frames="+frames+" audible="+audible);
   sc.clear();if(sc.networkFrame()!=null)throw new AssertionError("Stale queued voice");
   System.out.printf("ROUTE_PASS first audible %.3f s; %d frames, %d voiced; cancellation works%n",first,frames,audible);
  }
  long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);while(ProcessHandle.current().children().anyMatch(ProcessHandle::isAlive)&&System.nanoTime()<end)Thread.sleep(10);
  if(ProcessHandle.current().children().anyMatch(ProcessHandle::isAlive))throw new AssertionError("Orphan speech worker");
  System.out.println("PASS worker exit on controller shutdown");
 }
}
