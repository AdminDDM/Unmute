package io.github.adminddm.unmute;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
final class VoicePrefixScreen extends Screen{
 private final Screen parent;private EditBox input;private Button done;
 VoicePrefixScreen(Screen p){super(Component.translatable("unmute.voice_only.title"));parent=p;}
 @Override protected void init(){
  int w=Math.min(240,width-16),x=width/2-w/2,y=height/2-22;
  input=addRenderableWidget(new EditBox(font,x,y,w,20,title));
  input.setMaxLength(16);input.setValue(UnmuteClient.settings.voiceOnlyPrefix);
  addRenderableWidget(Button.builder(Component.translatable("unmute.voice_only.reset"),b->input.setValue("%")).bounds(x,y+24,w,20).build());
  done=addRenderableWidget(Button.builder(Component.translatable("gui.done"),b->onClose()).bounds(x,height-24,w,20).build());
  input.setResponder(value->done.active=VoiceOnlyChat.validPrefix(value));done.active=VoiceOnlyChat.validPrefix(input.getValue());
 }
 @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
  super.extractRenderState(g,mx,my,delta);g.centeredText(font,title,width/2,8,0xffffffff);
  g.centeredText(font,Component.translatable("unmute.voice_only.help"),width/2,height/2-50,0xffdddddd);
  g.centeredText(font,Component.translatable("unmute.voice_only.empty"),width/2,height/2-38,0xffbbbbbb);
  if(!VoiceOnlyChat.validPrefix(input.getValue()))g.centeredText(font,Component.translatable("unmute.voice_only.invalid"),width/2,height/2+26,0xffff8888);
  else if(!input.getValue().isEmpty())g.centeredText(font,Component.translatable("unmute.voice_only.example",input.getValue()),width/2,height/2+26,0xffbbbbbb);
 }
 @Override public void onClose(){
  if(input!=null&&VoiceOnlyChat.validPrefix(input.getValue()))UnmuteClient.settings.voiceOnlyPrefix=input.getValue();
  UnmuteClient.save();minecraft.setScreen(parent);
 }
}
