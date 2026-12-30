package io.github.adminddm.unmute;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

final class LanguageSelectScreen extends Screen {
    private final Screen parent;
    LanguageSelectScreen(Screen parent){super(Component.translatable("unmute.language.choose"));this.parent=parent;}
    @Override protected void init(){
        int w=Math.min(240,width-16),y=Math.max(26,height/2-36);
        for(VoiceLanguage language:VoiceLanguage.values()){
            addRenderableWidget(Button.builder(Component.translatable(language.labelKey()),b->minecraft.setScreen(new ModelSelectScreen(this,language))).bounds((width-w)/2,y,w,20).build());y+=24;
        }
        addRenderableWidget(Button.builder(Component.translatable("unmute.custom.title"),b->minecraft.setScreen(new CustomLanguageScreen(this))).bounds((width-w)/2,y,w,20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.back"),b->onClose()).bounds((width-w)/2,height-24,w,20).build());
    }
    Screen parentScreen(){return parent;}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){super.extractRenderState(g,mx,my,delta);g.centeredText(font,title,width/2,10,0xffffffff);}
    @Override public void onClose(){UnmuteClient.settings.setupDone=true;UnmuteClient.save();minecraft.setScreen(parent);}
}
