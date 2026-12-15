package kmod.com.ucdmrpg.client.menu;

import kmod.com.ucdmrpg.client.hud.HudStyle;
import kmod.com.ucdmrpg.client.ui.Caps;
import kmod.com.ucdmrpg.client.ui.UiKit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/**
 * O fundo da criação de mundo: uma cunha vermelha cortando a tela na diagonal, o painel das opções com a etiqueta
 * "novo mundo" pulsando no ritmo e as tiras de canto. As opções do jogo ficam por cima, como sempre.
 */
public final class WorldDecor {
    /** x, y, largura, altura do painel das opções (em pixels da interface); a tela preenche ao se organizar. */
    public static int[] left = {0, 0, 0, 0};
    private static long opened = Util.getMillis();

    private WorldDecor() {
    }

    public static void reset() {
        opened = Util.getMillis();
    }

    /** a faixa de cima do painel, onde fica a etiqueta; as opções começam abaixo dela. */
    public static int headerHeight() {
        return 28;
    }

    public static void draw(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        int w = g.guiWidth();
        int h = g.guiHeight();
        float t = (Util.getMillis() - opened) / 1000f;

        // cunha diagonal atrás de tudo, entrando da esquerda
        float wedge = UiKit.easeOutBack(Mth.clamp(t / 0.5f, 0, 1));
        float edge = -w * 0.2f + wedge * (left[0] + left[2] * 0.95f + w * 0.2f);
        UiKit.polygon(g, new float[]{edge - w * 0.5f, 0, edge + 60, 0, edge - 40, h, edge - w * 0.5f, h}, 0x40EE2D2A);
        UiKit.polygon(g, new float[]{edge + 66, 0, edge + 74, 0, edge - 34, h, edge - 42, h}, 0x30FFFFFF);

        if (left[2] <= 0) {
            return;
        }
        int x = left[0];
        int y = left[1];
        int bw = left[2];
        int bh = left[3];
        // painel das opções: sombra dura vermelha, moldura clara, miolo escuro com hachura
        g.fill(x + 3, y + 3, x + bw + 3, y + bh + 3, 0xFF000000 | HudStyle.shade(UiKit.RED, -0.6f));
        g.fill(x - 1, y - 1, x + bw + 1, y + bh + 1, 0xFF0B070E);
        g.fill(x, y, x + bw, y + bh, 0xFFE6E0EA);
        g.fill(x + 2, y + 2, x + bw - 2, y + bh - 2, 0xFF1B1326);
        g.enableScissor(x + 2, y + 2, x + bw - 2, y + bh - 2);
        for (int k = -bh; k < bw; k += 6) {
            UiKit.line(g, x + k, y + bh, x + k + bh, y, 0.6f, 0x0FFFFFFF);
        }
        g.disableScissor();

        // etiqueta "novo mundo": pula no ritmo (uns 100 por minuto) e chega com um quique
        float pop = UiKit.easeOutBack(Mth.clamp((t - 0.1f) / 0.4f, 0, 1));
        float beat = Math.max(0, 1 - ((t * 1.7f) % 1f) * 3.2f);
        float scale = 1 + 0.035f * beat;
        String text = I18n.get("menu.ucdmrpg.newworld");
        float tw = font.width(Caps.of(text)) * 1.5f + 26;
        g.pose().pushMatrix();
        g.pose().translate(x - 8 + (1 - pop) * -120, y - 8);
        g.pose().scale(scale, scale);
        UiKit.polygon(g, UiKit.slanted(3, 3, tw, 24, 8), UiKit.solid(UiKit.INK));
        UiKit.polygon(g, UiKit.slanted(-1, -1, tw + 2, 26, 8), UiKit.solid(UiKit.PAPER));
        UiKit.polygon(g, UiKit.slanted(0, 0, tw, 24, 8), UiKit.solid(UiKit.RED));
        UiKit.polygon(g, UiKit.slanted(0, 17, tw, 7, 2), UiKit.solid(UiKit.RED_DARK));
        g.pose().pushMatrix();
        g.pose().translate(16, 7);
        g.pose().scale(1.5f, 1.5f);
        g.text(font, Caps.of(text), 0, 0, 0xFFFFFFFF, true);
        g.pose().popMatrix();
        g.pose().popMatrix();
    }
}
