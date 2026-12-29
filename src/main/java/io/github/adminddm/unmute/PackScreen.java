package io.github.adminddm.unmute;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

final class PackScreen extends Screen {
 private final Screen parent;private volatile String state="";private volatile boolean installing;
 PackScreen(Screen p){super(Component.translatable("unmute.pack.title"));parent=p;}
 @Override protected void init(){int x=width/2-110,y=height/2-5;
  Button install=addRenderableWidget(Button.builder(Component.translatable("unmute.pack.install"),b->{if(installing)return;installing=true;b.active=false;state="unmute.pack.installing";Thread t=new Thread(()->{try{UnmuteClient.PACK.install();UnmuteClient.settings.setupDone=true;UnmuteClient.save();minecraft.execute(()->minecraft.setScreen(new UnmuteScreen(parent)));}catch(Exception e){UnmuteClient.LOG.warn("Could not install voice pack",e);state="unmute.pack.failed";installing=false;minecraft.execute(()->b.active=true);}},"Unmute voice pack installer");t.setDaemon(true);t.start();}).bounds(x,y,220,20).build());install.active=!installing;
  addRenderableWidget(Button.builder(Component.translatable("unmute.pack.later"),b->onClose()).bounds(x,y+26,220,20).build());}
 @Override public void extractRenderState(GuiGraphicsExtractor graphics,int mouseX,int mouseY,float delta){super.extractRenderState(graphics,mouseX,mouseY,delta);graphics.centeredText(font,title,width/2,height/2-55,0xffffffff);graphics.centeredText(font,Component.translatable("unmute.pack.description"),width/2,height/2-35,0xffdddddd);graphics.centeredText(font,Component.translatable("unmute.pack.license"),width/2,height/2-22,0xffaaaaaa);if(!state.isEmpty())graphics.centeredText(font,Component.translatable(state),width/2,height/2+57,0xffffffff);}
 @Override public void onClose(){if(installing)return;UnmuteClient.settings.setupDone=true;UnmuteClient.save();minecraft.setScreen(parent);}
}
