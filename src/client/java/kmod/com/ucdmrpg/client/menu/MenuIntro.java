package kmod.com.ucdmrpg.client.menu;

import kmod.com.ucdmrpg.menu.MenuArt;
import kmod.com.ucdmrpg.menu.MenuLayout;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

/**
 * Abertura, uma vez por vez que o jogo é aberto: tela preta com a logo da equipe (entra e sai suave), o menu sobe
 * de baixo para cima e cada peça chega no lugar deixando um rastro pontilhado. Clique ou tecla pula.
 */
final class MenuIntro {
    private static final float LOGO_IN = 0.4f;
    private static final float LOGO_FULL = 1.5f;
    private static final float LOGO_OUT = 3.0f;
    private static final float RISE = 4.0f;
    private static final float RISE_END = 4.9f;
    private static final float PIECES = 4.7f;
    private static final float STAGGER = 0.14f;
    private static final float PIECE_TIME = 0.55f;
    private static final float END = PIECES + 9 * STAGGER + PIECE_TIME + 0.3f;

    /** já passou nesta execução do jogo? */
    private static boolean done;
    private static float time;
    private int arrived = -1;

    boolean running() {
        return !done;
    }

    float time() {
        return time;
    }

    void advance(float delta) {
        if (done) {
            return;
        }
        float before = time;
        time += delta;
        if (before < LOGO_IN && time >= LOGO_IN) {
            MenuDraw.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.55f, 1f);
            MenuDraw.sound(SoundEvents.ENCHANTMENT_TABLE_USE, 0.7f, 0.5f);
        }
        if (before < RISE && time >= RISE) {
            MenuDraw.sound(SoundEvents.ENCHANTMENT_TABLE_USE, 1.5f, 0.6f);
        }
        int piece = time < PIECES + PIECE_TIME * 0.7f ? -1 : (int) ((time - PIECES - PIECE_TIME * 0.7f) / STAGGER);
        if (piece > this.arrived && piece < 9) {
            this.arrived = piece;
            MenuDraw.sound(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 0.9f + piece * 0.09f, 0.3f);
        }
        if (time >= END) {
            done = true;
        }
    }

    void skip() {
        if (time < RISE - 0.2f) {
            time = RISE - 0.2f;
        } else {
            done = true;
        }
    }

    /** a logo ainda está na tela (o menu não precisa ser desenhado). */
    boolean showingLogo() {
        return !done && time < RISE;
    }

    /** quanto o menu ainda está abaixo do lugar, em pixels. */
    float riseOffset(MenuLayout l) {
        if (done) {
            return 0;
        }
        float p = Mth.clamp((time - RISE) / (RISE_END - RISE), 0, 1);
        float eased = 1 - (1 - p) * (1 - p) * (1 - p);
        return (1 - eased) * l.height();
    }

    /** véu preto sobre o menu que sobe: some devagar, o menu "acende" enquanto chega. */
    float riseVeil() {
        if (done) {
            return 0;
        }
        float p = Mth.clamp((time - RISE) / (RISE_END - RISE + 0.35f), 0, 1);
        float eased = 1 - p * p * (3 - 2 * p);
        return eased * 0.92f;
    }

    /** 0 = a peça nem apareceu; 1 = no lugar. */
    float appear(int order) {
        if (done) {
            return 1;
        }
        float p = Mth.clamp((time - PIECES - order * STAGGER) / PIECE_TIME, 0, 1);
        return 1 - (1 - p) * (1 - p) * (1 - p);
    }

    void drawLogo(GuiGraphicsExtractor g, MenuLayout l) {
        float alpha = Mth.clamp((time - LOGO_IN) / (LOGO_FULL - LOGO_IN), 0, 1)
                * (1 - Mth.clamp((time - LOGO_OUT) / (RISE - 0.15f - LOGO_OUT), 0, 1));
        alpha = alpha * alpha * (3 - 2 * alpha);
        MenuArt.Sprite s = MenuArt.TEAM_LOGO;
        float grow = 0.95f + 0.05f * Mth.clamp((time - LOGO_IN) / (RISE - LOGO_IN), 0, 1);
        float height = Math.min(l.height() * 0.5f, l.width() * 0.5f * s.h() / s.w()) * grow;
        MenuDraw.image(g, s, l.width() / 2f, l.height() / 2f, height * s.w() / s.h(), height, 0,
                MenuDraw.argb(alpha, 0xFFFFFF));
    }

    /**
     * Rastro pontilhado de uma peça: uma curva que sai de fora da tela e termina em (toX, toY).
     * Some logo depois que a peça chega.
     */
    void trail(GuiGraphicsExtractor g, MenuLayout l, int order, float toX, float toY, float fromX, float fromY) {
        if (done) {
            return;
        }
        float p = (time - PIECES - order * STAGGER) / PIECE_TIME;
        if (p <= 0 || p >= 1.6f) {
            return;
        }
        float head = Math.min(1, 1 - (1 - Math.min(1, p)) * (1 - Math.min(1, p)));
        float tail = Mth.clamp(head - 0.55f + Math.max(0, p - 0.8f) * 0.9f, 0, 1);
        float fade = Mth.clamp((1.6f - p) / 0.6f, 0, 1);
        float midX = (fromX + toX) / 2 + (fromX < toX ? 1 : -1) * l.size(380);
        float midY = (fromY + toY) / 2 - l.size(160);
        int dots = 44;
        float size = Math.max(2, l.size(14));
        for (int i = 0; i <= dots; i++) {
            float u = i / (float) dots;
            if (u < tail || u > head || i % 2 != 0) {
                continue;
            }
            float x = (1 - u) * (1 - u) * fromX + 2 * (1 - u) * u * midX + u * u * toX;
            float y = (1 - u) * (1 - u) * fromY + 2 * (1 - u) * u * midY + u * u * toY;
            float strength = fade * (0.25f + 0.75f * (u - tail) / Math.max(0.01f, head - tail));
            MenuDraw.rect(g, x - size / 2, y - size / 2, x + size / 2, y + size / 2, MenuDraw.argb(strength, 0xFFFFFF));
        }
    }
}
