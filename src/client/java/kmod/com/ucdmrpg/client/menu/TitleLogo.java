package kmod.com.ucdmrpg.client.menu;

import kmod.com.ucdmrpg.menu.MenuArt;
import kmod.com.ucdmrpg.menu.MenuLayout;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * O título vivo: outline que troca de desenho a cada 3 s, balanço leve, brilho que passa de vez em quando,
 * raios de luz ao passar o mouse e runas que se mexem soltando letras de encantamento.
 * Tudo é desenhado nas medidas do desenho original (3840x2160), dentro de uma transformação única.
 */
final class TitleLogo {
    private static final float PIVOT_X = 1965;
    private static final float PIVOT_Y = 590;
    private static final float GLINT_EVERY = 6.5f;
    private static final float GLINT_TIME = 1.2f;
    private static final MenuArt.Sprite[] OUTLINES = {MenuArt.OUTLINE0, MenuArt.OUTLINE1, MenuArt.OUTLINE2};
    private static final Identifier[] GLYPHS = new Identifier[26];

    static {
        for (int i = 0; i < 26; i++) {
            GLYPHS[i] = Identifier.withDefaultNamespace("textures/particle/sga_" + (char) ('a' + i) + ".png");
        }
    }

    private static final class Glyph {
        float x;
        float y;
        float vx;
        float vy;
        float age;
        float life;
        float size;
        int letter;
        int color;
    }

    private final List<Glyph> glyphs = new ArrayList<>();
    private final Random random = new Random();
    private float spawn;
    private float glintClock = GLINT_EVERY - 2;
    private boolean wasHovered;

    void draw(GuiGraphicsExtractor g, MenuLayout l, float alpha, float hover, float t, float delta) {
        if (hover > 0.5f && !this.wasHovered) {
            this.glintClock = 0;
        }
        this.wasHovered = hover > 0.5f;
        float before = this.glintClock;
        this.glintClock = (this.glintClock + delta) % GLINT_EVERY;
        if (this.glintClock < before && alpha > 0.9f) {
            // tilintar baixinho junto do brilho que passa sozinho
            MenuDraw.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.9f, 0.18f);
        }

        float sway = Mth.sin(t * 1.05f) * 0.011f;
        float bob = Mth.sin(t * 1.7f) * 9;
        float inStep = t % 3f;
        float pop = 0.012f * (float) Math.exp(-inStep * 9);
        float grow = 1 + 0.06f * hover + pop;

        g.pose().pushMatrix();
        g.pose().translate(l.x(PIVOT_X), l.y(PIVOT_Y + bob));
        g.pose().rotate(sway);
        g.pose().scale(l.scale() * grow, l.scale() * grow);
        g.pose().translate(-PIVOT_X, -PIVOT_Y);

        if (hover > 0.02f) {
            rays(g, alpha * hover, t);
            float pulse = 0.75f + 0.25f * Mth.sin(t * 6);
            place(g, MenuArt.TITLE_HALO, MenuDraw.argb(alpha * hover * pulse, 0xB46CFF), 0, 0, 0);
        }
        place(g, OUTLINES[(int) (t / 3f) % OUTLINES.length], MenuDraw.argb(alpha, 0xFFFFFF), 0, 0, 0);
        place(g, MenuArt.TITLE, MenuDraw.argb(alpha, 0xFFFFFF), 0, 0, 0);
        for (int i = 0; i < MenuArt.RUNES.length; i++) {
            float amp = 1 + hover;
            float dy = Mth.sin(t * 2.1f + i * 0.9f) * 9 * amp;
            float dx = Mth.cos(t * 1.4f + i * 1.7f) * 3 * amp;
            float angle = Mth.sin(t * 1.3f + i * 2.3f) * 0.045f * amp;
            place(g, MenuArt.RUNES[i], MenuDraw.argb(alpha, 0xFFFFFF), dx, dy, angle);
        }
        glint(g, alpha);
        particles(g, alpha, hover, delta);
        g.pose().popMatrix();
    }

    private static void place(GuiGraphicsExtractor g, MenuArt.Sprite s, int color, float dx, float dy, float angle) {
        MenuDraw.image(g, s, s.cx() + dx, s.cy() + dy, s.w(), s.h(), angle, color);
    }

    /** Raios roxos girando atrás do título, como a luz do dragão do End. */
    private static void rays(GuiGraphicsExtractor g, float alpha, float t) {
        MenuArt.Sprite ray = MenuArt.RAY;
        for (int i = 0; i < 16; i++) {
            float flicker = 0.55f + 0.45f * Mth.sin(t * (2.3f + i % 4 * 0.6f) + i * 2.1f);
            float length = 1250 + 450 * Mth.sin(t * 0.8f + i * 1.9f);
            g.pose().pushMatrix();
            g.pose().translate(PIVOT_X, PIVOT_Y);
            g.pose().rotate(i * Mth.TWO_PI / 16 + t * (i % 2 == 0 ? 0.22f : -0.13f));
            MenuDraw.image(g, ray, 0, -length / 2, 300, length, 0,
                    MenuDraw.argb(alpha * flicker * 0.75f, i % 3 == 0 ? 0xFFFFFF : 0xC184FF));
            g.pose().popMatrix();
        }
    }

    /** Faixa de luz diagonal recortada no formato do título (fatia por fatia). */
    private void glint(GuiGraphicsExtractor g, float alpha) {
        if (this.glintClock > GLINT_TIME) {
            return;
        }
        MenuArt.Sprite s = MenuArt.TITLE_WHITE;
        float progress = this.glintClock / GLINT_TIME;
        float center = Mth.lerp(progress, -200, s.w() + s.h() * 0.45f + 200);
        int[] widths = {220, 120, 46};
        float[] strength = {0.16f, 0.24f, 0.45f};
        int strip = 10;
        for (int y = 0; y < s.h(); y += strip) {
            float xc = center - y * 0.45f;
            int h = Math.min(strip, s.h() - y);
            for (int i = 0; i < widths.length; i++) {
                int x0 = Math.max(0, Math.round(xc - widths[i] / 2f));
                int x1 = Math.min(s.w(), Math.round(xc + widths[i] / 2f));
                if (x1 > x0) {
                    g.blit(RenderPipelines.GUI_TEXTURED, MenuDraw.texture(s.name()), s.x() + x0, s.y() + y, x0, y,
                            x1 - x0, h, s.w(), s.h(),
                            MenuDraw.faded(MenuDraw.argb(alpha * strength[i], 0xFFFFFF)));
                }
            }
        }
    }

    private void particles(GuiGraphicsExtractor g, float alpha, float hover, float delta) {
        this.spawn += delta * (9 + 18 * hover);
        while (this.spawn >= 1 && this.glyphs.size() < 90) {
            this.spawn -= 1;
            MenuArt.Sprite rune = MenuArt.RUNES[this.random.nextInt(MenuArt.RUNES.length)];
            Glyph p = new Glyph();
            p.x = rune.x() + this.random.nextFloat() * rune.w();
            p.y = rune.y() + this.random.nextFloat() * rune.h();
            // para longe do título, saindo da parte branca para o fundo escuro
            p.vx = (p.x < PIVOT_X ? -1 : 1) * (40 + this.random.nextFloat() * 130);
            p.vy = -90 + this.random.nextFloat() * 130;
            p.life = 1.2f + this.random.nextFloat() * 1.3f;
            p.size = 52 + this.random.nextFloat() * 40;
            p.letter = this.random.nextInt(26);
            p.color = this.random.nextBoolean() ? 0xB57BFF : this.random.nextBoolean() ? 0x7FE8FF : 0xE9D9FF;
            this.glyphs.add(p);
        }
        this.spawn = Math.min(this.spawn, 1);
        for (Iterator<Glyph> it = this.glyphs.iterator(); it.hasNext(); ) {
            Glyph p = it.next();
            p.age += delta;
            if (p.age >= p.life) {
                it.remove();
                continue;
            }
            p.x += p.vx * delta;
            p.y += p.vy * delta;
            p.vy -= 35 * delta;
            float fade = Mth.sin(Mth.PI * p.age / p.life);
            MenuDraw.image(g, GLYPHS[p.letter], 8, 8, p.x, p.y, p.size, p.size, 0,
                    MenuDraw.argb(alpha * fade, p.color));
        }
    }
}
