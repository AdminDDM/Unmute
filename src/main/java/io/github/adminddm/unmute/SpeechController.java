package io.github.adminddm.unmute;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import java.util.concurrent.locks.LockSupport;

final class SpeechController implements AutoCloseable {
 interface Route {boolean connected();boolean muted();boolean disabled();default boolean recordingAllowed(){return !connected();}}
 private static final Route NONE=new Route(){public boolean connected(){return false;}public boolean muted(){return true;}public boolean disabled(){return false;}};
 private final VoiceQueue queue=new VoiceQueue();
 private final ExecutorService work=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"Unmute synthesis");t.setDaemon(true);t.setPriority(Thread.NORM_PRIORITY-1);return t;});
 private final AtomicBoolean scheduled=new AtomicBoolean(),preloading=new AtomicBoolean();
 private final AtomicReference<VoiceModel> pendingPreload=new AtomicReference<>();
 private volatile boolean worldActive;
 private volatile Route route=NONE;
 private volatile boolean previewPlaying=false;
 private final java.util.function.Function<VoiceModel,ModelPack> packs; private final VoicePacks registry; private final Supplier<Settings> settings;
 @FunctionalInterface interface EngineFactory { SpeechEngine open(ModelPack pack)throws Exception; }
 private final EngineFactory engineFactory;
 private volatile LocalMonitor monitor;
 private volatile SpeechEngine engine;private volatile VoiceModel activeEngine,warmedEngine,loadingEngine;
 SpeechController(VoicePacks packs,Supplier<Settings> settings){this.registry=packs;this.packs=packs::get;this.settings=settings;this.engineFactory=EngineLoader::open;}
 SpeechController(ModelPack pack,Supplier<Settings> settings){this(ignored->pack,settings,EngineLoader::open);}
 SpeechController(java.util.function.Function<VoiceModel,ModelPack> packs,Supplier<Settings> settings,EngineFactory factory){this.registry=null;this.packs=packs;this.settings=settings;this.engineFactory=factory;}
 private void releaseEngine(){if(engine!=null){try{engine.close();}catch(Exception|LinkageError e){UnmuteClient.LOG.warn("Error releasing voice model",e);}finally{engine=null;activeEngine=null;warmedEngine=null;}}}
 /** Read by the HUD; a stale loading model must never appear after switching or leaving a world. */
 VoiceModel loadingModel(){
  if(!worldActive)return null;
  Settings s=settings.get();VoiceModel selected=s.model();
  if(s.enabled&&s.preload&&pendingPreload.get()==selected)return selected;
  return loadingEngine==selected?selected:null;
 }
 private void initializeEngine(ModelPack pack,boolean warm)throws Exception{
  if(engine!=null&&!warm)return;
  loadingEngine=pack.model();
  try{
   if(engine==null){engine=engineFactory.open(pack);activeEngine=pack.model();}
   if(warm){engine.warmup();warmedEngine=pack.model();}
  }finally{loadingEngine=null;}
 }
 void selectModel(){clear();try{work.execute(()->{if(activeEngine!=settings.get().model())releaseEngine();});}catch(RejectedExecutionException ignored){}prewarm();}

 void worldActive(boolean active){worldActive=active;if(active)prewarm();else{pendingPreload.set(null);clear();if(settings.get().preload)try{work.execute(()->{if(!worldActive)releaseEngine();});}catch(RejectedExecutionException ignored){}}}
 private boolean canPreload(VoiceModel model){Settings s=settings.get();return worldActive&&s.enabled&&s.preload&&!model.custom()&&!model.piper()&&model==s.model()&&packs.apply(model).ready();}
 void prewarm(){
  VoiceModel selected=settings.get().model();
  if(!canPreload(selected)||warmedEngine==selected){pendingPreload.set(null);return;}
  // Publish the requested model immediately, including while an older load occupies
  // the single inference worker. Repeated selections replace, rather than queue, requests.
  pendingPreload.set(selected);
  if(!preloading.compareAndSet(false,true))return;
  try{work.execute(()->{
   VoiceModel target=pendingPreload.get();
   try{
    if(target==null||!canPreload(target)||warmedEngine==target)return;
    if(activeEngine!=target)releaseEngine();
    initializeEngine(packs.apply(target),true);
    if(!canPreload(target)&&!queue.hasPending())releaseEngine();
   }catch(Exception|LinkageError e){if(target!=null&&canPreload(target))UnmuteClient.LOG.warn("Could not preload voice model",e);releaseEngine();}
   finally{
    if(target!=null)pendingPreload.compareAndSet(target,null);
    preloading.set(false);
    // A user switch during a blocked load is a new request, not a stale completion.
    if(pendingPreload.get()!=null||settings.get().model()!=target)prewarm();
   }
  });}catch(RejectedExecutionException ignored){preloading.set(false);pendingPreload.compareAndSet(selected,null);}
 }

 CompletableFuture<Boolean> removePack(VoiceModel model){
  ModelPack pack=packs.apply(model);CompletableFuture<Boolean> result=new CompletableFuture<>();
  if(registry==null||!registry.contains(model)||!pack.beginRemove()){result.complete(false);return result;}
  // Mark the pack unavailable before clearing queues, so no new synthesis can start from it.
  if(model.samePack(settings.get().model())||model.samePack(activeEngine))clear();
  VoiceModel pending=pendingPreload.get();if(model.samePack(pending))pendingPreload.compareAndSet(pending,null);
  
  try{work.execute(()->{
    Throwable failure=null;
    try{if(model.samePack(activeEngine))releaseEngine();registry.remove(model);}
    catch(Exception|LinkageError e){failure=e;}
    finally{pack.endRemove();}
    if(failure==null)result.complete(true);else result.completeExceptionally(failure);
  });}catch(RejectedExecutionException e){pack.endRemove();result.completeExceptionally(e);}
  return result;
 }
 synchronized void setRoute(Route r){route=r;clear();}
 boolean eligible(){Settings s=settings.get();Route r=route;return s.enabled&&(!r.connected()?s.monitor:!r.disabled()&&r.muted());}
 boolean submit(String raw,boolean preview){Settings s=settings.get();VoiceModel model=s.model();ModelPack pack=packs.apply(model);if(raw.isBlank()||pack.model()!=model||!pack.ready()||(!preview&&!eligible()))return false;if(raw.codePointCount(0,raw.length())>256)raw=raw.substring(0,raw.offsetByCodePoints(0,256));queue.add(raw,s.voice(),model,s.queueLimit,preview);schedule();return true;}
 void schedule(){if(scheduled.compareAndSet(false,true))try{work.execute(this::drain);}catch(RejectedExecutionException closed){scheduled.set(false);}}
 private void drain(){VoiceQueue.Job j=null;try{while((j=queue.next())!=null){if(!queue.valid(j)||j.model()!=settings.get().model()||(!j.preview()&&!eligible()))continue;
   ModelPack pack=packs.apply(j.model());if(pack.model()!=j.model()||!pack.ready())continue;
   if(activeEngine!=j.model())releaseEngine();
   initializeEngine(pack,false);
   playParts(j);

  }}catch(Exception|LinkageError e){boolean changed=j!=null&&(!queue.valid(j)||j.model()!=settings.get().model());if(!changed)UnmuteClient.LOG.warn("Unmute failed to synthesize speech",e);releaseEngine();if(!changed&&j!=null)clearIfCurrent(j);}finally{previewPlaying=false;scheduled.set(false);if(queue.hasPending())schedule();}}
 /** Bound time to first speech for long English Balanced messages, and prepare
  * the next clause while the preceding one is already playing. */
 static java.util.List<String> chatterboxParts(String raw){
  java.util.List<String> out=new java.util.ArrayList<>();String remaining=raw.strip();
  while(!remaining.isEmpty()){
   if(remaining.length()<=42){out.add(remaining);break;}
   int end=Math.min(remaining.length(),42),cut=-1;
   for(int i=14;i<end;i++)if(".!?,;:".indexOf(remaining.charAt(i))>=0&&Character.isWhitespace(remaining.charAt(i+1)))cut=i+1;
   if(cut<0){cut=remaining.lastIndexOf(' ',end);if(cut<8)cut=end;}
   if(cut<remaining.length()&&Character.isHighSurrogate(remaining.charAt(cut-1)))cut--;
   out.add(remaining.substring(0,cut).strip());remaining=remaining.substring(cut).strip();
  }
  return out;
 }
 private boolean live(VoiceQueue.Job j){return queue.valid(j)&&j.model()==settings.get().model()&&(j.preview()||eligible());}
 private boolean finishPart(VoiceQueue.Job j,boolean network,CompletableFuture<Boolean> playback,long deadline){
  if(network){
   while(queue.playing()&&live(j)&&System.nanoTime()<deadline)LockSupport.parkNanos(20_000_000L);
   if(!live(j)||queue.playing()){clearIfCurrent(j);return false;}
  }else if(playback!=null){
   while(!playback.isDone()&&live(j)&&!Thread.currentThread().isInterrupted())LockSupport.parkNanos(10_000_000L);
   if(!live(j)){clearIfCurrent(j);return false;}
   queue.finish(j);
  }
  return live(j);
 }
 private void playParts(VoiceQueue.Job j)throws Exception{
  java.util.List<String> parts=j.model().chatterbox()?chatterboxParts(j.text()):java.util.List.of(j.text());
  boolean network=route.connected()&&!j.preview(),playing=false;
  CompletableFuture<Boolean> playback=null;long deadline=0;previewPlaying=j.preview();
  try{
   for(String part:parts){
    if(!live(j))break;
    short[] pcm=engine.synthesize(part,j.voice());warmedEngine=j.model();
    if(!live(j))break;
    if(playing&&!finishPart(j,network,playback,deadline))return;
    playing=false;
    if(pcm.length==0)continue;
    if(!queue.play(j,pcm))break;
    playing=true;
    if(network)deadline=System.nanoTime()+((pcm.length/48000L)+5)*1_000_000_000L;
    else playback=local().play(pcm,()->route.recordingAllowed());
   }
   if(playing)finishPart(j,network,playback,deadline);
  }finally{previewPlaying=false;}
 }
 synchronized short[] networkFrame(Route expected){if(route!=expected)return null;return networkFrame();}
 synchronized short[] networkFrame(){if(previewPlaying||!eligible()||!route.connected())return null;VoiceQueue.Packet packet=queue.packet();if(packet==null)return null;if(packet.startPcm()!=null&&settings.get().monitor)local().play(packet.startPcm());return packet.frame();}
 synchronized LocalMonitor local(){if(monitor==null)monitor=new LocalMonitor();return monitor;}
 private synchronized void clearIfCurrent(VoiceQueue.Job job){if(queue.valid(job))clear();}
 synchronized void clear(){queue.clear();LocalMonitor m=monitor;if(m!=null)m.clear();}
 public void close(){pendingPreload.set(null);worldActive=false;clear();try{work.execute(this::releaseEngine);}catch(RejectedExecutionException ignored){}work.shutdown();LocalMonitor m=monitor;if(m!=null)m.close();}
}
