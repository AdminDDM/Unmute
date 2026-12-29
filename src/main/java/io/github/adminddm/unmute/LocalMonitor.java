package io.github.adminddm.unmute;

import javax.sound.sampled.*;
import java.nio.IntBuffer;
import java.util.ArrayDeque;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.LockSupport;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.ALC;
import org.lwjgl.openal.ALCCapabilities;
import static org.lwjgl.openal.AL10.*;
import static org.lwjgl.openal.ALC10.*;
import static org.lwjgl.openal.EXTThreadLocalContext.*;

/** Bounded local output. OpenAL uses a dedicated thread-local context; Java Sound is a fallback. */
final class LocalMonitor implements AutoCloseable {
 private static final short[] RESET=new short[0];
 private final ArrayBlockingQueue<short[]> frames=new ArrayBlockingQueue<>(25);
 private final AtomicLong epoch=new AtomicLong();
 private final Thread worker;
 private volatile boolean closed=false;
 private volatile long framesWritten;
 private volatile String backend="none";
 LocalMonitor(){worker=new Thread(this::run,"Unmute monitor");worker.setDaemon(true);worker.start();}
 void offer(short[] data){if(!closed)frames.offer(data);}
 void clear(){epoch.incrementAndGet();frames.clear();frames.offer(RESET);}
 private interface Sink extends AutoCloseable {void write(short[] frame)throws Exception;void reset();void close();}
 private Sink makeSink()throws Exception {try{Sink s=new OpenALSink();backend="OpenAL";return s;}catch(Exception|LinkageError unavailable){Sink s=new JavaSink();backend="JavaSound";return s;}}
 private void run(){Sink sink=null;try{while(!closed){try{short[] frame=frames.take();if(frame==RESET){if(sink!=null)sink.reset();continue;}long current=epoch.get();if(sink==null)sink=makeSink();if(current!=epoch.get())continue;sink.write(frame);framesWritten++;if(current!=epoch.get())sink.reset();}catch(InterruptedException e){if(closed)return;}catch(Exception e){frames.clear();if(sink!=null){sink.close();sink=null;}backend="none";}}}finally{if(sink!=null)sink.close();}}
 @Override public void close(){closed=true;clear();worker.interrupt();}
 /** Requires thread-local contexts, so the Minecraft and voice chat contexts are untouched. */
 private static final class OpenALSink implements Sink {
  private long device,context;private int source;private final int[] buffers=new int[4];private final ArrayDeque<Integer> free=new ArrayDeque<>();
  OpenALSink(){try{device=alcOpenDevice((CharSequence)null);if(device==0)throw new IllegalStateException("No OpenAL output");ALCCapabilities caps=ALC.createCapabilities(device);if(!caps.ALC_EXT_thread_local_context)throw new IllegalStateException("Thread-local OpenAL unavailable");context=alcCreateContext(device,(IntBuffer)null);if(context==0||!alcSetThreadContext(context))throw new IllegalStateException("Cannot open local OpenAL context");AL.createCapabilities(caps);source=alGenSources();for(int i=0;i<buffers.length;i++){buffers[i]=alGenBuffers();free.add(buffers[i]);}if(alGetError()!=AL_NO_ERROR)throw new IllegalStateException("Cannot create audio source");}catch(RuntimeException e){close();throw e;}}
  private void reclaim(){int n=alGetSourcei(source,AL_BUFFERS_PROCESSED);for(int i=0;i<n;i++)free.add(alSourceUnqueueBuffers(source));}
  public void write(short[] frame){reclaim();long deadline=System.nanoTime()+100_000_000L;while(free.isEmpty()&&System.nanoTime()<deadline){LockSupport.parkNanos(2_000_000L);reclaim();}if(free.isEmpty())reset();int b=free.removeFirst();alBufferData(b,AL_FORMAT_MONO16,frame,48000);alSourceQueueBuffers(source,b);if(alGetSourcei(source,AL_SOURCE_STATE)!=AL_PLAYING)alSourcePlay(source);if(alGetError()!=AL_NO_ERROR)throw new IllegalStateException("OpenAL playback failed");}
  public void reset(){if(source==0)return;alSourceStop(source);int n=alGetSourcei(source,AL_BUFFERS_QUEUED);for(int i=0;i<n;i++)alSourceUnqueueBuffers(source);free.clear();for(int b:buffers)if(b!=0)free.add(b);alGetError();}
  public void close(){try{if(source!=0){reset();alDeleteSources(source);for(int b:buffers)if(b!=0)alDeleteBuffers(b);source=0;}}finally{if(context!=0){alcSetThreadContext(0);AL.setCurrentThread(null);alcDestroyContext(context);context=0;}if(device!=0){alcCloseDevice(device);device=0;}}}
 }
 private static final class JavaSink implements Sink {
  private final SourceDataLine line;
  JavaSink()throws LineUnavailableException{AudioFormat f=new AudioFormat(48000,16,1,true,false);line=AudioSystem.getSourceDataLine(f);line.open(f,3840);line.start();}
  public void write(short[] frame){byte[] b=new byte[frame.length*2];for(int i=0;i<frame.length;i++){b[2*i]=(byte)frame[i];b[2*i+1]=(byte)(frame[i]>>>8);}line.write(b,0,b.length);}
  public void reset(){line.flush();}public void close(){line.flush();line.close();}
 }
}
