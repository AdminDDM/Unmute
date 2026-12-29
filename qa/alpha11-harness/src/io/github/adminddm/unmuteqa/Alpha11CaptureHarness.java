package io.github.adminddm.unmuteqa;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;

public final class Alpha11CaptureHarness implements ClientModInitializer {
 static int n;int stage;long began;
 static List<Button> buttons(Screen screen){return screen.children().stream().filter(c->c instanceof Button).map(c->(Button)c).toList();}
 void ui(Minecraft mc){
  try{
   if(began==0)began=System.nanoTime();if(System.nanoTime()-began>60_000_000_000L){System.out.println("ALPHA11_UI_TIMEOUT");mc.stop();return;}
   Screen screen=mc.screen;if(screen==null)return;String name=screen.getClass().getSimpleName();
   if(stage==0&&name.equals("LanguageSelectScreen")){
    buttons(screen).stream().filter(b->b.getMessage().getString().equals("Russian")).findFirst().ifPresent(b->{stage=1;b.onPress(null);});}
   if(stage==1&&name.equals("ModelSelectScreen")){
    Button fast=buttons(screen).stream().filter(b->b.getMessage().getString().startsWith("Fast")).findFirst().orElseThrow();
    Button balanced=buttons(screen).stream().filter(b->b.getMessage().getString().startsWith("Balanced")).findFirst().orElseThrow();
    check(fast.getMessage().getStyle().getColor().getValue()==0xffffff&&balanced.getMessage().getStyle().getColor().getValue()==0xffffff,"both model labels white");
    check(buttons(screen).size()==3,"exactly two model choices plus Back");
    System.out.println("ALPHA11_UI_PASS");stage=2;mc.stop();
   }
  }catch(Throwable e){e.printStackTrace();System.out.println("ALPHA11_UI_FAIL");mc.stop();}
 }
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);n++;System.out.println("PASS "+m);}
 static Field f(Class<?> c,String name)throws Exception{Field x=c.getDeclaredField(name);x.setAccessible(true);return x;}
 static Method m(Class<?> c,String name,Class<?>...types)throws Exception{Method x=c.getDeclaredMethod(name,types);x.setAccessible(true);return x;}
 static Object make(Class<?> c,Class<?>[] types,Object...args)throws Exception{Constructor<?> x=c.getDeclaredConstructor(types);x.setAccessible(true);return x.newInstance(args);}
 static int peak(int[] a){int p=0;for(int x:a)p=Math.max(p,Math.abs(x));return p;}
 static long nonzero(int[] a){return Arrays.stream(a).filter(x->x!=0).count();}
 public void onInitializeClient(){
  try{
   Class<?> vc=Class.forName("io.github.rolano.videocircles.VideoCircles"),rs=Class.forName("io.github.rolano.videocircles.Recording"),vs=Class.forName("io.github.rolano.videocircles.Settings"),dim=Class.forName("io.github.rolano.videocircles.Settings$Dimensions");
   Class<?> capture=Class.forName("io.github.adminddm.unmute.VideoClipsCapture"),played=Class.forName(capture.getName()+"$Played"),mon=Class.forName("io.github.adminddm.unmute.LocalMonitor");
   Method frame=m(capture,"frame",short[].class),advance=m(played,"advance",int.class,boolean.class);
   Field active=f(vc,"active");
   Path folder=Path.of("qa-video").toAbsolutePath();Files.createDirectories(folder);
   Object settings=make(vs,new Class<?>[]{});
   f(vs,"game").setBoolean(settings,false);f(vs,"voice").setBoolean(settings,false);f(vs,"mic").setBoolean(settings,true);
   f(vs,"fps").setInt(settings,20);f(vs,"kbps").setInt(settings,500);
   Object dimensions=make(dim,new Class<?>[]{int.class,int.class},128,128);
   Consumer<Path> done=path->System.out.println("QA_VIDEO="+path);
   Consumer<String> failed=x->{throw new AssertionError(x);};
   Object r=make(rs,new Class<?>[]{Path.class,vs,dim,Consumer.class,Consumer.class},folder,settings,dimensions,done,failed);active.set(null,r);
   int[] pcm=(int[])f(rs,"pcm").get(r);
   short[] signal=new short[960];Arrays.fill(signal,(short)1200);
   frame.invoke(null,(Object)signal);
   check(peak(pcm)==1200&&nonzero(pcm)==1920,"actual Video Clips records mono outgoing frame into both channels");
   Arrays.fill(pcm,0);f(vs,"mic").setBoolean(settings,false);frame.invoke(null,(Object)signal);check(peak(pcm)==0,"microphone toggle respected");
   f(vs,"mic").setBoolean(settings,true);
   Object blocked=make(played,new Class<?>[]{short[].class,BooleanSupplier.class},signal,(BooleanSupplier)()->false);
   advance.invoke(blocked,960,true);check(peak(pcm)==0,"local capture denied by permission");
   Object local=make(played,new Class<?>[]{short[].class,BooleanSupplier.class},signal,(BooleanSupplier)()->true);
   advance.invoke(local,480,false);check(peak(pcm)==0,"does not send unplayed audio");
   advance.invoke(local,960,true);check(peak(pcm)==1200&&nonzero(pcm)==1920,"local sample progression captured once");
   // The monitor that repeats an outgoing network phrase never records a second copy.
   Arrays.fill(pcm,0);
   Object monitorOnly=make(mon,new Class<?>[]{});
   @SuppressWarnings("unchecked") CompletableFuture<Boolean> duplicate=(CompletableFuture<Boolean>)m(mon,"play",short[].class).invoke(monitorOnly,(Object)signal);
   check(duplicate.get(5,TimeUnit.SECONDS)&&peak(pcm)==0,"network local monitor produces no duplicate recording");
   m(mon,"close").invoke(monitorOnly);
   // Actual OpenAL local monitor plus original Video Clips encoder, no playback of music.
   Object settings2=make(vs,new Class<?>[]{});
   f(vs,"game").setBoolean(settings2,false);f(vs,"voice").setBoolean(settings2,false);f(vs,"mic").setBoolean(settings2,true);
   f(vs,"fps").setInt(settings2,20);f(vs,"kbps").setInt(settings2,500);
   Object r2=make(rs,new Class<?>[]{Path.class,vs,dim,Consumer.class,Consumer.class},folder,settings2,dimensions,done,failed);
   active.set(null,r2);
   Object player=make(mon,new Class<?>[]{});
   short[] tone=new short[24000];for(int i=0;i<tone.length;i++)tone[i]=(short)(2500*Math.sin(2*Math.PI*523*i/48000d));
   m(rs,"run").invoke(r2);
   byte[] rgb=new byte[128*128*3];
   m(rs,"frame",int.class,byte[].class).invoke(r2,0,rgb.clone());
   @SuppressWarnings("unchecked") CompletableFuture<Boolean> play=(CompletableFuture<Boolean>)m(mon,"play",short[].class,BooleanSupplier.class).invoke(player,tone,(BooleanSupplier)()->true);
   check(play.get(8,TimeUnit.SECONDS),"actual local monitor plays audio via OpenAL/JavaSound");
   // Save through Video Clips' real H.264/AAC encoder.
   long end=System.nanoTime();int frameIndex=(int)m(rs,"frameIndex",long.class).invoke(r2,end);
   m(rs,"frame",int.class,byte[].class).invoke(r2,Math.max(1,frameIndex),rgb.clone());
   m(rs,"stop",long.class).invoke(r2,end+60_000_000L);m(rs,"await",long.class).invoke(r2,12000L);active.set(null,null);
   check(f(mon,"backend").get(player).equals("OpenAL")||f(mon,"backend").get(player).equals("JavaSound"),"native playback backend");
   m(mon,"close").invoke(player);
   try(var paths=Files.list(folder)){check(paths.anyMatch(p->p.toString().endsWith(".mp4")),"actual Video Clips MP4 saved");}
   System.out.println("CAPTURE11_PASS "+n);
   ClientTickEvents.END_CLIENT_TICK.register(this::ui);
  }catch(Throwable e){e.printStackTrace();System.out.println("CAPTURE11_FAIL "+e);}
 }
}
