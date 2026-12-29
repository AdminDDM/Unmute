package io.github.adminddm.unmute;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import java.util.concurrent.atomic.AtomicBoolean;

final class PackScreen extends Screen {
    private final Screen parent;
    private volatile String state="";
    private volatile long received;
    private static final AtomicBoolean installing=new AtomicBoolean();
    private Button installButton,laterButton;
    PackScreen(Screen p){super(Component.translatable("unmute.pack.title"));parent=p;}
    @Override protected void init(){
        int x=width/2-110,y=height/2-5;
        installButton=addRenderableWidget(Button.builder(Component.translatable("unmute.pack.install"),b->start()).bounds(x,y,220,20).build());
        laterButton=addRenderableWidget(Button.builder(Component.translatable("unmute.pack.later"),b->onClose()).bounds(x,y+26,220,20).build());
        buttons(!installing.get());
    }
    private void buttons(boolean enabled){installButton.active=enabled;laterButton.active=enabled;}
    private void start(){
        if(!installing.compareAndSet(false,true))return;
        buttons(false);state="runtime";received=0;
        Thread worker=new Thread(()->{
            try{
                UnmuteClient.PACK.install((step,count)->{received=count;state=step;});
                minecraft.execute(()->{
                    UnmuteClient.settings.setupDone=true;UnmuteClient.save();
                    installing.set(false);
                    if(minecraft.screen==this)minecraft.setScreen(new UnmuteScreen(parent));
                });
            }catch(Exception e){
                UnmuteClient.LOG.warn("Could not install voice pack",e);
                state="failed";installing.set(false);
                minecraft.execute(()->{if(minecraft.screen==this)buttons(true);});
            }
        },"Unmute voice pack installer");
        worker.setDaemon(true);worker.start();
    }
    @Override public void extractRenderState(GuiGraphicsExtractor graphics,int mouseX,int mouseY,float delta){
        super.extractRenderState(graphics,mouseX,mouseY,delta);
        int middle=height/2;
        graphics.centeredText(font,title,width/2,middle-65,0xffffffff);
        graphics.centeredText(font,Component.translatable("unmute.pack.description"),width/2,middle-48,0xffdddddd);
        graphics.centeredText(font,Component.translatable("unmute.pack.license"),width/2,middle-35,0xffaaaaaa);
        graphics.centeredText(font,Component.translatable("unmute.pack.size"),width/2,middle-22,0xffaaaaaa);
        String stage=state;
        long total=stage.equals("runtime")?ModelPack.RUNTIME_BYTES:stage.equals("model")?ModelPack.MODEL_BYTES:0;
        if(total>0){
            int percent=(int)Math.clamp(received*100/total,0,100);
            graphics.centeredText(font,Component.translatable("unmute.pack."+stage,percent),width/2,middle+52,0xffffffff);
            int x=width/2-100,y=middle+65;
            graphics.fill(x,y,x+200,y+5,0xff424242);
            graphics.fill(x,y,x+percent*2,y+5,0xff50aab0);
        }else if(!stage.isEmpty())graphics.centeredText(font,Component.translatable("unmute.pack."+stage),width/2,middle+52,0xffffffff);
    }
    @Override public void onClose(){
        if(installing.get())return;
        UnmuteClient.settings.setupDone=true;UnmuteClient.save();minecraft.setScreen(parent);
    }
}
