package kmod.com.ucdmrpg.client.menu;

import kmod.com.ucdmrpg.UcdmRpg;
import kmod.com.ucdmrpg.menu.MenuArt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

import java.util.HashMap;
import java.util.Map;

/** Desenho em pixels reais da janela (independente da "Escala da interface") e sons de interface. */
public final class MenuDraw {
    private static final Map<String, Identifier> TEXTURES = new HashMap<>();

    /** multiplica a opacidade de tudo (usado enquanto as peças do menu estão chegando). */
    static float fade = 1;

    private MenuDraw() {
    }

    public static int faded(int color) {
        return fade >= 1 ? color : Math.round((color >>> 24) * fade) << 24 | (color & 0xFFFFFF);
    }

    public static Identifier texture(String name) {
        return TEXTURES.computeIfAbsent(name, n -> UcdmRpg.id("textures/gui/menu/" + n + ".png"));
    }

    public static int argb(float alpha, int rgb) {
        int a = Math.round(Math.max(0, Math.min(1, alpha)) * 255);
        return a << 24 | (rgb & 0xFFFFFF);
    }

    /** Começa a desenhar em pixels reais; fechar com {@link #end}. */
    public static void begin(GuiGraphicsExtractor g) {
        float k = 1f / Minecraft.getInstance().getWindow().getGuiScale();
        g.pose().pushMatrix();
        g.pose().scale(k, k);
    }

    public static void end(GuiGraphicsExtractor g) {
        g.pose().popMatrix();
    }

    public static void rect(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, int color) {
        int ix0 = Math.round(x0);
        int iy0 = Math.round(y0);
        int ix1 = Math.max(Math.round(x1), ix0 + 1);
        int iy1 = Math.max(Math.round(y1), iy0 + 1);
        g.fill(ix0, iy0, ix1, iy1, faded(color));
    }

    /** Textura centrada em (cx, cy) com tamanho w x h. */
    public static void image(GuiGraphicsExtractor g, MenuArt.Sprite s, float cx, float cy, float w, float h,
                             float angle, int color) {
        image(g, texture(s.name()), s.w(), s.h(), cx, cy, w, h, angle, color);
    }

    public static void image(GuiGraphicsExtractor g, Identifier id, int tw, int th, float cx, float cy, float w, float h,
                             float angle, int color) {
        color = faded(color);
        if ((color >>> 24) == 0 || w <= 0 || h <= 0) {
            return;
        }
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        if (angle != 0) {
            g.pose().rotate(angle);
        }
        g.pose().scale(w / tw, h / th);
        g.pose().translate(-tw / 2f, -th / 2f);
        g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0f, 0f, tw, th, tw, th, color);
        g.pose().popMatrix();
    }

    public static void sound(SoundEvent event, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(event, pitch, volume));
    }

    /** Aproxima {@code value} de {@code target} de forma suave e igual em qualquer FPS. */
    public static float approach(float value, float target, float speed, float seconds) {
        return value + (target - value) * (1 - (float) Math.exp(-speed * seconds));
    }
}
