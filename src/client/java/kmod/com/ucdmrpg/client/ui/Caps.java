package kmod.com.ucdmrpg.client.ui;

import kmod.com.ucdmrpg.UcdmRpg;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * Texto na fonte Small Caps do mod (assets/ucdmrpg/font/smallcaps.json): maiúsculas altas e minúsculas desenhadas
 * como maiúsculas pequenas. Toda interface do mod passa por aqui.
 */
public final class Caps {
    public static final Style STYLE = Style.EMPTY.withFont(new FontDescription.Resource(UcdmRpg.id("smallcaps")));

    private Caps() {
    }

    public static MutableComponent of(String text) {
        return Component.literal(text).withStyle(STYLE);
    }

    /** coloca um texto já montado na fonte (os pedaços de dentro herdam). */
    public static MutableComponent of(Component text) {
        return Component.empty().withStyle(STYLE).append(text);
    }

    public static int width(String text) {
        return Minecraft.getInstance().font.width(of(text));
    }
}
