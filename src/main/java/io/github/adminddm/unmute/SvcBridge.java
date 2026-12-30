package io.github.adminddm.unmute;

import de.maxhenkel.voicechat.api.*;
import de.maxhenkel.voicechat.api.events.*;
import java.util.UUID;
import de.maxhenkel.voicechat.voice.client.ClientManager;

/** Uses SVC's ordinary outgoing audio stream, not custom server audio packets. */
public final class SvcBridge implements VoicechatPlugin {
 private volatile VoicechatClientApi api;
 private UUID group; private SpeechController attached;
 private final SpeechController.Route route=new SpeechController.Route(){
  public boolean connected(){VoicechatClientApi a=api;return a!=null&&!a.isDisconnected();}
  public boolean muted(){VoicechatClientApi a=api;return a!=null&&a.isMuted();}
  public boolean disabled(){VoicechatClientApi a=api;return a!=null&&a.isDisabled();}
  public boolean recordingAllowed(){
   if(!connected())return true;
   // Same permission as Video Clips' own microphone/voice recording.
   try{var client=ClientManager.getClient();return client!=null&&client.getInitializationData()!=null&&client.getInitializationData().allowRecording();}
   catch(RuntimeException|LinkageError unavailable){return false;}
  }
 };
 @Override public String getPluginId(){return "unmute";}
 private void bind(VoicechatClientApi value){api=value;SpeechController c=UnmuteClient.controller;if(c!=null&&c!=attached){attached=c;UnmuteClient.TRANSPORTS.register(TransportManager.Backend.SIMPLE,route);UnmuteClient.refreshTransport();}}
 @Override public void registerEvents(EventRegistration reg){
  reg.registerEvent(ClientVoicechatInitializationEvent.class,e->bind(e.getVoicechat()));
  reg.registerEvent(ClientVoicechatConnectionEvent.class,e->{bind(e.getVoicechat());UnmuteClient.refreshTransport();if(UnmuteClient.controller!=null&&UnmuteClient.TRANSPORTS.active(TransportManager.Backend.SIMPLE))UnmuteClient.controller.clear();group=null;});
  reg.registerEvent(MicrophoneMuteEvent.class,e->{bind(e.getVoicechat());if(!e.isDisabled()&&UnmuteClient.TRANSPORTS.active(TransportManager.Backend.SIMPLE)&&UnmuteClient.controller!=null)UnmuteClient.controller.clear();});
  reg.registerEvent(VoicechatDisableEvent.class,e->{bind(e.getVoicechat());if(e.isDisabled()&&UnmuteClient.TRANSPORTS.active(TransportManager.Backend.SIMPLE)&&UnmuteClient.controller!=null)UnmuteClient.controller.clear();});
  reg.registerEvent(MergeClientSoundEvent.class,e->{bind(e.getVoicechat());SpeechController c=UnmuteClient.controller;Group g=api.getGroup();UUID current=g==null?null:g.getId();boolean changed=!java.util.Objects.equals(group,current);group=current;if(c==null||!UnmuteClient.TRANSPORTS.active(TransportManager.Backend.SIMPLE))return;if(changed){c.clear();return;}if(!route.connected()||route.disabled()||!route.muted())return;short[] frame=c.networkFrame(route);if(frame!=null){e.mergeAudio(frame);if(route.recordingAllowed())VideoClipsCapture.frame(frame); }});
 }
}
