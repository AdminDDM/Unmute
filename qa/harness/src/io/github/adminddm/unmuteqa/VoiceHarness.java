package io.github.adminddm.unmuteqa;
import de.maxhenkel.voicechat.api.*;import de.maxhenkel.voicechat.api.events.*;import java.util.concurrent.atomic.AtomicInteger;
public final class VoiceHarness implements VoicechatPlugin {
 static volatile VoicechatServerApi serverApi; static volatile boolean moderation; private final AtomicInteger frames=new AtomicInteger(); public void initialize(VoicechatApi api){if(api instanceof VoicechatServerApi s)serverApi=s;}public String getPluginId(){return "unmuteqa";}
 private final java.util.Map<String,Integer> outputs=new java.util.HashMap<>();private long lastFrame,lastPacket;private int segment;private void received(ClientReceiveSoundEvent e){short[] a=e.getRawAudio();
 if(e instanceof ClientReceiveSoundEvent.EntitySound){
  try{long now=System.nanoTime();if(lastPacket==0||now-lastPacket>600_000_000L)segment++;lastPacket=now;
   byte[] raw=new byte[a.length*2];for(int i=0;i<a.length;i++){raw[i*2]=(byte)a[i];raw[i*2+1]=(byte)(a[i]>>>8);}
   java.nio.file.Files.write(java.nio.file.Path.of("decoded-entity-"+segment+".pcm"),raw,java.nio.file.StandardOpenOption.CREATE,java.nio.file.StandardOpenOption.APPEND);
  }catch(java.io.IOException err){throw new RuntimeException(err);}
 }
 int peak=0;for(short v:a)peak=Math.max(peak,Math.abs((int)v));if(peak>100){int n=frames.incrementAndGet();long now=System.nanoTime();if(n%20==1||now-lastFrame>500_000_000L)System.out.println("UNMUTE_QA_RECEIVE kind="+e.getClass().getSimpleName()+" frames="+n+" peak="+peak);lastFrame=now;}} private void sent(SoundPacketEvent<?> e){var c=e.getReceiverConnection();if(c==null)return;String name=((net.minecraft.server.level.ServerPlayer)c.getPlayer().getPlayer()).getGameProfile().name();String k=e.getClass().getSimpleName()+":"+name;int n=outputs.merge(k,1,Integer::sum);if(n%20==1)System.out.println("UNMUTE_QA_ROUTE "+k+" frames="+n);}
 public void registerEvents(EventRegistration reg){reg.registerEvent(ClientReceiveSoundEvent.EntitySound.class,this::received);reg.registerEvent(ClientReceiveSoundEvent.StaticSound.class,this::received);reg.registerEvent(ClientReceiveSoundEvent.LocationalSound.class,this::received);reg.registerEvent(EntitySoundPacketEvent.class,e->sent(e));reg.registerEvent(StaticSoundPacketEvent.class,e->sent(e));reg.registerEvent(MicrophonePacketEvent.class,e->{if(moderation){e.cancel();System.out.println("UNMUTE_QA_MODERATION_CANCELLED");return;}if(frames.incrementAndGet()%20==1)System.out.println("UNMUTE_QA_SERVER_MIC frames="+frames.get());});reg.registerEvent(ClientVoicechatConnectionEvent.class,e->System.out.println("UNMUTE_QA_VOICE_CONNECTED="+e.isConnected()));}
}
