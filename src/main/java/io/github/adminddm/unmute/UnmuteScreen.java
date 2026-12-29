package io.github.adminddm.unmute;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.*;
import net.minecraft.network.chat.Component;
import java.util.function.*;
import java.util.Locale;

final class UnmuteScreen extends Screen {
 private final Screen parent;private final Settings s=UnmuteClient.settings;
 private static final String[] VOICES={"masha","sveta","dima"};
 private static final String[] EMOTIONS={"neutral","happy","surprise","arrogance","yawn","fear","laughing","whisper","disgust","angry","sad","tongue_twister","poem"};
 UnmuteScreen(Screen parent){super(Component.literal("Unmute"));this.parent=parent;}
 private Component c(String key,Object...args){return Component.translatable("unmute."+key,args);}
 private void rebuild(){clearWidgets();init();}
 private void btn(int x,int y,int w,Component label,Runnable action){addRenderableWidget(Button.builder(label,b->action.run()).bounds(x,y,w,20).build());}
 private Component bool(String label, boolean value){return c(label,c(value?"on":"off"));}
 private void slider(int x,int y,int w,String label,double lo,double hi,double val,DoubleConsumer consumer){addRenderableWidget(new AbstractSliderButton(x,y,w,20,Component.empty(),(val-lo)/(hi-lo)){
  {updateMessage();} protected void updateMessage(){setMessage(c(label,String.format(Locale.ROOT,label.equals("queue")?"%.0f":"%.2f",lo+value*(hi-lo))));}protected void applyValue(){consumer.accept(lo+value*(hi-lo));UnmuteClient.save();}});}
 @Override protected void init(){int w=Math.min(152,(width-24)/2),left=width/2-w-3,right=width/2+3,y=34;
  btn(left,y,w,bool("enabled",s.enabled),()->{s.enabled=!s.enabled;UnmuteClient.controller.clear();UnmuteClient.save();rebuild();});
  btn(right,y,w,bool("monitor",s.monitor),()->{s.monitor=!s.monitor;UnmuteClient.controller.clear();UnmuteClient.save();rebuild();});y+=24;
  btn(left,y,w,c("voice",c("voice."+VOICES[s.speaker])),()->{s.speaker=(s.speaker+1)%3;UnmuteClient.save();rebuild();});
  btn(right,y,w,c("emotion",c("emotion."+EMOTIONS[s.emotion])),()->{s.emotion=(s.emotion+1)%13;UnmuteClient.save();rebuild();});y+=24;
  slider(left,y,w,"speed",.5,2,s.speed,v->s.speed=(float)v);slider(right,y,w,"volume",0,1,s.volume,v->s.volume=(float)v);y+=24;
  slider(left,y,w,"variation",0,1.5,s.variation,v->s.variation=(float)v);slider(right,y,w,"queue",1,20,s.queueLimit,v->s.queueLimit=(int)Math.round(v));y+=24;
  btn(left,y,w,bool("stress",s.autoStress),()->{s.autoStress=!s.autoStress;UnmuteClient.save();rebuild();});btn(right,y,w,bool("normalize",s.normalize),()->{s.normalize=!s.normalize;UnmuteClient.save();rebuild();});y+=24;
  btn(left,y,w,c("commands"),()->minecraft.setScreen(new CommandScreen(this)));btn(right,y,w,c(UnmuteClient.PACK.ready()?"preview":"pack.install"),()->{if(!UnmuteClient.PACK.ready())minecraft.setScreen(new PackScreen(this));else{UnmuteClient.controller.clear();UnmuteClient.controller.submit("Привет! Ты где сейчас? Я возле портала.",true);}});
  btn(width/2-100,height-25,200,Component.translatable("gui.done"),this::onClose);
 }
 @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){super.extractRenderState(g,mx,my,delta);g.centeredText(font,title,width/2,12,0xffffffff);}
 @Override public void onClose(){UnmuteClient.save();minecraft.setScreen(parent);}
}
