package io.github.adminddm.unmute;
import java.nio.file.*;
import java.util.concurrent.TimeUnit;
public final class OfflineMonitorCheck{
 public static void main(String[] args)throws Exception{
  var packs=new VoicePacks(Path.of(args[0]));Settings s=new Settings();s.monitor=false;s.preload=false;
  try(var c=new SpeechController(packs,()->s)){
   if(c.submit("Привет",false))throw new AssertionError("offline monitor disabled");
   s.monitor=true;
   if(!c.submit("Привет",false))throw new AssertionError("offline local request rejected");
   long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(45);
   var m=c.local();var f=m.getClass().getDeclaredField("framesWritten");f.setAccessible(true);
   while(f.getLong(m)<25&&System.nanoTime()<until)Thread.sleep(100);
   if(f.getLong(m)<25)throw new AssertionError("no local playback");
   var backend=m.getClass().getDeclaredField("backend");backend.setAccessible(true);
   System.out.println("OFFLINE_MONITOR_PASS frames="+f.getLong(m)+" backend="+backend.get(m));
   c.clear();s.enabled=false;
   if(c.submit("Привет",false))throw new AssertionError("disabled mod accepted speech");
   System.out.println("PASS disabled synthesis");
  }
 }
}
