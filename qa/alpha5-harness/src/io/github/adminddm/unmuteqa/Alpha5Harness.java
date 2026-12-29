package io.github.adminddm.unmuteqa;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import java.lang.reflect.*;
public final class Alpha5Harness implements ClientModInitializer {
 long begin,stageTime;int stage;Object controller,settings;
 public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(this::tick);}
 static Object field(Class<?> type,Object owner,String name)throws Exception{Field f=type.getDeclaredField(name);f.setAccessible(true);return f.get(owner);}
 static void verify(boolean b,String msg){if(!b)throw new AssertionError(msg);}
 void tick(Minecraft c){try{
 long now=System.nanoTime();if(begin==0)begin=now;if(now-begin>120_000_000_000L)throw new AssertionError("timeout");
 if(stage==0 && c.screen!=null && c.screen.getClass().getName().endsWith("PackScreen")){
  String pack=Component.translatable("unmute.pack.description").getString();verify(pack.equals("Русский голос"),"wrong pack text: "+pack);System.out.println("UNMUTE_QA_SINGLE_VOICE_PACK "+pack);
  var category=new KeyMapping.Category(Identifier.fromNamespaceAndPath("unmute","controls"));verify(category.label().getString().equals("Unmute"),"incorrect category "+category.label().getString());
  var meta=net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("unmute").orElseThrow().getMetadata();
  verify(meta.getAuthors().stream().anyMatch(a->a.getName().equals("rolano")),"wrong author");
  verify(meta.getDescription().contains("an offline Russian voice"),"unexpected description");System.out.println("UNMUTE_QA_METADATA_PASS");stage=1;stageTime=now;return;
 }
 if(stage==1&&now-stageTime>2_000_000_000L){
 c.screen.onClose();
 Class<?> u=Class.forName("io.github.adminddm.unmute.UnmuteClient");settings=field(u,null,"settings");controller=field(u,null,"controller");Class<?> scr=Class.forName("io.github.adminddm.unmute.UnmuteScreen");var ctor=scr.getDeclaredConstructor(Screen.class);ctor.setAccessible(true);
 c.setScreen((Screen)ctor.newInstance(c.screen));
 verify((float)field(settings.getClass(),settings,"speed")==.8f&&(float)field(settings.getClass(),settings,"pitch")==2f&&(float)field(settings.getClass(),settings,"variation")==.3f,"wrong restored profile");
 int sliders=0,buttons=0;
 for(var ch:c.screen.children())if(ch instanceof AbstractWidget w){
  String label=w.getMessage().getString();
  verify(!label.matches("(?i).*(masha|dima|sveta|маша|дима|света|voice:|голос:).*"),"obsolete voice selector "+label);
  verify(w.getX()>=0&&w.getY()>=0&&w.getX()+w.getWidth()<=c.screen.width&&w.getY()+w.getHeight()<=c.screen.height,"widget clipped "+label);
  if(w instanceof AbstractSliderButton)sliders++;if(w instanceof Button)buttons++;
 }
 verify(sliders==5&&buttons==7,"wrong layout "+sliders+" "+buttons);
 System.out.println("UNMUTE_QA_SINGLE_VOICE_SETTINGS "+sliders+" sliders "+buttons+" buttons");
 stage=2;stageTime=now;return;
 }
 if(stage==2&&now-stageTime>2_000_000_000L){
  boolean clicked=false;for(var ch:c.screen.children())if(ch instanceof Button b&&(b.getMessage().getString().equals("Прослушать голос")||b.getMessage().getString().equals("Preview voice"))){b.onPress(null);clicked=true;break;}
  verify(clicked,"preview missing");stage=3;stageTime=now;return;
 }
 if(stage==3){
 Object monitor=field(controller.getClass(),controller,"monitor");
 if(monitor!=null&&(long)field(monitor.getClass(),monitor,"framesWritten")>40){
 System.out.println("UNMUTE_QA_PREVIEW_PLAYED "+field(monitor.getClass(),monitor,"framesWritten")+" frames, "+field(monitor.getClass(),monitor,"backend"));c.stop();stage=4;
 }
 }
 }catch(Exception|AssertionError e){e.printStackTrace();System.out.println("UNMUTE_QA_ALPHA5_FAIL");c.stop();}}
}
