package kmod.com.ucdmrpg.client.menu;

import kmod.com.ucdmrpg.menu.MenuArt;
import kmod.com.ucdmrpg.menu.MenuLayout;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/** O visual comum a todos os menus: xadrez escuro que troca de cor devagar e a moldura branca. */
public final class MenuTheme {
    /** segundos para o fundo dar a volta completa nas cores (lento o bastante para não se notar). */
    private static final float COLOR_CYCLE = 150;

    private MenuTheme() {
    }

    public static float seconds() {
        return (Util.getMillis() % 3_600_000L) / 1000f;
    }

    /** Xadrez que desliza devagar na diagonal. Coordenadas em pixels reais (entre begin e end). */
    public static void checker(GuiGraphicsExtractor g, MenuLayout l) {
        float t = seconds();
        float hue = (t / COLOR_CYCLE + 0.72f) % 1f;
        int dark = 0xFF000000 | Mth.hsvToRgb(hue, 0.30f, 0.15f);
        int light = 0xFF000000 | Mth.hsvToRgb(hue, 0.26f, 0.21f);
        int cell = Math.max(8, Math.round(l.size(170)));
        int shift = (int) ((t * l.size(18)) % (cell * 2));
        g.fill(0, 0, l.width(), l.height(), MenuDraw.faded(dark));
        light = MenuDraw.faded(light);
        for (int row = -2; row * cell + shift < l.height(); row++) {
            for (int col = -2 + (row & 1); col * cell + shift < l.width(); col += 2) {
                int x = col * cell + shift;
                int y = row * cell + shift;
                // nada passa do topo: durante a abertura o menu inteiro está deslocado
                if (y + cell > 0) {
                    g.fill(x, Math.max(0, y), x + cell, y + cell, light);
                }
            }
        }
    }

    /** Sombreado arroxeado em cima e embaixo, barras pretas, linhas brancas e cantos. */
    public static void frame(GuiGraphicsExtractor g, MenuLayout l) {
        int w = l.width();
        int h = l.height();
        g.fillGradient(0, 0, w, Math.round(l.size(400)), MenuDraw.faded(0x903B001C), 0x003B001C);
        g.fillGradient(0, h - Math.round(l.size(420)), w, h, 0x003B001C, MenuDraw.faded(0x903B001C));

        MenuDraw.rect(g, 0, 0, w, l.size(129), 0xFF000000);
        MenuDraw.rect(g, 0, l.size(129), w, l.size(153), 0xFFFFFFFF);
        MenuDraw.rect(g, 0, l.edgeY(2004), w, l.edgeY(2034), 0xFFFFFFFF);
        MenuDraw.rect(g, 0, l.edgeY(2034), w, h, 0xFF000000);

        // moldura fina (linha branca com sombra preta)
        // a linha de cima para antes do recorte, como no desenho
        line(g, l, 40, l.edgeY(41), 1090, true);
        line(g, l, 2844, l.edgeY(41), 3800, true);
        line(g, l, 40, l.edgeY(2117), 3800, true);
        line(g, l, 40, l.edgeY(41), 2129, false);
        line(g, l, 3787, l.edgeY(41), 2129, false);

        corner(g, l, 232, 242, 0, 0);
        corner(g, l, 3613, 224, 3840, 0);
        corner(g, l, 256, 1901, 0, 2160);
        corner(g, l, 3613, 1922, 3840, 2160);
    }

    private static void line(GuiGraphicsExtractor g, MenuLayout l, float designX, float y, float designEnd, boolean horizontal) {
        float t = Math.max(1, l.size(11));
        if (horizontal) {
            MenuDraw.rect(g, l.edgeX(designX), y, l.edgeX(designEnd), y + t, 0xFFFFFFFF);
        } else {
            MenuDraw.rect(g, l.edgeX(designX), y, l.edgeX(designX) + t, l.edgeY(designEnd), 0xFFFFFFFF);
            MenuDraw.rect(g, l.edgeX(designX) + t, y, l.edgeX(designX) + t * 2, l.edgeY(designEnd), 0xFF000000);
        }
    }

    /** quadradinho do canto: linhas em (designX, designY) até a borda (toX, toY). */
    private static void corner(GuiGraphicsExtractor g, MenuLayout l, float designX, float designY, float toX, float toY) {
        float t = Math.max(1, l.size(11));
        float x = l.edgeX(designX);
        float y = l.edgeY(designY);
        float ex = toX == 0 ? 0 : l.width();
        float ey = toY == 0 ? 0 : l.edgeY(Math.min(toY, 2159));
        MenuDraw.rect(g, x, Math.min(y, ey), x + t, Math.max(y + t, ey), 0xFFFFFFFF);
        MenuDraw.rect(g, x + t, Math.min(y, ey), x + t * 2, Math.max(y + t, ey), 0xFF000000);
        MenuDraw.rect(g, Math.min(x, ex), y, Math.max(x + t, ex), y + t, 0xFFFFFFFF);
    }

    /** Recorte arredondado do topo (onde ficam a versão e o changelog). */
    public static void notch(GuiGraphicsExtractor g, MenuLayout l) {
        MenuArt.Sprite s = MenuArt.NOTCH;
        float w = l.size(s.w());
        float h = l.size(s.h());
        MenuDraw.image(g, s, l.x(s.cx()), l.size(s.y()) + h / 2, w, h, 0, 0xFFFFFFFF);
    }
}
