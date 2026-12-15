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

    /**
     * placa em "recorte": sombra dura deslocada na cor da peça, contorno grosso de tinta, miolo chapado com uma faixa
     * mais escura embaixo (sombreado em dois tons, sem degradê) e um fio de luz só na quina de cima.
     */
    public static void plate(GuiGraphicsExtractor g, float x, float y, float w, float h, float slant, int rim) {
        UiKit.polygon(g, UiKit.slanted(x + 1.6f, y + 1.9f, w + 0.4f, h + 0.4f, slant), UiKit.solid(shade(rim, -0.7f)));
        UiKit.polygon(g, UiKit.slanted(x - 1, y - 1, w + 2, h + 2, slant), UiKit.solid(UiKit.INK));
        UiKit.polygon(g, UiKit.slanted(x, y, w, h, slant), UiKit.solid(shade(rim, -0.2f)));
        UiKit.polygon(g, UiKit.slanted(x + 1, y + 1, w - 2, h - 2, slant * 0.9f), UiKit.solid(0xFF21172F));
        UiKit.polygon(g, UiKit.slanted(x + 1, y + h * 0.58f, w - 2, h * 0.42f - 1, slant * 0.5f),
                UiKit.solid(0xFF1A1226));
        UiKit.line(g, x + slant + 1.5f, y + 0.5f, x + w - 1, y + 0.5f, 0.7f, 0xFF000000 | shade(rim, 0.55f));
    }

    /**
     * Medidor chapado: fundo escuro, cor cheia, faixa de baixo mais escura (cel shading) e uma ponta branca na borda
     * do que sobrou. {@code ghost} é a marca clara do que acabou de ser perdido.
     */
    public static void gauge(GuiGraphicsExtractor g, float x, float y, float w, float h, float slant, float fill, float ghost,
                      int color, float t, boolean mirror) {
        UiKit.polygon(g, UiKit.slanted(x - 1, y - 1, w + 2, h + 2, slant), UiKit.solid(UiKit.INK));
        UiKit.polygon(g, UiKit.slanted(x, y, w, h, slant), UiKit.solid(shade(color, -0.82f)));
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
        UiKit.polygon(g, UiKit.slanted(left, y, width, h, slant), UiKit.solid(color));
        // lado de baixo na sombra: um corte reto, não um degradê
        UiKit.polygon(g, UiKit.slanted(left, y + h * 0.62f, width, h * 0.38f, slant * 0.4f),
                UiKit.solid(shade(color, -0.32f)));
        UiKit.polygon(g, UiKit.slanted(left + slant * 0.6f, y + h * 0.1f, Math.max(0, width - slant * 0.6f), h * 0.12f,
                slant * 0.1f), UiKit.solid(shade(color, 0.5f)));
        for (int i = 1; i < 10; i++) {
            float at = x + w * i / 10;
            if (at > left + 1 && at < left + width - 1) {
                UiKit.line(g, at + slant, y, at, y + h, 0.5f, 0x40100420);
            }
        }
        float edge = mirror ? left : left + width;
        UiKit.line(g, edge + slant, y, edge, y + h, 1f, 0xFFFFFFFF);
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
