package kmod.com.ucdmrpg.client.duel;

import com.mojang.blaze3d.platform.InputConstants;
import kmod.com.ucdmrpg.client.hud.HudSounds;
import kmod.com.ucdmrpg.client.menu.MenuDraw;
import kmod.com.ucdmrpg.client.menu.MenuText;
import kmod.com.ucdmrpg.client.menu.MenuTheme;
import kmod.com.ucdmrpg.client.ui.UiKit;
import kmod.com.ucdmrpg.combat.Duels;
import kmod.com.ucdmrpg.menu.MenuLayout;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * O pedido de duelo (aberto pelo menu do jogador): escolhe o rival, monta as regras e envia. Medidas em 3840x2160.
 */
public class DuelScreen extends Screen {
    private static final int ROWS = 5;
    /** os valores possíveis de cada regra. */
    private static final int[][] VALUES = {{0, 1}, {0, 1}, {0, 1, 2}, {0, 1}, {1, 3, 5}};
    private static final String[] NAMES = {"attributes", "equipment", "powers", "healing", "rounds"};
    private static final int PLAYERS = 8;
    private static final int OPTION = 100;
    private static final int FREE = 200;
    private static final int FAIR = 201;
    private static final int SEND = 210;
    private static final int CLOSE = 211;

    private final Screen parent;
    private final int[] rule = {0, 0, 0, 0, 0};
    private final float[] hover = new float[260];
    private List<PlayerInfo> others = List.of();
    private UUID chosen;
    private int scroll;
    private int hovered = -1;
    private float openTime;
    private long lastFrame = Util.getMillis();

    public DuelScreen(Screen parent) {
        super(Component.translatable("duel.ucdmrpg.title"));
        this.parent = parent;
        apply(Duels.Rules.FAIR);
    }

    private void apply(Duels.Rules rules) {
        int[] values = {rules.attributes(), rules.equipment(), rules.powers(), rules.healing(), rules.rounds()};
        for (int row = 0; row < ROWS; row++) {
            for (int option = 0; option < VALUES[row].length; option++) {
                if (VALUES[row][option] == values[row]) {
                    this.rule[row] = option;
                }
            }
        }
    }

    private Duels.Rules rules() {
        return new Duels.Rules(VALUES[0][this.rule[0]], VALUES[1][this.rule[1]], VALUES[2][this.rule[2]],
                VALUES[3][this.rule[3]], VALUES[4][this.rule[4]]);
    }

    @Override
    protected void init() {
        if (this.openTime == 0) {
            HudSounds.menu(true);
        }
        refresh();
    }

    private void refresh() {
        var connection = this.minecraft.getConnection();
        if (connection == null) {
            return;
        }
        this.others = connection.getOnlinePlayers().stream()
                .filter(info -> !info.getProfile().id().equals(this.minecraft.player.getUUID()))
                .sorted(Comparator.comparing(info -> info.getProfile().name().toLowerCase())).toList();
        if (this.chosen != null && this.others.stream().noneMatch(info -> info.getProfile().id().equals(this.chosen))) {
            this.chosen = null;
        }
    }

    @Override
    public void onClose() {
        HudSounds.menu(false);
        this.minecraft.gui.setScreen(this.parent);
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
        for (int i = 0; i < Math.min(PLAYERS, this.others.size() - this.scroll); i++) {
            if (l.over(x, y, 340, 450 + i * 150, 1160, 118)) {
                return i;
            }
        }
        for (int row = 0; row < ROWS; row++) {
            for (int option = 0; option < VALUES[row].length; option++) {
                if (l.over(x, y, 1820 + option * 600, 520 + row * 230, 520, 110)) {
                    return OPTION + row * 10 + option;
                }
            }
        }
        if (l.over(x, y, 1820, 1720, 520, 110)) {
            return FREE;
        }
        if (l.over(x, y, 2400, 1720, 520, 110)) {
            return FAIR;
        }
        if (l.over(x, y, 3000, 1860, 560, 130)) {
            return SEND;
        }
        return l.over(x, y, 340, 1860, 380, 130) ? CLOSE : -1;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        int max = Math.max(0, this.others.size() - PLAYERS);
        this.scroll = Mth.clamp(this.scroll - (int) Math.signum(dy), 0, max);
        return true;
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
        if (zone == CLOSE) {
            MenuDraw.sound(SoundEvents.UI_BUTTON_CLICK.value(), 1f, 0.7f);
            onClose();
        } else if (zone == SEND) {
            if (this.chosen == null) {
                MenuDraw.sound(SoundEvents.VILLAGER_NO, 1.2f, 0.5f);
                return true;
            }
            ClientPlayNetworking.send(new Duels.Challenge(this.chosen, rules()));
            MenuDraw.sound(SoundEvents.UI_BUTTON_CLICK.value(), 1.3f, 0.8f);
            MenuDraw.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.4f, 1f);
            onClose();
        } else if (zone == FREE || zone == FAIR) {
            apply(zone == FREE ? Duels.Rules.FREE : Duels.Rules.FAIR);
            MenuDraw.sound(SoundEvents.UI_BUTTON_CLICK.value(), zone == FREE ? 0.9f : 1.3f, 0.7f);
        } else if (zone >= OPTION) {
            int row = (zone - OPTION) / 10;
            this.rule[row] = (zone - OPTION) % 10;
            MenuDraw.sound(SoundEvents.UI_BUTTON_CLICK.value(), 1f + this.rule[row] * 0.2f, 0.7f);
        } else {
            this.chosen = this.others.get(this.scroll + zone).getProfile().id();
            MenuDraw.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f, 0.8f);
        }
        return true;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        // desenhado junto
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        if (this.minecraft.player == null) {
            return;
        }
        long now = Util.getMillis();
        float delta = Math.min(0.1f, (now - this.lastFrame) / 1000f);
        this.lastFrame = now;
        this.openTime += delta;
        if (this.minecraft.player.tickCount % 40 == 0) {
            refresh();
        }
        int zone = zoneAt(mouseX, mouseY);
        if (zone != this.hovered && zone >= 0) {
            MenuDraw.sound(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1.45f, 0.3f);
        }
        this.hovered = zone;
        for (int i = 0; i < this.hover.length; i++) {
            this.hover[i] = MenuDraw.approach(this.hover[i], i == zone ? 1 : 0, 15, delta);
        }
        float t = MenuTheme.seconds();
        MenuLayout l = layout();
        float u = l.scale();
        MenuDraw.begin(g);
        g.fill(0, 0, l.width(), l.height(), MenuDraw.argb(0.88f * Math.min(1, this.openTime * 5), 0x0B070E));

        UiKit.ribbon(g, l.x(260), l.y(150), l.size(1100), l.size(130), u);
        UiKit.title(g, I18n.get("duel.ucdmrpg.title"), l.x(810), l.y(215), l.size(11), 1, UiKit.PAPER);

        players(g, l, u, t);
        rules(g, l, u);
        footer(g, l, u);
        MenuDraw.end(g);
    }

    private void players(GuiGraphicsExtractor g, MenuLayout l, float u, float t) {
        MenuText.draw(g, I18n.get("duel.ucdmrpg.players"), l.x(340), l.y(340), l.size(6), 1, UiKit.MUTED);
        if (this.others.isEmpty()) {
            MenuText.draw(g, I18n.get("duel.ucdmrpg.nobody"), l.x(340), l.y(480), l.size(6), 1, UiKit.PAPER);
            MenuText.draw(g, I18n.get("duel.ucdmrpg.nobody_hint"), l.x(340), l.y(580), l.size(4.6f), 1, UiKit.MUTED);
            return;
        }
        for (int i = 0; i < Math.min(PLAYERS, this.others.size() - this.scroll); i++) {
            PlayerInfo info = this.others.get(this.scroll + i);
            boolean selected = info.getProfile().id().equals(this.chosen);
            float in = UiKit.easeOutBack((this.openTime - i * 0.04f) / 0.3f);
            if (in <= 0) {
                continue;
            }
            float y = l.y(450 + i * 150);
            UiKit.strip(g, l.x(340) - l.size(300) * (1 - Mth.clamp(in, 0, 1)), y, l.size(1160), l.size(118), u,
                    selected ? UiKit.GOLD : UiKit.RUNE, this.hover[i], selected ? 1 : 0);
            UiKit.title(g, info.getProfile().name(), l.x(790) + UiKit.shift(u, this.hover[i], selected ? 1 : 0),
                    y + l.size(59), Math.min(l.size(7), l.size(900) / MenuText.width(info.getProfile().name(), 1)), 1,
                    selected ? UiKit.GOLD : UiKit.PAPER);
        }
        if (this.others.size() > PLAYERS) {
            MenuText.draw(g, "▲▼  " + (this.scroll + 1) + "-" + Math.min(this.others.size(), this.scroll + PLAYERS)
                    + " / " + this.others.size(), l.x(340), l.y(1680), l.size(4.6f), 1, UiKit.MUTED);
        }
    }

    private void rules(GuiGraphicsExtractor g, MenuLayout l, float u) {
        MenuText.draw(g, I18n.get("duel.ucdmrpg.rules"), l.x(1820), l.y(340), l.size(6), 1, UiKit.MUTED);
        for (int row = 0; row < ROWS; row++) {
            float top = 450 + row * 230;
            MenuText.draw(g, I18n.get("duel.ucdmrpg.rule." + NAMES[row]), l.x(1820), l.y(top), l.size(5.4f), 1,
                    UiKit.PAPER);
            for (int option = 0; option < VALUES[row].length; option++) {
                boolean selected = this.rule[row] == option;
                int index = OPTION + row * 10 + option;
                float in = UiKit.easeOutBack((this.openTime - 0.1f - row * 0.05f - option * 0.03f) / 0.3f);
                if (in <= 0) {
                    continue;
                }
                float x = l.x(1820 + option * 600) + l.size(500) * (1 - Mth.clamp(in, 0, 1));
                float y = l.y(top + 70);
                UiKit.strip(g, x, y, l.size(520), l.size(110), u, selected ? UiKit.GOLD : 0x6C6078,
                        this.hover[index], selected ? 1 : 0);
                String label = I18n.get("duel.ucdmrpg.opt." + NAMES[row] + "." + VALUES[row][option]);
                UiKit.title(g, label, x + l.size(260) + UiKit.shift(u, this.hover[index], selected ? 1 : 0),
                        y + l.size(55), Math.min(l.size(5.6f), l.size(460) / MenuText.width(label, 1)), 1,
                        selected ? UiKit.GOLD : UiKit.PAPER);
            }
        }
        // explicação da regra sob o mouse
        if (this.hovered >= OPTION && this.hovered < FREE) {
            int row = (this.hovered - OPTION) / 10;
            int option = (this.hovered - OPTION) % 10;
            UiKit.paragraph(g, Component.translatable("duel.ucdmrpg.opt." + NAMES[row] + "." + VALUES[row][option]
                    + ".desc"), l.x(1820), l.y(1610), l.size(1700), Math.max(1, Math.round(l.size(4.6f))), UiKit.MUTED);
        }
        for (int i = 0; i < 2; i++) {
            int zone = FREE + i;
            UiKit.strip(g, l.x(1820 + i * 580), l.y(1720), l.size(520), l.size(110), u, i == 0 ? UiKit.RUNE : UiKit.GOLD,
                    this.hover[zone], 0);
            UiKit.title(g, I18n.get(i == 0 ? "duel.ucdmrpg.free" : "duel.ucdmrpg.fair"),
                    l.x(2080 + i * 580) + UiKit.shift(u, this.hover[zone], 0), l.y(1775), l.size(6), 1, UiKit.PAPER);
        }
    }

    private void footer(GuiGraphicsExtractor g, MenuLayout l, float u) {
        boolean ready = this.chosen != null;
        UiKit.strip(g, l.x(3000), l.y(1860), l.size(560), l.size(130), u, ready ? UiKit.RED : 0x6C6078,
                this.hover[SEND], ready ? 0.4f : 0);
        UiKit.title(g, I18n.get("duel.ucdmrpg.send"), l.x(3280) + UiKit.shift(u, this.hover[SEND], 0), l.y(1925),
                l.size(6.5f), 1, ready ? UiKit.PAPER : UiKit.MUTED);
        UiKit.strip(g, l.x(340), l.y(1860), l.size(380), l.size(130), u, UiKit.RED, this.hover[CLOSE], 0);
        UiKit.title(g, I18n.get("duel.ucdmrpg.close"), l.x(530) + UiKit.shift(u, this.hover[CLOSE], 0), l.y(1925),
                l.size(6.5f), 1, UiKit.PAPER);
    }
}
