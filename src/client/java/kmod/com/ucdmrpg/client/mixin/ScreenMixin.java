package kmod.com.ucdmrpg.client.mixin;

import kmod.com.ucdmrpg.client.menu.LoadingArt;
import kmod.com.ucdmrpg.client.menu.MenuScreens;
import kmod.com.ucdmrpg.client.menu.MenuTransition;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fundo e moldura do UCDM nas telas de menu. */
@Mixin(Screen.class)
public class ScreenMixin {
    @Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
    private void ucdmrpg$fundo(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (MenuScreens.background((Screen) (Object) this, g)) {
            ci.cancel();
        }
    }

    @Inject(method = "extractBackground", at = @At("TAIL"))
    private void ucdmrpg$moldura(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        MenuScreens.overlay((Screen) (Object) this, g);
    }

    @Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At("TAIL"))
    private void ucdmrpg$fade(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        LoadingArt.cover((Screen) (Object) this, g);
        MenuTransition.draw(g);
    }
}
