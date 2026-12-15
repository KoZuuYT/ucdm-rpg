package kmod.com.ucdmrpg.client.menu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.util.Util;

/**
 * Fade preto entre os menus: a tela atual escurece, troca e a nova clareia. Só a troca entre telas de menu é
 * adiada; telas do jogo (carregamento, inventário, avisos) continuam trocando na hora.
 */
public final class MenuTransition {
    private static final float OUT = 0.14f;
    private static final float IN = 0.26f;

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

    /** O véu preto, por cima de tudo. */
    public static void draw(GuiGraphicsExtractor g) {
        long now = Util.getMillis();
        float alpha = pending != null
                ? Math.min(1, (now - outStart) / 1000f / OUT)
                : 1 - (now - inStart) / 1000f / IN;
        if (alpha <= 0.01f) {
            return;
        }
        // curva suave nas duas pontas
        float eased = alpha * alpha * (3 - 2 * alpha);
        g.nextStratum();
        g.fill(0, 0, g.guiWidth(), g.guiHeight(), MenuDraw.argb(eased, 0x000000));
    }
}
