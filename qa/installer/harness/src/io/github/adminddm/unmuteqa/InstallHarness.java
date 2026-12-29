package io.github.adminddm.unmuteqa;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import java.lang.reflect.*;

public final class InstallHarness implements ClientModInitializer {
 private boolean clicked,preview;
 private long start;
 private int stage=0;
 public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(this::tick);}
 static Object field(Class<?> type,Object owner,String name)throws Exception{Field f=type.getDeclaredField(name);f.setAccessible(true);return f.get(owner);}
 private void tick(Minecraft c){
  try{
   if(start==0)start=System.nanoTime();
   if(System.nanoTime()-start>180_000_000_000L)throw new AssertionError("installer timed out");
   if(c.screen==null)return;
   String screen=c.screen.getClass().getName();
   if(screen.endsWith("PackScreen")&&!clicked){
    clicked=true;
    try{Class.forName("ai.onnxruntime.OrtEnvironment");throw new AssertionError("runtime already in mod loader");}
    catch(ClassNotFoundException expected){}
    System.out.println("UNMUTE_QA_INSTALL_SCREEN_WITHOUT_ORT");
    for(var element:c.screen.children())if(element instanceof Button b){b.onPress(null);break;}
   }
   if(screen.endsWith("UnmuteScreen")&&clicked&&!preview){
     preview=true;
     Class<?> u=Class.forName("io.github.adminddm.unmute.UnmuteClient");
     if(!(Boolean)u.getMethod("voicePackReady").invoke(null))throw new AssertionError("voicepack is missing");
     System.out.println("UNMUTE_QA_INSTALL_COMPLETE");
     for(var element:c.screen.children())if(element instanceof Button b&&(b.getMessage().getString().contains("Preview")||b.getMessage().getString().contains("Прослушать"))){b.onPress(null);break;}
   }
   if(preview){
     Class<?> u=Class.forName("io.github.adminddm.unmute.UnmuteClient");
     Object controller=field(u,null,"controller");
     Object engine=field(controller.getClass(),controller,"engine");
     Object monitor=field(controller.getClass(),controller,"monitor");
     if(engine!=null&&monitor!=null){
      long frames=(long)field(monitor.getClass(),monitor,"framesWritten");
      if(frames>=60){
       System.out.println("UNMUTE_QA_INSTALL_PREVIEW_PASS frames="+frames+" backend="+field(monitor.getClass(),monitor,"backend")+" engineLoader="+engine.getClass().getClassLoader().getClass().getName());
       c.stop();
      }
     }
   }
  }catch(Exception|AssertionError e){e.printStackTrace();System.out.println("UNMUTE_QA_INSTALL_FAIL");c.stop();}
 }
}
