package kmod.com.ucdmrpg.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.tabs.TabNavigationBar;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Na criação de mundo as abas (Jogo, Mundo, Mais) foram levadas para baixo. O jogo só entrega o clique à barra se o
 * mouse estiver sobre a faixa original dela, então aqui vale a posição de cada botão.
 */
@Mixin(TabNavigationBar.class)
public class TabNavigationBarMixin {
    @Inject(method = "isMouseOver", at = @At("HEAD"), cancellable = true)
    private void ucdmrpg$botoesMovidos(double mouseX, double mouseY, CallbackInfoReturnable<Boolean> cir) {
        if (Minecraft.getInstance().gui.screen() instanceof CreateWorldScreen) {
            for (GuiEventListener child : ((TabNavigationBar) (Object) this).children()) {
                if (child.isMouseOver(mouseX, mouseY)) {
                    cir.setReturnValue(true);
                    return;
                }
            }
            cir.setReturnValue(false);
        }
    }
}
