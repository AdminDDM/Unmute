package io.github.adminddm.unmute;

import javax.sound.sampled.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/** A bounded asynchronous local audio output, never recording the microphone. */
final class LocalMonitor implements AutoCloseable {
 private final ArrayBlockingQueue<short[]> frames=new ArrayBlockingQueue<>(25);
 private volatile SourceDataLine line;
 private final AtomicLong epoch=new AtomicLong();
 private final Thread worker;
 private volatile boolean closed=false;
 LocalMonitor(){worker=new Thread(this::run,"Unmute monitor");worker.setDaemon(true);worker.start();}
 void offer(short[] data){if(!closed)frames.offer(data);}
 void clear(){epoch.incrementAndGet();frames.clear();SourceDataLine l=line;if(l!=null)l.flush();}
 private void run(){while(!closed){try{short[] frame=frames.take();long current=epoch.get();if(line==null){AudioFormat f=new AudioFormat(48000,16,1,true,false);SourceDataLine l=AudioSystem.getSourceDataLine(f);l.open(f,3840);l.start();line=l;}if(current!=epoch.get())continue;byte[] b=new byte[frame.length*2];for(int i=0;i<frame.length;i++){b[2*i]=(byte)frame[i];b[2*i+1]=(byte)(frame[i]>>>8);}line.write(b,0,b.length);}catch(InterruptedException e){if(closed)return;}catch(Exception e){frames.clear();if(line!=null){line.close();line=null;}try{Thread.sleep(150);}catch(InterruptedException ignored){}}}}
 public void close(){closed=true;clear();worker.interrupt();if(line!=null)line.close();}
}
