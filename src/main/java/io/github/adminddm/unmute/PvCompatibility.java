package io.github.adminddm.unmute;
import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.nio.file.*;
import java.io.*;
import java.util.*;
import java.util.function.Function;

/** Capability check, not a fragile version allowlist. If a future Plasmo
 * version changes any safety-critical hook, skip the entire bridge. */
public final class PvCompatibility{
 public static final String CAPTURE="su/plo/voice/client/audio/capture/VoiceAudioCapture";
 public static final String ACTIVATION="su/plo/voice/client/audio/capture/VoiceClientActivation";
 public static final String ENCODED=CAPTURE+"$EncodedCapture";
 private static final String DEVICE="su/plo/voice/api/client/audio/device/InputDevice";
 private static final String VOICE_CONFIG="su/plo/voice/client/config/VoiceClientConfig$Voice";
 private static final String ENTRY="su/plo/config/entry/BooleanConfigEntry";
 private static volatile Boolean cached;
 public static boolean supported(){
  Boolean ready=cached;if(ready!=null)return ready;
  try{
   var mod=FabricLoader.getInstance().getModContainer("plasmovoice");
   cached=mod.isPresent()&&check(name->{try{return Files.readAllBytes(mod.get().findPath(name+".class").orElseThrow());}catch(Exception e){return null;}});
  }catch(RuntimeException|LinkageError failure){cached=false;}
  return cached;
 }
 static boolean check(Function<String,byte[]> classes){
  try{
   ClassNode capture=read(classes.apply(CAPTURE)),activation=read(classes.apply(ACTIVATION)),encoded=read(classes.apply(ENCODED));
   MethodNode run=method(capture,"run","()V");
   if(run==null||method(capture,"getDevice","()Ljava/util/Optional;")==null)return false;
   int get=0,read=0,mute=0,disable=0,valueAfterMute=0,serverMute=0;boolean inMute=false;
   for(var ins:run.instructions)if(ins instanceof MethodInsnNode m){
    if(m.owner.equals(CAPTURE)&&m.name.equals("getDevice")&&m.desc.equals("()Ljava/util/Optional;"))get++;
    if(m.owner.equals(DEVICE)&&m.name.equals("read")&&m.desc.equals("()[S"))read++;
    if(m.owner.equals(VOICE_CONFIG)&&m.name.equals("getMicrophoneDisabled")){mute++;inMute=true;}
    if(m.owner.equals(VOICE_CONFIG)&&m.name.equals("getDisabled")){disable++;inMute=false;}
    if(inMute&&m.owner.equals(ENTRY)&&m.name.equals("value")&&m.desc.equals("()Ljava/lang/Object;"))valueAfterMute++;
    if(m.owner.equals(CAPTURE)&&m.name.equals("isServerMuted")&&m.desc.equals("()Z"))serverMute++;
   }
   String result="Lsu/plo/voice/api/client/audio/capture/ClientActivation$Result;";
   return get==1&&read==1&&mute==1&&disable==1&&valueAfterMute==1&&serverMute==1
    &&method(activation,"process","([S"+result+")"+result)!=null
    &&activation.fields.stream().anyMatch(f->f.name.equals("active")&&f.desc.equals("Z"))
    &&activation.fields.stream().anyMatch(f->f.name.equals("lastActivation")&&f.desc.equals("J"))
    &&method(encoded,"getMono","()[S")!=null&&method(encoded,"getStereo","()[S")!=null;
  }catch(RuntimeException e){return false;}
 }
 private static ClassNode read(byte[] b){if(b==null)throw new IllegalArgumentException();ClassNode node=new ClassNode();new ClassReader(b).accept(node,0);return node;}
 private static MethodNode method(ClassNode n,String name,String desc){return n.methods.stream().filter(m->name.equals(m.name)&&desc.equals(m.desc)).findFirst().orElse(null);}
}
