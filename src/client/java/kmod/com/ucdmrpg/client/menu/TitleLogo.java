package kmod.com.ucdmrpg.client.menu;

import kmod.com.ucdmrpg.menu.MenuArt;
import kmod.com.ucdmrpg.menu.MenuLayout;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** O título: outline branca, UCDM + subtítulo e as runas. */
final class TitleLogo {
    void draw(GuiGraphicsExtractor g, MenuLayout l, float alpha, float hover, float seconds, float delta) {
        int color = MenuDraw.argb(alpha, 0xFFFFFF);
        place(g, l, MenuArt.OUTLINE0, color);
        place(g, l, MenuArt.TITLE, color);
        for (MenuArt.Sprite rune : MenuArt.RUNES) {
            place(g, l, rune, color);
        }
    }

    private static void place(GuiGraphicsExtractor g, MenuLayout l, MenuArt.Sprite s, int color) {
        MenuDraw.image(g, s, l.x(s.cx()), l.y(s.cy()), l.size(s.w()), l.size(s.h()), 0, color);
    }
}
