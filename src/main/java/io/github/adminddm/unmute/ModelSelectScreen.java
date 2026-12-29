package io.github.adminddm.unmute;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

final class ModelSelectScreen extends Screen {
 private final Screen parent;
 private final VoiceLanguage language;
 ModelSelectScreen(Screen p){this(p,VoiceLanguage.RUSSIAN);}
 ModelSelectScreen(Screen p,VoiceLanguage language){super(Component.translatable("unmute.model.choose"));parent=p;this.language=language;}
 private int rowStart(){return height<180?23:32;}
 private int rowStep(){return height<180?34:40;}
 @Override protected void init(){
   int widthButton=Math.min(350,width-18),y=rowStart(),x=width/2-widthButton/2;
   for(VoiceModel model:language.models){
     ModelPack pack=UnmuteClient.PACKS.get(model);
     String state=pack.ready()?(UnmuteClient.settings.model()==model?"unmute.model.selected":"unmute.model.installed"):pack.hasData()?"unmute.model.partial":pack.downloadable()?"unmute.model.download":"unmute.model.unavailable";
     Component label=Component.translatable("unmute."+model.labelKey()).copy().withStyle(model==VoiceModel.VOSK?ChatFormatting.GOLD:ChatFormatting.WHITE).append(" · ").append(Component.translatable(state).withStyle(ChatFormatting.WHITE));
     boolean canDelete=pack.hasData();int deleteWidth=canDelete?Math.min(68,widthButton/4):0;
     Button b=addRenderableWidget(Button.builder(label,bb->{
       if(pack.ready()){UnmuteClient.chooseModel(model);minecraft.setScreen(new UnmuteScreen(parentScreen()));}
       else minecraft.setScreen(new PackScreen(this,model));
     }).bounds(x,y,widthButton-(canDelete?deleteWidth+4:0),20).build());
     b.active=(pack.ready()||pack.downloadable())&&!pack.removing();
     if(canDelete){Button del=addRenderableWidget(Button.builder(Component.translatable("unmute.model.delete"),bb->minecraft.setScreen(new DeletePackScreen(this,model))).bounds(x+widthButton-deleteWidth,y,deleteWidth,20).build());del.active=!pack.removing();}
     y+=rowStep();
   }
   addRenderableWidget(Button.builder(Component.translatable("gui.back"),b->onClose()).bounds(width/2-100,height-24,200,20).build());
 }
 @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
   super.extractRenderState(g,mx,my,delta);g.centeredText(font,title,width/2,8,0xffffffff);
   int y=rowStart()+22;for(VoiceModel model:language.models){
     g.centeredText(font,Component.translatable("unmute."+model.detailKey()),width/2,y,model==VoiceModel.VOSK?0xffffd45c:0xffbbbbbb);y+=rowStep();
   }
 }
 Screen parentScreen(){Screen p=parent instanceof LanguageSelectScreen l?l.parentScreen():parent;return p instanceof UnmuteScreen u?u.parentScreen():p;}
 @Override public void onClose(){UnmuteClient.settings.setupDone=true;UnmuteClient.save();minecraft.setScreen(parent);}
}
