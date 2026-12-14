package kmod.com.ucdmrpg.test;

import kmod.com.ucdmrpg.menu.MenuArt;
import kmod.com.ucdmrpg.menu.MenuLayout;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;

/** O menu precisa caber em qualquer resolução sem esticar. */
public class MenuLayoutGameTests {
    private static final int[][] SIZES = {
            {854, 480}, {1024, 768}, {1280, 720}, {1366, 768}, {1920, 1080}, {1920, 1200},
            {2560, 1080}, {3440, 1440}, {3840, 2160}, {1280, 1024}, {900, 1600},
    };

    @GameTest
    public void menuCabeEmQualquerResolucao(GameTestHelper context) {
        MenuArt.Sprite[] centrais = {MenuArt.OUTLINE0, MenuArt.OUTLINE2, MenuArt.TITLE, MenuArt.SINGLE, MenuArt.MULTI,
                MenuArt.GEAR, MenuArt.EXIT, MenuArt.ARROW};
        for (int[] size : SIZES) {
            MenuLayout l = MenuLayout.of(size[0], size[1]);
            String res = size[0] + "x" + size[1];
            for (MenuArt.Sprite s : centrais) {
                check(context, l.x(s.x()) >= 0 && l.x(s.x() + s.w()) <= size[0] + 0.5f, s.name() + " sai pelos lados em " + res);
                check(context, l.y(s.y()) >= 0 && l.y(s.y() + s.h()) <= size[1] + 0.5f, s.name() + " sai por cima/baixo em " + res);
            }
            check(context, l.edgeX(0) == 0 && l.edgeX(3840) == size[0], "borda lateral solta em " + res);
            check(context, l.edgeY(0) == 0 && l.edgeY(2160) == size[1], "borda vertical solta em " + res);
            // os cubos dos cantos não podem cobrir os ícones do rodapé
            check(context, l.edgeX(MenuArt.CUBE_BOTTOM.x()) + l.size(MenuArt.CUBE_BOTTOM.w()) < l.x(MenuArt.GEAR.x()),
                    "cubo cobre os ícones em " + res);
        }
        context.succeed();
    }

    private static void check(GameTestHelper context, boolean ok, String message) {
        context.assertTrue(ok, Component.literal(message));
    }
}
