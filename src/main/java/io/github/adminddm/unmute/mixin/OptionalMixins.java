package io.github.adminddm.unmute.mixin;
import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.*;
import java.util.*;
public final class OptionalMixins implements IMixinConfigPlugin {
 public void onLoad(String p){} public String getRefMapperConfig(){return null;}
 public boolean shouldApplyMixin(String c,String m){if(m.endsWith(".PvCaptureMixin")||m.endsWith(".PvActivationMixin")||m.endsWith(".PvEncodedMixin"))return io.github.adminddm.unmute.PvCompatibility.supported();if(!m.endsWith(".MicThreadMixin"))return true;return FabricLoader.getInstance().getModContainer("voicechat").map(x->x.getMetadata().getVersion().getFriendlyString().startsWith("2.6.28")).orElse(false);}
 public void acceptTargets(Set<String> a,Set<String>b){} public List<String> getMixins(){return null;}
 public void preApply(String t,ClassNode n,String m,IMixinInfo i){}public void postApply(String t,ClassNode n,String m,IMixinInfo i){}
}
