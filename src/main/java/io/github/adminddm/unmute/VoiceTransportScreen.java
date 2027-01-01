package io.github.adminddm.unmute;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import java.util.List;
final class VoiceTransportScreen extends Screen{
 private final Screen parent;
 VoiceTransportScreen(Screen parent){super(Component.translatable("unmute.transport.title"));this.parent=parent;}
 private void rebuild(){clearWidgets();init();}
 private String activeKey(){return switch(UnmuteClient.TRANSPORTS.active()){case SIMPLE->"unmute.transport.simple";case PLASMO->"unmute.transport.plasmo";default->"unmute.transport.none";};}
 @Override protected void init(){
  int w=Math.min(260,width-16),x=(width-w)/2,y=height/2-26;
  Settings settings=UnmuteClient.settings;TransportManager manager=UnmuteClient.TRANSPORTS;
  Button backend=addRenderableWidget(Button.builder(Component.translatable("unmute.transport.current",Component.translatable(settings.voiceTransport.key())),b->{
   VoiceTransport[] choices=VoiceTransport.values();settings.voiceTransport=choices[(settings.voiceTransport.ordinal()+1)%choices.length];UnmuteClient.refreshTransport();UnmuteClient.save();rebuild();
  }).bounds(x,y,w,20).build());backend.active=manager.simpleInstalled()&&manager.plasmoInstalled();
  if(manager.plasmoInstalled()){
   List<TransportManager.Target> targets=manager.targets();
   var selected=targets.stream().filter(t->t.name().equals(settings.plasmoActivation)).findFirst();
   Component channel=selected.map(t->net.minecraft.locale.Language.getInstance().has(t.translation())?Component.translatable(t.translation()):Component.literal(t.name())).orElse(Component.literal(settings.plasmoActivation));
   Button target=addRenderableWidget(Button.builder(Component.translatable("unmute.transport.target",channel),b->{
    List<TransportManager.Target> available=manager.targets().stream().filter(TransportManager.Target::enabled).toList();
    if(available.isEmpty())return;
    int index=-1;for(int i=0;i<available.size();i++)if(available.get(i).name().equals(settings.plasmoActivation)){index=i;break;}
    settings.plasmoActivation=available.get((index+1)%available.size()).name();UnmuteClient.controller.clear();UnmuteClient.save();rebuild();
   }).bounds(x,y+24,w,20).build());
   target.active=targets.stream().anyMatch(TransportManager.Target::enabled);
  }
  addRenderableWidget(Button.builder(Component.translatable("gui.done"),b->onClose()).bounds(x,height-24,w,20).build());
 }
 @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
  super.extractRenderState(g,mx,my,delta);g.centeredText(font,title,width/2,8,0xffffffff);
  g.centeredText(font,Component.translatable("unmute.transport.active",Component.translatable(activeKey())),width/2,height/2-42,0xffeeeeee);
  if(UnmuteClient.TRANSPORTS.plasmoInstalled()){
   g.centeredText(font,Component.translatable("unmute.transport.pv_input"),width/2,height/2+23,0xffbbbbbb);
   g.centeredText(font,Component.translatable("unmute.transport.pv_mic"),width/2,height/2+35,0xffbbbbbb);
  }
 }
 @Override public void onClose(){UnmuteClient.save();minecraft.setScreen(parent);}
}
