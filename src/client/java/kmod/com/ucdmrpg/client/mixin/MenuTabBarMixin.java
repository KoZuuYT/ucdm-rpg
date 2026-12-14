package kmod.com.ucdmrpg.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.tabs.MenuTabBar;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Na tela de mundos as abas ficam embaixo das opções: desenha só os botões, sem a faixa de cabeçalho. */
@Mixin(MenuTabBar.class)
public class MenuTabBarMixin {
    @Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true)
    private void ucdmrpg$soBotoes(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (Minecraft.getInstance().gui.screen() instanceof CreateWorldScreen) {
            for (var child : ((MenuTabBar) (Object) this).children()) {
                if (child instanceof Renderable button) {
                    button.extractRenderState(g, mouseX, mouseY, partialTick);
                }
            }
            ci.cancel();
        }
    }
}
