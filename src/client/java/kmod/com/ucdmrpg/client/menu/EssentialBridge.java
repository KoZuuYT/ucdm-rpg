package kmod.com.ucdmrpg.client.menu;

import kmod.com.ucdmrpg.UcdmRpg;
import net.minecraft.client.gui.screens.Screen;

/**
 * Abre as telas do Essential sem depender dele para compilar ou rodar (tudo por reflexão). Os nomes abaixo são do
 * Essential 1.5.3; se uma versão nova mudar algum, o botão avisa em vez de derrubar o jogo.
 */
final class EssentialBridge {
    enum Page {
        FRIENDS("menu.ucdmrpg.essential.friends"),
        WARDROBE("menu.ucdmrpg.essential.wardrobe"),
        PICTURES("menu.ucdmrpg.essential.pictures"),
        SETTINGS("menu.ucdmrpg.essential.settings");

        /** chave de tradução. */
        final String label;

        Page(String label) {
            this.label = label;
        }
    }

    private static final String GUI_UTIL = "gg.essential.util.GuiUtil";

    private EssentialBridge() {
    }

    static boolean isInstalled() {
        try {
            Class.forName(GUI_UTIL, false, EssentialBridge.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    /** @return false se o Essential não deixou abrir (o motivo vai para o log). */
    static boolean open(Page page) {
        try {
            Screen screen = switch (page) {
                case FRIENDS -> create("gg.essential.gui.friends.SocialMenu");
                case WARDROBE -> create("gg.essential.gui.wardrobe.Wardrobe");
                case PICTURES -> create("gg.essential.gui.screenshot.components.ScreenshotBrowser");
                case SETTINGS -> settings();
            };
            Class<?> util = Class.forName(GUI_UTIL);
            Object instance = util.getField("INSTANCE").get(null);
            util.getMethod("openScreen", Screen.class).invoke(instance, screen);
            return true;
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            UcdmRpg.LOGGER.error("Não foi possível abrir a tela {} do Essential", page, e);
            return false;
        }
    }

    private static Screen create(String name) throws ReflectiveOperationException {
        return (Screen) Class.forName(name).getConstructor().newInstance();
    }

    private static Screen settings() throws ReflectiveOperationException {
        Class<?> config = Class.forName("gg.essential.config.McEssentialConfig");
        Object instance = config.getField("INSTANCE").get(null);
        return (Screen) config.getMethod("gui", String.class).invoke(instance, (Object) null);
    }
}
