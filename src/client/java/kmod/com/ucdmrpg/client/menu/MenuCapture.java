package kmod.com.ucdmrpg.client.menu;

import kmod.com.ucdmrpg.UcdmRpg;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Só para desenvolvimento: com a variável WW_MENU_CAPTURE=1 o jogo percorre o menu sozinho, tira prints
 * (run/screenshots/menu_*.png) e fecha. Sem a variável nada disto é ligado.
 */
public final class MenuCapture {
    private record Step(float at, Consumer<Minecraft> action) {
    }

    private static final List<Step> STEPS = new ArrayList<>();
    private static long start;
    private static int next;

    private MenuCapture() {
    }

    public static void initIfRequested() {
        if (!"1".equals(System.getenv("WW_MENU_CAPTURE"))) {
            return;
        }
        script();
        ClientTickEvents.END_CLIENT_TICK.register(MenuCapture::tick);
    }

    private static void script() {
        at(2.5f, "1_menu");
        force(3.0f, UcdmTitleScreen.Item.SINGLE);
        at(3.8f, "2_singleplayer");
        force(4.2f, UcdmTitleScreen.Item.TITLE);
        at(5.2f, "3_titulo");
        force(5.5f, UcdmTitleScreen.Item.GEAR);
        at(6.2f, "4_opcoes_icone");
        force(6.4f, null);
        step(6.6f, mc -> mc.getWindow().setWindowed(1024, 768));
        at(8.0f, "5_quadrado");
        step(8.2f, mc -> mc.getWindow().setWindowed(1800, 700));
        at(9.6f, "6_largo");
        step(9.8f, mc -> mc.getWindow().setWindowed(1600, 900));
        step(10.5f, mc -> mc.gui.setScreen(new ChangelogScreen(mc.gui.screen())));
        at(11.5f, "7_novidades");
        step(12.0f, mc -> mc.gui.setScreen(new OptionsScreen(mc.gui.screen(), mc.options)));
        at(13.2f, "8_opcoes");
        step(14.0f, Minecraft::stop);
    }

    private static void step(float at, Consumer<Minecraft> action) {
        STEPS.add(new Step(at, action));
    }

    private static void at(float at, String name) {
        step(at, mc -> Screenshot.grab(mc.gameDirectory, "menu_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1,
                message -> UcdmRpg.LOGGER.info("print {}", name)));
    }

    private static void force(float at, UcdmTitleScreen.Item item) {
        step(at, mc -> {
            if (mc.gui.screen() instanceof UcdmTitleScreen screen) {
                screen.forced = item;
            }
        });
    }

    private static void tick(Minecraft mc) {
        if (start == 0) {
            if (!(mc.gui.screen() instanceof UcdmTitleScreen) || mc.gui.overlay() != null) {
                return;
            }
            start = Util.getMillis();
        }
        float seconds = (Util.getMillis() - start) / 1000f;
        while (next < STEPS.size() && STEPS.get(next).at() <= seconds) {
            STEPS.get(next++).action().accept(mc);
        }
    }
}
