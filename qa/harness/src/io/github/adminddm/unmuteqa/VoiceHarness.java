package io.github.adminddm.unmuteqa;
import de.maxhenkel.voicechat.api.*;import de.maxhenkel.voicechat.api.events.*;import java.util.concurrent.atomic.AtomicInteger;
public final class VoiceHarness implements VoicechatPlugin {
 static volatile VoicechatServerApi serverApi; static volatile boolean moderation; private final AtomicInteger frames=new AtomicInteger(); public void initialize(VoicechatApi api){if(api instanceof VoicechatServerApi s)serverApi=s;}public String getPluginId(){return "unmuteqa";}
 public void registerEvents(EventRegistration reg){reg.registerEvent(ClientReceiveSoundEvent.class,e->{short[] a=e.getRawAudio();int peak=0;for(short v:a)peak=Math.max(peak,Math.abs((int)v));if(peak>100&&frames.incrementAndGet()%20==1)System.out.println("UNMUTE_QA_RECEIVE frames="+frames.get()+" peak="+peak);});reg.registerEvent(MicrophonePacketEvent.class,e->{if(moderation){e.cancel();System.out.println("UNMUTE_QA_MODERATION_CANCELLED");return;}if(frames.incrementAndGet()%20==1)System.out.println("UNMUTE_QA_SERVER_MIC frames="+frames.get());});reg.registerEvent(ClientVoicechatConnectionEvent.class,e->System.out.println("UNMUTE_QA_VOICE_CONNECTED="+e.isConnected()));}
}
