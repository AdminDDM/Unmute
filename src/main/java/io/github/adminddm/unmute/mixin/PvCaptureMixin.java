package io.github.adminddm.unmute.mixin;
import io.github.adminddm.unmute.PlasmoBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import su.plo.config.entry.BooleanConfigEntry;
import su.plo.voice.api.client.audio.device.InputDevice;
import su.plo.voice.client.audio.capture.VoiceAudioCapture;
import java.util.Optional;
@Mixin(value=VoiceAudioCapture.class,remap=false)
public abstract class PvCaptureMixin{
 @Redirect(method="run",at=@At(value="INVOKE",target="Lsu/plo/voice/client/audio/capture/VoiceAudioCapture;getDevice()Ljava/util/Optional;"),remap=false)
 private Optional<InputDevice> unmute$device(VoiceAudioCapture capture){return PlasmoBridge.input(capture.getDevice());}
 @Redirect(method="run",at=@At(value="INVOKE",target="Lsu/plo/voice/api/client/audio/device/InputDevice;read()[S"),remap=false)
 private short[] unmute$read(InputDevice device){return PlasmoBridge.capture(device,device.read());}
 @Redirect(method="run",slice=@Slice(from=@At(value="INVOKE",target="Lsu/plo/voice/client/config/VoiceClientConfig$Voice;getMicrophoneDisabled()Lsu/plo/config/entry/BooleanConfigEntry;"),to=@At(value="INVOKE",target="Lsu/plo/voice/client/config/VoiceClientConfig$Voice;getDisabled()Lsu/plo/config/entry/BooleanConfigEntry;")),at=@At(value="INVOKE",target="Lsu/plo/config/entry/BooleanConfigEntry;value()Ljava/lang/Object;"),remap=false)
 private Object unmute$localMute(BooleanConfigEntry entry){return PlasmoBridge.localMute(entry.value());}
}
