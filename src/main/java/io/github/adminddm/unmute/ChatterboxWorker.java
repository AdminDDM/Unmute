package io.github.adminddm.unmute;
import java.io.*;
import java.nio.file.Path;

/** Private binary pipe protocol. The dedicated JVM owns ONNX Runtime 1.27, so
 * Windows cannot resolve JNI against older ORT DLLs already loaded by Minecraft. */
public final class ChatterboxWorker {
 static final int MAGIC=0x43425731;
 static final int STOP=0,WARM=1,SYNTH=2;
 private static void success(DataOutputStream out,short[] pcm)throws IOException{
  out.writeByte(0);out.writeInt(pcm.length);for(short sample:pcm)out.writeShort(sample);out.flush();
 }
 private static void failure(DataOutputStream out,Throwable error)throws IOException{
  StringBuilder problem=new StringBuilder();for(Throwable e=error;e!=null&&problem.length()<1800;e=e.getCause()){
   if(!problem.isEmpty())problem.append(" | ");problem.append(e.getClass().getSimpleName()).append(": ").append(e.getMessage());
   if(e.getCause()==e)break;
  }
  out.writeByte(1);out.writeUTF(problem.substring(0,Math.min(problem.length(),2000)));out.flush();
 }
 public static void main(String[] args)throws Exception{
  // Preserve stdout solely for the protocol; route Java diagnostics to stderr.
  DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(FileDescriptor.out)));
  System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.err),true,java.nio.charset.StandardCharsets.UTF_8));
  DataInputStream in=new DataInputStream(new BufferedInputStream(System.in));
  out.writeInt(MAGIC);out.flush();
  try(ChatterboxEngine engine=new ChatterboxEngine(Path.of(args[0]),args[1])){
   success(out,new short[0]);
   for(;;){
    int op=in.read();if(op<0||op==STOP)return;
    try{
     if(op==WARM){engine.warmup();success(out,new short[0]);}
     else if(op==SYNTH){
      String text=in.readUTF();float speed=in.readFloat(),volume=in.readFloat(),variation=in.readFloat(),pitch=in.readFloat();boolean normalize=in.readBoolean();
      if(text.codePointCount(0,text.length())>256)throw new IOException("Text exceeds 256 characters");
      success(out,engine.synthesize(text,new Settings.Voice(0,0,speed,volume,variation,normalize,false,pitch)));
     }else throw new IOException("Unknown speech command");
    }catch(Exception|LinkageError error){failure(out,error);return;}
   }
  }catch(Exception|LinkageError error){failure(out,error);}
 }
}
