package io.github.adminddm.unmute;
import su.plo.voice.api.client.audio.device.*;
import su.plo.voice.api.client.audio.filter.AudioFilter;
import javax.sound.sampled.AudioFormat;
import java.util.*;
import java.util.function.Predicate;
import java.util.concurrent.locks.LockSupport;

/** A paced silent clock only when Plasmo lacks an actual input device. Never
 * opens a microphone and never modifies the player's configured device. */
final class PvSilentInput implements InputDevice{
 private final AudioFormat format;private volatile boolean open=true,started=false;
 private long next;
 PvSilentInput(AudioFormat f){format=f;}
 public String getName(){return "Unmute virtual silence";}
 public AudioFormat getFormat(){return format;}
 public int getFrameSize(){return Math.round(format.getSampleRate()/50f);}
 public boolean isOpen(){return open;}
 public boolean isStarted(){return started&&open;}
 public void start(){if(open&&!started){started=true;next=System.nanoTime();}}
 public void stop(){started=false;}
 public void close(){started=false;open=false;}
 public void reload(){open=true;started=false;}
 public int available(){return isStarted()?getFrameSize():0;}
 public short[] read(int frameSize){
  if(!isStarted()||Thread.currentThread().isInterrupted())return null;
  long now=System.nanoTime();
  if(next>now)LockSupport.parkNanos(next-now);
  next=Math.max(next+20_000_000L,System.nanoTime());
  return Thread.currentThread().isInterrupted()?null:new short[Math.max(0,frameSize)*format.getChannels()];
 }
 public void addFilter(AudioFilter filter,AudioFilter.Priority priority){}
 public void removeFilter(AudioFilter filter){}
 public Collection<AudioFilter> getFilters(){return List.of();}
 public short[] processFilters(short[] samples,Predicate<AudioFilter> exclude){
  if(format.getChannels()!=2||exclude!=null)return samples;
  short[] mono=new short[samples.length/2];for(int i=0;i<mono.length;i++)mono[i]=(short)(((int)samples[i*2]+samples[i*2+1])/2);return mono;
 }
}
