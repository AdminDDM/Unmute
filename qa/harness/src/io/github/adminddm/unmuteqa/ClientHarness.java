package io.github.adminddm.unmuteqa;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import java.nio.file.*;
import de.maxhenkel.voicechat.voice.client.ClientManager;

public final class ClientHarness implements ClientModInitializer {
 private boolean installed,ui,joined,started;private long start;private int tick;
 @Override public void onInitializeClient(){ClientPlayConnectionEvents.JOIN.register((h,s,c)->{joined=true;start=System.nanoTime();System.out.println("UNMUTE_QA_JOINED");});ClientTickEvents.END_CLIENT_TICK.register(this::tick);}
 private void tick(Minecraft c){String role=System.getProperty("unmute.qa.role","smoke");if(c.screen!=null&&c.screen.getClass().getName().endsWith("PackScreen")&&!installed){installed=true;System.out.println("UNMUTE_QA_PACK_SCREEN");try{for(var element:c.screen.children())if(element instanceof Button b){b.onPress(null);break;}}catch(Exception e){e.printStackTrace();}}
  if(c.screen!=null&&c.screen.getClass().getName().endsWith("UnmuteScreen")&&!ui){ui=true;System.out.println("UNMUTE_QA_SETTINGS_SCREEN widgets="+c.screen.children().size());try{for(var element:c.screen.children())if(element instanceof Button b&&(b.getMessage().getString().contains("Commands")||b.getMessage().getString().equals("unmute.commands"))){b.onPress(null);break;}}catch(Exception e){e.printStackTrace();}}
  if(c.screen!=null&&c.screen.getClass().getName().endsWith("CommandScreen")&&role.equals("smoke")){System.out.println("UNMUTE_QA_COMMAND_SCREEN widgets="+c.screen.children().size());try{c.screen.onClose();}catch(Exception e){e.printStackTrace();}if(++tick>10)c.stop();else c.stop();}
  if(!joined||!role.equals("sender"))return;
  if(!started&&c.getConnection()!=null&&ClientManager.getClient()!=null&&!ClientManager.getPlayerStateManager().isDisconnected()&&Files.exists(Path.of(System.getProperty("unmute.qa.signal","signal.txt")))){
    started=true;start=System.nanoTime();ClientManager.getPlayerStateManager().setMuted(true);System.out.println("UNMUTE_QA_SEND_FIRST");c.getConnection().sendChat("Привет! Ты где сейчас? Я возле портала.");
  }
  if(started&&c.getConnection()!=null){long elapsed=(System.nanoTime()-start)/1_000_000_000L;if(elapsed>=8&&tick==0){tick++;ClientManager.getPlayerStateManager().setMuted(false);c.getConnection().sendChat("Это сообщение не должно звучать.");System.out.println("UNMUTE_QA_UNMUTED_SENT");}if(elapsed>=15&&tick==1){tick++;ClientManager.getPlayerStateManager().setMuted(true);c.getConnection().sendCommand("msg Receiver Не читать личное сообщение");System.out.println("UNMUTE_QA_COMMAND_SENT");}if(elapsed>=22&&tick==2){tick++;c.getConnection().sendChat("Мы проверяем голос после смены группы.");System.out.println("UNMUTE_QA_GROUP_SENT");}if(elapsed>=29&&tick==3){tick++;ClientManager.getPlayerStateManager().setDisabled(true);c.getConnection().sendChat("Это не должно звучать при отключенном войсе.");System.out.println("UNMUTE_QA_DISABLED_SENT");}if(elapsed>=36&&tick==4){tick++;ClientManager.getPlayerStateManager().setDisabled(false);ClientManager.getPlayerStateManager().setMuted(true);c.getConnection().sendChat("Это сообщение сервер заглушит.");System.out.println("UNMUTE_QA_MODERATION_SENT");}if(elapsed>=43)c.stop();}
 }
}
