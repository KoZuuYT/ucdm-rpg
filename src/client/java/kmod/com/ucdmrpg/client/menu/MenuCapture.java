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
        at(1.9f, "0a_logo");
        at(4.45f, "0b_subindo");
        at(5.35f, "0c_chegando");
        force(7.2f, null);
        at(8.0f, "1_menu");
        force(8.2f, UcdmTitleScreen.Item.SINGLE);
        at(9.0f, "2_singleplayer");
        force(9.2f, UcdmTitleScreen.Item.TITLE);
        at(10.3f, "3_titulo");
        force(10.5f, UcdmTitleScreen.Item.GEAR);
        at(11.2f, "4_opcoes_icone");
        force(11.4f, null);
        step(11.6f, mc -> mc.getWindow().setWindowed(1024, 768));
        at(13.0f, "5_quadrado");
        step(13.2f, mc -> mc.getWindow().setWindowed(1600, 900));
        step(14.0f, mc -> mc.gui.setScreen(new ChangelogScreen(mc.gui.screen())));
        at(15.0f, "7_novidades");
        step(15.5f, mc -> mc.gui.setScreen(new OptionsScreen(mc.gui.screen(), mc.options)));
        at(16.7f, "8_opcoes");
        step(17.5f, Minecraft::stop);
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
