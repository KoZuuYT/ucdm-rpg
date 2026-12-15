package kmod.com.ucdmrpg.client.mixin;

import kmod.com.ucdmrpg.client.menu.WorldPanel;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.tabs.MenuTabBar;
import net.minecraft.client.gui.components.tabs.TabManager;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A criação de mundo passa a ocupar a coluna da esquerda (com as abas embaixo das opções) e os mundos já criados
 * aparecem ao lado. Todas as opções vanilla continuam funcionando.
 */
@Mixin(CreateWorldScreen.class)
public abstract class CreateWorldScreenMixin extends Screen {
    @Unique
    private static final int UCDM_LEFT = 320;

    @Shadow
    private MenuTabBar tabNavigationBar;

    @Shadow
    @Final
    private TabManager tabManager;

    @Shadow
    @Final
    private HeaderAndFooterLayout layout;

    @Unique
    private WorldPanel ucdmrpg$worlds;

    private CreateWorldScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void ucdmrpg$mundos(CallbackInfo ci) {
        kmod.com.ucdmrpg.client.menu.WorldDecor.reset();
        this.ucdmrpg$worlds = addRenderableWidget(new WorldPanel(this));
        ucdmrpg$arrange();
    }

    @Inject(method = "repositionElements", at = @At("TAIL"))
    private void ucdmrpg$reposicionar(CallbackInfo ci) {
        ucdmrpg$arrange();
    }

    @Unique
    private void ucdmrpg$arrange() {
        // o jogo chama repositionElements dentro do init, antes do painel existir
        if (this.ucdmrpg$worlds == null || this.tabNavigationBar == null) {
            return;
        }
        int margin = 12;
        int left = Math.min(UCDM_LEFT, this.width - margin * 2);
        int bottom = this.height - this.layout.getFooterHeight();

        var tabs = this.tabNavigationBar.children();
        int tabWidth = (left - 16) / Math.max(1, tabs.size());
        int tabsY = bottom - 28;
        for (int i = 0; i < tabs.size(); i++) {
            if (tabs.get(i) instanceof AbstractWidget button) {
                button.setWidth(tabWidth);
                button.setX(margin + 8 + i * tabWidth);
                button.setY(tabsY);
            }
        }
        int head = kmod.com.ucdmrpg.client.menu.WorldDecor.headerHeight();
        kmod.com.ucdmrpg.client.menu.WorldDecor.left = new int[]{margin, margin + 4, left, bottom - margin - 8};
        this.tabManager.setTabArea(new ScreenRectangle(margin + 4, margin + 4 + head, left - 8,
                Math.max(40, tabsY - margin - head - 10)));

        int x = margin + left + 10;
        this.ucdmrpg$worlds.place(x, margin, Math.max(120, this.width - x - margin), bottom - margin - 4);
    }

    @Inject(method = "removed", at = @At("HEAD"), require = 0)
    private void ucdmrpg$liberar(CallbackInfo ci) {
        if (this.ucdmrpg$worlds != null) {
            this.ucdmrpg$worlds.release();
        }
    }
}
