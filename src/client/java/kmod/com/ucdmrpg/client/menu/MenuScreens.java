package kmod.com.ucdmrpg.client.menu;

import kmod.com.ucdmrpg.menu.MenuLayout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.sounds.SoundEvents;

/** Leva o visual do menu principal para as outras telas de menu do jogo. */
public final class MenuScreens {
    private MenuScreens() {
    }

    private static MenuLayout layout() {
        var window = Minecraft.getInstance().getWindow();
        return MenuLayout.of(window.getWidth(), window.getHeight());
    }

    /** Menu do jogo (pausa, opções, mundos, servidores...). Inventários e afins ficam como são. */
    private static boolean isMenu(Screen screen) {
        if (screen instanceof UcdmTitleScreen || screen instanceof ChangelogScreen
                || screen instanceof EssentialMenuScreen || screen.isInGameUi()) {
            return false;
        }
        if (Minecraft.getInstance().level == null) {
            return true;
        }
        String name = screen.getClass().getName();
        return screen instanceof PauseScreen || name.contains(".screens.options.") || name.contains(".screens.packs.");
    }

    /** Sem mundo aberto: troca o panorama pelo fundo do UCDM. Devolve true se desenhou. */
    public static boolean background(Screen screen, GuiGraphicsExtractor g) {
        if (Minecraft.getInstance().level != null || !isMenu(screen)) {
            return false;
        }
        MenuLayout l = layout();
        MenuDraw.begin(g);
        MenuTheme.checker(g, l);
        g.fill(0, 0, l.width(), l.height(), 0x40000000);
        sideFrame(g, l);
        MenuDraw.end(g);
        if (screen instanceof net.minecraft.client.gui.screens.worldselection.CreateWorldScreen) {
            WorldDecor.draw(g);
        }
        return true;
    }

    /** Com mundo aberto: o jogo continua aparecendo, só entra a moldura. */
    public static void overlay(Screen screen, GuiGraphicsExtractor g) {
        if (Minecraft.getInstance().level == null || !isMenu(screen)) {
            return;
        }
        MenuLayout l = layout();
        MenuDraw.begin(g);
        sideFrame(g, l);
        MenuDraw.end(g);
    }

    /**
     * Moldura fina para telas cheias de botões: nada de barras grossas, para não cobrir os controles
     * (os botões do topo e do rodapé ficam bem perto das bordas).
     */
    private static void sideFrame(GuiGraphicsExtractor g, MenuLayout l) {
        int w = l.width();
        int h = l.height();
        float t = Math.max(1, l.size(9));
        float m = l.size(30);
        float c = l.size(130);
        for (int side = 0; side < 2; side++) {
            float x = side == 0 ? m : w - m - t;
            MenuDraw.rect(g, x, m, x + t, h - m, 0xCCFFFFFF);
            float cx = side == 0 ? m : w - m - c;
            MenuDraw.rect(g, cx, m, cx + c, m + t, 0xFFFFFFFF);
            MenuDraw.rect(g, cx, h - m - t, cx + c, h - m, 0xFFFFFFFF);
            float inner = side == 0 ? m + c : w - m - c - t;
            MenuDraw.rect(g, inner, m, inner + t, m + c * 0.5f, 0xFFFFFFFF);
            MenuDraw.rect(g, inner, h - m - c * 0.5f, inner + t, h - m, 0xFFFFFFFF);
        }
    }

    /** Som ao passar o mouse em qualquer botão ou barra. */
    public static void hovered(AbstractWidget widget) {
        Screen screen = Minecraft.getInstance().gui.screen();
        if (widget.active && screen != null && isMenu(screen)
                && (widget instanceof AbstractButton || widget instanceof AbstractSliderButton)) {
            MenuDraw.sound(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1.25f, 0.4f);
        }
    }
}
