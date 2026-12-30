package io.github.adminddm.unmute;

import com.google.gson.Gson;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** A warm, persistent child JVM. All chat text and synthesized samples travel
 * through standard input/output pipes; no server, network or disk audio. */
final class ChatterboxProcessEngine implements SpeechEngine {
 private static final int MAX_PCM=48_000*30;
 private static final int TIMEOUT_SECONDS=45;
 private final Process process;
 private final DataInputStream in;
 private final DataOutputStream out;
 private final ExecutorService io=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"Unmute Chatterbox IPC");t.setDaemon(true);return t;});
 private final StringBuilder diagnostics=new StringBuilder();
 private volatile boolean closed;
 ChatterboxProcessEngine(EnglishModelPack pack)throws Exception{
  Path executable=Path.of(System.getProperty("java.home"),"bin",CustomRuntime.windows()?"java.exe":"java").toAbsolutePath();
  if(!Files.isRegularFile(executable))throw new IOException("Java executable for local speech worker is missing");
  Set<String> classpath=new LinkedHashSet<>();
  classpath.add(location(ChatterboxWorker.class).toString());classpath.add(location(Gson.class).toString());classpath.add(pack.runtime().toAbsolutePath().toString());
  // Development builds may have class files and assets in different directories.
  URL resource=ChatterboxWorker.class.getResource("/assets/unmute/conditioning/p229.bin");
  if(resource!=null&&resource.getProtocol().equals("file")){
   Path root=Path.of(resource.toURI());for(int i=0;i<4;i++)root=root.getParent();classpath.add(root.toString());
  }
  List<String> args=new ArrayList<>(List.of(executable.toString(),"-Xms24m","-Xmx512m","--enable-native-access=ALL-UNNAMED","-cp",String.join(File.pathSeparator,classpath),ChatterboxWorker.class.getName(),pack.directory().toAbsolutePath().toString(),pack.model().conditioning()));
  // No shell, no user-controlled executable or CLI flags, no chat text in argv.
  ProcessBuilder builder=new ProcessBuilder(args).directory(pack.directory().toAbsolutePath().toFile());
  process=builder.start();in=new DataInputStream(new BufferedInputStream(process.getInputStream()));out=new DataOutputStream(new BufferedOutputStream(process.getOutputStream()));
  Thread stderr=new Thread(()->{
   try(InputStream stream=process.getErrorStream()){byte[] bytes=new byte[1024];for(int n;(n=stream.read(bytes))>=0;){synchronized(diagnostics){diagnostics.append(new String(bytes,0,n,StandardCharsets.UTF_8));if(diagnostics.length()>4096)diagnostics.delete(0,diagnostics.length()-4096);}}}
   catch(IOException ignored){}
  },"Unmute Chatterbox diagnostics");stderr.setDaemon(true);stderr.start();
  try{exchange(()->{if(in.readInt()!=ChatterboxWorker.MAGIC)throw new IOException("Invalid speech worker handshake");return reply();});}
  catch(Exception e){close();throw e;}
 }
 private static Path location(Class<?> type)throws Exception{
  if(type.getProtectionDomain().getCodeSource()==null)throw new IOException("Cannot locate worker dependency "+type.getName());
  return Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI()).toAbsolutePath();
 }
 private short[] reply()throws IOException{
  int status=in.readUnsignedByte();
  if(status==1)throw new IOException("Local Chatterbox worker: "+in.readUTF());
  if(status!=0)throw new IOException("Invalid response from local speech worker");
  int count=in.readInt();if(count<0||count>MAX_PCM)throw new IOException("Invalid speech worker audio size");
  short[] audio=new short[count];for(int i=0;i<count;i++)audio[i]=in.readShort();return audio;
 }
 private <T> T exchange(Callable<T> action)throws Exception{
  if(closed||!process.isAlive())throw new IOException("Local speech worker is not running");
  Future<T> work=io.submit(action);
  try{return work.get(TIMEOUT_SECONDS,TimeUnit.SECONDS);}
  catch(InterruptedException e){work.cancel(true);close();Thread.currentThread().interrupt();throw e;}
  catch(TimeoutException e){work.cancel(true);close();throw new IOException("Local speech worker timed out",e);}
  catch(ExecutionException e){String detail; synchronized(diagnostics){detail=diagnostics.toString().strip();}close();
   throw new IOException("Local speech worker failed"+(detail.isEmpty()?"":": "+detail),e.getCause());}
 }
 @Override public synchronized void warmup()throws Exception{
  exchange(()->{out.writeByte(ChatterboxWorker.WARM);out.flush();return reply();});
 }
 @Override public synchronized short[] synthesize(String text,Settings.Voice voice)throws Exception{
  if(text.codePointCount(0,text.length())>256)text=text.substring(0,text.offsetByCodePoints(0,256));
  String raw=text;
  return exchange(()->{out.writeByte(ChatterboxWorker.SYNTH);out.writeUTF(raw);out.writeFloat(voice.speed());out.writeFloat(voice.volume());out.writeFloat(voice.variation());out.writeFloat(voice.pitch());out.writeBoolean(voice.normalize());out.flush();return reply();});
 }
 @Override public void close(){
  if(closed)return;closed=true;
  process.destroy();
  try{if(!process.waitFor(500,TimeUnit.MILLISECONDS))process.destroyForcibly();}catch(InterruptedException e){process.destroyForcibly();Thread.currentThread().interrupt();}
  io.shutdownNow();try{in.close();}catch(IOException ignored){}try{out.close();}catch(IOException ignored){}
 }
}
