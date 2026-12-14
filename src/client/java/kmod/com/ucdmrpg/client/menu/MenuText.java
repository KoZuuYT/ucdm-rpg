package kmod.com.ucdmrpg.client.menu;

import kmod.com.ucdmrpg.client.ui.Caps;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Texto no estilo do desenho: contorno preto, face clara e "lateral" 3D embaixo. */
public final class MenuText {
    private MenuText() {
    }

    /** @param px tamanho de um pixel da fonte, em pixels reais da janela; (x, y) é o canto de cima. */
    public static void draw(GuiGraphicsExtractor g, String text, float x, float y, float px, float alpha, int face) {
        alpha *= MenuDraw.fade;
        if (alpha <= 0.02f) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(px, px);
        int black = MenuDraw.argb(alpha, 0x000000);
        for (float dx = -0.7f; dx <= 0.71f; dx += 0.7f) {
            for (float dy = -0.7f; dy <= 1.71f; dy += 0.6f) {
                at(g, font, text, dx, dy, black);
            }
        }
        at(g, font, text, 0, 1f, MenuDraw.argb(alpha, 0x4A4444));
        at(g, font, text, 0, 0.5f, MenuDraw.argb(alpha, 0x4A4444));
        at(g, font, text, 0, 0, MenuDraw.argb(alpha, face));
        g.pose().popMatrix();
    }

    private static void at(GuiGraphicsExtractor g, Font font, String text, float dx, float dy, int color) {
        g.pose().pushMatrix();
        g.pose().translate(dx, dy);
        g.text(font, Caps.of(text), 0, 0, color, false);
        g.pose().popMatrix();
    }

    public static float width(String text, float px) {
        return Caps.width(text) * px;
    }
}
