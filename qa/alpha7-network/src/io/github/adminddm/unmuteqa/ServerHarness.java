package io.github.adminddm.unmuteqa;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import de.maxhenkel.voicechat.api.*;
import java.nio.file.*;
public final class ServerHarness implements DedicatedServerModInitializer {
 private boolean began,grouped,moderated,restored;private long start;private int tick;
 @Override public void onInitializeServer(){ServerTickEvents.END_SERVER_TICK.register(this::tick);}
 private void tick(MinecraftServer server){if(++tick%20!=0)return;VoicechatServerApi api=VoiceHarness.serverApi;if(api==null)return;var a=server.getPlayerList().getPlayerByName("Sender");var b=server.getPlayerList().getPlayerByName("Receiver");var c=server.getPlayerList().getPlayerByName("Outsider");if(a==null||b==null||c==null)return;VoicechatConnection ca=api.getConnectionOf(a.getUUID()),cb=api.getConnectionOf(b.getUUID()),cc=api.getConnectionOf(c.getUUID());if(ca==null||cb==null||cc==null||!ca.isConnected()||!cb.isConnected()||!cc.isConnected())return;
 if(!began){try{Files.writeString(Path.of(System.getProperty("unmute.qa.signal")),"ready");}catch(Exception e){throw new RuntimeException(e);}began=true;start=System.nanoTime();System.out.println("UNMUTE_QA_ALL_CONNECTED");}
 long elapsed=(System.nanoTime()-start)/1_000_000_000L;if(elapsed>=85&&!grouped){grouped=true;Group g=api.groupBuilder().setName("Unmute QA closed").setType(Group.Type.ISOLATED).setPassword("qa").build();ca.setGroup(g);cb.setGroup(g);System.out.println("UNMUTE_QA_GROUP_CREATED");}if(elapsed>=185&&!moderated){moderated=true;VoiceHarness.moderation=true;System.out.println("UNMUTE_QA_MODERATION_ENABLED");}if(elapsed>=195&&!restored){restored=true;VoiceHarness.moderation=false;System.out.println("UNMUTE_QA_MODERATION_RESTORED");}
 }
}
