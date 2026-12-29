package io.github.adminddm.unmuteqa;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import java.nio.file.*;
import de.maxhenkel.voicechat.voice.client.ClientManager;
public final class ClientHarness implements ClientModInitializer {
 boolean joined,started;int stage;long start;
 public void onInitializeClient(){ClientPlayConnectionEvents.JOIN.register((h,s,c)->{joined=true;de.maxhenkel.voicechat.gui.onboarding.OnboardingManager.finishOnboarding();ClientManager.getPlayerStateManager().setDisabled(false);System.out.println("UNMUTE_QA_JOINED");});ClientTickEvents.END_CLIENT_TICK.register(this::tick);}
 void tick(Minecraft c){try{
 if(!joined||!System.getProperty("unmute.qa.role","").equals("sender"))return;
 if(!started&&c.getConnection()!=null&&ClientManager.getClient()!=null&&!ClientManager.getPlayerStateManager().isDisconnected()&&Files.exists(Path.of(System.getProperty("unmute.qa.signal","signal.txt")))){
  started=true;start=System.nanoTime();ClientManager.getPlayerStateManager().setMuted(true);System.out.println("UNMUTE7_MAT_ONLY_SEND");c.getConnection().sendChat("Привет! Как дела?");
 }
 if(!started||c.getConnection()==null)return;
 long e=(System.nanoTime()-start)/1_000_000_000L;
 // Only unmute once actual PCM reached the local monitor, so cold model load isn't arbitrarily capped.
 if(stage==0){
   Class<?> u=Class.forName("io.github.adminddm.unmute.UnmuteClient");var cf=u.getDeclaredField("controller");cf.setAccessible(true);Object ctrl=cf.get(null);var mf=ctrl.getClass().getDeclaredField("monitor");mf.setAccessible(true);Object m=mf.get(ctrl);
   if(m!=null){var f=m.getClass().getDeclaredField("framesWritten");f.setAccessible(true);if((long)f.get(m)>70){stage=1;start=System.nanoTime();ClientManager.getPlayerStateManager().setMuted(false);System.out.println("UNMUTE7_MAT_ONLY_UNMUTED");c.getConnection().sendChat("Это сообщение не должно звучать.");}}
   if(e>=130){System.out.println("UNMUTE7_MAT_ONLY_TIMEOUT");c.stop();}
 }else if(e>=12){System.out.println("UNMUTE7_MAT_ONLY_STOP");c.stop();}
 }catch(Throwable e){e.printStackTrace();System.out.println("UNMUTE7_FAIL");c.stop();}}
}
