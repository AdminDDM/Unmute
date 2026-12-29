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
 void select(String model)throws Exception{
  Class<?> u=Class.forName("io.github.adminddm.unmute.UnmuteClient"),kind=Class.forName("io.github.adminddm.unmute.VoiceModel");
  @SuppressWarnings({"rawtypes","unchecked"}) Object value=Enum.valueOf((Class)kind,model);
  var m=u.getDeclaredMethod("chooseModel",kind);m.setAccessible(true);m.invoke(null,value);}
 void tick(Minecraft c){try{
 if(!joined||!System.getProperty("unmute.qa.role","").equals("sender"))return;
 if(!started&&c.getConnection()!=null&&ClientManager.getClient()!=null&&!ClientManager.getPlayerStateManager().isDisconnected()&&Files.exists(Path.of(System.getProperty("unmute.qa.signal","signal.txt")))){
  started=true;start=System.nanoTime();ClientManager.getPlayerStateManager().setMuted(true);select("VOSK");System.out.println("UNMUTE7_VOSK_SEND");c.getConnection().sendChat("Привет! Ты где сейчас?");
 }
 if(!started||c.getConnection()==null)return;
 long e=(System.nanoTime()-start)/1_000_000_000L;
 if(e>=40&&stage==0){stage++;select("MAT");System.out.println("UNMUTE7_MAT_SEND");c.getConnection().sendChat("Привет! Как дела?");}
 if(e>=80&&stage==1){stage++;ClientManager.getPlayerStateManager().setMuted(false);System.out.println("UNMUTE7_UNMUTED");c.getConnection().sendChat("Это сообщение не должно звучать.");}
 if(e>=90&&stage==2){stage++;ClientManager.getPlayerStateManager().setMuted(true);System.out.println("UNMUTE7_GROUP_SEND");c.getConnection().sendChat("Мя. Ты где?");}
 if(e>=115&&stage==3){stage++;System.out.println("UNMUTE7_COMMAND");c.getConnection().sendCommand("msg Receiver Личное сообщение не для озвучки");}
 if(e>=130&&stage==4){stage++;System.out.println("UNMUTE7_STOP");c.stop();}
 }catch(Throwable e){e.printStackTrace();System.out.println("UNMUTE7_FAIL");c.stop();}}
}
