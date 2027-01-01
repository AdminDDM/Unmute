package io.github.adminddm.unmute.mixin;
import de.maxhenkel.voicechat.voice.client.MicThread;
import de.maxhenkel.voicechat.voice.client.MicrophoneException;
import de.maxhenkel.voicechat.voice.client.microphone.*;
import io.github.adminddm.unmute.SilentMic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Compatible SVC builds exit its microphone thread entirely when no device can open.
 * Supply silence only in that case, preserving its normal 20 ms frames, mute/disable checks,
 * encoder, group routing and server moderation. Never activate real recording. */
@Mixin(value=MicThread.class,remap=false)
public abstract class MicThreadMixin {
 @Redirect(method="getMic",at=@At(value="INVOKE",target="Lde/maxhenkel/voicechat/voice/client/microphone/MicrophoneManager;createMicrophone()Lde/maxhenkel/voicechat/voice/client/microphone/Microphone;",remap=false),remap=false)
 private Microphone unmute$allowNoDevice()throws MicrophoneException{try{return MicrophoneManager.createMicrophone();}catch(MicrophoneException noDevice){SilentMic fallback=new SilentMic();fallback.open();return fallback;}}
}
