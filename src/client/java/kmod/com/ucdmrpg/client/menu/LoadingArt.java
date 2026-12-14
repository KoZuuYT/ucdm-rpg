package kmod.com.ucdmrpg.client.menu;

import kmod.com.ucdmrpg.menu.MenuArt;
import kmod.com.ucdmrpg.menu.MenuLayout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** A tela de carregamento do UCDM, com curiosidades que vão se revezando. */
public final class LoadingArt {
    /** quantas chaves menu.ucdmrpg.fact.N existem nos arquivos de idioma. */
    private static final int FACTS = 6;
    private static final float FACT_TIME = 6;
    private static final int FIRST = new Random().nextInt(FACTS);

    private LoadingArt() {
    }

    /**
     * @param progress de 0 a 1, ou negativo quando não dá para saber quanto falta
     * @param alpha    opacidade da tela inteira (para sumir suave)
     */
    public static void draw(GuiGraphicsExtractor g, String title, float progress, float alpha) {
        if (alpha <= 0.01f) {
            return;
        }
        var window = Minecraft.getInstance().getWindow();
        MenuLayout l = MenuLayout.of(window.getWidth(), window.getHeight());
        float t = (Util.getMillis() % 3_600_000L) / 1000f;
        float previous = MenuDraw.fade;
        MenuDraw.fade = alpha;
        g.nextStratum();
        MenuDraw.begin(g);
        MenuTheme.checker(g, l);
        MenuTheme.frame(g, l);

        // título pequeno balançando de leve
        float scale = 0.52f;
        float bob = Mth.sin(t * 1.7f) * 8;
        List<MenuArt.Sprite> pieces = new ArrayList<>(List.of(MenuArt.OUTLINE0, MenuArt.TITLE));
        pieces.addAll(List.of(MenuArt.RUNES));
        for (MenuArt.Sprite s : pieces) {
            MenuDraw.image(g, s, l.x(1920 + (s.cx() - 1965) * scale), l.y(520 + (s.cy() - 590) * scale + bob),
                    l.size(s.w() * scale), l.size(s.h() * scale), 0, 0xFFFFFFFF);
        }
        // cubo girando
        MenuArt.Sprite cube = MenuArt.CUBE_TOP;
        MenuDraw.image(g, cube, l.x(1920), l.y(1010 + Mth.sin(t * 3) * 30), l.size(cube.w()), l.size(cube.h()),
                Mth.sin(t * 2.2f) * 0.35f, 0xFFFFFFFF);

        float tp = l.size(11);
        String dots = ".".repeat((int) (t * 3) % 4);
        String head = title.replaceAll("[.…]+$", "");
        MenuText.draw(g, head + dots, l.x(1920) - MenuText.width(head, tp) / 2, l.y(1220), tp, 1, 0xFFE08A);

        // barra
        float x0 = l.x(1120);
        float x1 = l.x(2720);
        float y0 = l.y(1370);
        float y1 = l.y(1430);
        float b = Math.max(1, l.size(9));
        MenuDraw.rect(g, x0 - b * 2, y0 - b * 2, x1 + b * 2, y1 + b * 2, 0xFF000000);
        MenuDraw.rect(g, x0 - b, y0 - b, x1 + b, y1 + b, 0xFFFFFFFF);
        MenuDraw.rect(g, x0, y0, x1, y1, 0xFF1A1220);
        float from = 0;
        float to = Mth.clamp(progress, 0, 1);
        if (progress < 0) {
            // sem porcentagem: um pedaço que vai e volta
            float p = 0.5f + 0.5f * Mth.sin(t * 2.4f);
            from = p * 0.7f;
            to = from + 0.3f;
        }
        if (to > from) {
            MenuDraw.rect(g, Mth.lerp(from, x0, x1), y0, Mth.lerp(to, x0, x1), y1, 0xFFFFD66A);
            MenuDraw.rect(g, Mth.lerp(from, x0, x1), y0, Mth.lerp(to, x0, x1), y0 + b, 0xFFFFF3C4);
        }

        // curiosidade da vez
        int step = (int) (t / FACT_TIME);
        float inStep = t % FACT_TIME;
        float factAlpha = Mth.clamp(Math.min(inStep / 0.4f, (FACT_TIME - inStep) / 0.4f), 0, 1);
        float fp = l.size(8);
        String know = I18n.get("menu.ucdmrpg.did_you_know");
        MenuText.draw(g, know, l.x(1920) - MenuText.width(know, fp) / 2, l.y(1570), fp, 1, 0xC184FF);
        Font font = Minecraft.getInstance().font;
        FormattedText fact = kmod.com.ucdmrpg.client.ui.Caps.of(
                Component.translatable("menu.ucdmrpg.fact." + (FIRST + step) % FACTS));
        List<FormattedCharSequence> lines = font.split(fact, Math.max(60, (int) (l.size(2200) / fp)));
        int color = MenuDraw.argb(factAlpha * alpha, 0xF2ECEA);
        for (int i = 0; i < lines.size() && (color >>> 24) > 4; i++) {
            g.pose().pushMatrix();
            g.pose().translate(l.x(1920) - font.width(lines.get(i)) * fp / 2, l.y(1680) + i * fp * 11);
            g.pose().scale(fp, fp);
            g.text(font, lines.get(i), 0, 0, color, true);
            g.pose().popMatrix();
        }
        MenuDraw.end(g);
        MenuDraw.fade = previous;
    }

    /** Telas de espera do jogo (criar mundo, carregar terreno, salvar...): desenha a nossa por cima. */
    public static void cover(Screen screen, GuiGraphicsExtractor g) {
        if (screen instanceof LoadingProgress loading) {
            String title = loading.ucdmrpg$title();
            draw(g, title.isEmpty() ? I18n.get("menu.ucdmrpg.loading") : title, loading.ucdmrpg$progress(), 1);
        }
    }
}
