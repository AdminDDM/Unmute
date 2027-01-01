package io.github.adminddm.unmute;
import de.maxhenkel.voicechat.api.*;
import de.maxhenkel.voicechat.api.events.*;
import de.maxhenkel.voicechat.plugins.impl.events.MergeClientSoundEventImpl;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.*;
import java.util.function.Consumer;
public final class SvcRouteCheck{
 static int n;
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++n)+" "+m);}
 static final AtomicBoolean connected=new AtomicBoolean(true),muted=new AtomicBoolean(true),disabled=new AtomicBoolean(false);
 static final AtomicReference<Group> group=new AtomicReference<>();
 static final Map<Class<?>,Consumer<Event>> events=new HashMap<>();
 static final VoicechatClientApi api=(VoicechatClientApi)Proxy.newProxyInstance(VoicechatClientApi.class.getClassLoader(),new Class[]{VoicechatClientApi.class},(p,m,a)->switch(m.getName()){case "isDisconnected"->!connected.get();case "isMuted"->muted.get();case "isDisabled"->disabled.get();case "getGroup"->group.get();case "toString"->"QA client";default->null;});
 static final class Merge extends MergeClientSoundEventImpl{
  @Override public VoicechatClientApi getVoicechat(){return api;}
 }
 static List<short[]> frame(){Merge e=new Merge();events.get(MergeClientSoundEvent.class).accept(e);return e.getAudioToMerge()==null?List.of():e.getAudioToMerge();}
 static short[] next(long seconds)throws Exception{
  long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(seconds);
  while(System.nanoTime()<until){List<short[]> a=frame();if(!a.isEmpty())return a.getFirst();Thread.sleep(20);}
  throw new AssertionError("no SVC frame");
 }
 static final class Pack extends ModelPack{
  Pack(VoiceModel v){super(Path.of("fixture",v.key),v,Path.of("fixture/ort.jar"));}
  @Override boolean ready(){return true;}
 }
 public static void run()throws Exception{
  Settings s=new Settings();s.monitor=false;s.voiceTransport=VoiceTransport.SIMPLE;s.preload=false;UnmuteClient.settings=s;
  String realRoot=System.getProperty("unmute.qa.realPacks");
  boolean real=realRoot!=null;
  List<VoiceModel> voices=new ArrayList<>(Arrays.asList(VoiceModel.values()));
  SpeechController sc;
  if(real){
    VoicePacks packs=new VoicePacks(Path.of(realRoot));
    for(var cp:packs.custom())voices.add(cp.model());
    sc=new SpeechController(packs,()->s);
  }else{
    voices.add(VoiceModel.custom("custom-0123456789abcdef0123456789abcdef","Fixture Piper"));
    voices.add(VoiceModel.custom("custom-abcdef0123456789abcdef0123456789","Fixture Kokoro"));
    sc=new SpeechController(Pack::new,()->s,p->new SpeechEngine(){
     public short[] synthesize(String x,Settings.Voice v){short[] result=new short[960*6];Arrays.fill(result,(short)1234);return result;} public void close(){}
    });
  }
  UnmuteClient.controller=sc;
  SvcBridge bridge=new SvcBridge();
  bridge.registerEvents(new EventRegistration(){
   @SuppressWarnings("unchecked") public <T extends Event>void registerEvent(Class<T> c,Consumer<T> cb,int priority){events.put(c,(Consumer<Event>)(Consumer<?>)cb);}
  });
  frame(); // normal merge event binds transport
  check(UnmuteClient.TRANSPORTS.active(TransportManager.Backend.SIMPLE),"SVC selected");
  try{
   for(VoiceModel v:voices){
    s.selectModel(v);sc.selectModel();
    String phrase=(!v.english()&&(v==VoiceModel.DIALOGS||v==VoiceModel.VOSK||v.id.equals("custom-0123456789abcdef0123456789abcdef")))?"Привет!":"Hello there!";
    check(sc.submit(phrase,false),"submit "+v);
    long start=System.nanoTime();short[] pcm=next(real?90:5);check(pcm.length==960,"real merge event frame "+v);
    boolean audible=false;long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);
    do{for(short x:pcm)if(Math.abs((int)x)>300){audible=true;break;}if(!audible)pcm=next(3);}while(!audible&&System.nanoTime()<until);
    check(audible,"audible "+v+" "+(System.nanoTime()-start)/1e9+" s");sc.clear();
   }
   muted.set(false);check(!sc.submit("not muted",false)&&frame().isEmpty(),"unmuted suppresses synthesis");
   muted.set(true);disabled.set(true);check(!sc.submit("disabled",false)&&frame().isEmpty(),"voice disabled suppresses synthesis");
   disabled.set(false);connected.set(false);check(!sc.submit("offline",false)&&frame().isEmpty(),"disconnected monitor off");
   connected.set(true);check(sc.submit("test",false),"connected again");next(real?90:5);
   UUID gid=UUID.randomUUID();group.set((Group)Proxy.newProxyInstance(Group.class.getClassLoader(),new Class[]{Group.class},(p,m,a)->m.getName().equals("getId")?gid:null));
   check(frame().isEmpty(),"group transition clears pending frames");
   check(sc.submit("private channel",false),"new group speech accepted");next(real?90:5);
   sc.clear();check(frame().isEmpty(),"cancellation prevents further merge");
   System.out.println("SVC_ROUTE_PASS "+n);
  }finally{sc.close();}
 }
}
