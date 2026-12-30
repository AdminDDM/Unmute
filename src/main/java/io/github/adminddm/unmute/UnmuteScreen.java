package io.github.adminddm.unmute;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.*;
import net.minecraft.network.chat.Component;
import java.util.function.*;
import java.util.Locale;

final class UnmuteScreen extends Screen {
 private final Screen parent;private final Settings s=UnmuteClient.settings;
 UnmuteScreen(Screen parent){super(Component.literal("Unmute"));this.parent=parent;}
 static String languageTag(VoiceModel model,ModelPack pack){
  if(model.custom())return pack instanceof CustomModelPack cp?cp.info.language().split("-",2)[0].toUpperCase(Locale.ROOT):"?";
  return model.english()?"EN":"RU";
 }
 private Component c(String key,Object...args){return Component.translatable("unmute."+key,args);}
 private void rebuild(){clearWidgets();init();}
 private int rowHeight(){return height<210?17:20;}
 private void btn(int x,int y,int w,Component label,Runnable action){addRenderableWidget(Button.builder(label,b->action.run()).bounds(x,y,w,rowHeight()).build());}
 private Component bool(String label, boolean value){return c(label,c(value?"on":"off"));}
 private void slider(int x,int y,int w,String label,double lo,double hi,double val,DoubleConsumer consumer){addRenderableWidget(new AbstractSliderButton(x,y,w,rowHeight(),Component.empty(),(val-lo)/(hi-lo)){
  {updateMessage();} protected void updateMessage(){setMessage(c(label,String.format(Locale.ROOT,label.equals("queue")?"%.0f":label.equals("pitch")?"%+.1f":"%.2f",label.equals("pitch")?Math.round((lo+value*(hi-lo))*2)/2.0:lo+value*(hi-lo))));}protected void applyValue(){consumer.accept(lo+value*(hi-lo));UnmuteClient.save();}});}
 @Override protected void init(){int w=Math.min(152,(width-24)/2),left=width/2-w-3,right=width/2+3,y=24,step=rowHeight()+2;
  addRenderableWidget(new ModelButton(left,y,2*w+6,rowHeight(),c("model.current",UnmuteClient.modelLabel(s.model()).copy().append(" ("+languageTag(s.model(),UnmuteClient.selectedPack())+")")),b->minecraft.setScreen(new LanguageSelectScreen(this))));y+=step;
  btn(left,y,w,bool("enabled",s.enabled),()->{s.enabled=!s.enabled;UnmuteClient.controller.clear();UnmuteClient.controller.prewarm();UnmuteClient.save();rebuild();});
  btn(right,y,w,bool("monitor",s.monitor),()->{s.monitor=!s.monitor;UnmuteClient.controller.clear();UnmuteClient.save();rebuild();});y+=step;
  slider(left,y,w,"pitch",-6,6,s.pitch,v->s.pitch=(float)(Math.round(v*2)/2.0));slider(right,y,w,"speed",.5,2,s.speed,v->s.speed=(float)v);y+=step;
  boolean custom=s.model().custom(), piper=s.model().piper()||custom&&UnmuteClient.selectedPack() instanceof CustomModelPack p&&p.info.format()==CustomFormat.PIPER;
  boolean nativeModel=custom||s.model().piper();
  slider(left,y,w,"volume",0,1,s.volume,v->s.volume=(float)v);
  if(!nativeModel||piper)slider(right,y,w,"variation",0,1.5,s.variation,v->s.variation=(float)v);
  else slider(right,y,w,"queue",1,20,s.queueLimit,v->s.queueLimit=(int)Math.round(v));
  y+=step;
  if(!nativeModel){
   slider(left,y,w,"queue",1,20,s.queueLimit,v->s.queueLimit=(int)Math.round(v));
   btn(right,y,w,bool("preload",s.preload),()->{s.preload=!s.preload;UnmuteClient.controller.prewarm();UnmuteClient.save();rebuild();});y+=step;
   if(s.model().english())btn(left,y,2*w+6,bool("normalize",s.normalize),()->{s.normalize=!s.normalize;UnmuteClient.save();rebuild();});
   else {
    btn(left,y,w,bool("stress",s.autoStress),()->{s.autoStress=!s.autoStress;UnmuteClient.save();rebuild();});
    btn(right,y,w,bool("normalize",s.normalize),()->{s.normalize=!s.normalize;UnmuteClient.save();rebuild();});
   }
  }else if(piper){
   slider(left,y,w,"queue",1,20,s.queueLimit,v->s.queueLimit=(int)Math.round(v));
   btn(right,y,w,bool("normalize",s.normalize),()->{s.normalize=!s.normalize;UnmuteClient.save();rebuild();});
  }else{
   btn(left,y,2*w+6,bool("normalize",s.normalize),()->{s.normalize=!s.normalize;UnmuteClient.save();rebuild();});
  }
  y+=step;
  int full=2*w+6,third=(full-8)/3;
  btn(left,y,third,c("commands"),()->minecraft.setScreen(new CommandScreen(this)));
  btn(left+third+4,y,third,c("voice_only.prefix",s.voiceOnlyPrefix.isEmpty()?c("off"):s.voiceOnlyPrefix),()->minecraft.setScreen(new VoicePrefixScreen(this)));
  btn(left+2*(third+4),y,full-2*(third+4),c("preview"),()->{if(s.model().custom())UnmuteClient.controller.submit(CustomModelPack.sample(((CustomModelPack)UnmuteClient.selectedPack()).info.language()),true);else VoicePreview.play(minecraft,s.model());});
  btn(left,height-rowHeight()-4,w,c("transport.button"),()->minecraft.setScreen(new VoiceTransportScreen(this)));
  btn(right,height-rowHeight()-4,w,Component.translatable("gui.done"),this::onClose);
 }
 @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){super.extractRenderState(g,mx,my,delta);g.centeredText(font,title,width/2,9,0xffffffff); }
 Screen parentScreen(){return parent;}
 @Override public void removed(){VoicePreview.stop(minecraft);super.removed();}
 @Override public void onClose(){UnmuteClient.save();minecraft.setScreen(parent);}
}
