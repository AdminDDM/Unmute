package io.github.adminddm.unmute;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

final class DeletePackScreen extends Screen {
    private final Screen parent;
    private final VoiceModel model;
    private volatile boolean busy,failed;
    private Button delete,cancel;
    DeletePackScreen(Screen parent,VoiceModel model){super(Component.translatable("unmute.delete.title"));this.parent=parent;this.model=model;}
    @Override protected void init(){
        int w=Math.min(220,width-20),x=(width-w)/2,y=height/2+12;
        delete=addRenderableWidget(Button.builder(Component.translatable("unmute.delete.confirm"),b->start()).bounds(x,y,w,20).build());
        cancel=addRenderableWidget(Button.builder(Component.translatable("unmute.delete.cancel"),b->onClose()).bounds(x,y+24,w,20).build());
        delete.active=cancel.active=!busy;
    }
    private void start(){
        if(busy)return;if(model.custom()&&UnmuteClient.settings.model()==model)UnmuteClient.chooseModel(VoiceModel.DIALOGS);busy=true;failed=false;delete.active=cancel.active=false;
        UnmuteClient.controller.removePack(model).whenComplete((ok,error)->minecraft.execute(()->{
            busy=false;
            if(error==null&&Boolean.TRUE.equals(ok)){if(model.custom()&&UnmuteClient.settings.model()==model)UnmuteClient.chooseModel(VoiceModel.DIALOGS);UnmuteClient.settings.modelProfiles.remove(model);UnmuteClient.save();if(minecraft.screen==this)minecraft.setScreen(parent);}
            else {failed=true;UnmuteClient.LOG.warn("Could not fully delete voice pack {}",model,error);if(minecraft.screen==this)delete.active=cancel.active=true;}
        }));
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        super.extractRenderState(g,mx,my,delta);int y=height/2;
        g.centeredText(font,title,width/2,y-58,0xffffffff);
        g.centeredText(font,Component.translatable("unmute.delete.description",UnmuteClient.modelLabel(model)),width/2,y-42,0xffdddddd);
        g.centeredText(font,Component.translatable(model.chatterbox()?"unmute.delete.shared":"unmute.delete.warning"),width/2,y-27,0xffaaaaaa);
        if(busy)g.centeredText(font,Component.translatable("unmute.delete.running"),width/2,y-7,0xffffffff);
        else if(failed)g.centeredText(font,Component.translatable("unmute.delete.failed"),width/2,y-7,0xffff8080);
    }
    @Override public void onClose(){if(!busy)minecraft.setScreen(parent);}
}
