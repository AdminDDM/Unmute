package io.github.adminddm.unmute;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** The primary model selector uses exactly the vanilla nine-sliced button sprites,
 * with a muted red tint on the background only. Vanilla input, narration and text
 * rendering remain unchanged. */
final class ModelButton extends Button {
    private static final Identifier NORMAL=Identifier.withDefaultNamespace("widget/button");
    private static final Identifier HOVER=Identifier.withDefaultNamespace("widget/button_highlighted");
    private static final Identifier DISABLED=Identifier.withDefaultNamespace("widget/button_disabled");
    ModelButton(int x,int y,int width,int height,Component label,OnPress onPress) {
        super(x,y,width,height,label,onPress,DEFAULT_NARRATION);
    }
    static int tint(boolean active,boolean highlighted,float alpha) {
        int rgb=!active?0xaaaaaa:highlighted?0xffa5a5:0xff8f8f;
        return (Math.round(Math.clamp(alpha,0f,1f)*255f)<<24)|rgb;
    }
    @Override protected void extractContents(GuiGraphicsExtractor graphics,int mouseX,int mouseY,float delta) {
        boolean highlighted=isHoveredOrFocused();
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED,!active?DISABLED:highlighted?HOVER:NORMAL,
            getX(),getY(),getWidth(),getHeight(),tint(active,highlighted,alpha));
        extractDefaultLabel(graphics.textRendererForWidget(this,GuiGraphicsExtractor.HoveredTextEffects.NONE));
    }
}
