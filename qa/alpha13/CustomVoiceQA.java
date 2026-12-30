package io.github.adminddm.unmute;
import java.nio.file.*;
import java.util.*;
import java.io.*;
public final class CustomVoiceQA {
 static int tests;
 static void check(boolean b,String why){if(!b)throw new AssertionError(why);System.out.println("PASS "+(++tests)+" "+why);}
 static CustomVoice voice(String name,String language,CustomFormat f,int speaker){return new CustomVoice("custom-"+UUID.randomUUID().toString().replace("-",""),name,language,f,speaker);}
 static void assertPcm(short[] pcm,String label){int peak=0;long sum=0;for(short s:pcm){peak=Math.max(peak,Math.abs((int)s));sum+=(long)s*s;}check(pcm.length>22000&&peak>100&&sum>10000000,label+" PCM "+pcm.length+" peak "+peak);}
 static void checkFrame(short[] f){if(f.length!=960)throw new AssertionError("Incorrect frame length");}
 public static void main(String[] args)throws Exception{
   Path assets=Path.of(args[0]),root=Path.of(args[1]);Files.createDirectories(root.resolve("custom-runtime"));
   Files.copy(assets.resolve("piper_linux_x86_64.tar.gz"),root.resolve("custom-runtime/piper_linux_x86_64.tar.gz"),StandardCopyOption.REPLACE_EXISTING);
   Files.copy(assets.resolve("sherpa-old.tar.bz2"),root.resolve("custom-runtime/sherpa-onnx-v1.12.20-linux-x64-shared.tar.bz2"),StandardCopyOption.REPLACE_EXISTING);
   VoicePacks packs=new VoicePacks(root);
   check(packs.custom().isEmpty(),"empty catalog");
   check(!packs.runtime(CustomFormat.PIPER).ready()&&!packs.runtime(CustomFormat.KOKORO).ready(),"no runtimes loaded by default");
   var ru=voice("Irina","ru-RU",CustomFormat.PIPER,0);
   var en=voice("Lessac","en-US",CustomFormat.PIPER,0);
   var ko=voice("Kokoro","en-US",CustomFormat.KOKORO,0);
   var p1=packs.importVoice(ru,assets.resolve("ru_RU-irina-medium.onnx"),assets.resolve("ru_RU-irina-medium.onnx.json"),x->{});
   check(p1.ready(),"Piper Russian import and test");
   check(packs.runtime(CustomFormat.PIPER).ready()&&!packs.runtime(CustomFormat.KOKORO).ready(),"only requested engine installed");
   var p2=packs.importVoice(en,assets.resolve("en_US-lessac-medium.onnx"),assets.resolve("en_US-lessac-medium.onnx.json"),x->{});
   check(p2.ready(),"Piper English import and test");
   Path k=assets.resolve("kokoro-int8-en-v0_19");
   var p3=packs.importVoice(ko,k.resolve("model.int8.onnx"),k,x->{});
   check(p3.ready(),"Kokoro English import and test");
   check(packs.custom().size()==3,"all three voices");
   Settings s=new Settings();s.selectModel(p1.model());s.pitch=2.5f;s.volume=.42f;s.selectModel(p2.model());s.pitch=-1.5f;s.volume=.61f;s.selectModel(p1.model());
   check(s.pitch==2.5f&&s.volume==.42f,"independent profile");
   Path settings=root.resolve("config/settings.json");s.save(settings);s=Settings.load(settings);
   check(s.model()==p1.model()&&s.pitch==2.5f,"active custom profile survives restart");
   s.selectModel(p2.model());check(s.pitch==-1.5f&&s.volume==.61f,"other custom profile survives restart");
   s.selectModel(VoiceModel.DIALOGS);check(s.speed==.8f&&s.pitch==2f,"built-in profile unchanged");
   var packs2=new VoicePacks(root);check(packs2.custom().size()==3&&packs2.contains(p3.model()),"catalog persists");
   var v=new Settings.Voice(0,0,1,.8f,.5f,true,false,0);
   try(var e=EngineLoader.open(packs2.get(p1.model()))){assertPcm(e.synthesize("Привет, как твои дела?",v),"Piper Russian");}
   try(var e=EngineLoader.open(packs2.get(p2.model()))){assertPcm(e.synthesize("Hello, welcome to the game.",v),"Piper English");}
   try(var e=EngineLoader.open(packs2.get(p3.model()))){assertPcm(e.synthesize("Hello, welcome to Minecraft.",v),"Kokoro English");}
   Settings routeSettings=new Settings();routeSettings.monitor=false;routeSettings.selectModel(p3.model());
   try(var controller=new SpeechController(packs2,()->routeSettings)){
     controller.setRoute(new SpeechController.Route(){public boolean connected(){return true;}public boolean muted(){return true;}public boolean disabled(){return false;}});
     controller.submit("Testing the outgoing voice channel.",false);
     long until=System.nanoTime()+30_000_000_000L;int frames=0,audible=0;
     while(System.nanoTime()<until&&audible==0){short[] frame=controller.networkFrame();if(frame!=null){frames++;checkFrame(frame);for(short sample:frame)if(Math.abs((int)sample)>100){audible++;break;}}else Thread.sleep(25);}
     check(frames>0&&audible>0,"actual SpeechController job emits normal 960-sample SVC frames");
     routeSettings.selectModel(p2.model());controller.selectModel();check(controller.networkFrame()==null,"switch invalidates old queued custom audio");
   }
   Path junk=assets.resolve("fake.onnx");Files.write(junk,new byte[2048]);
   try{packs.importVoice(voice("Malformed","en-US",CustomFormat.PIPER,0),junk,assets.resolve("en_US-lessac-medium.onnx.json"),x->{});throw new AssertionError("accepted malformed ONNX");}
   catch(IOException expected){check(packs.custom().size()==3,"bad ONNX rejected without crashing Java or adding voice");}
   Files.deleteIfExists(junk);
   var bad=voice("Broken","en-US",CustomFormat.PIPER,999);
   try{packs.importVoice(bad,assets.resolve("en_US-lessac-medium.onnx"),assets.resolve("en_US-lessac-medium.onnx.json"),x->{});throw new AssertionError("accepted wrong speaker");}catch(IOException expected){check(packs.custom().size()==3,"invalid speaker rejected without catalog pollution");}
   packs2.remove(p1.model());check(!Files.exists(p1.directory())&&packs2.runtime(CustomFormat.PIPER).ready(),"delete first voice retains shared runtime");
   packs2.remove(p2.model());check(!packs2.runtime(CustomFormat.PIPER).ready()&&packs2.runtime(CustomFormat.KOKORO).ready(),"delete last Piper keeps Kokoro");
   packs2.remove(p3.model());check(packs2.custom().isEmpty()&&!packs2.runtime(CustomFormat.KOKORO).ready(),"delete final voice and runtime");
   Files.createDirectories(packs2.get(VoiceModel.DIALOGS).directory());Files.writeString(packs2.get(VoiceModel.DIALOGS).directory().resolve("sentinel"),"keep");
   try{packs2.remove(p3.model());throw new AssertionError("removed nonexistent model");}catch(IOException expected){
     check(Files.isRegularFile(packs2.get(VoiceModel.DIALOGS).directory().resolve("sentinel")),"repeat custom deletion never touches built-in files");
   }
   Path traversal=root.resolve("traversal.zip");try(var zip=new java.util.zip.ZipOutputStream(Files.newOutputStream(traversal))){zip.putNextEntry(new java.util.zip.ZipEntry("../escape"));zip.write(42);zip.closeEntry();}
   Path unpack=root.resolve("extract");Files.createDirectories(unpack);
   try{CustomRuntime.unpack(traversal,unpack);throw new AssertionError("path traversal accepted");}catch(IOException expected){check(!Files.exists(root.resolve("escape")),"runtime extraction rejects traversal");}
   System.out.println("TOTAL "+tests);
 }
}
