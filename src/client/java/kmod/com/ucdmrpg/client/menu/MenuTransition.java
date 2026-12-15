package kmod.com.ucdmrpg.client.menu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import kmod.com.ucdmrpg.client.ui.UiKit;

/**
 * Fade preto entre os menus: a tela atual escurece, troca e a nova clareia. Só a troca entre telas de menu é
 * adiada; telas do jogo (carregamento, inventário, avisos) continuam trocando na hora.
 */
public final class MenuTransition {
    private static final float OUT = 0.22f;
    private static final float IN = 0.34f;

    private static Screen pending;
    private static boolean switching;
    private static long outStart;
    private static long inStart;

    private MenuTransition() {
    }

    private static boolean smooth(Screen screen) {
        // dentro de um mundo (menu de pausa, opções em jogo) a troca é na hora
        if (Minecraft.getInstance().level != null) {
            return false;
        }
        if (screen instanceof UcdmTitleScreen || screen instanceof ChangelogScreen || screen instanceof EssentialMenuScreen
                || screen instanceof JoinMultiplayerScreen || screen instanceof SafetyScreen
                || screen instanceof CreateWorldScreen || screen instanceof SelectWorldScreen) {
            return true;
        }
        if (screen == null) {
            return false;
        }
        String name = screen.getClass().getName();
        return name.contains(".screens.options.") || name.contains(".screens.packs.");
    }

    /** Chamado antes de cada troca de tela. Devolve true quando a troca fica para depois do escurecimento. */
    public static boolean intercept(Screen current, Screen next) {
        if (switching) {
            return false;
        }
        if (smooth(current) && smooth(next) && current != next) {
            if (pending == null) {
                outStart = Util.getMillis();
                MenuDraw.sound(net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN, 0.7f, 0.5f);
            }
            pending = next;
            return true;
        }
        pending = null;
        if (smooth(next) && current != next) {
            inStart = Util.getMillis();
        }
        return false;
    }

    public static void tick(Minecraft minecraft) {
        if (pending == null || (Util.getMillis() - outStart) / 1000f < OUT) {
            return;
        }
        Screen next = pending;
        pending = null;
        switching = true;
        try {
            minecraft.gui.setScreen(next);
        } finally {
            switching = false;
        }
        inStart = Util.getMillis();
    }

    /**
     * A cortina: faixas inclinadas (tinta, vermelho e branco) varrem a tela da esquerda para a direita, a tela troca
     * por baixo delas e a cortina continua até sair do outro lado. Cada faixa anda um pouco atrás da outra.
     */
    public static void draw(GuiGraphicsExtractor g) {
        long now = Util.getMillis();
        boolean covering = pending != null;
        float p = covering ? (now - outStart) / 1000f / OUT : (now - inStart) / 1000f / IN;
        if (!covering && p >= 1 || p < 0) {
            return;
        }
        p = Math.min(1, p);
        float w = g.guiWidth();
        float h = g.guiHeight();
        float slant = h * 0.22f;
        float span = w + slant * 2;
        g.nextStratum();
        float eased = p * p * (3 - 2 * p);
        float reach = -slant + eased * (span + slant * 1.4f);
        float red = slant * 0.9f;
        float white = slant * 0.35f;
        if (covering) {
            // o corpo escuro cresce da esquerda; vermelho e branco vão na frente dele
            band(g, -slant, reach, h, slant, 0xFF0B070E);
            band(g, reach, reach + red, h, slant, 0xFFEE2D2A);
            band(g, reach + red, reach + red + white, h, slant, 0xFFFFFFFF);
        } else {
            // na saída as mesmas faixas seguem e deixam a tela nova para trás
            band(g, reach, w + slant, h, slant, 0xFF0B070E);
            band(g, reach - red, reach, h, slant, 0xFFEE2D2A);
            band(g, reach - red - white, reach - red, h, slant, 0xFFFFFFFF);
        }
    }

    private static void band(GuiGraphicsExtractor g, float left, float right, float h, float slant, int color) {
        float l = Math.max(-slant, left);
        float r = Math.min(g.guiWidth() + slant, right);
        if (r > l) {
            UiKit.polygon(g, new float[]{l + slant, 0, r + slant, 0, r, h, l, h}, color);
        }
    }
}
