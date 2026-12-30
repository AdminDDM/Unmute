package io.github.adminddm.unmute;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Small, pre-rendered voice examples delivered by the base mod. Only local
 * Minecraft UI audio: no voice pack, synthesis work, voice-chat route or
 * selected-model changes. At most one example can be playing. */
final class VoicePreview {
    private static SimpleSoundInstance playing;
    private VoicePreview(){}
    static void play(Minecraft client,VoiceModel model){
        if(model.custom())return;
        play(client.getSoundManager(),model);
    }
    static void play(SoundManager sounds,VoiceModel model){
        stop(sounds);
        playing=SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(
            Identifier.fromNamespaceAndPath("unmute",model.previewPath())),1f,1f);
        sounds.play(playing);
    }
    static void stop(Minecraft client){
        if(playing!=null)stop(client.getSoundManager());
    }
    static void stop(SoundManager sounds){
        if(playing!=null){sounds.stop(playing);playing=null;}
    }
}
