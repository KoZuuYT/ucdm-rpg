package kmod.com.ucdmrpg.client.menu;

import com.mojang.blaze3d.platform.InputConstants;
import kmod.com.ucdmrpg.UcdmRpg;
import kmod.com.ucdmrpg.menu.MenuArt;
import kmod.com.ucdmrpg.menu.MenuLayout;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.Musics;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/** O menu principal do UCDM, desenhado a partir da arte do menu.kra. */
public class UcdmTitleScreen extends Screen {
    /** tudo o que reage ao mouse. */
    public enum Item {
        SINGLE(MenuArt.SINGLE, 1.18f),
        MULTI(MenuArt.MULTI, 1.06f),
        GEAR(MenuArt.GEAR, 1.3f),
        ESSENTIAL(MenuArt.ESSENTIAL, 1.42f),
        EXIT(MenuArt.EXIT, 0.9f),
        VERSION(null, 1.55f),
        CUBE_TOP(MenuArt.CUBE_TOP, 1.7f),
        CUBE_BOTTOM(MenuArt.CUBE_BOTTOM, 0.8f),
        TITLE(null, 1f);

        final MenuArt.Sprite sprite;
        final float pitch;

        Item(MenuArt.Sprite sprite, float pitch) {
            this.sprite = sprite;
            this.pitch = pitch;
        }
    }

    private final float[] hover = new float[Item.values().length];
    private final float[] flash = new float[Item.values().length];
    private final TitleLogo logo = new TitleLogo();
    private final MenuIntro intro = new MenuIntro();
    private Item hovered;
    private Item keyboard;
    private int selected;
    private float arrowX = MenuArt.SINGLE.x();
    private float arrowY = MenuArt.SINGLE.cy();
    private float gearAngle;
    private long lastFrame = Util.getMillis();
    private int lastMouseX = -1;
    private int lastMouseY = -1;
    private String notice = "";
    private float noticeTime;
    private static boolean started;

    /** o menu principal já apareceu nesta execução (o carregamento inicial acabou)? */
    public static boolean gameStarted() {
        return started;
    }

    /** usado só pela captura automática de prints: finge que o mouse está sobre um item. */
    Item forced;

    public UcdmTitleScreen() {
        super(Component.translatable("narrator.screen.title"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public Music getBackgroundMusic() {
        return Musics.MENU;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        // o fundo é desenhado junto com o resto
    }

    MenuLayout layout() {
        return MenuLayout.of(this.minecraft.getWindow().getWidth(), this.minecraft.getWindow().getHeight());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        long now = Util.getMillis();
        float delta = Math.min(0.1f, (now - this.lastFrame) / 1000f);
        this.lastFrame = now;
        float t = MenuTheme.seconds();
        MenuLayout l = layout();

        if (mouseX != this.lastMouseX || mouseY != this.lastMouseY) {
            this.lastMouseX = mouseX;
            this.lastMouseY = mouseY;
            this.keyboard = null;
        }
        int scale = this.minecraft.getWindow().getGuiScale();
        updateHover(this.intro.running() ? null : itemAt(l, mouseX * (double) scale, mouseY * (double) scale), delta);

        MenuDraw.begin(g);
        // a abertura só começa depois que a tela de carregamento sai da frente
        if (this.minecraft.gui.overlay() == null) {
            started = true;
            this.intro.advance(delta);
        }
        if (this.intro.showingLogo()) {
            g.fill(0, 0, l.width(), l.height(), 0xFF000000);
            this.intro.drawLogo(g, l);
            MenuDraw.end(g);
            return;
        }
        float rise = this.intro.riseOffset(l);
        if (rise > 0) {
            g.fill(0, 0, l.width(), l.height(), 0xFF000000);
            g.pose().pushMatrix();
            g.pose().translate(0, rise);
        }
        MenuTheme.checker(g, l);
        drawSpotlight(g, l);
        MenuTheme.frame(g, l);
        MenuTheme.notch(g, l);

        // cada peça chega na sua vez, subindo um pouco e aparecendo
        piece(g, l, 0, 1920, 105, 1920, -400, () -> drawVersion(g, l, t));
        piece(g, l, 1, 1965, 590, -300, 2300, () -> this.logo.draw(g, l, 1f, hover(Item.TITLE), t, delta));
        piece(g, l, 2, 160, 2010, -400, 900, () -> drawCube(g, l, Item.CUBE_BOTTOM, MenuArt.CUBE_BOTTOM, t, 2.1f));
        piece(g, l, 2, 3715, 135, 4240, 1400, () -> drawCube(g, l, Item.CUBE_TOP, MenuArt.CUBE_TOP, t, 0f));
        piece(g, l, 3, MenuArt.SINGLE.cx(), MenuArt.SINGLE.cy(), 4200, 1900,
                () -> drawButton(g, l, Item.SINGLE, MenuArt.SINGLE, MenuArt.SINGLE_WHITE, t));
        piece(g, l, 4, MenuArt.MULTI.cx(), MenuArt.MULTI.cy(), -400, 1900,
                () -> drawButton(g, l, Item.MULTI, MenuArt.MULTI, MenuArt.MULTI_WHITE, t));
        piece(g, l, 5, MenuArt.ARROW.cx(), MenuArt.ARROW.cy(), -500, 700, () -> drawArrow(g, l, t, delta));
        piece(g, l, 6, MenuArt.GEAR.cx(), MenuArt.GEAR.cy(), 300, 2500,
                () -> drawIcon(g, l, Item.GEAR, MenuArt.GEAR, MenuArt.GEAR_WHITE, text("menu.ucdmrpg.options"), t, delta));
        piece(g, l, 7, MenuArt.ESSENTIAL.cx(), MenuArt.ESSENTIAL.cy(), 2900, 2600,
                () -> drawIcon(g, l, Item.ESSENTIAL, MenuArt.ESSENTIAL, MenuArt.ESSENTIAL_WHITE, text("menu.ucdmrpg.essential"), t, delta));
        piece(g, l, 8, MenuArt.EXIT.cx(), MenuArt.EXIT.cy(), 3600, 2500,
                () -> drawIcon(g, l, Item.EXIT, MenuArt.EXIT, MenuArt.EXIT_WHITE, text("menu.ucdmrpg.quit"), t, delta));
        drawNotice(g, l, delta);
        if (rise > 0) {
            g.pose().popMatrix();
        }
        float veil = this.intro.riseVeil();
        if (veil > 0.01f) {
            MenuDraw.rect(g, 0, 0, l.width(), l.height(), MenuDraw.argb(veil, 0x000000));
        }
        MenuDraw.end(g);
    }

    private void piece(GuiGraphicsExtractor g, MenuLayout l, int order, float toX, float toY, float fromX, float fromY,
                       Runnable drawing) {
        float a = this.intro.appear(order);
        this.intro.trail(g, l, order, l.x(toX), l.y(toY), l.x(fromX), l.y(fromY));
        if (a <= 0) {
            return;
        }
        MenuDraw.fade = a;
        g.pose().pushMatrix();
        g.pose().translate(0, (1 - a) * l.size(140));
        drawing.run();
        g.pose().popMatrix();
        MenuDraw.fade = 1;
    }

    // ------------------------------------------------------------------ interação

    private float hover(Item item) {
        return this.hover[item.ordinal()];
    }

    private Item itemAt(MenuLayout l, double px, double py) {
        for (Item item : new Item[]{Item.CUBE_TOP, Item.CUBE_BOTTOM}) {
            MenuArt.Sprite s = item.sprite;
            double x0 = l.edgeX(s.x());
            double y0 = l.edgeY(s.y());
            if (px >= x0 && px < x0 + l.size(s.w()) && py >= y0 && py < y0 + l.size(s.h())) {
                return item;
            }
        }
        // versão e papel, no recorte do topo
        float cx = l.x(1920);
        if (px >= cx - l.size(320) && px < cx + l.size(360) && py < l.size(205)) {
            return Item.VERSION;
        }
        for (Item item : new Item[]{Item.SINGLE, Item.MULTI}) {
            MenuArt.Sprite s = item.sprite;
            if (l.over(px, py, s.x() - 40, s.y() - 25, s.w() + 80, s.h() + 50)) {
                return item;
            }
        }
        for (Item item : new Item[]{Item.GEAR, Item.ESSENTIAL, Item.EXIT}) {
            MenuArt.Sprite s = item.sprite;
            if (l.over(px, py, s.x() - 20, s.y() - 25, s.w() + 40, s.h() + 50)) {
                return item;
            }
        }
        if (l.over(px, py, 1290, 330, 1330, 610)) {
            return Item.TITLE;
        }
        return null;
    }

    private void updateHover(Item mouse, float delta) {
        Item now = this.forced != null ? this.forced : this.keyboard != null ? this.keyboard : mouse;
        if (now != this.hovered) {
            this.hovered = now;
            if (now != null) {
                onEnter(now);
            }
        }
        for (Item item : Item.values()) {
            int i = item.ordinal();
            this.hover[i] = MenuDraw.approach(this.hover[i], item == now ? 1 : 0, 14, delta);
            this.flash[i] = MenuDraw.approach(this.flash[i], 0, 7, delta);
        }
    }

    private void onEnter(Item item) {
        this.flash[item.ordinal()] = 1;
        if (item == Item.SINGLE) {
            this.selected = 0;
        } else if (item == Item.MULTI) {
            this.selected = 1;
        }
        if (item == Item.TITLE) {
            MenuDraw.sound(SoundEvents.ENCHANTMENT_TABLE_USE, 1.25f, 0.35f);
            MenuDraw.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.7f, 0.8f);
        } else if (item == Item.CUBE_TOP || item == Item.CUBE_BOTTOM) {
            MenuDraw.sound(SoundEvents.AMETHYST_BLOCK_CHIME, item.pitch, 0.7f);
        } else {
            MenuDraw.sound(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, item.pitch, 0.55f);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (this.intro.running()) {
            this.intro.skip();
            return true;
        }
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        int scale = this.minecraft.getWindow().getGuiScale();
        Item item = itemAt(layout(), event.x() * scale, event.y() * scale);
        if (item == null) {
            return false;
        }
        activate(item);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.intro.running()) {
            this.intro.skip();
            return true;
        }
        Item current = this.keyboard != null ? this.keyboard : this.selected == 0 ? Item.SINGLE : Item.MULTI;
        boolean icon = current == Item.GEAR || current == Item.ESSENTIAL || current == Item.EXIT;
        if (event.isUp()) {
            this.keyboard = icon ? Item.MULTI : Item.SINGLE;
        } else if (event.isDown()) {
            this.keyboard = current == Item.SINGLE ? Item.MULTI : icon ? current : Item.GEAR;
        } else if (event.isLeft() && icon) {
            this.keyboard = current == Item.EXIT ? Item.ESSENTIAL : Item.GEAR;
        } else if (event.isRight() && icon) {
            this.keyboard = current == Item.GEAR ? Item.ESSENTIAL : Item.EXIT;
        } else if (event.isConfirmation() || event.isSelection()) {
            activate(current);
        } else {
            return super.keyPressed(event);
        }
        return true;
    }

    void activate(Item item) {
        if (item == Item.TITLE || item == Item.CUBE_TOP || item == Item.CUBE_BOTTOM) {
            this.flash[item.ordinal()] = 1;
            MenuDraw.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.5f, 1f);
            return;
        }
        MenuDraw.sound(SoundEvents.UI_BUTTON_CLICK.value(), 1f, 1f);
        switch (item) {
            case SINGLE -> CreateWorldScreen.openFresh(this.minecraft, () -> this.minecraft.gui.setScreen(this));
            case MULTI -> openMultiplayer();
            case GEAR -> this.minecraft.gui.setScreen(new OptionsScreen(this, this.minecraft.options));
            case ESSENTIAL -> openEssential();
            case EXIT -> this.minecraft.stop();
            case VERSION -> {
                MenuDraw.sound(SoundEvents.BOOK_PAGE_TURN, 1f, 1f);
                this.minecraft.gui.setScreen(new ChangelogScreen(this));
            }
            default -> {
            }
        }
    }

    private static String text(String key) {
        return Component.translatable(key).getString();
    }

    private void openMultiplayer() {
        if (!this.minecraft.allowsMultiplayer()) {
            notice(text("menu.ucdmrpg.no_multiplayer"));
            return;
        }
        this.minecraft.gui.setScreen(this.minecraft.options.skipMultiplayerWarning
                ? new JoinMultiplayerScreen(this) : new SafetyScreen(this));
    }

    private void openEssential() {
        if (EssentialBridge.isInstalled()) {
            this.minecraft.gui.setScreen(new EssentialMenuScreen(this));
        } else {
            notice(text("menu.ucdmrpg.no_essential"));
        }
    }

    private void notice(String text) {
        this.notice = text;
        this.noticeTime = 3;
        MenuDraw.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.5f, 1f);
    }

    // ------------------------------------------------------------------ desenho

    private void image(GuiGraphicsExtractor g, MenuLayout l, MenuArt.Sprite s, float alpha) {
        MenuDraw.image(g, s, l.x(s.cx()), l.y(s.cy()), l.size(s.w()), l.size(s.h()), 0, MenuDraw.argb(alpha, 0xFFFFFF));
    }

    /** o holofote desce até a barra de baixo, mesmo em telas quadradas. */
    private void drawSpotlight(GuiGraphicsExtractor g, MenuLayout l) {
        MenuArt.Sprite s = MenuArt.SPOTLIGHT;
        float top = l.y(s.y());
        float height = Math.max(1, l.edgeY(2004) - top);
        MenuDraw.image(g, s, l.x(s.cx()), top + height / 2, l.size(s.w()), height, 0, 0xFFFFFFFF);
    }

    private void drawButton(GuiGraphicsExtractor g, MenuLayout l, Item item, MenuArt.Sprite s, MenuArt.Sprite white, float t) {
        float h = hover(item);
        boolean on = this.selected == item.ordinal();
        float idle = Mth.sin(t * 1.6f + item.ordinal() * 1.7f) * 5;
        float grow = 1 + h * 0.09f + (on ? 0.015f * Mth.sin(t * 3f) : 0);
        float angle = h * Mth.sin(t * 5f) * 0.012f;
        float cx = l.x(s.cx());
        float cy = l.y(s.cy() + idle);
        // as letras ficam douradas, como o título
        int tint = 0xFF000000 | 0xFF0000 | Math.round(255 - 35 * h) << 8 | Math.round(255 - 150 * h);
        MenuDraw.image(g, s, cx, cy, l.size(s.w()) * grow, l.size(s.h()) * grow, angle, tint);
        MenuDraw.image(g, white, cx, cy, l.size(s.w()) * grow, l.size(s.h()) * grow, angle,
                MenuDraw.argb(this.flash[item.ordinal()] * 0.7f, 0xFFFFFF));
    }

    private void drawArrow(GuiGraphicsExtractor g, MenuLayout l, float t, float delta) {
        MenuArt.Sprite target = this.selected == 0 ? MenuArt.SINGLE : MenuArt.MULTI;
        this.arrowX = MenuDraw.approach(this.arrowX, target.x(), 12, delta);
        this.arrowY = MenuDraw.approach(this.arrowY, target.cy(), 16, delta);
        MenuArt.Sprite s = MenuArt.ARROW;
        float bob = Mth.sin(t * 4.5f) * 22;
        float squash = 1 + Mth.sin(t * 4.5f) * 0.05f;
        float cx = this.arrowX - 100 - s.w() / 2f + bob;
        MenuDraw.image(g, s, l.x(cx), l.y(this.arrowY), l.size(s.w()) * squash, l.size(s.h()) / squash, 0, 0xFFFFFFFF);
    }

    private void drawIcon(GuiGraphicsExtractor g, MenuLayout l, Item item, MenuArt.Sprite s, MenuArt.Sprite white,
                          String label, float t, float delta) {
        float h = hover(item);
        float idle = Mth.sin(t * 1.8f + item.ordinal() * 1.3f) * 8;
        float cx = s.cx();
        float cy = s.cy() + idle - 22 * h;
        float w = s.w() * (1 + 0.2f * h);
        float height = s.h() * (1 + 0.2f * h);
        float angle = Mth.sin(t * 1.1f + item.ordinal()) * 0.03f;
        if (item == Item.GEAR) {
            this.gearAngle += delta * (0.25f + h * 3.5f);
            angle = this.gearAngle;
        } else if (item == Item.ESSENTIAL) {
            // gira como uma moeda
            w *= Mth.lerp(h, 1f, Math.abs(Mth.cos(t * 4f)) * 0.75f + 0.25f);
        } else if (item == Item.EXIT) {
            cx += h * (18 + Mth.sin(t * 9f) * 10);
        }
        MenuDraw.image(g, s, l.x(cx), l.y(cy), l.size(w), l.size(height), angle, 0xFFFFFFFF);
        MenuDraw.image(g, white, l.x(cx), l.y(cy), l.size(w), l.size(height), angle,
                MenuDraw.argb(this.flash[item.ordinal()] * 0.8f, 0xFFFFFF));
        if (h > 0.05f) {
            float px = l.size(9);
            MenuText.draw(g, label, l.x(s.cx()) - MenuText.width(label, px) / 2, l.y(1925 + 20 * (1 - h)), px, h, 0xFFFFFF);
        }
    }

    private void drawCube(GuiGraphicsExtractor g, MenuLayout l, Item item, MenuArt.Sprite s, float t, float phase) {
        float h = hover(item);
        float size = 1 + 0.12f * h + 0.1f * this.flash[item.ordinal()];
        float cx = l.edgeX(s.x()) + l.size(s.w()) / 2;
        float cy = l.edgeY(s.y()) + l.size(s.h()) / 2 + Mth.sin(t * 1.4f + phase) * l.size(9);
        float angle = Mth.sin(t * 0.9f + phase) * 0.05f + h * Mth.sin(t * 7f) * 0.09f;
        MenuDraw.image(g, s, cx, cy, l.size(s.w()) * size, l.size(s.h()) * size, angle, 0xFFFFFFFF);
    }

    private void drawVersion(GuiGraphicsExtractor g, MenuLayout l, float t) {
        float h = hover(Item.VERSION);
        String version = "v" + FabricLoader.getInstance().getModContainer(UcdmRpg.MOD_ID)
                .map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("?");
        float px = l.size(15) * (1 + 0.08f * h);
        MenuArt.Sprite s = MenuArt.PAPER;
        float size = 1 + 0.2f * h;
        // texto e papel formam um só bloco, centrado na tela e alinhado pelo meio
        float textWidth = MenuText.width(version, px);
        float gap = l.size(46);
        float paperWidth = l.size(s.w());
        float start = l.x(1920) - (textWidth + gap + paperWidth) / 2;
        float middle = l.size(s.y() + s.h() / 2f + Mth.sin(t * 2.6f) * 5);
        MenuText.draw(g, version, start, middle - px * 4.2f, px, 1f, h > 0.5f ? 0xFFF1A8 : 0xCFC4C0);
        float wiggle = Mth.sin(t * 2.2f) * 0.07f + h * Mth.sin(t * 9f) * 0.16f;
        MenuDraw.image(g, s, start + textWidth + gap + paperWidth / 2, middle, paperWidth * size,
                l.size(s.h()) * size, wiggle, 0xFFFFFFFF);
        if (h > 0.05f) {
            float small = l.size(8);
            String label = text("menu.ucdmrpg.news");
            MenuText.draw(g, label, l.x(1920) - MenuText.width(label, small) / 2, l.size(215), small, h, 0xFFFFFF);
        }
    }

    private void drawNotice(GuiGraphicsExtractor g, MenuLayout l, float delta) {
        if (this.noticeTime <= 0) {
            return;
        }
        this.noticeTime -= delta;
        float px = l.size(10);
        MenuText.draw(g, this.notice, l.x(1920) - MenuText.width(this.notice, px) / 2, l.y(1575), px,
                Math.min(1, this.noticeTime), 0xFFD0D0);
    }
}
