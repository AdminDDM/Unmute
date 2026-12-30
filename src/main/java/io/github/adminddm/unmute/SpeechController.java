package io.github.adminddm.unmute;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import java.util.concurrent.locks.LockSupport;

final class SpeechController implements AutoCloseable {
 interface Route {boolean connected();boolean muted();boolean disabled();default boolean recordingAllowed(){return !connected();}}
 private static final Route NONE=new Route(){public boolean connected(){return false;}public boolean muted(){return true;}public boolean disabled(){return false;}};
 private final VoiceQueue queue=new VoiceQueue();
 private final ExecutorService work=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"Unmute synthesis");t.setDaemon(true);t.setPriority(Thread.NORM_PRIORITY-1);return t;});
 private final AtomicBoolean scheduled=new AtomicBoolean(),preloading=new AtomicBoolean();
 private volatile boolean worldActive;
 private volatile Route route=NONE;
 private volatile boolean previewPlaying=false;
 private final java.util.function.Function<VoiceModel,ModelPack> packs; private final VoicePacks registry; private final Supplier<Settings> settings;
 private volatile LocalMonitor monitor;
 private volatile SpeechEngine engine;private volatile VoiceModel activeEngine,warmedEngine,loadingEngine;
 SpeechController(VoicePacks packs,Supplier<Settings> settings){this.registry=packs;this.packs=packs::get;this.settings=settings;}
 SpeechController(ModelPack pack,Supplier<Settings> settings){this.registry=null;this.packs=ignored->pack;this.settings=settings;}
 private void releaseEngine(){if(engine!=null){try{engine.close();}catch(Exception|LinkageError e){UnmuteClient.LOG.warn("Error releasing voice model",e);}finally{engine=null;activeEngine=null;warmedEngine=null;}}}
 /** Read by the HUD; a stale loading model must never appear after switching or leaving a world. */
 VoiceModel loadingModel(){VoiceModel model=loadingEngine;return worldActive&&model!=null&&model==settings.get().model()?model:null;}
 private void initializeEngine(ModelPack pack,boolean warm)throws Exception{
  if(engine!=null&&!warm)return;
  loadingEngine=pack.model();
  try{
   if(engine==null){engine=EngineLoader.open(pack);activeEngine=pack.model();}
   if(warm){engine.warmup();warmedEngine=pack.model();}
  }finally{loadingEngine=null;}
 }
 void selectModel(){clear();try{work.execute(()->{if(activeEngine!=settings.get().model())releaseEngine();});}catch(RejectedExecutionException ignored){}prewarm();}

 void worldActive(boolean active){worldActive=active;if(active)prewarm();else{clear();if(settings.get().preload)try{work.execute(()->{if(!worldActive)releaseEngine();});}catch(RejectedExecutionException ignored){}}}
 private boolean canPreload(VoiceModel model){Settings s=settings.get();return worldActive&&s.enabled&&s.preload&&!model.custom()&&model==s.model()&&packs.apply(model).ready();}
 void prewarm(){
  VoiceModel model=settings.get().model();if(!canPreload(model)||warmedEngine==model||!preloading.compareAndSet(false,true))return;
  try{work.execute(()->{
   try{if(!canPreload(model)||warmedEngine==model)return;
    if(activeEngine!=model)releaseEngine();
    initializeEngine(packs.apply(model),true);
    if(!canPreload(model)&&!queue.hasPending())releaseEngine();
   }catch(Exception|LinkageError e){if(canPreload(model))UnmuteClient.LOG.warn("Could not preload voice model",e);releaseEngine();}
   finally{preloading.set(false);if(settings.get().model()!=model)prewarm();}
  });}catch(RejectedExecutionException ignored){preloading.set(false);}
 }

 CompletableFuture<Boolean> removePack(VoiceModel model){
  ModelPack pack=packs.apply(model);CompletableFuture<Boolean> result=new CompletableFuture<>();
  if(registry==null||!registry.contains(model)||!pack.beginRemove()){result.complete(false);return result;}
  // Mark the pack unavailable before clearing queues, so no new synthesis can start from it.
  if(settings.get().model()==model||activeEngine==model)clear();
  
  try{work.execute(()->{
    Throwable failure=null;
    try{if(activeEngine==model)releaseEngine();registry.remove(model);}
    catch(Exception|LinkageError e){failure=e;}
    finally{pack.endRemove();}
    if(failure==null)result.complete(true);else result.completeExceptionally(failure);
  });}catch(RejectedExecutionException e){pack.endRemove();result.completeExceptionally(e);}
  return result;
 }
 void setRoute(Route r){route=r;clear();}
 boolean eligible(){Settings s=settings.get();Route r=route;return s.enabled&&(!r.connected()?s.monitor:!r.disabled()&&r.muted());}
 void submit(String raw,boolean preview){Settings s=settings.get();VoiceModel model=s.model();ModelPack pack=packs.apply(model);if(raw.isBlank()||pack.model()!=model||!pack.ready()||(!preview&&!eligible()))return;if(raw.codePointCount(0,raw.length())>256)raw=raw.substring(0,raw.offsetByCodePoints(0,256));queue.add(raw,s.voice(),model,s.queueLimit,preview);schedule();}
 void schedule(){if(scheduled.compareAndSet(false,true))try{work.execute(this::drain);}catch(RejectedExecutionException closed){scheduled.set(false);}}
 private void drain(){try{VoiceQueue.Job j;while((j=queue.next())!=null){if(!queue.valid(j)||j.model()!=settings.get().model()||(!j.preview()&&!eligible()))continue;
   ModelPack pack=packs.apply(j.model());if(pack.model()!=j.model()||!pack.ready())continue;
   if(activeEngine!=j.model())releaseEngine();
   initializeEngine(pack,false);
   short[] pcm=engine.synthesize(j.text(),j.voice());warmedEngine=j.model();if(pcm.length==0||!queue.valid(j)||(!j.preview()&&!eligible()))continue;
   previewPlaying=j.preview();if(!queue.play(j,pcm)){previewPlaying=false;continue;}boolean network=route.connected()&&!j.preview();
   if(network){long deadline=System.nanoTime()+((pcm.length/48000L)+5)*1_000_000_000L;while(queue.playing()&&queue.valid(j)&&eligible()&&System.nanoTime()<deadline)LockSupport.parkNanos(20_000_000L);if(!eligible()||queue.playing())clear();}
   else{CompletableFuture<Boolean> playback=local().play(pcm,()->route.recordingAllowed());
    while(!playback.isDone()&&queue.valid(j)&&(j.preview()||eligible())&&!Thread.currentThread().isInterrupted())LockSupport.parkNanos(10_000_000L);
    if(!queue.valid(j)||(!j.preview()&&!eligible()))local().clear();
    queue.finish(j);
   }
   previewPlaying=false;
  }}catch(Exception|LinkageError e){boolean changed=activeEngine!=null&&activeEngine!=settings.get().model();if(!changed)UnmuteClient.LOG.warn("Unmute failed to synthesize speech",e);releaseEngine();if(!changed)clear();}finally{previewPlaying=false;scheduled.set(false);if(queue.hasPending())schedule();}}
 synchronized short[] networkFrame(){if(previewPlaying||!eligible()||!route.connected())return null;VoiceQueue.Packet packet=queue.packet();if(packet==null)return null;if(packet.startPcm()!=null&&settings.get().monitor)local().play(packet.startPcm());return packet.frame();}
 synchronized LocalMonitor local(){if(monitor==null)monitor=new LocalMonitor();return monitor;}
 synchronized void clear(){queue.clear();LocalMonitor m=monitor;if(m!=null)m.clear();}
 public void close(){clear();try{work.execute(this::releaseEngine);}catch(RejectedExecutionException ignored){}work.shutdown();LocalMonitor m=monitor;if(m!=null)m.close();}
}
