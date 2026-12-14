package kmod.com.ucdmrpg.client.mixin;

import kmod.com.ucdmrpg.client.menu.LoadingArt;
import kmod.com.ucdmrpg.client.menu.UcdmTitleScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Recarregar pacotes de recursos (e sombreadores): a nossa tela no lugar da vermelha da Mojang. No carregamento
 * inicial do jogo fica a original, porque ali as texturas do mod ainda não existem.
 */
@Mixin(LoadingOverlay.class)
public class LoadingOverlayMixin {
    @Shadow
    @Final
    private boolean fadeIn;

    @Shadow
    private float currentProgress;

    @Shadow
    private long fadeOutStart;

    @Shadow
    private long fadeInStart;

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void ucdmrpg$recarregando(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (!UcdmTitleScreen.gameStarted()) {
            return;
        }
        long now = Util.getMillis();
        float alpha = 1;
        if (this.fadeOutStart > -1) {
            alpha = 1 - Mth.clamp((now - this.fadeOutStart) / 1000f, 0, 1);
        } else if (this.fadeIn && this.fadeInStart > -1) {
            alpha = Mth.clamp((now - this.fadeInStart) / 500f, 0, 1);
        }
        LoadingArt.draw(g, I18n.get("menu.ucdmrpg.reloading"), this.currentProgress, alpha);
    }
}
