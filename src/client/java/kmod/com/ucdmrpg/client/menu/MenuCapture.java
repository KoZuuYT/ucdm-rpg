package kmod.com.ucdmrpg.client.menu;

import kmod.com.ucdmrpg.UcdmRpg;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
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
        step(8.5f, mc -> mc.gui.setScreen(new OptionsScreen(mc.gui.screen(), mc.options)));
        at(9.8f, "8_opcoes");
        step(10.3f, mc -> mc.gui.setScreen(new SelectWorldScreen(mc.gui.screen())));
        at(12.0f, "9_mundos");
        step(12.5f, mc -> mc.gui.setScreen(new JoinMultiplayerScreen(mc.gui.screen())));
        at(14.0f, "10_multiplayer");
        step(14.5f, mc -> CreateWorldScreen.openFresh(mc, () -> mc.gui.setScreen(null)));
        at(17.5f, "11_criar_mundo");
        step(18.5f, Minecraft::stop);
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
