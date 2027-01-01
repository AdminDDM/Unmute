package io.github.adminddm.unmute;
import su.plo.voice.api.client.PlasmoVoiceClient;
import su.plo.voice.api.client.audio.capture.*;
import su.plo.voice.api.client.audio.device.*;
import su.plo.voice.api.client.config.ClientConfig;
import su.plo.voice.api.client.connection.*;
import su.plo.voice.api.client.socket.UdpClient;
import su.plo.voice.api.event.EventBus;
import su.plo.voice.api.util.AudioUtil;
import su.plo.voice.audio.codec.opus.JavaOpusEncoder;
import su.plo.voice.audio.codec.opus.JavaOpusDecoder;
import su.plo.voice.proto.data.audio.codec.opus.OpusMode;
import su.plo.voice.proto.data.player.VoicePlayerInfo;
import su.plo.voice.proto.data.audio.capture.VoiceActivation;
import su.plo.voice.proto.packets.udp.serverbound.PlayerAudioPacket;
import su.plo.voice.proto.packets.tcp.serverbound.PlayerAudioEndPacket;
import su.plo.voice.client.audio.capture.VoiceAudioCapture;
import su.plo.voice.client.audio.capture.VoiceClientActivation;
import su.plo.voice.client.config.VoiceClientConfig;
import su.plo.config.entry.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.lang.reflect.*;
import java.nio.file.Path;
import javax.sound.sampled.AudioFormat;
import java.util.concurrent.locks.LockSupport;

public final class PvCaptureCheck {
 static int n;
 static void check(boolean yes,String msg){if(!yes)throw new AssertionError(msg);System.out.println("PASS "+(++n)+" "+msg);}
 static sun.misc.Unsafe unsafe;
 static {
  try{Field f=sun.misc.Unsafe.class.getDeclaredField("theUnsafe");f.setAccessible(true);unsafe=(sun.misc.Unsafe)f.get(null);}
  catch(Exception e){throw new ExceptionInInitializerError(e);}
 }
 static <T>T alloc(Class<T> c)throws Exception{return c.cast(unsafe.allocateInstance(c));}
 static Field field(Class<?> c,String name)throws Exception{while(c!=null){try{Field f=c.getDeclaredField(name);f.setAccessible(true);return f;}catch(NoSuchFieldException e){c=c.getSuperclass();}}throw new NoSuchFieldException(name);}
 static void set(Object o,String name,Object v)throws Exception{field(o.getClass(),name).set(o,v);}
 interface Dispatch {Object call(Method m,Object[] args)throws Throwable;}
 static <T>T proxy(Class<T> c,Dispatch d){return c.cast(Proxy.newProxyInstance(c.getClassLoader(),new Class<?>[]{c},(p,m,a)->{
  if(m.getName().equals("toString"))return "Fixture "+c.getSimpleName();
  if(m.getName().equals("hashCode"))return System.identityHashCode(p);
  if(m.getName().equals("equals"))return p==a[0];
  return d.call(m,a==null?new Object[0]:a);
 }));}
 static Object zero(Method m){Class<?> t=m.getReturnType();if(t==boolean.class)return false;if(t==int.class)return 0;if(t==long.class)return 0L;if(t==double.class)return 0d;if(t==float.class)return 0f;if(t==short.class)return (short)0;if(t==Optional.class)return Optional.empty();if(t==List.class||t==Collection.class)return List.of();if(t==Map.class)return Map.of();return null;}
 static VoiceClientActivation activation(String name,boolean proximity)throws Exception{
  VoiceClientActivation a=alloc(VoiceClientActivation.class);
  set(a,"id",VoiceActivation.generateId(name));set(a,"name",name);set(a,"translation","fixture."+name);set(a,"proximity",proximity);
  set(a,"transitive",true);set(a,"stereoSupported",false);set(a,"configType",new ConfigEntry<>(ClientActivation.Type.PUSH_TO_TALK));
  set(a,"configToggle",new BooleanConfigEntry(false));set(a,"configDistance",new IntConfigEntry(20,0,100));set(a,"disabled",new AtomicBoolean(false));return a;
 }
 static final class Pack extends ModelPack{
  Pack(VoiceModel v){super(Path.of("fixture",v.key),v,Path.of("fixture/ort.jar"));}
  @Override boolean ready(){return true;}
 }
 public static void run()throws Exception{
  Settings s=new Settings();s.preload=false;s.monitor=false;s.voiceTransport=VoiceTransport.PLASMO;UnmuteClient.settings=s;
  String realRoot=System.getProperty("unmute.qa.realPacks");
  boolean real=realRoot!=null,opus=Boolean.getBoolean("unmute.qa.opus"),stereo=Boolean.getBoolean("unmute.qa.stereo"),physical=Boolean.getBoolean("unmute.qa.physical");
  List<VoiceModel> voices=new ArrayList<>(Arrays.asList(VoiceModel.values()));
  SpeechController sc;
  if(real){
   Path root=Path.of(realRoot);VoicePacks packs=new VoicePacks(root);
   packs.install(VoiceModel.EN_FAST_FEMALE,(step,n)->{});packs.install(VoiceModel.EN_FAST_MALE,(step,n)->{});
   Path assets=root.getParent().resolve("custom");
   var irina=packs.importVoice(new CustomVoice("custom-0123456789abcdef0123456789abcdef","Irina","ru-RU",CustomFormat.PIPER,0),assets.resolve("irina.onnx"),assets.resolve("irina.onnx.json"),n->{});
   Path k=assets.resolve("kokoro-int8-en-v0_19");
   var kokoro=packs.importVoice(new CustomVoice("custom-abcdef0123456789abcdef0123456789","Kokoro","en-US",CustomFormat.KOKORO,0),k.resolve("model.int8.onnx"),k,n->{});
   voices.add(irina.model());voices.add(kokoro.model());
   for(VoiceModel v:voices)check(packs.get(v).ready(),"actual installed model "+v);
   sc=new SpeechController(packs,()->s);
  }else{
   voices.add(VoiceModel.custom("custom-0123456789abcdef0123456789abcdef","Fixture custom Piper"));voices.add(VoiceModel.custom("custom-abcdef0123456789abcdef0123456789","Fixture custom Kokoro"));
   // Fake synthesized frames cover every model identity using the real shared queue.
   sc=new SpeechController(Pack::new,()->s,pack->new SpeechEngine(){
    public short[] synthesize(String x,Settings.Voice v){short[] pcm=new short[960*8];if(opus)for(int i=0;i<pcm.length;i++)pcm[i]=(short)(12000*Math.sin(i*Math.PI*2*440/48000));else Arrays.fill(pcm,(short)1234);return pcm;}
    public void close(){}
   });
  }
  UnmuteClient.controller=sc;
  VoiceClientActivation proximity=activation("proximity",true),group=activation("groups",false);
  List<ClientActivation> active=List.of(group,proximity);
  ClientActivationManager manager=proxy(ClientActivationManager.class,(m,a)->switch(m.getName()){
   case "getParentActivation"->Optional.of(proximity);case "getActivations"->active;case "getActivationByName"->active.stream().filter(x->x.getName().equals(a[0])).findFirst();default->zero(m);
  });
  VoiceClientConfig cfg=alloc(VoiceClientConfig.class);VoiceClientConfig.Voice cfgVoice=new VoiceClientConfig.Voice();
  cfgVoice.getMicrophoneDisabled().set(false);cfgVoice.getDisabled().set(false);cfgVoice.getDisableInputDevice().set(true);cfgVoice.getStereoCapture().set(stereo);cfg.setVoice(cfgVoice);if(stereo){set(proximity,"stereoSupported",true);set(group,"stereoSupported",true);}
  BlockingQueue<PlayerAudioPacket> packets=new LinkedBlockingQueue<>();
  BlockingQueue<PlayerAudioEndPacket> ends=new LinkedBlockingQueue<>();
  VoicePlayerInfo local=new VoicePlayerInfo(UUID.randomUUID(),"test",false,false,true);
  UdpClient udp=proxy(UdpClient.class,(m,a)->{if(m.getName().equals("sendPacket")&&a[0] instanceof PlayerAudioPacket p)packets.add(p);return zero(m);});
  UdpClientManager udpManager=proxy(UdpClientManager.class,(m,a)->switch(m.getName()){case "isConnected"->true;case "getClient"->Optional.of(udp);default->zero(m);});
  ServerConnection conn=proxy(ServerConnection.class,(m,a)->{if(m.getName().equals("getLocalPlayer"))return Optional.of(local);if(m.getName().equals("sendPacket")&&a[0] instanceof PlayerAudioEndPacket p)ends.add(p);return zero(m);});
  AudioFormat format=new AudioFormat(48000,16,stereo?2:1,true,false);
  ServerInfo.VoiceInfo voiceInfo=proxy(ServerInfo.VoiceInfo.class,(m,a)->m.getName().equals("createFormat")?format:zero(m));
  ServerInfo info=proxy(ServerInfo.class,(m,a)->m.getName().equals("getVoiceInfo")?voiceInfo:zero(m));
  EventBus bus=proxy(EventBus.class,(m,a)->m.getName().equals("fire")?true:zero(m));
  VoiceAudioCapture capture=alloc(VoiceAudioCapture.class);
  PlasmoVoiceClient client=proxy(PlasmoVoiceClient.class,(m,a)->switch(m.getName()){
   case "getConfig"->cfg;case "getAudioCapture"->capture;case "getActivationManager"->manager;case "getUdpClientManager"->udpManager;case "getServerConnection"->Optional.of(conn);case "getServerInfo"->Optional.of(info);case "getEventBus"->bus;default->zero(m);
  });
  // Deliberately provide no real microphone. The real patched capture loop uses
  // our virtual silent input, but its own activation and packet constructors.
  Field devices=field(VoiceAudioCapture.class,"devices");
  Object deviceManager;
  InputDevice original=physical?proxy(InputDevice.class,(m,a)->switch(m.getName()){
   case "isOpen","isStarted"->true;case "getFormat"->format;case "getFrameSize"->960;
   case "read"->{LockSupport.parkNanos(20_000_000L);short[] x=new short[960*(stereo?2:1)];Arrays.fill(x,(short)30000);yield x;}
   default->zero(m);
  }):null;
  if(devices.getType().isInterface())deviceManager=proxy(DeviceManager.class,(m,a)->m.getName().equals("getInputDevice")?Optional.ofNullable(original):zero(m));
  else {deviceManager=alloc(devices.getType());set(deviceManager,"voiceClient",client);set(deviceManager,"config",cfg);set(deviceManager,"inputDevice",original);}
  set(capture,"voiceClient",client);set(capture,"config",cfg);set(capture,"activations",manager);set(capture,"devices",deviceManager);
  JavaOpusDecoder decoder=null;
  if(opus){JavaOpusEncoder enc=new JavaOpusEncoder(48000,stereo,OpusMode.VOIP,1024);enc.open();enc.setBitrate(48000);
   set(capture,stereo?"stereoEncoder":"monoEncoder",enc);decoder=new JavaOpusDecoder(48000,stereo,960);decoder.open();}
  set(capture,"activationStreams",new HashSet<UUID>());set(capture,"activationSequenceNumbers",new HashMap<UUID,Long>());
  PlasmoBridge bridge=new PlasmoBridge();set(bridge,"client",client);bridge.onAddonInitialize();
  Method run=VoiceAudioCapture.class.getDeclaredMethod("run");run.setAccessible(true);
  Thread nativeLoop=new Thread(()->{try{run.invoke(capture);}catch(Exception e){throw new RuntimeException(e);}},"QA real Plasmo capture");
  nativeLoop.setDaemon(true);set(capture,"thread",nativeLoop);nativeLoop.start();
  try{
   check(UnmuteClient.TRANSPORTS.active(TransportManager.Backend.PLASMO),"selected Plasmo route");
   for(VoiceModel v:voices){
    s.selectModel(v);sc.selectModel();packets.clear();ends.clear();s.plasmoActivation="proximity";
    String phrase=real&&(!v.english()&&(v==VoiceModel.DIALOGS||v==VoiceModel.VOSK||v.id.equals("custom-0123456789abcdef0123456789abcdef")))?"Привет!":"Hello there!";
    long start=System.nanoTime();check(sc.submit(phrase,false),"speech accepted "+v);
    PlayerAudioPacket packet=packets.poll(real?90:3,TimeUnit.SECONDS);check(packet!=null&&packet.getActivationId().equals(proximity.getId()),"real PV proximity packet "+v);
    if(real){
     boolean audible=false;long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);
     do{
      if(packet!=null&&Arrays.stream(toInts(AudioUtil.bytesToShorts(packet.getData()))).anyMatch(x->Math.abs(x)>300)){audible=true;break;}
      packet=packets.poll(500,TimeUnit.MILLISECONDS);
     }while(System.nanoTime()<until);
     check(audible,"audible actual "+v+" first "+(System.nanoTime()-start)/1e9+" s");
    }else if(opus){
     decoder.reset();short[] decoded=decoder.decode(packet.getData());
     check(packet.isStereo()==stereo&&packet.getData().length<960*2*(stereo?2:1)&&decoded.length==960*(stereo?2:1),"real Opus packet/decode "+v);
    }else check(Arrays.stream(toInts(AudioUtil.bytesToShorts(packet.getData()))).allMatch(x->x==1234),"only generated PCM "+v);
    PlayerAudioEndPacket end=ends.poll(real?30:3,TimeUnit.SECONDS);check(end!=null&&end.getActivationId().equals(proximity.getId()),"actual PV stream ended "+v);
    check(packets.stream().allMatch(p->p.getActivationId().equals(proximity.getId())),"no group leak "+v);
   }
   s.plasmoActivation="groups";sc.clear();packets.clear();ends.clear();
   check(sc.submit("private group",false),"group speech accepted");
   PlayerAudioPacket packet=packets.poll(real?45:3,TimeUnit.SECONDS);
   check(packet!=null&&packet.getActivationId().equals(group.getId()),"real packet only for selected group");
   PlayerAudioEndPacket end=ends.poll(real?30:3,TimeUnit.SECONDS);
   check(end!=null&&end.getActivationId().equals(group.getId()),"group stream ends");
   check(packets.stream().allMatch(p->p.getActivationId().equals(group.getId())),"closed group never sends proximity");
   packets.clear();local.setMuted(true);check(!sc.submit("server muted",false),"server mute blocks synthesized speech");Thread.sleep(150);check(packets.isEmpty(),"no packet during server mute");
   local.setMuted(false);cfgVoice.getDisabled().set(true);check(!sc.submit("disabled",false),"voice disable blocks speech");Thread.sleep(150);check(packets.isEmpty(),"no packet while disabled");
   cfgVoice.getDisabled().set(false);cfgVoice.getMicrophoneDisabled().set(true);check(!sc.submit("microphone muted",false),"client mute is honored");Thread.sleep(150);check(packets.isEmpty(),"no packets when client microphone muted");
   cfgVoice.getMicrophoneDisabled().set(false);cfgVoice.getDisableInputDevice().set(false);check(!sc.submit("hardware input enabled",false),"hardware input must be disabled");Thread.sleep(150);check(packets.isEmpty(),"no synthesized packets while hardware input is enabled");
   cfgVoice.getDisableInputDevice().set(true);s.plasmoActivation="missing";check(!sc.submit("missing target",false),"missing private target does not fall back");
   Thread.sleep(100);check(packets.isEmpty(),"no fallback packet");
   System.out.println("PV_CAPTURE_PASS "+n);
  }finally{nativeLoop.interrupt();nativeLoop.join(1500);sc.close();bridge.onAddonShutdown();if(decoder!=null)decoder.close();}
 }
 static int[] toInts(short[] s){int[] out=new int[s.length];for(int i=0;i<s.length;i++)out[i]=s[i];return out;}
}
