package io.github.adminddm.unmute;

import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class CustomLanguageScreen extends Screen {
 private final LanguageSelectScreen parent;private final String language;private int page;
 CustomLanguageScreen(LanguageSelectScreen parent){this(parent,null);}
 private CustomLanguageScreen(LanguageSelectScreen parent,String language){super(Component.translatable("unmute.custom.title"));this.parent=parent;this.language=language;}
 private void rebuild(){clearWidgets();init();}
 private Component c(String key,Object...args){return Component.translatable("unmute.custom."+key,args);}
 @Override protected void init(){
   int w=Math.min(330,width-16),x=(width-w)/2,y=26,rows=Math.max(1,(height-90)/24);
   List<CustomModelPack> packs=UnmuteClient.PACKS.custom();
   if(language==null){
     List<String> groups=packs.stream().map(p->p.info.language()).distinct().toList();page=Math.clamp(page,0,Math.max(0,(groups.size()-1)/rows));
     for(String group:groups.subList(Math.min(groups.size(),page*rows),Math.min(groups.size(),(page+1)*rows))){
       String name=Locale.forLanguageTag(group).getDisplayName(Locale.getDefault());
       long count=packs.stream().filter(p->p.info.language().equals(group)).count();
       addRenderableWidget(Button.builder(Component.literal(name+" ("+group+") · "+count),b->minecraft.setScreen(new CustomLanguageScreen(parent,group))).bounds(x,y,w,20).build());y+=24;
     }
   }else{
     List<CustomModelPack> list=packs.stream().filter(p->p.info.language().equals(language)).toList();page=Math.clamp(page,0,Math.max(0,(list.size()-1)/rows));
     for(CustomModelPack p:list.subList(Math.min(list.size(),page*rows),Math.min(list.size(),(page+1)*rows))){
       String label=p.info.name()+" · "+p.info.format()+(UnmuteClient.settings.model()==p.model()?" ✓":"");
       Button select=addRenderableWidget(Button.builder(Component.literal(label),b->{UnmuteClient.chooseModel(p.model());minecraft.setScreen(new UnmuteScreen(parent.parentScreen() instanceof UnmuteScreen u?u.parentScreen():parent.parentScreen()));}).bounds(x,y,w-52,20).build());
       select.active=p.ready();
       addRenderableWidget(Button.builder(Component.literal("×"),b->minecraft.setScreen(new DeletePackScreen(this,p.model()))).bounds(x+w-48,y,48,20).build());y+=24;
     }
   }
   if(language==null)addRenderableWidget(Button.builder(c("import"),b->minecraft.setScreen(new CustomImportScreen(this,null))).bounds(x,height-50,w,20).build());
   addRenderableWidget(Button.builder(Component.literal("<"),b->{page--;rebuild();}).bounds(x,height-24,28,20).build());
   addRenderableWidget(Button.builder(Component.translatable("gui.back"),b->onClose()).bounds(x+32,height-24,w-64,20).build());
   addRenderableWidget(Button.builder(Component.literal(">"),b->{page++;rebuild();}).bounds(x+w-28,height-24,28,20).build());
 }
 @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){super.extractRenderState(g,mx,my,delta);g.centeredText(font,language==null?title:Component.literal(language),width/2,8,0xffffffff);
   if(language==null&&UnmuteClient.PACKS.custom().isEmpty())g.centeredText(font,c("empty"),width/2,height/2-14,0xffaaaaaa);
 }
 @Override public void onClose(){minecraft.setScreen(language==null?parent:new CustomLanguageScreen(parent));}
}
