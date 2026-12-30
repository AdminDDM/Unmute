package io.github.adminddm.unmute.mixin;
import io.github.adminddm.unmute.UnmuteClient;
import net.minecraft.client.gui.screens.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
/** Intercept GUI messages BEFORE vanilla adds recent-chat history, signs a chat
 * packet, or calls ClientPacketListener.sendChat. Only synthesized voice is sent. */
@Mixin(value=ChatScreen.class,priority=2000,remap=false)
public abstract class ChatScreenMixin {
 @Inject(method="handleChatInput",at=@At("HEAD"),cancellable=true,remap=false)
 private void unmute$voiceOnly(String message,boolean remember,CallbackInfo ci){
  String normalized=((ChatScreen)(Object)this).normalizeChatMessage(message);
  if(UnmuteClient.interceptVoiceOnly(normalized))ci.cancel();
 }
}
