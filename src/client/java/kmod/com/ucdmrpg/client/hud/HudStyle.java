package kmod.com.ucdmrpg.client.hud;

import kmod.com.ucdmrpg.UcdmRpg;
import kmod.com.ucdmrpg.client.ui.Caps;
import kmod.com.ucdmrpg.client.ui.UiKit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Os materiais do HUD: placas com sombra de contato (oclusão), borda com luz em cima, medidores com volume e texto
 * com contorno. Luz puxa para o quente e sombra para o roxo (o "color grading" de todas as peças).
 */
public final class HudStyle {
    private HudStyle() {
    }

    /** clareia (amount &gt; 0, puxando para o quente) ou escurece (puxando para o roxo). */
    public static int shade(int rgb, float amount) {
        return amount >= 0 ? UiKit.mix(rgb, 0xFFF4CD, Math.min(1, amount)) : UiKit.mix(rgb, 0x24104A, Math.min(1, -amount));
    }

    public static void gradient(GuiGraphicsExtractor g, float x, float y, float w, float h, float slant, int top, int bottom) {
        UiKit.gradient(g, UiKit.slanted(x, y, w, h, slant), top, bottom);
    }

    /** placa: sombra macia, contorno preto, friso iluminado por cima e miolo escuro. */
    public static void plate(GuiGraphicsExtractor g, float x, float y, float w, float h, float slant, int rim) {
        for (int i = 3; i >= 1; i--) {
            UiKit.polygon(g, UiKit.slanted(x - i * 0.3f + 1, y + i * 0.4f + 1, w + i * 0.6f, h + i * 0.5f, slant),
                    0x30050208);
        }
        UiKit.polygon(g, UiKit.slanted(x - 1, y - 1, w + 2, h + 2, slant), UiKit.solid(UiKit.INK));
        gradient(g, x, y, w, h, slant, UiKit.solid(shade(rim, 0.35f)), UiKit.solid(shade(rim, -0.45f)));
        gradient(g, x + 0.8f, y + 0.8f, w - 1.6f, h - 1.6f, slant * 0.9f, 0xF2302247, 0xF2120B1E);
        gradient(g, x + 0.8f, y + 0.8f, w - 1.6f, h * 0.4f, slant * 0.4f, 0x66000000, 0x00000000);
    }

    /**
     * Medidor com volume. {@code mirror} enche da direita para a esquerda; {@code ghost} é a marca branca do que
     * acabou de ser perdido.
     */
    public static void gauge(GuiGraphicsExtractor g, float x, float y, float w, float h, float slant, float fill, float ghost,
                      int color, float t, boolean mirror) {
        UiKit.polygon(g, UiKit.slanted(x - 0.7f, y - 0.7f, w + 1.4f, h + 1.4f, slant), UiKit.solid(UiKit.INK));
        gradient(g, x, y, w, h, slant, UiKit.solid(shade(color, -0.85f)), UiKit.solid(shade(color, -0.6f)));
        fill = Mth.clamp(fill, 0, 1);
        ghost = Mth.clamp(ghost, 0, 1);
        if (ghost > fill) {
            UiKit.polygon(g, UiKit.slanted(mirror ? x + w * (1 - ghost) : x, y, w * ghost, h, slant), 0xFFF4EFFA);
        }
        float width = w * fill;
        if (width < 0.4f) {
            return;
        }
        float left = mirror ? x + w - width : x;
        gradient(g, left, y, width, h, slant, UiKit.solid(shade(color, 0.3f)), UiKit.solid(shade(color, -0.4f)));
        // brilho fino em cima e sombra de contato embaixo
        UiKit.polygon(g, UiKit.slanted(left + slant * 0.6f, y + h * 0.14f, width - slant * 0.4f, h * 0.14f,
                slant * 0.1f), 0x8CFFFFFF);
        gradient(g, left, y + h * 0.72f, width, h * 0.28f, slant * 0.28f, 0x00000000, 0x70100420);
        // listra de luz que atravessa a barra
        float run = (t * 26) % (w + 60) - 10;
        float from = Math.max(left, x + (mirror ? w - run - 7 : run));
        float to = Math.min(left + width, x + (mirror ? w - run : run + 7));
        if (to - from > 1) {
            UiKit.polygon(g, UiKit.slanted(from, y, to - from, h, slant), 0x30FFFFFF);
        }
        for (int i = 1; i < 10; i++) {
            float at = x + w * i / 10;
            if (at > left + 1 && at < left + width - 1) {
                UiKit.line(g, at + slant, y, at, y + h, 0.5f, 0x55100420);
            }
        }
        float edge = mirror ? left : left + width;
        UiKit.line(g, edge + slant, y, edge, y + h, 0.8f, 0xCCFFFFFF);
    }

    public static void diamond(GuiGraphicsExtractor g, float cx, float cy, float r, int top, int bottom) {
        UiKit.gradient(g, new float[]{cx, cy - r, cx + r, cy, cx, cy + r, cx - r, cy}, top, bottom);
    }

    /** octógono (moldura do retrato). */
    public static float[] octagon(float cx, float cy, float r) {
        float c = r * 0.42f;
        return new float[]{cx - c, cy - r, cx + c, cy - r, cx + r, cy - c, cx + r, cy + c, cx + c, cy + r, cx - c,
                cy + r, cx - r, cy + c, cx - r, cy - c};
    }

    /**
     * Texto com contorno preto. {@code k} é o tamanho relativo; é arredondado para que cada ponto da letra tenha um
     * número inteiro de pixels na tela ({@code px} = pixels reais por unidade).
     *
     * @return a largura ocupada, em unidades
     */
    public static float text(GuiGraphicsExtractor g, float px, String value, float x, float y, int rgb, float k, float align) {
        float scale = snap(px, k);
        float width = Caps.width(value) * scale;
        var font = Minecraft.getInstance().font;
        var component = Caps.of(value);
        g.pose().pushMatrix();
        g.pose().translate(x - width * align, y);
        g.pose().scale(scale, scale);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                if (dx != 0 || dy != 0) {
                    offset(g, component, dx * 0.75f, dy * 0.75f + 0.25f, 0xE0000000 | 0x0B070E);
                }
            }
        }
        g.text(font, component, 0, 0, 0xFF000000 | rgb, false);
        g.pose().popMatrix();
        return width;
    }

    private static void offset(GuiGraphicsExtractor g, net.minecraft.network.chat.Component text, float dx, float dy,
                               int color) {
        g.pose().pushMatrix();
        g.pose().translate(dx, dy);
        g.text(Minecraft.getInstance().font, text, 0, 0, color, false);
        g.pose().popMatrix();
    }

    public static float snap(float px, float k) {
        return Math.max(1, Math.round(px * k)) / px;
    }

    public static float width(float px, String value, float k) {
        return Caps.width(value) * snap(px, k);
    }

    public static Identifier icon(String name) {
        return UcdmRpg.id("textures/gui/icon/" + name + ".png");
    }

    public static void image(GuiGraphicsExtractor g, Identifier id, float cx, float cy, float w, float h, int tw, int th) {
        g.pose().pushMatrix();
        g.pose().translate(cx - w / 2, cy - h / 2);
        g.pose().scale(w / tw, h / th);
        g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0f, 0f, tw, th, tw, th);
        g.pose().popMatrix();
    }
}
