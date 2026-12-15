package kmod.com.ucdmrpg.client.duel;

import com.mojang.blaze3d.platform.InputConstants;
import kmod.com.ucdmrpg.client.hud.HudSounds;
import kmod.com.ucdmrpg.client.menu.MenuDraw;
import kmod.com.ucdmrpg.client.menu.MenuText;
import kmod.com.ucdmrpg.client.menu.MenuTheme;
import kmod.com.ucdmrpg.client.ui.UiKit;
import kmod.com.ucdmrpg.combat.Duels;
import kmod.com.ucdmrpg.menu.MenuLayout;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/** O desafio recebido: mostra as regras e deixa aceitar ou recusar. */
public class DuelInviteScreen extends Screen {
    private static final String[] NAMES = {"attributes", "equipment", "powers", "healing", "rounds"};
    private static final int ACCEPT = 0;
    private static final int DECLINE = 1;

    private final float[] hover = new float[2];
    private int hovered = -1;
    private float openTime;
    private long lastFrame = Util.getMillis();

    public DuelInviteScreen() {
        super(Component.translatable("duel.ucdmrpg.invite_title"));
    }

    @Override
    protected void init() {
        if (this.openTime == 0) {
            HudSounds.menu(true);
        }
    }

    @Override
    public void onClose() {
        HudSounds.menu(false);
        this.minecraft.gui.setScreen(null);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private MenuLayout layout() {
        return MenuLayout.of(this.minecraft.getWindow().getWidth(), this.minecraft.getWindow().getHeight());
    }

    private int zoneAt(double mouseX, double mouseY) {
        MenuLayout l = layout();
        int scale = this.minecraft.getWindow().getGuiScale();
        double x = mouseX * scale;
        double y = mouseY * scale;
        if (l.over(x, y, 1160, 1500, 760, 130)) {
            return ACCEPT;
        }
        return l.over(x, y, 2040, 1500, 640, 130) ? DECLINE : -1;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        int zone = zoneAt(event.x(), event.y());
        if (zone < 0) {
            return false;
        }
        MenuDraw.sound(SoundEvents.UI_BUTTON_CLICK.value(), zone == ACCEPT ? 1.3f : 0.8f, 0.8f);
        DuelClient.answer(zone == ACCEPT);
        onClose();
        return true;
    }

    private static int value(Duels.Rules rules, int row) {
        return switch (row) {
            case 0 -> rules.attributes();
            case 1 -> rules.equipment();
            case 2 -> rules.powers();
            case 3 -> rules.healing();
            default -> rules.rounds();
        };
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        // desenhado junto
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        if (!DuelClient.pending()) {
            onClose();
            return;
        }
        long now = Util.getMillis();
        float delta = Math.min(0.1f, (now - this.lastFrame) / 1000f);
        this.lastFrame = now;
        this.openTime += delta;
        int zone = zoneAt(mouseX, mouseY);
        if (zone != this.hovered && zone >= 0) {
            MenuDraw.sound(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1.45f, 0.3f);
        }
        this.hovered = zone;
        for (int i = 0; i < 2; i++) {
            this.hover[i] = MenuDraw.approach(this.hover[i], i == zone ? 1 : 0, 15, delta);
        }
        float t = MenuTheme.seconds();
        MenuLayout l = layout();
        float u = l.scale();
        MenuDraw.begin(g);
        g.fill(0, 0, l.width(), l.height(), MenuDraw.argb(0.8f * Math.min(1, this.openTime * 5), 0x0B070E));
        float pop = UiKit.easeOutBack(this.openTime / 0.35f);

        UiKit.panel(g, l.x(1000), l.y(330), l.size(1840), l.size(1320), u, 41, t);
        UiKit.ribbon(g, l.x(1100), l.y(250), l.size(1500), l.size(130), u);
        UiKit.title(g, I18n.get("duel.ucdmrpg.invite_title"), l.x(1850), l.y(315),
                Math.min(l.size(9), l.size(1380) / MenuText.width(I18n.get("duel.ucdmrpg.invite_title"), 1)), 1,
                UiKit.PAPER);
        String from = DuelClient.inviteFrom() == null ? "" : DuelClient.inviteFrom();
        UiKit.title(g, from, l.x(1920), l.y(500) - l.size(40) * (1 - Mth.clamp(pop, 0, 1)),
                Math.min(l.size(12), l.size(1500) / MenuText.width(from, 1)), 1, UiKit.GOLD);

        Duels.Rules rules = DuelClient.inviteRules();
        for (int row = 0; row < 5; row++) {
            float y = 640 + row * 150;
            MenuText.draw(g, I18n.get("duel.ucdmrpg.rule." + NAMES[row]), l.x(1160), l.y(y), l.size(5.2f), 1,
                    UiKit.MUTED);
            String option = I18n.get("duel.ucdmrpg.opt." + NAMES[row] + "." + value(rules, row));
            MenuText.draw(g, option, l.x(2000), l.y(y), l.size(5.6f), 1,
                    value(rules, row) == 0 && row < 4 ? UiKit.PAPER : UiKit.GOLD);
        }

        UiKit.strip(g, l.x(1160), l.y(1500), l.size(760), l.size(130), u, UiKit.GOLD, this.hover[ACCEPT], 0.4f);
        UiKit.title(g, I18n.get("duel.ucdmrpg.accept"), l.x(1540) + UiKit.shift(u, this.hover[ACCEPT], 0.4f),
                l.y(1565), l.size(7), 1, UiKit.PAPER);
        UiKit.strip(g, l.x(2040), l.y(1500), l.size(640), l.size(130), u, UiKit.RED, this.hover[DECLINE], 0);
        UiKit.title(g, I18n.get("duel.ucdmrpg.decline"), l.x(2360) + UiKit.shift(u, this.hover[DECLINE], 0),
                l.y(1565), l.size(7), 1, UiKit.PAPER);
        MenuDraw.end(g);
    }
}
