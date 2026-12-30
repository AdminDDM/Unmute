package io.github.adminddm.unmute;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

final class ModelSelectScreen extends Screen {
 private final Screen parent;
 private final VoiceLanguage language;
 private int page;
 private int perPage(){int noNav=Math.max(1,(height-rowStart()-28)/rowStep());return language.models.size()<=noNav?noNav:Math.max(1,(height-rowStart()-54)/rowStep());}
 private int pages(){return Math.max(1,(language.models.size()+perPage()-1)/perPage());}
 private java.util.List<VoiceModel> visibleModels(){int first=Math.min(page,pages()-1)*perPage();return language.models.subList(first,Math.min(language.models.size(),first+perPage()));}
 private void showPage(int next){page=Math.clamp(next,0,pages()-1);VoicePreview.stop(minecraft);clearWidgets();init();}
 ModelSelectScreen(Screen p){this(p,VoiceLanguage.RUSSIAN);}
 ModelSelectScreen(Screen p,VoiceLanguage language){super(Component.translatable("unmute.model.choose"));parent=p;this.language=language;}
 private int rowStart(){return height<180?23:32;}
 private int rowStep(){return height<180?45:50;}
 private String status(VoiceModel model,ModelPack pack){return pack.ready()?(UnmuteClient.settings.model()==model?"unmute.model.selected":"unmute.model.installed"):pack.hasData()?"unmute.model.partial":pack.downloadable()?"unmute.model.download":"unmute.model.unavailable";}
 @Override protected void init(){
   page=Math.min(page,pages()-1);
   int widthButton=Math.min(420,width-18),y=rowStart(),x=width/2-widthButton/2;
   for(VoiceModel model:visibleModels()){
     ModelPack pack=UnmuteClient.PACKS.get(model);
     String state=status(model,pack);
     Component label=Component.translatable("unmute."+model.labelKey()).copy().withStyle(ChatFormatting.WHITE);
     boolean canDelete=pack.hasData();
     int deleteWidth=canDelete?Math.min(68,widthButton/5):0;
     int previewWidth=Math.min(94,widthButton/4);
     int modelWidth=widthButton-previewWidth-4-(canDelete?deleteWidth+4:0);
     Button b=addRenderableWidget(Button.builder(label,bb->{
       if(pack.ready()){UnmuteClient.chooseModel(model);minecraft.setScreen(new UnmuteScreen(parentScreen()));}
       else minecraft.setScreen(new PackScreen(this,model));
     }).bounds(x,y,modelWidth,20).tooltip(Tooltip.create(Component.translatable(state))).build());
     b.active=(pack.ready()||pack.downloadable())&&!pack.removing();
     Component preview=Component.translatable("unmute.model.preview");
     Component previewLabel=font.width(preview)+8<=previewWidth?preview:Component.literal("▶");
     addRenderableWidget(Button.builder(previewLabel,bb->VoicePreview.play(minecraft,model))
         .bounds(x+modelWidth+4,y,previewWidth,20).tooltip(Tooltip.create(preview)).build());
     if(canDelete){Button del=addRenderableWidget(Button.builder(Component.translatable("unmute.model.delete"),bb->minecraft.setScreen(new DeletePackScreen(this,model))).bounds(x+widthButton-deleteWidth,y,deleteWidth,20).build());del.active=!pack.removing();}
     y+=rowStep();
   }
   if(pages()>1){
     int navY=height-48;
     Button prev=addRenderableWidget(Button.builder(Component.literal("<"),b->showPage(page-1)).bounds(width/2-100,navY,40,20).build());prev.active=page>0;
     Button next=addRenderableWidget(Button.builder(Component.literal(">"),b->showPage(page+1)).bounds(width/2+60,navY,40,20).build());next.active=page+1<pages();
   }
   addRenderableWidget(Button.builder(Component.translatable("gui.back"),b->onClose()).bounds(width/2-100,height-24,200,20).build());
 }
 @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
   super.extractRenderState(g,mx,my,delta);g.centeredText(font,title,width/2,8,0xffffffff);
   if(pages()>1)g.centeredText(font,Component.translatable("unmute.page",page+1,pages()),width/2,height-42,0xffeeeeee);
   int y=rowStart();for(VoiceModel model:visibleModels()){
     g.centeredText(font,Component.translatable("unmute."+model.detailKey()),width/2,y+22,0xffbbbbbb);
     Component info=Component.translatable(status(model,UnmuteClient.PACKS.get(model))).copy()
       .append(" · ").append(Component.translatable("unmute."+model.diskKey()));
     g.centeredText(font,info,width/2,y+32,0xffaaaaaa);y+=rowStep();
   }
 }
 Screen parentScreen(){Screen p=parent instanceof LanguageSelectScreen l?l.parentScreen():parent;return p instanceof UnmuteScreen u?u.parentScreen():p;}
 @Override public void removed(){VoicePreview.stop(minecraft);super.removed();}
 @Override public void onClose(){UnmuteClient.settings.setupDone=true;UnmuteClient.save();minecraft.setScreen(parent);}
}
