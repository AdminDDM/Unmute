package io.github.adminddm.unmute;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;
public final class TransportSwitchCheck {
 static final class Pack extends ModelPack{
  Pack(VoiceModel v){super(Path.of("fixture",v.key),v,Path.of("fixture/ort.jar"));}
  @Override boolean ready(){return true;}
 }
 static SpeechController.Route route(){return new SpeechController.Route(){public boolean connected(){return true;}public boolean muted(){return true;}public boolean disabled(){return false;}};}
 static short[] next(SpeechController sc,SpeechController.Route r)throws Exception{
  long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(3);
  while(System.nanoTime()<until){short[] frame=sc.networkFrame(r);if(frame!=null)return frame;Thread.sleep(2);}
  throw new AssertionError("Expected queued frame disappeared");
 }
 public static void main(String[] args)throws Exception{
  Settings s=new Settings();s.monitor=false;
  SpeechController.Route a=route(),b=route();
  try(SpeechController sc=new SpeechController(Pack::new,()->s,pack->new SpeechEngine(){
   public short[] synthesize(String x,Settings.Voice v){short[] pcm=new short[960*100];Arrays.fill(pcm,(short)(x.equals("new")?222:111));return pcm;}
   public void close(){}
  })){
   for(int i=0;i<100;i++){
    s.selectModel(VoiceModel.DIALOGS);sc.selectModel();sc.setRoute(a);
    if(!sc.submit("old",false)||next(sc,a)[0]!=111)throw new AssertionError("old frame");
    s.selectModel(VoiceModel.VOSK);sc.selectModel();sc.setRoute(b);
    if(!sc.submit("new",false))throw new AssertionError("new enqueue");
    if(sc.networkFrame(a)!=null)throw new AssertionError("inactive route consumed frame");
    if(next(sc,b)[0]!=222)throw new AssertionError("stale frame or new request cleared");
   }
  }
  System.out.println("TRANSPORT_SWITCH_PASS 100 rapid changes, no stale-frame leak or lost new job");
 }
}
