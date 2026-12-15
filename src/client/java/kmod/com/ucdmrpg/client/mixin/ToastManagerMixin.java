package kmod.com.ucdmrpg.client.mixin;

import kmod.com.ucdmrpg.client.hud.RpgHud;
import net.minecraft.client.gui.components.toasts.RecipeToast;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.gui.components.toasts.TutorialToast;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Quem já tem personagem não vê o tutorial nem os avisos de receita do jogo: eles brigam com o HUD do mod
 * (as dicas de verdade vêm do guia inicial do UCDM).
 */
@Mixin(ToastManager.class)
public class ToastManagerMixin {
    @Inject(method = "addToast", at = @At("HEAD"), cancellable = true)
    private void ucdmrpg$semAvisosDoJogo(Toast toast, CallbackInfo ci) {
        if ((toast instanceof TutorialToast || toast instanceof RecipeToast) && RpgHud.active()) {
            ci.cancel();
        }
    }
}
