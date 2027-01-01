package io.github.adminddm.unmute;
import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.nio.file.Files;
import java.util.function.Function;

/** Only apply the no-device fallback to the exact microphone factory shape.
 * The upstream capture, mute, group routing and moderation remain unchanged. */
public final class SvcCompatibility {
 private static final String THREAD="de/maxhenkel/voicechat/voice/client/MicThread";
 private static final String MIC="de/maxhenkel/voicechat/voice/client/microphone/Microphone";
 private static final String MANAGER="de/maxhenkel/voicechat/voice/client/microphone/MicrophoneManager";
 private static final String EXCEPTION="de/maxhenkel/voicechat/voice/client/MicrophoneException";
 private static volatile Boolean cached;
 public static boolean supported(){
  if(cached!=null)return cached;
  try{
   var mod=FabricLoader.getInstance().getModContainer("voicechat");
   cached=mod.isPresent()&&check(name->{try{return Files.readAllBytes(mod.get().findPath(name+".class").orElseThrow());}catch(Exception e){return null;}});
  }catch(RuntimeException|LinkageError failure){cached=false;}
  return cached;
 }
 static boolean check(Function<String,byte[]> classes){
  try{
   ClassNode thread=read(classes.apply(THREAD)), mic=read(classes.apply(MIC)), manager=read(classes.apply(MANAGER));
   String desc="()L"+MIC+";";
   MethodNode get=method(thread,"getMic",desc),create=method(manager,"createMicrophone",desc);
   if(get==null||create==null||(create.access&Opcodes.ACC_STATIC)==0||(mic.access&Opcodes.ACC_INTERFACE)==0)return false;
   int count=0;boolean caught=false;
   for(var ins:get.instructions)if(ins instanceof MethodInsnNode m&&m.getOpcode()==Opcodes.INVOKESTATIC&&m.owner.equals(MANAGER)&&m.name.equals("createMicrophone")&&m.desc.equals(desc)){
    count++;int index=get.instructions.indexOf(ins);
    caught=get.tryCatchBlocks.stream().anyMatch(t->EXCEPTION.equals(t.type)&&get.instructions.indexOf(t.start)<=index&&index<get.instructions.indexOf(t.end));
   }
   if(count!=1||!caught)return false;
   for(String n:new String[]{"open","start","stop","close"})if(method(mic,n,"()V")==null)return false;
   for(String n:new String[]{"isOpen","isStarted"})if(method(mic,n,"()Z")==null)return false;
   return method(mic,"available","()I")!=null&&method(mic,"read","()[S")!=null;
  }catch(RuntimeException e){return false;}
 }
 private static ClassNode read(byte[] b){if(b==null)throw new IllegalArgumentException();ClassNode node=new ClassNode();new ClassReader(b).accept(node,0);return node;}
 private static MethodNode method(ClassNode n,String name,String desc){return n.methods.stream().filter(m->name.equals(m.name)&&desc.equals(m.desc)).findFirst().orElse(null);}
}
