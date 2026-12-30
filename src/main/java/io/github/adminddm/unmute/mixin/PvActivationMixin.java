package io.github.adminddm.unmute.mixin;
import io.github.adminddm.unmute.PlasmoBridge;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import su.plo.voice.api.client.audio.capture.ClientActivation;
import su.plo.voice.client.audio.capture.VoiceClientActivation;
import java.util.UUID;
@Mixin(value=VoiceClientActivation.class,remap=false)
public abstract class PvActivationMixin{
 @Shadow private boolean active;
 @Shadow private long lastActivation;
 @Inject(method="process",at=@At("HEAD"),cancellable=true,remap=false)
 private void unmute$activation(short[] samples,ClientActivation.Result parent,CallbackInfoReturnable<ClientActivation.Result> cir){
  if(!PlasmoBridge.hasSynthetic())return;
  ClientActivation a=(ClientActivation)(Object)this;UUID target=PlasmoBridge.syntheticTarget();
  if(!a.getId().equals(target)||a.isDisabled()){
   // END could send the current private frame to this other channel: never do that.
   cir.setReturnValue(ClientActivation.Result.NOT_ACTIVATED);
   return;
  }
  active=true;lastActivation=System.currentTimeMillis();cir.setReturnValue(ClientActivation.Result.ACTIVATED);
 }
}
