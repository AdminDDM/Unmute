package io.github.adminddm.unmute;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

final class ModelSelectScreen extends Screen {
 private final Screen parent;
 ModelSelectScreen(Screen p){super(Component.translatable("unmute.model.choose"));parent=p;}
 @Override protected void init(){
   int widthButton=Math.min(300,width-26),y=32,x=width/2-widthButton/2;
   for(VoiceModel model:VoiceModel.values()){
     ModelPack pack=UnmuteClient.PACKS.get(model);
     Component label=Component.translatable("unmute."+model.labelKey()).copy().append(" · ").append(Component.translatable(pack.ready()?"unmute.model.installed":pack.downloadable()?"unmute.model.download":"unmute.model.unavailable"));
     Button b=addRenderableWidget(Button.builder(label,bb->{
       if(pack.ready()){UnmuteClient.chooseModel(model);minecraft.setScreen(new UnmuteScreen(parent instanceof UnmuteScreen u?u.parentScreen():parent));}
       else minecraft.setScreen(new PackScreen(this,model));
     }).bounds(x,y,widthButton,20).build());
     b.active=pack.ready()||pack.downloadable();y+=40;
   }
   addRenderableWidget(Button.builder(Component.translatable("gui.back"),b->onClose()).bounds(width/2-100,height-25,200,20).build());
 }
 @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
   super.extractRenderState(g,mx,my,delta);g.centeredText(font,title,width/2,10,0xffffffff);
   int y=55;for(VoiceModel model:VoiceModel.values()){
     g.centeredText(font,Component.translatable("unmute."+model.detailKey()),width/2,y,0xffbbbbbb);y+=40;
   }
 }
 Screen parentScreen(){return parent instanceof UnmuteScreen u?u.parentScreen():parent;}
 @Override public void onClose(){UnmuteClient.settings.setupDone=true;UnmuteClient.save();minecraft.setScreen(parent);}
}
