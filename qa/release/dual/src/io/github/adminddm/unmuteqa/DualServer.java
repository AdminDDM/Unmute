package io.github.adminddm.unmuteqa;
import net.fabricmc.api.DedicatedServerModInitializer;
import su.plo.voice.api.addon.*;
import su.plo.voice.api.addon.annotation.Addon;
import su.plo.voice.api.server.PlasmoVoiceServer;
import su.plo.voice.api.server.event.connection.*;
import su.plo.voice.api.server.event.audio.source.PlayerSpeakEvent;
import su.plo.voice.proto.packets.udp.serverbound.PlayerAudioPacket;
import su.plo.voice.proto.packets.udp.clientbound.SourceAudioPacket;
import su.plo.voice.api.event.EventSubscribe;
import java.util.concurrent.atomic.AtomicInteger;
public final class DualServer implements DedicatedServerModInitializer{
 public void onInitializeServer(){PlasmoVoiceServer.getAddonsLoader().load(new Listener());}
 @Addon(id="unmuteqa-dual-server",name="Unmute QA Server",version="1.0",authors={"QA"},scope=AddonLoaderScope.SERVER)
 public static final class Listener implements AddonInitializer{
  static final AtomicInteger incoming=new AtomicInteger(),outgoing=new AtomicInteger(),speak=new AtomicInteger();
  @Override public void onAddonInitialize(){System.out.println("DUAL_SERVER_ADDON_READY");}
  @Override public void onAddonShutdown(){}
  @EventSubscribe public void in(UdpPacketReceivedEvent e){if(e.getPacket() instanceof PlayerAudioPacket p&&incoming.incrementAndGet()%20==1)System.out.println("DUAL_SERVER_PV_IN "+incoming.get()+" distance="+p.getDistance()+" id="+p.getActivationId()+" bytes="+p.getData().length);}
  @EventSubscribe public void out(UdpPacketSendEvent e){if(e.getPacket() instanceof SourceAudioPacket p&&outgoing.incrementAndGet()%20==1)System.out.println("DUAL_SERVER_PV_OUT "+outgoing.get());}
  @EventSubscribe public void speak(PlayerSpeakEvent e){if(speak.incrementAndGet()%20==1)System.out.println("DUAL_SERVER_PV_SPEAK "+speak.get()+" result="+e.getResult());}
 }
}
