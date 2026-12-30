package io.github.adminddm.unmute;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
public final class HudSwitchCheck {
 static int count;
 static void check(boolean b,String label){if(!b)throw new AssertionError(label);System.out.println("PASS "+(++count)+" "+label);}
 static void await(BooleanSupplier b,String label)throws Exception{
  long until=System.nanoTime()+3_000_000_000L;while(!b.getAsBoolean()&&System.nanoTime()<until)Thread.sleep(2);check(b.getAsBoolean(),label);
 }
 static final class Pack extends ModelPack{
  Pack(VoiceModel v){super(Path.of("fixture",v.key),v,Path.of("fixture/ort.jar"));}
  @Override boolean ready(){return true;}
 }
 public static void main(String[] args)throws Exception{
  VoiceModel a=VoiceModel.DIALOGS,b=VoiceModel.VOSK,c=VoiceModel.EN_BALANCED_22,piper=VoiceModel.EN_FAST_FEMALE;
  Map<VoiceModel,Pack> packs=Map.of(a,new Pack(a),b,new Pack(b),c,new Pack(c),piper,new Pack(piper));
  Settings s=new Settings();s.preload=true;
  BlockingQueue<VoiceModel> began=new LinkedBlockingQueue<>();
  Map<VoiceModel,CountDownLatch> finish=Map.of(a,new CountDownLatch(1),b,new CountDownLatch(1),c,new CountDownLatch(1));
  SpeechController.EngineFactory opener=pack->{
   began.add(pack.model());CountDownLatch gate=finish.get(pack.model());if(gate!=null&&!gate.await(5,TimeUnit.SECONDS))throw new AssertionError("Blocked gate");
   return new SpeechEngine(){public short[] synthesize(String x,Settings.Voice v){return new short[0];}public void close(){}};
  };
  try(SpeechController sc=new SpeechController(packs::get,()->s,opener)){
   sc.worldActive(true);check(began.poll(3,TimeUnit.SECONDS)==a,"first model begins loading");
   check(sc.loadingModel()==a,"first loading indicator");
   s.selectModel(b);sc.selectModel();check(sc.loadingModel()==b,"new selection immediately replaces old loading indicator");
   s.selectModel(c);sc.selectModel();check(sc.loadingModel()==c,"rapid third selection immediately replaces second");
   finish.get(a).countDown();check(began.poll(3,TimeUnit.SECONDS)==c,"stale queued model is skipped");
   check(sc.loadingModel()==c,"indicator survives previous completion and follows actual newest load");
   finish.get(c).countDown();await(()->sc.loadingModel()==null,"indicator clears when latest model is warmed");
   s.selectModel(b);sc.selectModel();check(sc.loadingModel()==b,"subsequent change shows loading before worker opens");
   check(began.poll(3,TimeUnit.SECONDS)==b,"next model starts");
   s.selectModel(piper);sc.selectModel();check(sc.loadingModel()==null,"Piper does not falsely claim it preloads");
   sc.worldActive(false);finish.get(b).countDown();check(sc.loadingModel()==null,"HUD hidden after leaving world");
   Thread.sleep(100);check(sc.loadingModel()==null,"stale load completion cannot restore text");
  }
  System.out.println("HUD_SWITCH_PASS "+count);
 }
}
