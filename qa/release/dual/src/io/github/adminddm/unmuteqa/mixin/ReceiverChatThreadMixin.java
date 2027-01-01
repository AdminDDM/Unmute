package io.github.adminddm.unmuteqa.mixin;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import de.maxhenkel.voicechat.voice.client.ChatUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
/** QA-ONLY: when a client has no physical microphone, upstream SVC emits a
 * chat notice from its worker thread; 26.4's glyph upload invokes GL without
 * a context. Schedule that display-only notice on the render thread.
 * Does not touch capture, receive, decode, packets or audio. */
@Mixin(value=ChatUtils.class,remap=false)
public abstract class ReceiverChatThreadMixin{
 @Inject(method="sendPlayerMessage",at=@At("HEAD"),cancellable=true,remap=false)
 private static void unmuteqa$mainThread(Component message,CallbackInfo ci){
  Minecraft mc=Minecraft.getInstance();
  if(!mc.isSameThread()){ci.cancel();mc.execute(()->ChatUtils.sendPlayerMessage(message));}
 }
}
