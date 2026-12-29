package io.github.adminddm.unmuteqa;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import java.lang.reflect.*;
public final class Alpha7Harness implements ClientModInitializer {
 long begin,stageTime;int stage;Object controller,settings;
 public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(this::tick);}
 static Object field(Class<?> t,Object owner,String n)throws Exception{var f=t.getDeclaredField(n);f.setAccessible(true);return f.get(owner);}
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 static Button find(Screen screen,String s){return screen.children().stream().filter(c->c instanceof Button).map(c->(Button)c).filter(c->c.getMessage().getString().contains(s)).findFirst().orElseThrow(()->new AssertionError("Missing "+s));}
 static void bounds(Screen s){for(var ch:s.children())if(ch instanceof AbstractWidget w)check(w.getX()>=0&&w.getY()>=0&&w.getX()+w.getWidth()<=s.width&&w.getY()+w.getHeight()<=s.height,"clipped "+w.getMessage().getString());}
 void tick(Minecraft c){try{
 long now=System.nanoTime();if(begin==0)begin=now;check(now-begin<240_000_000_000L,"timeout");
 if(stage==0&&c.screen!=null&&c.screen.getClass().getName().endsWith("ModelSelectScreen")){
   bounds(c.screen);check(find(c.screen,"Vosk").active,"Vosk unavailable");check(find(c.screen,"Mat-TTS")!=null,"Mat absent");check(find(c.screen,"Dialogs")!=null,"Dialogs absent");System.out.println("UNMUTE_QA_MODEL_SELECTOR 3 rows Russian");
   find(c.screen,"Vosk").onPress(null);stage=1;stageTime=now;return;
 }
 if(stage==1&&now-stageTime>2_000_000_000L){
   Class<?> u=Class.forName("io.github.adminddm.unmute.UnmuteClient");settings=field(u,null,"settings");controller=field(u,null,"controller");
   check(c.screen.getClass().getName().endsWith("UnmuteScreen"),"settings screen wrong");bounds(c.screen);
   check(field(settings.getClass(),settings,"model").toString().equals("VOSK"),"wrong model");
   check(find(c.screen,"Модель").getMessage().getString().contains("Vosk"),"model label missing");
   System.out.println("UNMUTE_QA_VOSK_SELECTED");
   find(c.screen,"Прослушать").onPress(null);stage=2;stageTime=now;return;
 }
 if(stage==2){
   Object mon=field(controller.getClass(),controller,"monitor");
   if(mon!=null&&(long)field(mon.getClass(),mon,"framesWritten")>40){
     System.out.println("UNMUTE_QA_VOSK_PREVIEW frames="+field(mon.getClass(),mon,"framesWritten")+" backend="+field(mon.getClass(),mon,"backend"));
     find(c.screen,"Модель").onPress(null);stage=3;stageTime=now;return;
   }
 }
 if(stage==3&&now-stageTime>1_000_000_000L){
    check(c.screen.getClass().getName().endsWith("ModelSelectScreen"),"could not return to selection");bounds(c.screen);
    Button mat=find(c.screen,"Mat-TTS");
    if(mat.active){mat.onPress(null);stage=4;stageTime=now;}
    else{System.out.println("UNMUTE_QA_MAT_NOT_INSTALLED");stage=6;c.stop();}
 }
 if(stage==4&&now-stageTime>2_000_000_000L){
    check(field(settings.getClass(),settings,"model").toString().equals("MAT"),"wrong Mat selection");
    check(c.screen.getClass().getName().endsWith("UnmuteScreen"),"wrong settings screen");
    bounds(c.screen);Object mon=field(controller.getClass(),controller,"monitor");
    before=(long)field(mon.getClass(),mon,"framesWritten");
    find(c.screen,"Прослушать").onPress(null);stage=5;stageTime=now;
 }
 if(stage==5){Object mon=field(controller.getClass(),controller,"monitor");if((long)field(mon.getClass(),mon,"framesWritten")>before+40){
   System.out.println("UNMUTE_QA_MAT_PREVIEW frames="+field(mon.getClass(),mon,"framesWritten")+" backend="+field(mon.getClass(),mon,"backend"));
   stage=6;c.stop();
 }}
 }catch(Throwable e){e.printStackTrace();System.out.println("UNMUTE_QA_ALPHA7_FAIL");c.stop();}}
 long before;
}
