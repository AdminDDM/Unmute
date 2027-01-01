package io.github.adminddm.unmuteqa;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import de.maxhenkel.voicechat.voice.client.ClientManager;
import su.plo.voice.api.addon.*;
import su.plo.voice.api.addon.annotation.Addon;
import su.plo.voice.api.client.PlasmoVoiceClient;
import su.plo.voice.api.client.event.audio.source.AudioSourceWriteEvent;
import su.plo.voice.api.event.EventSubscribe;
import java.lang.reflect.*;
import java.util.concurrent.atomic.AtomicInteger;
public final class DualClient implements ClientModInitializer{
 static volatile PlasmoVoiceClient pv;
 static final AtomicInteger pvFrames=new AtomicInteger();
 @Addon(id="unmuteqa-dual",name="Unmute QA Dual",version="1.0",authors={"QA"},scope=AddonLoaderScope.CLIENT)
 public static final class PvListener implements AddonInitializer{
  @InjectPlasmoVoice PlasmoVoiceClient client;
  @Override public void onAddonInitialize(){pv=client;System.out.println("DUAL_PV_ADDON_READY");}
  @Override public void onAddonShutdown(){pv=null;}
  static final AtomicInteger captureFrames=new AtomicInteger(),sentFrames=new AtomicInteger();
  @EventSubscribe public void capture(su.plo.voice.api.client.event.audio.capture.AudioCaptureEvent e){if(captureFrames.incrementAndGet()%25==1)System.out.println("DUAL_PV_CAPTURE "+captureFrames.get()+" device="+e.getDevice().getName());}
  @EventSubscribe public void sent(su.plo.voice.api.client.event.connection.UdpClientPacketSendEvent e){if(e.getPacket() instanceof su.plo.voice.proto.packets.udp.serverbound.PlayerAudioPacket&&sentFrames.incrementAndGet()%20==1)System.out.println("DUAL_PV_SENT "+sentFrames.get()+" distance="+((su.plo.voice.proto.packets.udp.serverbound.PlayerAudioPacket)e.getPacket()).getDistance());}
  static final AtomicInteger rx=new AtomicInteger();
  @EventSubscribe public void packet(su.plo.voice.api.client.event.connection.UdpClientPacketReceivedEvent e){if(e.getPacket() instanceof su.plo.voice.proto.packets.udp.clientbound.SourceAudioPacket p&&rx.incrementAndGet()%20==1)System.out.println("DUAL_PV_PACKET_RECEIVED "+rx.get());}
  @EventSubscribe public void received(AudioSourceWriteEvent e){int peak=0;for(short x:e.getSamples())peak=Math.max(peak,Math.abs((int)x));if(peak>100&&pvFrames.incrementAndGet()%20==1)System.out.println("DUAL_PV_RECEIVED frames="+pvFrames.get()+" peak="+peak);}
 }
 private boolean tried,joined,started;private long start;private int stage,ticks;
 public void onInitializeClient(){
  PlasmoVoiceClient.getAddonsLoader().load(new PvListener());
  ClientPlayConnectionEvents.JOIN.register((h,s,c)->{joined=true;de.maxhenkel.voicechat.gui.onboarding.OnboardingManager.finishOnboarding();ClientManager.getPlayerStateManager().setDisabled(false);System.out.println("DUAL_JOINED");});
  ClientTickEvents.END_CLIENT_TICK.register(this::tick);
 }
 static Object read(Object o,String field)throws Exception{Field f=o.getClass().getDeclaredField(field);f.setAccessible(true);return f.get(o);}
 static void set(Object o,String field,Object value)throws Exception{Field f=o.getClass().getDeclaredField(field);f.setAccessible(true);f.set(o,value);}
 static void transport(String name)throws Exception{
  Class<?> u=Class.forName("io.github.adminddm.unmute.UnmuteClient");Field sf=u.getDeclaredField("settings");sf.setAccessible(true);Object s=sf.get(null);
  Field tf=s.getClass().getDeclaredField("voiceTransport");tf.setAccessible(true);tf.set(s,Enum.valueOf((Class)tf.getType(),name));set(s,"plasmoActivation","proximity");
  Method r=u.getDeclaredMethod("refreshTransport");r.setAccessible(true);r.invoke(null);
  Field f=u.getDeclaredField("TRANSPORTS");f.setAccessible(true);Object t=f.get(null);Method active=t.getClass().getDeclaredMethod("active");active.setAccessible(true);System.out.println("DUAL_ACTIVE "+active.invoke(t));
  Field cf=u.getDeclaredField("controller");cf.setAccessible(true);Object ctrl=cf.get(null);Method eligible=ctrl.getClass().getDeclaredMethod("eligible");eligible.setAccessible(true);System.out.println("DUAL_ELIGIBLE "+eligible.invoke(ctrl)+" captureActive="+pv.getAudioCapture().isActive()+" serverMuted="+pv.getAudioCapture().isServerMuted()+" micMuted="+pv.getConfig().getVoice().getMicrophoneDisabled().value()+" disabled="+pv.getConfig().getVoice().getDisabled().value()+" parent="+pv.getActivationManager().getParentActivation().map(a->a.getName()).orElse("none")+" activations="+pv.getActivationManager().getActivations().stream().map(a->a.getName()+":"+a.isDisabled()).toList());
 }
 private void tick(Minecraft c){try{
  if(++ticks%100==0)System.out.println("DUAL_SCREEN "+(c.screen==null?"null":c.screen.getClass().getName()));
  if(!tried&&!joined&&c.screen instanceof TitleScreen){tried=true;String target="127.0.0.1:25579";ConnectScreen.startConnecting(c.screen,c,ServerAddress.parseString(target),new ServerData("QA",target,ServerData.Type.OTHER),false,null);}
  if(!joined||!System.getProperty("unmute.qa.role","receiver").equals("sender"))return;
  if(!started&&pv!=null&&pv.getUdpClientManager().isConnected()&&!ClientManager.getPlayerStateManager().isDisconnected()){
   started=true;start=System.nanoTime();ClientManager.getPlayerStateManager().setMuted(true);pv.getConfig().getVoice().getDisableInputDevice().set(true);pv.getConfig().getVoice().getMicrophoneDisabled().set(false);pv.getConfig().getVoice().getDisabled().set(false);transport("AUTO");
   c.getConnection().sendChat("Привет! Проверяем Simple Voice Chat.");System.out.println("DUAL_SEND_SVC");
  }
  if(!started)return;long elapsed=(System.nanoTime()-start)/1_000_000_000L;
  if(elapsed>=12&&stage==0){stage++;transport("PLASMO");new ChatScreen("",false).handleChatInput("% QA voice only Привет!",true);System.out.println("DUAL_SEND_PV_PRIVATE");}
  if(elapsed>=24&&stage==1){stage++;pv.getConfig().getVoice().getDisabled().set(true);c.getConnection().sendChat("Не должно быть звука");System.out.println("DUAL_SEND_DISABLED");}
  if(elapsed>=33&&stage==2){stage++;pv.getConfig().getVoice().getDisabled().set(false);transport("SIMPLE");c.getConnection().sendChat("Проверяем обратное переключение.");System.out.println("DUAL_SEND_SVC_AGAIN");}
  if(elapsed>=45&&stage==3){stage++;System.out.println("DUAL_DONE");c.stop();}
 }catch(Exception e){e.printStackTrace();System.out.println("DUAL_ERROR");c.stop();}}
}
