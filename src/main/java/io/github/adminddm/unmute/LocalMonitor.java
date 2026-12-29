package io.github.adminddm.unmute;

import javax.sound.sampled.*;
import java.nio.IntBuffer;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;
import static org.lwjgl.openal.AL11.AL_SAMPLE_OFFSET;
import java.util.concurrent.locks.LockSupport;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.ALC;
import org.lwjgl.openal.ALCCapabilities;
import static org.lwjgl.openal.AL10.*;
import static org.lwjgl.openal.ALC10.*;
import static org.lwjgl.openal.EXTThreadLocalContext.*;

/** Plays complete synthesized phrases. Local audio never depends on 20 ms network scheduling. */
final class LocalMonitor implements AutoCloseable {
 private record Job(short[] pcm,long epoch,CompletableFuture<Boolean> done,BooleanSupplier record){}
 private final ArrayBlockingQueue<Job> pending=new ArrayBlockingQueue<>(3);
 private final AtomicLong epoch=new AtomicLong();
 private final Thread worker;
 private volatile boolean closed=false;
 private volatile long framesWritten;
 private volatile String backend="none";
 LocalMonitor(){worker=new Thread(this::run,"Unmute monitor");worker.setDaemon(true);worker.start();}
 synchronized CompletableFuture<Boolean> play(short[] pcm){return play(pcm,()->false);}
 synchronized CompletableFuture<Boolean> play(short[] pcm,BooleanSupplier record){
  CompletableFuture<Boolean> done=new CompletableFuture<>();
  if(closed||pcm.length==0){done.complete(false);return done;}
  Job job=new Job(pcm,epoch.get(),done,record);
  while(!pending.offer(job)){Job drop=pending.poll();if(drop!=null)drop.done.complete(false);}
  return done;
 }
 synchronized void clear(){epoch.incrementAndGet();Job job;while((job=pending.poll())!=null)job.done.complete(false);}
 private interface Sink extends AutoCloseable {
  boolean play(short[] pcm,BooleanSupplier live,AtomicLong samples,VideoClipsCapture.Played capture)throws Exception;
  void reset();
  void close();
 }
 private Sink makeSink()throws Exception {try{Sink s=new OpenALSink();backend="OpenAL";return s;}catch(Exception|LinkageError unavailable){Sink s=new JavaSink();backend="JavaSound";return s;}}
 private void run(){
  Sink sink=null;
  try{
   while(!closed){
    Job job;
    try{job=pending.take();}catch(InterruptedException e){if(closed)return;else continue;}
    if(job.epoch!=epoch.get()){job.done.complete(false);continue;}
    AtomicLong samples=new AtomicLong();
    try{
     if(sink==null)sink=makeSink();
     boolean result=sink.play(job.pcm,()->!closed&&job.epoch==epoch.get(),samples,new VideoClipsCapture.Played(job.pcm,job.record));
     framesWritten+=(samples.get()+959)/960;
     job.done.complete(result);
    }catch(Exception|LinkageError e){
     framesWritten+=(samples.get()+959)/960;job.done.complete(false);
     UnmuteClient.LOG.warn("Unmute local audio failed",e);
     if(sink!=null){try{sink.close();}catch(Exception ignored){}sink=null;}
     backend="none";
    }
   }
  }finally{if(sink!=null)sink.close();}
 }
 @Override public synchronized void close(){closed=true;clear();worker.interrupt();}
 /** Single static buffer: no network jitter, starvation, per-frame resets or AL source restarts. */
 private static final class OpenALSink implements Sink {
  private long device,context;private int source,buffer;
  OpenALSink(){try{device=alcOpenDevice((CharSequence)null);if(device==0)throw new IllegalStateException("No OpenAL output");ALCCapabilities caps=ALC.createCapabilities(device);if(!caps.ALC_EXT_thread_local_context)throw new IllegalStateException("Thread-local OpenAL unavailable");context=alcCreateContext(device,(IntBuffer)null);if(context==0||!alcSetThreadContext(context))throw new IllegalStateException("Cannot open local OpenAL context");AL.createCapabilities(caps);source=alGenSources();buffer=alGenBuffers();if(alGetError()!=AL_NO_ERROR)throw new IllegalStateException("Cannot create audio source");}catch(RuntimeException e){close();throw e;}}
  public boolean play(short[] pcm,BooleanSupplier live,AtomicLong samples,VideoClipsCapture.Played capture){
   if(!live.getAsBoolean())return false;
   reset();
   alBufferData(buffer,AL_FORMAT_MONO16,pcm,48000);
   alSourcei(source,AL_BUFFER,buffer);
   alSourcePlay(source);
   if(alGetError()!=AL_NO_ERROR)throw new IllegalStateException("OpenAL playback failed");
   long deadline=System.nanoTime()+((pcm.length*1_000_000_000L)/48000)+5_000_000_000L;
   boolean completed=false;
   while(live.getAsBoolean()&&System.nanoTime()<deadline){
    int state=alGetSourcei(source,AL_SOURCE_STATE);
    if(state==AL_STOPPED){samples.set(pcm.length);capture.advance(pcm.length,true);completed=true;break;}
    if(state!=AL_PLAYING)break;
    int played=alGetSourcei(source,AL_SAMPLE_OFFSET);if(played>=samples.get()){samples.set(played);capture.advance(played,false);}
    LockSupport.parkNanos(5_000_000L);
   }
   reset();return completed&&live.getAsBoolean();
  }
  public void reset(){if(source==0)return;alSourceStop(source);alSourcei(source,AL_BUFFER,0);alGetError();}
  public void close(){try{if(source!=0){reset();alDeleteSources(source);source=0;}if(buffer!=0){alDeleteBuffers(buffer);buffer=0;}}finally{if(context!=0){alcSetThreadContext(0);AL.setCurrentThread(null);alcDestroyContext(context);context=0;}if(device!=0){alcCloseDevice(device);device=0;}}}
 }
 private static final class JavaSink implements Sink {
  private final SourceDataLine line;
  JavaSink()throws LineUnavailableException{AudioFormat f=new AudioFormat(48000,16,1,true,false);line=AudioSystem.getSourceDataLine(f);line.open(f,19200);}
  public boolean play(short[] pcm,BooleanSupplier live,AtomicLong samples,VideoClipsCapture.Played capture){
   reset();byte[] b=new byte[pcm.length*2];for(int i=0;i<pcm.length;i++){b[2*i]=(byte)pcm[i];b[2*i+1]=(byte)(pcm[i]>>>8);}
   long base=line.getLongFramePosition();int offset=0;
   // Prefill at least a few frames before starting the device; write only to available space.
   int first=Math.min(b.length,Math.min(9600,line.available())&~1);
   if(first>0&&live.getAsBoolean())offset=line.write(b,0,first);
   line.start();
   long deadline=System.nanoTime()+pcm.length*1_000_000_000L/48000+5_000_000_000L;
   while(live.getAsBoolean()&&System.nanoTime()<deadline){
    long played=Math.min(pcm.length,line.getLongFramePosition()-base);samples.set(Math.max(0,played));capture.advance((int)Math.max(0,played),played>=pcm.length);
    if(offset==b.length&&played>=pcm.length){reset();return true;}
    int n=Math.min(b.length-offset,Math.min(7680,line.available())&~1);
    if(n>0)offset+=line.write(b,offset,n);
    else LockSupport.parkNanos(5_000_000L);
   }
   reset();return false;
  }
  public void reset(){line.stop();line.flush();}
  public void close(){reset();line.close();}
 }
}
