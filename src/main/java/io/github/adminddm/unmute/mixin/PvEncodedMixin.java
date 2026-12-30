package io.github.adminddm.unmute.mixin;
import io.github.adminddm.unmute.PlasmoBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(targets="su.plo.voice.client.audio.capture.VoiceAudioCapture$EncodedCapture",remap=false)
public abstract class PvEncodedMixin{
 @Inject(method="getMono",at=@At("HEAD"),cancellable=true,remap=false)
 private void unmute$mono(CallbackInfoReturnable<short[]> cir){short[] pcm=PlasmoBridge.encoded(false);if(pcm!=null)cir.setReturnValue(pcm);}
 @Inject(method="getStereo",at=@At("HEAD"),cancellable=true,remap=false)
 private void unmute$stereo(CallbackInfoReturnable<short[]> cir){short[] pcm=PlasmoBridge.encoded(true);if(pcm!=null)cir.setReturnValue(pcm);}
}
