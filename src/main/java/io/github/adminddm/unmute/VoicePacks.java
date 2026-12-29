package io.github.adminddm.unmute;
import java.nio.file.Path;
import java.util.EnumMap;

final class VoicePacks {
 private final EnumMap<VoiceModel,ModelPack> packs=new EnumMap<>(VoiceModel.class);
 VoicePacks(Path root){for(VoiceModel m:VoiceModel.values())packs.put(m,new ModelPack(root,m));}
 ModelPack get(VoiceModel m){return packs.get(m);}
}
