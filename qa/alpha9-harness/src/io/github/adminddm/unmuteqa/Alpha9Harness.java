package io.github.adminddm.unmuteqa;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import java.nio.file.*;
import java.util.*;

public final class Alpha9Harness implements ClientModInitializer {
    long start,debug; int stage; Path root;
    public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(this::tick);}
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    static boolean screen(Screen s,String suffix){return s!=null&&s.getClass().getName().endsWith(suffix);}
    static List<Button> buttons(Screen s,String m){return s.children().stream().filter(c->c instanceof Button).map(c->(Button)c).filter(c->c.getMessage().getString().contains(m)).toList();}
    static Button find(Screen s,String m){return buttons(s,m).stream().findFirst().orElseThrow(()->new AssertionError("Missing "+m));}
    static void bounds(Screen s){for(var ch:s.children())if(ch instanceof AbstractWidget w)check(w.getX()>=0&&w.getY()>=0&&w.getX()+w.getWidth()<=s.width&&w.getY()+w.getHeight()<=s.height,"clipped "+w.getMessage().getString());}
    void tick(Minecraft c){try{
        long now=System.nanoTime();if(start==0){start=now;root=Path.of("unmute/voicepacks");}
        check(now-start<90_000_000_000L,"timeout stage="+stage);
        Screen s=c.screen; if(now-debug>3_000_000_000L){debug=now;System.out.println("UNMUTE9_STAGE="+stage+" screen="+(s==null?"null":s.getClass().getName()+" title="+s.getTitle().getString()+" buttons="+s.children().stream().filter(w->w instanceof AbstractWidget).map(w->((AbstractWidget)w).getMessage().getString()).toList()));}
        if(stage==0&&screen(s,"LanguageSelectScreen")){check(!buttons(s,"Russian").isEmpty(),"English locale not loaded");bounds(s);find(s,"Russian").onPress(null);stage=1;System.out.println("UNMUTE9_LANGUAGE_FIRST");return;}
        if(stage==1&&screen(s,"ModelSelectScreen")){bounds(s);check(find(s,"Vosk TTS · balanced").active,"Vosk unavailable");check(find(s,"Dialogs-RU · speed").active,"Dialogs unavailable");check(find(s,"Mat-TTS v3 · quality").active,"Mat unavailable");check(buttons(s,"Delete").size()==3,"delete rows");find(s,"Vosk TTS").onPress(null);stage=2;return;}
        if(stage==2&&screen(s,"UnmuteScreen")){bounds(s);check(find(s,"Model: Vosk").active,"wrong model");check(s.children().stream().filter(w->w instanceof AbstractWidget).map(w->((AbstractWidget)w).getMessage().getString()).anyMatch(x->x.contains("Pitch: +0.5")),"pitch");check(s.children().stream().filter(w->w instanceof AbstractWidget).map(w->((AbstractWidget)w).getMessage().getString()).anyMatch(x->x.contains("Speed: 1.15")),"speed");check(find(s,"Preload: Off").active,"preload is not off by default");find(s,"Preload: Off").onPress(null);check(find(s,"Preload: On").active,"preload toggle did not change");find(s,"Preload: On").onPress(null);find(s,"Model: Vosk").onPress(null);stage=3;System.out.println("UNMUTE9_VOSK_DEFAULTS");return;}
        if(stage==3&&screen(s,"LanguageSelectScreen")){if(buttons(s,"Russian").isEmpty())return;find(s,"Russian").onPress(null);stage=4;return;}
        if(stage==4&&screen(s,"ModelSelectScreen")){buttons(s,"Delete").get(1).onPress(null);stage=5;return;}
        if(stage==5&&screen(s,"DeletePackScreen")){bounds(s);find(s,"Cancel").onPress(null);stage=6;return;}
        if(stage==6&&screen(s,"ModelSelectScreen")){check(Files.exists(root.resolve("vosk-model-tts-ru-0.9-multi")),"cancel removed data");buttons(s,"Delete").get(1).onPress(null);stage=7;return;}
        if(stage==7&&screen(s,"DeletePackScreen")){find(s,"Delete pack").onPress(null);stage=8;return;}
        if(stage==8&&screen(s,"ModelSelectScreen")){check(!Files.exists(root.resolve("vosk-model-tts-ru-0.9-multi"))&&!Files.exists(root.resolve("vosk-model-tts-ru-0.9-multi.zip.part")),"Vosk files remain");check(Files.exists(root.resolve("runtime/onnxruntime-1.20.0.jar")),"shared runtime removed early");check(find(s,"Vosk TTS").getMessage().getString().contains("Download"),"Vosk not downloadable after delete");check(buttons(s,"Delete").size()==2,"delete row still present");System.out.println("UNMUTE9_VOSK_DELETE_AND_CANCEL");buttons(s,"Delete").get(0).onPress(null);stage=9;return;}
        if(stage==9&&screen(s,"DeletePackScreen")){find(s,"Delete pack").onPress(null);stage=10;return;}
        if(stage==10&&screen(s,"ModelSelectScreen")){check(!Files.exists(root.resolve("dialogs-ru-v1"))&&!Files.exists(root.resolve("runtime/onnxruntime-1.20.0.jar")),"last ONNX pack did not clear runtime");check(buttons(s,"Delete").size()==1,"wrong delete rows");buttons(s,"Delete").get(0).onPress(null);stage=11;return;}
        if(stage==11&&screen(s,"DeletePackScreen")){find(s,"Delete pack").onPress(null);stage=12;return;}
        if(stage==12&&screen(s,"ModelSelectScreen")){check(buttons(s,"Delete").isEmpty(),"Mat remains");check(!Files.exists(root.resolve("mat-tts-v3-v1-linux-x64")),"Mat folder remains");check(Files.exists(root.resolve("keep.txt")),"unrelated data removed");System.out.println("UNMUTE9_UI_PASS language, model selection, Vosk settings, confirm/cancel, 3 deletions, shared runtime, unrelated files");stage=13;c.stop();}
    }catch(Throwable e){e.printStackTrace();System.out.println("UNMUTE9_UI_FAIL stage="+stage);c.stop();}}
}
