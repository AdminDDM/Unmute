package io.github.adminddm.unmute;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

final class CustomImportScreen extends Screen {
 private final Screen parent;private final CustomFormat format;
 private EditBox name,lang,speaker,model,config;
 private volatile boolean busy;private volatile long received;private volatile String error="";
 private Button start,back;
 CustomImportScreen(Screen parent,CustomFormat format){super(Component.translatable("unmute.custom.import"));this.parent=parent;this.format=format;}
 private Component c(String k,Object...v){return Component.translatable("unmute.custom."+k,v);}
 private EditBox field(int x,int y,int w,String key,String value,int max){
   EditBox e=addRenderableWidget(new EditBox(font,x,y,w,height<180?16:20,c(key)));e.setMaxLength(max);e.setHint(c(key));e.setValue(value);return e;
 }
 @Override protected void init(){
   String nameText=name==null?"":name.getValue(),langText=lang==null?"":lang.getValue(),speakerText=speaker==null?"0":speaker.getValue(),modelText=model==null?"":model.getValue(),configText=config==null?"":config.getValue();
   int w=Math.min(340,width-16),x=(width-w)/2;
   if(format==null){
     int y=Math.max(30,height/2-30);
     for(CustomFormat f:CustomFormat.values()){Button b=addRenderableWidget(Button.builder(Component.literal(f==CustomFormat.PIPER?"Piper (.onnx + .json)":"Kokoro (sherpa-onnx)"),v->minecraft.setScreen(new CustomImportScreen(this,f))).bounds(x,y,w,20).build());b.active=UnmuteClient.PACKS.runtime(f).supported();y+=24;}
   }else{
     int y=height<180?22:26,step=height<180?18:22;
     name=field(x,y,w,"name",nameText,64);y+=step;
     lang=field(x,y,w-100,"language",langText,24);speaker=field(x+w-96,y,96,"speaker",speakerText,4);y+=step;
     model=field(x,y,w-62,"model",modelText,4096);addRenderableWidget(Button.builder(c("browse"),b->browse(model,false)).bounds(x+w-58,y,58,height<180?16:20).build());y+=step;
     config=field(x,y,w-62,format==CustomFormat.PIPER?"config":"folder",configText,4096);
     addRenderableWidget(Button.builder(c("browse"),b->browse(config,format==CustomFormat.KOKORO)).bounds(x+w-58,y,58,height<180?16:20).build());
     start=addRenderableWidget(Button.builder(c("install"),b->start()).bounds(x,height-49,w,20).build());start.active=!busy;
   }
   back=addRenderableWidget(Button.builder(Component.translatable("gui.back"),b->onClose()).bounds(x,height-24,w,20).build());back.active=!busy;
 }
 private void browse(EditBox target,boolean directory){
   if(busy)return;
   try{
     String selected=directory?TinyFileDialogs.tinyfd_selectFolderDialog("Unmute - Kokoro",target.getValue()):TinyFileDialogs.tinyfd_openFileDialog("Unmute - model",target.getValue(),null,null,false);
     if(selected!=null){target.setValue(selected);if(target==model){
       Path p=Path.of(selected);
       if(name.getValue().isBlank())name.setValue(p.getFileName().toString().replaceFirst("\\.onnx$",""));
       Path cfg=Path.of(selected+".json");
       if(format==CustomFormat.PIPER&&Files.isRegularFile(cfg)){config.setValue(cfg.toString());guessLanguage(cfg);}
       if(format==CustomFormat.KOKORO&&p.getParent()!=null)config.setValue(p.getParent().toString());
     }}
   }catch(Exception|LinkageError e){error="unmute.custom.path_hint";}
 }
 private void guessLanguage(Path cfg){
   try{var j=com.google.gson.JsonParser.parseString(Files.readString(cfg)).getAsJsonObject();
     if(lang.getValue().isBlank()&&j.has("language"))lang.setValue(j.getAsJsonObject("language").get("code").getAsString());
   }catch(Exception ignored){}
 }
 @Override public void onFilesDrop(List<Path> files){
   if(busy||format==null)return;
   for(Path p:files){String v=p.toString();
     if(v.endsWith(".onnx"))model.setValue(v);
     else if(v.endsWith(".json")&&format==CustomFormat.PIPER){config.setValue(v);guessLanguage(p);}
     else if(Files.isDirectory(p)&&format==CustomFormat.KOKORO)config.setValue(v);
   }
 }
 private void start(){
   if(busy)return;
   CustomVoice info;Path m,cfg;
   try{
     info=new CustomVoice("custom-"+UUID.randomUUID().toString().replace("-",""),name.getValue().strip(),lang.getValue().strip(),format,Integer.parseInt(speaker.getValue()));
     m=Path.of(model.getValue().strip());cfg=Path.of(config.getValue().strip());if(!Files.isRegularFile(m)||!Files.exists(cfg))throw new IllegalArgumentException();
   }catch(Exception e){error="unmute.custom.invalid";return;}
   busy=true;start.active=back.active=false;received=0;error="";
   Thread worker=new Thread(()->{
     try{CustomModelPack pack=UnmuteClient.PACKS.importVoice(info,m,cfg,bytes->received=bytes);
       minecraft.execute(()->{busy=false;UnmuteClient.chooseModel(pack.model());if(minecraft.screen==this)minecraft.setScreen(parent instanceof CustomImportScreen sub?sub.parent:parent);});
     }catch(Exception|LinkageError e){UnmuteClient.LOG.warn("Custom voice import failed: {}",e.toString());minecraft.execute(()->{busy=false;error="unmute.custom.failed";if(minecraft.screen==this){start.active=back.active=true;}});}
   },"Unmute custom voice import");worker.setDaemon(true);worker.start();
 }
 @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
   super.extractRenderState(g,mx,my,delta);g.centeredText(font,format==null?title:Component.literal(format.toString()),width/2,8,0xffffffff);
   if(format!=null){
     if(busy){long bytes=UnmuteClient.PACKS.runtime(format).bytes();int percent=bytes==0?0:(int)Math.min(100,received*100/bytes);g.centeredText(font,received>0&&percent<100?c("progress",percent):c("testing"),width/2,height-63,0xffffffff);}
     else if(!error.isEmpty())g.centeredText(font,Component.translatable(error),width/2,height-63,0xffff8888);
     else{CustomRuntime rt=UnmuteClient.PACKS.runtime(format);g.centeredText(font,rt.ready()?c("runtime_ready"):c("runtime_size",(rt.bytes()+999999)/1000000),width/2,height-63,0xffbbbbbb);}
   }
 }
 @Override public void onClose(){if(!busy)minecraft.setScreen(parent);}
}
