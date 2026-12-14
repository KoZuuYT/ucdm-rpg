package kmod.com.ucdmrpg.client.menu;

import com.mojang.blaze3d.platform.InputConstants;
import kmod.com.ucdmrpg.menu.MenuArt;
import kmod.com.ucdmrpg.menu.MenuLayout;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/** As opções do Essential reunidas em um submenu com a cara do menu principal. */
public class EssentialMenuScreen extends Screen {
    private static final int BACK = EssentialBridge.Page.values().length;
    private static final float FIRST_Y = 720;
    private static final float STEP = 190;
    private static final float BACK_Y = 1640;

    private final Screen parent;
    private final float[] hover = new float[BACK + 1];
    private int selected;
    private int hovered = -1;
    private float arrowY = FIRST_Y;
    private long lastFrame = Util.getMillis();
    private int lastMouseX = -1;
    private int lastMouseY = -1;
    private String notice = "";
    private float noticeTime;

    public EssentialMenuScreen(Screen parent) {
        super(Component.literal("Essential"));
        this.parent = parent;
    }

    private MenuLayout layout() {
        return MenuLayout.of(this.minecraft.getWindow().getWidth(), this.minecraft.getWindow().getHeight());
    }

    private static String label(int index) {
        return Component.translatable(index == BACK ? "menu.ucdmrpg.back" : EssentialBridge.Page.values()[index].label)
                .getString();
    }

    private static float rowY(int index) {
        return index == BACK ? BACK_Y : FIRST_Y + index * STEP;
    }

    private int rowAt(MenuLayout l, double px, double py) {
        for (int i = 0; i <= BACK; i++) {
            if (l.over(px, py, 1120, rowY(i) - 85, 1600, 170)) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.parent);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        MenuLayout l = layout();
        MenuDraw.begin(g);
        MenuTheme.checker(g, l);
        MenuTheme.frame(g, l);
        MenuTheme.notch(g, l);
        MenuDraw.end(g);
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
            int scale = this.minecraft.getWindow().getGuiScale();
            int row = rowAt(l, mouseX * (double) scale, mouseY * (double) scale);
            if (row != this.hovered) {
                this.hovered = row;
                if (row >= 0) {
                    select(row);
                }
            }
        }

        MenuDraw.begin(g);
        MenuArt.Sprite icon = MenuArt.ESSENTIAL;
        float size = 230 + Mth.sin(t * 2f) * 8;
        MenuDraw.image(g, icon, l.x(1920), l.y(330 + Mth.sin(t * 1.6f) * 10), l.size(size), l.size(size),
                Mth.sin(t * 0.9f) * 0.06f, 0xFFFFFFFF);
        float tp = l.size(16);
        MenuText.draw(g, "ESSENTIAL", l.x(1920) - MenuText.width("ESSENTIAL", tp) / 2, l.y(490), tp, 1f, 0xFFE08A);

        for (int i = 0; i <= BACK; i++) {
            this.hover[i] = MenuDraw.approach(this.hover[i], i == this.selected ? 1 : 0, 14, delta);
            float h = this.hover[i];
            float px = l.size(13) * (1 + 0.1f * h);
            MenuText.draw(g, label(i), l.x(1920) - MenuText.width(label(i), px) / 2, l.y(rowY(i)) - px * 4, px, 1f,
                    h > 0.5f ? 0xFFE08A : 0xD2C6C2);
        }

        this.arrowY = MenuDraw.approach(this.arrowY, rowY(this.selected), 16, delta);
        MenuArt.Sprite arrow = MenuArt.ARROW;
        float half = MenuText.width(label(this.selected), 13 * 1.1f) / 2;
        float x = 1920 - half - 80 - arrow.w() * 0.4f + Mth.sin(t * 4.5f) * 20;
        MenuDraw.image(g, arrow, l.x(x), l.y(this.arrowY), l.size(arrow.w() * 0.75f), l.size(arrow.h() * 0.75f), 0,
                0xFFFFFFFF);

        if (this.noticeTime > 0) {
            this.noticeTime -= delta;
            float px = l.size(9);
            MenuText.draw(g, this.notice, l.x(1920) - MenuText.width(this.notice, px) / 2, l.y(1790), px,
                    Math.min(1, this.noticeTime), 0xFFD0D0);
        }
        MenuDraw.end(g);
    }

    private void select(int row) {
        if (row != this.selected) {
            this.selected = row;
            MenuDraw.sound(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1.1f + row * 0.08f, 0.55f);
        }
    }

    private void activate(int row) {
        MenuDraw.sound(SoundEvents.UI_BUTTON_CLICK.value(), 1f, 1f);
        if (row == BACK) {
            onClose();
        } else if (!EssentialBridge.isInstalled()) {
            warn(Component.translatable("menu.ucdmrpg.no_essential").getString());
        } else if (!EssentialBridge.open(EssentialBridge.Page.values()[row])) {
            warn(Component.translatable("menu.ucdmrpg.essential_failed").getString());
        }
    }

    private void warn(String text) {
        this.notice = text;
        this.noticeTime = 3;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int scale = this.minecraft.getWindow().getGuiScale();
        int row = event.button() == InputConstants.MOUSE_BUTTON_LEFT ? rowAt(layout(), event.x() * scale, event.y() * scale) : -1;
        if (row < 0) {
            return false;
        }
        activate(row);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isUp()) {
            select(Math.max(0, this.selected - 1));
        } else if (event.isDown()) {
            select(Math.min(BACK, this.selected + 1));
        } else if (event.isConfirmation() || event.isSelection()) {
            activate(this.selected);
        } else {
            return super.keyPressed(event);
        }
        return true;
    }
}
