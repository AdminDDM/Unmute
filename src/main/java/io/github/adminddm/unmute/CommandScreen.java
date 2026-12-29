package io.github.adminddm.unmute;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.*;
import net.minecraft.network.chat.Component;
import java.util.*;

final class CommandScreen extends Screen {
 private final Screen parent;private int page;private EditBox command,skip;private String error="";
 CommandScreen(Screen parent){super(Component.translatable("unmute.commands"));this.parent=parent;}
 private void rebuild(){clearWidgets();init();}
 @Override protected void init(){int left=width/2-150;int rows=Math.max(1,(height-100)/24);List<String> keys=new ArrayList<>(UnmuteClient.settings.commands.keySet());page=Math.clamp(page,0,Math.max(0,(keys.size()-1)/rows));
  int y=32;
  for(String key:keys.subList(Math.min(keys.size(),page*rows),Math.min(keys.size(),(page+1)*rows))){int n=UnmuteClient.settings.commands.get(key);addRenderableWidget(Button.builder(Component.literal("/"+key+"  |  "+n),b->{command.setValue(key);skip.setValue(Integer.toString(n));}).bounds(left,y,250,20).build());addRenderableWidget(Button.builder(Component.literal("×"),b->{UnmuteClient.settings.commands.remove(key);UnmuteClient.save();rebuild();}).bounds(left+254,y,46,20).build());y+=24;}
  int bottom=height-60;command=addRenderableWidget(new EditBox(font,left,bottom,154,20,Component.translatable("unmute.command.name")));command.setMaxLength(64);command.setHint(Component.literal("msg"));skip=addRenderableWidget(new EditBox(font,left+158,bottom,42,20,Component.translatable("unmute.command.skip")));skip.setValue("0");skip.setMaxLength(2);
  addRenderableWidget(Button.builder(Component.translatable("unmute.command.add"),b->{String k=Settings.canonical(command.getValue());try{if(!k.matches("[a-z0-9_:.\\-]+")||Settings.sensitive(k))throw new IllegalArgumentException();int val=skip.getValue().isBlank()?0:Integer.parseInt(skip.getValue());UnmuteClient.settings.commands.put(k,Math.clamp(val,0,50));UnmuteClient.save();error="";rebuild();}catch(Exception e){error="unmute.command.invalid";}}).bounds(left+204,bottom,96,20).build());
  addRenderableWidget(Button.builder(Component.literal("<"),b->{page--;rebuild();}).bounds(left,height-25,40,20).build());addRenderableWidget(Button.builder(Component.translatable("gui.done"),b->onClose()).bounds(left+45,height-25,210,20).build());addRenderableWidget(Button.builder(Component.literal(">"),b->{page++;rebuild();}).bounds(left+260,height-25,40,20).build());}
 @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){super.extractRenderState(g,mx,my,delta);g.centeredText(font,title,width/2,8,0xffffffff);g.centeredText(font,Component.translatable("unmute.command.warning"),width/2,20,0xffe6bc79);g.text(font,Component.translatable("unmute.command.name"),width/2-150,height-73,0xffffffff);g.text(font,Component.translatable("unmute.command.skip"),width/2+8,height-73,0xffffffff);if(!error.isEmpty())g.centeredText(font,Component.translatable(error),width/2,height-36,0xffff8888);}
 @Override public void onClose(){UnmuteClient.save();minecraft.setScreen(parent);}
}
