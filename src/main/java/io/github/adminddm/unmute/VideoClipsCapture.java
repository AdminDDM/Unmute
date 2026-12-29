package io.github.adminddm.unmute;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.loader.api.FabricLoader;

/** Optional integration with Video Clips 1.2's own microphone recording channel. */
final class VideoClipsCapture {
 private static final int FRAME=960;
 private record Api(Method listens,Method voice){}
 private static final Api API=find();
 private static Api find(){
  if(!FabricLoader.getInstance().isModLoaded("video_circles"))return null;
  try{
   Class<?> api=Class.forName("io.github.rolano.videocircles.VideoCircles",false,VideoClipsCapture.class.getClassLoader());
   return new Api(api.getMethod("listens",boolean.class),api.getMethod("voice",UUID.class,short[].class,boolean.class,int.class,double.class));
  }catch(ReflectiveOperationException|LinkageError e){return null;}
 }
 private static volatile boolean failed;
 private static boolean listening(){
  if(API==null||failed)return false;
  try{return Boolean.TRUE.equals(API.listens.invoke(null,true));}
  catch(ReflectiveOperationException|RuntimeException|LinkageError e){failed=true;return false;}
 }
 private static void send(short[] pcm){
  try{API.voice.invoke(null,null,pcm,true,1,1d);}
  catch(ReflectiveOperationException|RuntimeException|LinkageError e){failed=true;}
 }
 static void frame(short[] pcm){if(listening())send(pcm);}
 /** Local audio is tapped as played, not queued ahead of time. Network monitoring is never tapped twice. */
 static final class Played {
  private final short[] pcm;private final BooleanSupplier allowed;private int cursor;
  Played(short[] pcm,BooleanSupplier allowed){this.pcm=pcm;this.allowed=allowed;}
  void advance(int position,boolean complete){
   int end=Math.clamp(position,cursor,pcm.length);
   if(!allowed.getAsBoolean()||!listening()){cursor=end;return;}
   while(end-cursor>=FRAME||(complete&&end>cursor)){
    int to=Math.min(cursor+FRAME,end);
    send(Arrays.copyOfRange(pcm,cursor,to));cursor=to;
   }
  }
 }
}
