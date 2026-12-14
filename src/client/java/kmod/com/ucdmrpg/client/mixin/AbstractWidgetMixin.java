package kmod.com.ucdmrpg.client.mixin;

import kmod.com.ucdmrpg.client.menu.MenuScreens;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Avisa quando o mouse entra em um botão, para tocar o som. */
@Mixin(AbstractWidget.class)
public class AbstractWidgetMixin {
    @Shadow
    protected boolean isHovered;

    @Unique
    private boolean ucdmrpg$wasHovered;

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void ucdmrpg$somAoPassar(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (this.isHovered && !this.ucdmrpg$wasHovered) {
            MenuScreens.hovered((AbstractWidget) (Object) this);
        }
        this.ucdmrpg$wasHovered = this.isHovered;
    }
}
