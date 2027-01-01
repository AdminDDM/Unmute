package io.github.adminddm.unmute;
import su.plo.voice.api.addon.*;
import su.plo.voice.api.addon.annotation.Addon;
import su.plo.voice.api.client.PlasmoVoiceClient;
import su.plo.voice.api.client.audio.capture.*;
import su.plo.voice.api.client.audio.device.*;
import su.plo.voice.api.client.connection.ServerInfo;
import su.plo.voice.api.client.event.audio.capture.*;
import su.plo.voice.api.client.event.socket.UdpClientClosedEvent;
import su.plo.voice.api.event.EventSubscribe;
import javax.sound.sampled.AudioFormat;
import java.util.*;

/** Adapter feeding the normal Plasmo Voice capture/activation/encoder path.
 * Plasmo servers reject audio when the client's normal microphone mute is on.
 * Use its separate Disable Input Device setting to suppress hardware capture
 * without falsifying the server-visible microphone state. Global mute,
 * disable, permissions, distance and activation checks remain intact. */
@Addon(id="unmute",name="Unmute",version="0.1.0-rc.2",authors={"rolano"},scope=AddonLoaderScope.CLIENT)
public final class PlasmoBridge implements AddonInitializer{
 @InjectPlasmoVoice private PlasmoVoiceClient client;
 private static volatile PlasmoBridge instance;
 private static final ThreadLocal<Frame> FRAME=new ThreadLocal<>();
 private record Frame(UUID activation,short[] mono){}
 private PvSilentInput clock;
 private final SpeechController.Route route=new SpeechController.Route(){
  public boolean connected(){return client!=null&&client.getUdpClientManager().isConnected()&&client.getServerInfo().isPresent();}
  public boolean muted(){return client!=null&&client.getConfig().getVoice().getDisableInputDevice().value()&&!client.getConfig().getVoice().getMicrophoneDisabled().value();}
  public boolean disabled(){return client==null||client.getConfig().getVoice().getDisabled().value()||client.getAudioCapture().isServerMuted()||target().filter(a->!a.isDisabled()).isEmpty();}
  public boolean recordingAllowed(){return !connected()||!disabled();}
 };
 static void load(){if(!PvCompatibility.supported()){UnmuteClient.LOG.warn("Plasmo Voice capture API changed; voice bridge disabled safely");return;}PlasmoVoiceClient.getAddonsLoader().load(new PlasmoBridge());}
 @Override public void onAddonInitialize(){
  instance=this; // Plasmo registers annotated listeners after addon initialization.
  UnmuteClient.TRANSPORTS.register(TransportManager.Backend.PLASMO,route);
  UnmuteClient.TRANSPORTS.targetProvider(this::targets);UnmuteClient.refreshTransport();
 }
 @Override public void onAddonShutdown(){clear();if(clock!=null)clock.close();client=null;if(instance==this)instance=null;UnmuteClient.refreshTransport();}
 private Optional<ClientActivation> target(){
  Settings settings=UnmuteClient.settings;if(settings==null||client==null)return Optional.empty();
  return client.getActivationManager().getActivationByName(settings.plasmoActivation);
 }
 private List<TransportManager.Target> targets(){
  if(client==null)return List.of();
  return client.getActivationManager().getActivations().stream()
   .filter(a->!a.getTranslation().equals("pv.activation.parent"))
   .map(a->new TransportManager.Target(a.getName(),a.getTranslation(),!a.isDisabled()))
   .sorted(Comparator.comparing((TransportManager.Target t)->!t.name().equals("proximity")).thenComparing(TransportManager.Target::name)).toList();
 }
 private void clear(){if(UnmuteClient.TRANSPORTS.active(TransportManager.Backend.PLASMO)&&UnmuteClient.controller!=null)UnmuteClient.controller.clear();}
 @EventSubscribe public void disconnected(UdpClientClosedEvent event){clear();UnmuteClient.refreshTransport();}
 @EventSubscribe public void activationRemoved(ClientActivationUnregisteredEvent event){clear();}
 @EventSubscribe public void activationAdded(ClientActivationRegisteredEvent event){clear();}
 private boolean selected(){return UnmuteClient.TRANSPORTS.active(TransportManager.Backend.PLASMO);}
 private boolean canSend(){return selected()&&route.connected()&&route.muted()&&!route.disabled();}
 // Called from capture.run only, not from initialization or shutdown; no device manager changes.
 public static Optional<InputDevice> input(Optional<InputDevice> actual){
  PlasmoBridge b=instance;if(b==null||!b.canSend())return actual;
  Optional<ServerInfo> server=b.client.getServerInfo();
  if(server.isEmpty())return actual;
  AudioFormat format=server.get().getVoiceInfo().createFormat(b.client.getConfig().getVoice().getStereoCapture().value());
  if(b.clock==null||!b.clock.isOpen()||!b.clock.getFormat().matches(format)){if(b.clock!=null)b.clock.close();b.clock=new PvSilentInput(format);}
  return Optional.of(b.clock);
 }
 public static short[] capture(InputDevice device,short[] original){
  FRAME.remove();PlasmoBridge b=instance;
  if(original==null||b==null||!b.canSend()||UnmuteClient.controller==null)return original;
  ClientActivation target=b.target().orElse(null);if(target==null||target.isDisabled())return original;
  // Let PV flush any previous physical/other-channel stream before the first
  // synthetic frame. Never complete another channel with the private audio.
  if(b.client.getActivationManager().getActivations().stream().anyMatch(a->a.isActive()&&!a.getId().equals(target.getId())))return original;
  short[] pcm=UnmuteClient.controller.networkFrame(b.route);if(pcm==null)return original;
  int count=Math.round(device.getFormat().getSampleRate()/50f);
  if(count<=0||count>3840)return original;
  short[] mono=resizeFrame(pcm,count);
  FRAME.set(new Frame(target.getId(),mono));
  if(b.route.recordingAllowed())VideoClipsCapture.frame(pcm);
  return channels(mono,device.getFormat().getChannels()==2);
 }
 static short[] resizeFrame(short[] samples,int count){
  if(samples.length==count)return samples.clone();
  short[] result=new short[count];
  for(int i=0;i<count;i++){double pos=i*(samples.length/(double)count);int j=Math.min(samples.length-1,(int)pos);result[i]=(short)Math.round(samples[j]+(samples[Math.min(j+1,samples.length-1)]-samples[j])*(pos-j));}
  return result;
 }
 static short[] channels(short[] mono,boolean stereo){
  if(!stereo)return mono.clone();short[] out=new short[mono.length*2];for(int i=0;i<mono.length;i++){out[i*2]=mono[i];out[i*2+1]=mono[i];}return out;
 }
 public static Object localMute(Object value){
  PlasmoBridge b=instance;if(b==null||!b.selected())return value;
  // Only a synthetic frame is allowed while hardware input is disabled.
  // Never lift the user's actual microphone mute (the server also enforces it).
  if(FRAME.get()!=null&&b.canSend())return Boolean.FALSE;
  if(b.client.getConfig().getVoice().getDisableInputDevice().value())return Boolean.TRUE;
  return value;
 }
 public static UUID syntheticTarget(){Frame f=FRAME.get();PlasmoBridge b=instance;return f!=null&&b!=null&&b.canSend()?f.activation():null;}
 public static boolean hasSynthetic(){return FRAME.get()!=null;}
 public static short[] encoded(boolean stereo){Frame f=FRAME.get();return f==null?null:channels(f.mono(),stereo);}
}
