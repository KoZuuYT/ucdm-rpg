package kmod.com.ucdmrpg.client.ui;

import kmod.com.ucdmrpg.client.menu.MenuDraw;
import kmod.com.ucdmrpg.client.menu.MenuText;
import kmod.com.ucdmrpg.client.mixin.GuiGraphicsAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2f;

import java.util.Random;

/**
 * Peças do estilo "Recorte" (ver ESTILO_UI.md): papel recortado à mão com contorno branco que se redesenha a cada
 * segundo, faixas inclinadas, sombra preta dura e texto em relevo. Tudo em pixels reais (entre MenuDraw.begin/end).
 * Toda tela nova do mod deve ser montada com estas peças.
 */
public final class UiKit {
    public static final int INK = 0x0B070E;
    public static final int PLUM = 0x1E1526;
    public static final int PLUM_LIGHT = 0x362546;
    public static final int PAPER = 0xFFFFFF;
    public static final int GOLD = 0xFFD66A;
    public static final int RED = 0xEE2D2A;
    public static final int RED_DARK = 0x7D0000;
    public static final int RUNE = 0xC184FF;
    public static final int MUTED = 0xBDB1C6;

    private UiKit() {
    }

    public static int solid(int rgb) {
        return 0xFF000000 | rgb;
    }

    public static int mix(int a, int b, float t) {
        int r = (int) Mth.lerp(t, a >> 16 & 255, b >> 16 & 255);
        int g = (int) Mth.lerp(t, a >> 8 & 255, b >> 8 & 255);
        int bl = (int) Mth.lerp(t, a & 255, b & 255);
        return r << 16 | g << 8 | bl;
    }

    /** chega passando um pouco do ponto e volta (para peças que "batem" no lugar). */
    public static float easeOutBack(float t) {
        t = Mth.clamp(t, 0, 1) - 1;
        return 1 + 2.70158f * t * t * t + 1.70158f * t * t;
    }

    public static float easeOut(float t) {
        t = 1 - Mth.clamp(t, 0, 1);
        return 1 - t * t * t;
    }

    // ------------------------------------------------------------------ formas

    /** Polígono preenchido (pares x,y). */
    public static void polygon(GuiGraphicsExtractor g, float[] xy, int color) {
        color = MenuDraw.faded(color);
        if (color >>> 24 == 0) {
            return;
        }
        ((GuiGraphicsAccessor) g).ucdmrpg$renderState().addGuiElement(Mesh.of(new Matrix3x2f(g.pose()), xy, color,
                color));
    }

    /** Polígono com degradê de cima para baixo (cores com transparência): dá volume e sombra às peças. */
    public static void gradient(GuiGraphicsExtractor g, float[] xy, int top, int bottom) {
        top = MenuDraw.faded(top);
        bottom = MenuDraw.faded(bottom);
        if (top >>> 24 == 0 && bottom >>> 24 == 0) {
            return;
        }
        ((GuiGraphicsAccessor) g).ucdmrpg$renderState().addGuiElement(Mesh.of(new Matrix3x2f(g.pose()), xy, top,
                bottom));
    }

    /** linha grossa entre dois pontos. */
    public static void line(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, float width, int color) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float len = Math.max(0.001f, Mth.sqrt(dx * dx + dy * dy));
        float nx = -dy / len * width / 2;
        float ny = dx / len * width / 2;
        polygon(g, new float[]{x0 + nx, y0 + ny, x1 + nx, y1 + ny, x1 - nx, y1 - ny, x0 - nx, y0 - ny}, color);
    }

    /** paralelogramo inclinado; {@code slant} é quanto o topo anda para a direita. */
    public static float[] slanted(float x, float y, float w, float h, float slant) {
        return new float[]{x + slant, y, x + w + slant, y, x + w, y + h, x, y + h};
    }

    public static float[] moved(float[] xy, float dx, float dy) {
        float[] out = new float[xy.length];
        for (int i = 0; i < xy.length; i += 2) {
            out[i] = xy[i] + dx;
            out[i + 1] = xy[i + 1] + dy;
        }
        return out;
    }

    /** qual dos três desenhos do contorno vale agora (troca a cada segundo, como o título). */
    public static int boil(float seconds) {
        return (int) seconds % 3;
    }

    /**
     * Contorno de recorte: um retângulo com as bordas "cortadas à tesoura". O mesmo seed e quadro dão sempre o mesmo
     * desenho. {@code jitter} é o quanto a borda pode sair para fora.
     */
    public static float[] ragged(float x, float y, float w, float h, float jitter, int seed, int frame) {
        Random random = new Random(seed * 31L + frame);
        int across = Mth.clamp((int) (w / (jitter * 9)), 2, 7);
        int down = Mth.clamp((int) (h / (jitter * 9)), 1, 5);
        float[] out = new float[(across + down) * 4];
        int k = 0;
        for (int i = 0; i < across; i++) {
            out[k++] = x + w * i / across + (i == 0 ? -random.nextFloat() : random.nextFloat() - 0.5f) * jitter;
            out[k++] = y - random.nextFloat() * jitter;
        }
        for (int i = 0; i < down; i++) {
            out[k++] = x + w + random.nextFloat() * jitter;
            out[k++] = y + h * i / down + (i == 0 ? -random.nextFloat() : random.nextFloat() - 0.5f) * jitter;
        }
        for (int i = 0; i < across; i++) {
            out[k++] = x + w - w * i / across + (i == 0 ? random.nextFloat() : random.nextFloat() - 0.5f) * jitter;
            out[k++] = y + h + random.nextFloat() * jitter;
        }
        for (int i = 0; i < down; i++) {
            out[k++] = x - random.nextFloat() * jitter;
            out[k++] = y + h - h * i / down + (i == 0 ? random.nextFloat() : random.nextFloat() - 0.5f) * jitter;
        }
        return out;
    }

    // ------------------------------------------------------------------ peças

    /** Painel: sombra dura, recorte branco e miolo escuro. */
    public static void panel(GuiGraphicsExtractor g, float x, float y, float w, float h, float unit, int seed,
                             float seconds) {
        int frame = boil(seconds);
        float[] outer = ragged(x, y, w, h, unit * 22, seed, frame);
        polygon(g, moved(outer, unit * 22, unit * 26), solid(INK));
        polygon(g, outer, solid(PAPER));
        polygon(g, ragged(x + unit * 16, y + unit * 16, w - unit * 32, h - unit * 32, unit * 7, seed + 7, frame),
                solid(PLUM));
    }

    /** Faixa vermelha inclinada com o "degrau" escuro embaixo, como o subtítulo do logo. */
    public static void ribbon(GuiGraphicsExtractor g, float x, float y, float w, float h, float unit) {
        float slant = h * 0.35f;
        polygon(g, slanted(x - unit * 12, y - unit * 12, w + unit * 24, h + unit * 46, slant), solid(INK));
        polygon(g, slanted(x, y + h - unit * 2, w, unit * 24, slant * 0.12f), solid(RED_DARK));
        polygon(g, slanted(x, y, w, h, slant), solid(RED));
        polygon(g, slanted(x + slant * 0.9f, y + unit * 8, w - slant * 0.3f, unit * 8, slant * 0.05f), 0x66FFFFFF);
    }

    /** quanto a peça {@link #strip} anda para a direita: o texto de cima dela precisa andar junto. */
    public static float shift(float unit, float hover, float selected) {
        return unit * 46 * Math.max(hover, selected);
    }

    /**
     * Botão/opção inclinado. {@code hover} e {@code selected} vão de 0 a 1: a peça desliza para a direita, ganha
     * contorno branco e a cor de destaque.
     */
    public static void strip(GuiGraphicsExtractor g, float x, float y, float w, float h, float unit, int accent,
                             float hover, float selected) {
        float on = Math.max(hover, selected);
        float slant = h * 0.32f;
        x += shift(unit, hover, selected);
        polygon(g, slanted(x + unit * 14, y + unit * 16, w, h, slant), solid(INK));
        float border = unit * (5 + 7 * on);
        polygon(g, slanted(x - border, y - border, w + border * 2, h + border * 2, slant), solid(mix(0x8C7E98, PAPER, on)));
        polygon(g, slanted(x, y, w, h, slant), solid(mix(PLUM, PLUM_LIGHT, on)));
        // lingueta colorida na ponta esquerda
        polygon(g, slanted(x, y, unit * (18 + 34 * selected), h, slant), solid(accent));
    }

    /** texto em relevo centrado em (cx, cy). {@code px} é o tamanho de um pixel da fonte. */
    public static void title(GuiGraphicsExtractor g, String text, float cx, float cy, float px, float alpha, int color) {
        MenuText.draw(g, text, cx - MenuText.width(text, px) / 2, cy - px * 4.5f, px, alpha, color);
    }

    /** texto simples, nítido (escala inteira), quebrando em linhas. Devolve a altura usada. */
    public static float paragraph(GuiGraphicsExtractor g, Component text, float x, float y, float width, int px,
                                  int color) {
        Font font = Minecraft.getInstance().font;
        var lines = font.split(Caps.of(text), Math.max(40, (int) (width / px)));
        color = MenuDraw.faded(color);
        for (int i = 0; i < lines.size() && (color >>> 24) > 4; i++) {
            g.pose().pushMatrix();
            g.pose().translate(Math.round(x), Math.round(y + i * px * 11));
            g.pose().scale(px, px);
            g.text(font, lines.get(i), 0, 0, color, true);
            g.pose().popMatrix();
        }
        return lines.size() * px * 11f;
    }
}
