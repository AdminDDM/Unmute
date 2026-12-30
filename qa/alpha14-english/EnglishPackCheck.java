package io.github.adminddm.unmute;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
public final class EnglishPackCheck{
 static int n;
 static void check(boolean pass,String msg){if(!pass)throw new AssertionError(msg);System.out.println("PASS "+(++n)+" "+msg);}
 public static void main(String[] args)throws Exception{
  Path root=Path.of(args[0]);VoicePacks packs=new VoicePacks(root);
  VoiceModel f=VoiceModel.EN_FAST_FEMALE,m=VoiceModel.EN_FAST_MALE,b=VoiceModel.EN_BALANCED_22;
  check(!packs.get(f).ready()&&!packs.get(m).ready(),"Fast separately uninstalled");
  check(!packs.get(b).ready(),"shared Balanced uninstalled");
  for(VoiceModel model:List.of(f,m,b)){packs.install(model,(stage,bytes)->{});check(packs.get(model).ready(),"real installer verifies pinned "+model);}
  for(VoiceModel v:VoiceLanguage.ENGLISH.models)check(packs.get(v).ready(),"English ready "+v);
  check(packs.get(f).directory()!=packs.get(m).directory()&&!packs.get(f).directory().equals(packs.get(m).directory()),"separate Fast storage");
  for(VoiceModel v:VoiceLanguage.ENGLISH.models)if(v.chatterbox())check(packs.get(v).directory().equals(packs.get(b).directory()),"shared Balanced directory "+v);
  for(VoiceModel v:List.of(f,m)){
   try(SpeechEngine engine=EngineLoader.open(packs.get(v))){
    long t=System.nanoTime();short[] pcm=engine.synthesize("Hey, wait!",new Settings.Voice(0,0,1,.75f,.5f,true,false,0));
    int peak=0;for(short x:pcm)peak=Math.max(peak,Math.abs((int)x));
    check(pcm.length>20000&&peak>300,"real Piper voice "+v+" "+(System.nanoTime()-t)/1e9+" s");
   }
  }
  Settings s=new Settings();s.selectModel(b);s.monitor=false;s.preload=true;
  try(SpeechController controller=new SpeechController(packs,()->s)){
   controller.setRoute(new SpeechController.Route(){public boolean connected(){return true;}public boolean muted(){return true;}public boolean disabled(){return false;}});
   controller.worldActive(true);
   Thread.sleep(8000);
   long t=System.nanoTime(),deadline=t+35_000_000_000L;controller.submit("Hey, wait! Are you coming with us? I found something really cool near the village.",false);
   double first=-1;int frames=0,audible=0;
   while(System.nanoTime()<deadline){
    short[] frame=controller.networkFrame();if(frame!=null){frames++;if(frame.length!=960)throw new AssertionError("Wrong network frame");for(short x:frame)if(Math.abs((int)x)>300){audible++;if(first<0)first=(System.nanoTime()-t)/1e9;break;}}
    if(first>=0&&System.nanoTime()-t>15_000_000_000L)break;
    Thread.sleep(20);
   }
   check(first>=0&&first<3.0,"warm chat-to-first audible SVC frame "+first+" s");
   check(frames>100&&audible>10,"long phrase delivered in network frames "+frames);
   controller.clear();check(controller.networkFrame()==null,"clear cancels pending speech");
   check(controller.removePack(VoiceModel.EN_BALANCED_GEORGE).get(15,TimeUnit.SECONDS),"remove shared package through a different selected voice");
   for(VoiceModel v:VoiceLanguage.ENGLISH.models)if(v.chatterbox())check(!packs.get(v).ready(),"all Balanced voices gone "+v);
  }
  packs.remove(f);check(!packs.get(f).ready()&&packs.get(m).ready(),"deleting Fast female keeps male and runtime");
  packs.remove(m);check(!packs.get(m).ready()&&!packs.runtime(CustomFormat.PIPER).ready(),"last Fast removes unused runtime");
  check(SpeechController.chatterboxParts("A long message that should be split before the first sound. The game continues.").size()>1,"long text is chunked");
  check(VoiceModel.valueOf("EN_BALANCED_MICHAEL")==VoiceModel.EN_BALANCED_MICHAEL,"stable English config ID");
  System.out.println("ENGLISH_PACK_PASS "+n);
 }
}
