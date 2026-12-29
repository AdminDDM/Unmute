package io.github.adminddm.unmute;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import java.util.concurrent.locks.LockSupport;

final class SpeechController implements AutoCloseable {
 interface Route {boolean connected();boolean muted();boolean disabled();}
 private static final Route NONE=new Route(){public boolean connected(){return false;}public boolean muted(){return true;}public boolean disabled(){return false;}};
 private final VoiceQueue queue=new VoiceQueue();
 private final ExecutorService work=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"Unmute synthesis");t.setDaemon(true);t.setPriority(Thread.NORM_PRIORITY-1);return t;});
 private final AtomicBoolean scheduled=new AtomicBoolean();
 private volatile Route route=NONE;
 private volatile boolean previewPlaying=false;
 private final ModelPack pack; private final Supplier<Settings> settings;
 private volatile LocalMonitor monitor;
 private DialogsEngine engine;
 SpeechController(ModelPack pack,Supplier<Settings> settings){this.pack=pack;this.settings=settings;}
 void setRoute(Route r){route=r;clear();}
 boolean eligible(){Settings s=settings.get();Route r=route;return s.enabled&&(!r.connected()?s.monitor:!r.disabled()&&r.muted());}
 void submit(String raw,boolean preview){Settings s=settings.get();if(raw.isBlank()||!pack.ready()||(!preview&&!eligible()))return;if(raw.codePointCount(0,raw.length())>256)raw=raw.substring(0,raw.offsetByCodePoints(0,256));queue.add(raw,s.voice(),s.queueLimit,preview);schedule();}
 void schedule(){if(scheduled.compareAndSet(false,true))work.execute(this::drain);}
 private void drain(){try{VoiceQueue.Job j;while((j=queue.next())!=null){if(!queue.valid(j)||(!j.preview()&&!eligible()))continue;
   if(engine==null)engine=new DialogsEngine(pack.directory());short[] pcm=engine.synthesize(j.text(),j.voice());if(pcm.length==0||!queue.valid(j)||(!j.preview()&&!eligible()))continue;
   previewPlaying=j.preview();if(!queue.play(j,pcm)){previewPlaying=false;continue;}boolean network=route.connected()&&!j.preview();
   if(network){long deadline=System.nanoTime()+((pcm.length/48000L)+5)*1_000_000_000L;while(queue.playing()&&queue.valid(j)&&eligible()&&System.nanoTime()<deadline)LockSupport.parkNanos(20_000_000L);if(!eligible()||queue.playing())clear();}
   else{long next=System.nanoTime();while(queue.valid(j)&&queue.playing()&&(j.preview()||eligible())){short[] frame=queue.frame();if(frame!=null)local().offer(frame);next+=20_000_000L;LockSupport.parkNanos(Math.max(0,next-System.nanoTime()));}}
   previewPlaying=false;
  }}catch(Exception e){UnmuteClient.LOG.warn("Unmute failed to synthesize speech",e);clear();}finally{previewPlaying=false;scheduled.set(false);if(queue.hasPending())schedule();}}
 short[] networkFrame(){if(previewPlaying||!eligible()||!route.connected())return null;short[] frame=queue.frame();if(frame!=null&&settings.get().monitor)local().offer(frame);return frame;}
 synchronized LocalMonitor local(){if(monitor==null)monitor=new LocalMonitor();return monitor;}
 void clear(){queue.clear();LocalMonitor m=monitor;if(m!=null)m.clear();}
 public void close(){clear();work.shutdownNow();LocalMonitor m=monitor;if(m!=null)m.close();}
}
