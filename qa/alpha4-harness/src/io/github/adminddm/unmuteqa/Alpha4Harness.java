package io.github.adminddm.unmuteqa;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import java.lang.reflect.*;
public final class Alpha4Harness implements ClientModInitializer {
 long begin,stageTime;int stage;Object controller,settings;
 public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(this::tick);}
 static Object field(Class<?> type,Object owner,String name)throws Exception{Field f=type.getDeclaredField(name);f.setAccessible(true);return f.get(owner);}
 static void setFloat(Object o,String n,float v)throws Exception{Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);f.setFloat(o,v);}
 static Object invoke(Object o,String n,Class<?>[] types,Object...args)throws Exception{Method m=o.getClass().getDeclaredMethod(n,types);m.setAccessible(true);return m.invoke(o,args);}
 static void verify(boolean b,String msg){if(!b)throw new AssertionError(msg);}
 static Button voiceButton(Screen screen){for(var w:screen.children())if(w instanceof Button b&&(b.getMessage().getString().startsWith("Voice:")||b.getMessage().getString().startsWith("Голос:")))return b;throw new AssertionError("Voice button missing");}
 void tick(Minecraft c){try{
 long now=System.nanoTime();if(begin==0)begin=now;if(now-begin>120_000_000_000L)throw new AssertionError("timeout");
 if(stage==0 && c.screen!=null && c.screen.getClass().getName().endsWith("PackScreen")){
  var meta=net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("unmute").orElseThrow().getMetadata();
  verify(meta.getAuthors().stream().anyMatch(a->a.getName().equals("rolano")),"wrong author");
  verify(meta.getContact().get("sources").orElse("").equals("https://github.com/AdminDDM/Unmute"),"missing GitHub");
  System.out.println("UNMUTE_QA_METADATA_PASS rolano GitHub");
  String pack=Component.translatable("unmute.pack.description").getString();verify(pack.equals("Russian voices · Masha, Dima"),"wrong pack text: "+pack);System.out.println("UNMUTE_QA_PACK_TWO_VOICES "+pack);
  var category=new KeyMapping.Category(Identifier.fromNamespaceAndPath("unmute","controls"));verify(category.label().getString().equals("Unmute"),"incorrect category "+category.label().getString());
  System.out.println("UNMUTE_QA_CATEGORY_PASS "+category.label().getString());stage=1;stageTime=now;return;
 }
 if(stage==1&&now-stageTime>2_000_000_000L){c.screen.onClose();c.setScreen(new KeyBindsScreen(c.screen,c.options));stage=2;stageTime=now;System.out.println("UNMUTE_QA_BINDS_SCREEN");return;}
 if(stage==2&&now-stageTime>2_000_000_000L){
 Class<?> u=Class.forName("io.github.adminddm.unmute.UnmuteClient");settings=field(u,null,"settings");controller=field(u,null,"controller");Class<?> scr=Class.forName("io.github.adminddm.unmute.UnmuteScreen");var ctor=scr.getDeclaredConstructor(Screen.class);ctor.setAccessible(true);
 c.setScreen((Screen)ctor.newInstance(c.screen));
 verify((float)field(settings.getClass(),settings,"speed")==.8f&&(float)field(settings.getClass(),settings,"pitch")==2f&&(float)field(settings.getClass(),settings,"variation")==.3f,"wrong Masha defaults");
 setFloat(settings,"speed",.85f);setFloat(settings,"pitch",3f);voiceButton(c.screen).onPress(null);
 verify((int)field(settings.getClass(),settings,"speaker")==2,"did not switch to Dima");verify((float)field(settings.getClass(),settings,"pitch")==-1f,"wrong Dima default pitch");setFloat(settings,"speed",1.15f);setFloat(settings,"pitch",-1f);voiceButton(c.screen).onPress(null);
 verify((float)field(settings.getClass(),settings,"speed")==.85f&&(float)field(settings.getClass(),settings,"pitch")==3f,"Masha selection lost");
 voiceButton(c.screen).onPress(null);verify((float)field(settings.getClass(),settings,"speed")==1.15f&&(float)field(settings.getClass(),settings,"pitch")==-1f,"Dima selection lost");
 System.out.println("UNMUTE_QA_PROFILES_PASS");voiceButton(c.screen).onPress(null);setFloat(settings,"speed",.8f);setFloat(settings,"pitch",2f);c.screen.onClose();
 // Actual production preview path, with already installed exact pack.
 verify((boolean)u.getMethod("voicePackReady").invoke(null),"pack unavailable");
 invoke(controller,"submit",new Class<?>[]{String.class,boolean.class},"ну бо, оля, дурак, бубух",true);
 stage=3;stageTime=now;return;
 }
 if(stage==3){
 Object monitor=field(controller.getClass(),controller,"monitor");
 if(monitor!=null&&(long)field(monitor.getClass(),monitor,"framesWritten")>40){
 System.out.println("UNMUTE_QA_PREVIEW_PLAYED "+field(monitor.getClass(),monitor,"framesWritten")+" frames, "+field(monitor.getClass(),monitor,"backend"));c.stop();stage=4;
 }
 }
 }catch(Exception|AssertionError e){e.printStackTrace();System.out.println("UNMUTE_QA_ALPHA4_FAIL");c.stop();}}
}
