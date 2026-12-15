package kmod.com.ucdmrpg.client.progress;

import kmod.com.ucdmrpg.client.ui.Caps;
import com.mojang.blaze3d.platform.InputConstants;
import kmod.com.ucdmrpg.character.Attribute;
import kmod.com.ucdmrpg.character.Category;
import kmod.com.ucdmrpg.character.CharacterSheet;
import kmod.com.ucdmrpg.client.Keys;
import kmod.com.ucdmrpg.client.cyber.ClinicScreen;
import kmod.com.ucdmrpg.cyber.Cyberware;
import kmod.com.ucdmrpg.client.hud.HudEditorScreen;
import kmod.com.ucdmrpg.client.hud.HudSounds;
import kmod.com.ucdmrpg.client.menu.MenuDraw;
import kmod.com.ucdmrpg.client.menu.MenuText;
import kmod.com.ucdmrpg.client.menu.MenuTheme;
import kmod.com.ucdmrpg.client.ui.Portrait;
import kmod.com.ucdmrpg.client.ui.UiKit;
import kmod.com.ucdmrpg.menu.MenuLayout;
import kmod.com.ucdmrpg.progress.ProgressPackets;
import kmod.com.ucdmrpg.progress.Progression;
import kmod.com.ucdmrpg.progress.Stats;
import kmod.com.ucdmrpg.util.Numbers;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.List;

/** O menu de treino (tecla V): a ficha e os seis atributos, comprados com pontos de treino. Medidas em 3840x2160. */
public class TrainingScreen extends Screen {
    private static final int[] AMOUNTS = {1, 10, 100};
    private static final float ROW_Y = 470;
    private static final float ROW_H = 208;

    private int amount;
    private int hovered = -1;
    private final float[] hover = new float[17];
    private final float[] flash = new float[6];
    private float openTime;
    private float balloonTime;
    private float lastDelta;
    private long lastFrame = Util.getMillis();

    public TrainingScreen() {
        super(Component.translatable("training.ucdmrpg.title"));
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
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private MenuLayout layout() {
        return MenuLayout.of(this.minecraft.getWindow().getWidth(), this.minecraft.getWindow().getHeight());
    }

    private Stats stats() {
        return Progression.stats(this.minecraft.player);
    }

    /**
     * 0..5 = botão + de cada atributo; 6..8 = quantidade; 9 = fechar; 10..13 = raça, classe, arquétipo e origem;
     * 14 = HUD; 15 = árvore de habilidades.
     */
    private int zoneAt(double mouseX, double mouseY) {
        MenuLayout l = layout();
        int scale = this.minecraft.getWindow().getGuiScale();
        double x = mouseX * scale;
        double y = mouseY * scale;
        for (int i = 0; i < 6; i++) {
            if (l.over(x, y, 3220, ROW_Y + i * ROW_H + 30, 320, 130)) {
                return i;
            }
        }
        for (int i = 0; i < AMOUNTS.length; i++) {
            if (l.over(x, y, 2450 + i * 240, 1740, 220, 130)) {
                return 6 + i;
            }
        }
        for (int i = 0; i < 4; i++) {
            if (l.over(x, y, 340, 960 + i * 150, 1020, 118)) {
                return 10 + i;
            }
        }
        if (l.over(x, y, 3000, 180, 580, 130)) {
            return 14;
        }
        if (l.over(x, y, 2320, 180, 600, 130)) {
            return 15;
        }
        if (l.over(x, y, 1640, 180, 580, 130)) {
            return 16;
        }
        return l.over(x, y, 3200, 1740, 380, 130) ? 9 : -1;
    }

    private void buy(int index) {
        Stats stats = stats();
        Attribute attribute = Attribute.values()[index];
        if (Stats.affordable(stats.progress().spentTotal(), stats.progress().tp(), AMOUNTS[this.amount]) == 0) {
            MenuDraw.sound(SoundEvents.VILLAGER_NO, 1.2f, 0.5f);
            return;
        }
        ClientPlayNetworking.send(new ProgressPackets.Buy(attribute.ordinal(), AMOUNTS[this.amount]));
        this.flash[index] = 1;
        MenuDraw.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.9f + index * 0.14f, 0.9f);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        int zone = zoneAt(event.x(), event.y());
        if (zone == 14) {
            MenuDraw.sound(SoundEvents.BOOK_PAGE_TURN, 1.2f, 1f);
            this.minecraft.gui.setScreen(new HudEditorScreen());
            return true;
        }
        if (zone == 15) {
            MenuDraw.sound(SoundEvents.BOOK_PAGE_TURN, 1.2f, 1f);
            this.minecraft.gui.setScreen(Cyberware.isCyber(this.minecraft.player) ? new ClinicScreen(-1, this)
                    : new SkillTreeScreen(this));
            return true;
        }
        if (zone == 16) {
            MenuDraw.sound(SoundEvents.BOOK_PAGE_TURN, 1.2f, 1f);
            this.minecraft.gui.setScreen(new kmod.com.ucdmrpg.client.duel.DuelScreen(this));
            return true;
        }
        if (zone < 0 || zone > 9) {
            return false;
        }
        MenuDraw.sound(SoundEvents.UI_BUTTON_CLICK.value(), 1f, 0.7f);
        if (zone < 6) {
            buy(zone);
        } else if (zone < 9) {
            this.amount = zone - 6;
        } else {
            onClose();
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (Keys.TRAINING.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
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
        this.lastDelta = delta;
        int zone = zoneAt(mouseX, mouseY);
        if (zone != this.hovered && zone >= 0) {
            MenuDraw.sound(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1.45f, 0.3f);
        }
        this.hovered = zone;
        for (int i = 0; i < this.hover.length; i++) {
            this.hover[i] = MenuDraw.approach(this.hover[i], i == zone ? 1 : 0, 15, delta);
        }
        for (int i = 0; i < this.flash.length; i++) {
            this.flash[i] = MenuDraw.approach(this.flash[i], 0, 4, delta);
        }

        float t = MenuTheme.seconds();
        MenuLayout l = layout();
        float u = l.scale();
        Stats stats = stats();
        CharacterSheet sheet = stats.sheet();
        if (sheet == null) {
            return;
        }
        MenuDraw.begin(g);
        g.fill(0, 0, l.width(), l.height(), MenuDraw.argb(0.55f * Math.min(1, this.openTime * 5), 0x0B070E));

        UiKit.ribbon(g, l.x(260), l.y(180), l.size(1200), l.size(130), u);
        UiKit.title(g, I18n.get("training.ucdmrpg.title"), l.x(880), l.y(245), l.size(11), 1, UiKit.PAPER);

        UiKit.strip(g, l.x(3000), l.y(190), l.size(540), l.size(110), u, UiKit.RUNE, this.hover[14], 0);
        String hud = I18n.get("training.ucdmrpg.hud");
        UiKit.title(g, hud, l.x(3290) + UiKit.shift(u, this.hover[14], 0), l.y(245),
                Math.min(l.size(6), l.size(440) / MenuText.width(hud, 1)), 1, UiKit.PAPER);

        UiKit.strip(g, l.x(2320), l.y(190), l.size(560), l.size(110), u, UiKit.GOLD, this.hover[15], 0);
        String tree = I18n.get(Cyberware.isCyber(this.minecraft.player) ? "clinic.ucdmrpg.body"
                : "training.ucdmrpg.tree");
        UiKit.title(g, tree, l.x(2620) + UiKit.shift(u, this.hover[15], 0), l.y(245),
                Math.min(l.size(6), l.size(460) / MenuText.width(tree, 1)), 1, UiKit.GOLD);

        UiKit.strip(g, l.x(1640), l.y(190), l.size(560), l.size(110), u, UiKit.RED, this.hover[16], 0);
        String duel = I18n.get("training.ucdmrpg.duel");
        UiKit.title(g, duel, l.x(1920) + UiKit.shift(u, this.hover[16], 0), l.y(245),
                Math.min(l.size(6), l.size(440) / MenuText.width(duel, 1)), 1, UiKit.PAPER);

        card(g, l, u, t, stats, sheet);
        rows(g, l, u, t, stats);
        footer(g, l, u, t, stats);
        balloon(g, l, u, t, sheet, mouseX, mouseY);
        MenuDraw.end(g);
    }

    private void card(GuiGraphicsExtractor g, MenuLayout l, float u, float t, Stats stats, CharacterSheet sheet) {
        float slide = (1 - UiKit.easeOut(this.openTime / 0.3f)) * -1600;
        float x = 260 + slide;
        UiKit.panel(g, l.x(x), l.y(440), l.size(1200), l.size(1430), u, 7, t);
        Portrait.head(g, Portrait.look(sheet), l.x(x + 300), l.y(690 + Mth.sin(t * 2) * 8), l.size(430), 0xFFFFFFFF);
        String name = this.minecraft.getUser().getName();
        MenuText.draw(g, name, l.x(x + 540), l.y(530), Math.min(l.size(10), l.size(620) / MenuText.width(name, 1)), 1,
                UiKit.PAPER);
        MenuText.draw(g, I18n.get("training.ucdmrpg.level", stats.level()), l.x(x + 540), l.y(660), l.size(8), 1,
                UiKit.GOLD);
        MenuText.draw(g, I18n.get("training.ucdmrpg.power") + "  " + Numbers.format(stats.power()), l.x(x + 540),
                l.y(780), l.size(6.5f), 1, UiKit.RUNE);

        String race = I18n.get(Category.RACE.nameKey(Category.RACE.byId(sheet.race())));
        Category.Option sub = sheet.subspecies();
        if (sub != null) {
            race += " · " + I18n.get(Category.RACE.nameKey(Category.RACE.byId(sheet.race())) + "." + sub.id());
        }
        String[] values = {race, name(sheet, Category.CLASS), name(sheet, Category.ARCHETYPE),
                name(sheet, Category.ORIGIN)};
        for (int i = 0; i < values.length; i++) {
            float y = 960 + i * 150;
            Category category = Category.values()[i];
            int color = category.byId(sheet.id(category)).color();
            float on = this.hover[10 + i];
            float move = UiKit.shift(u, on, 0);
            UiKit.strip(g, l.x(x + 80), l.y(y), l.size(1020), l.size(118), u, color, on, 0);
            MenuText.draw(g, I18n.get(category.translationKey()), l.x(x + 160) + move, l.y(y + 40),
                    l.size(4.6f), 1, UiKit.MUTED);
            MenuText.draw(g, values[i], l.x(x + 500) + move, l.y(y + 30),
                    Math.min(l.size(6.5f), l.size(570) / MenuText.width(values[i], 1)), 1, UiKit.PAPER);
        }
        // poder liberado
        int release = stats.progress().release();
        MenuText.draw(g, I18n.get("training.ucdmrpg.release", release), l.x(x + 100), l.y(1600), l.size(6), 1,
                UiKit.PAPER);
        bar(g, l, x + 90, 1690, 1010, 60, release / 100f, release > 50 ? UiKit.GOLD : UiKit.RUNE);
        MenuText.draw(g, I18n.get("training.ucdmrpg.release_hint", Keys.POWER.getTranslatedKeyMessage().getString()), l.x(x + 100),
                l.y(1780), Math.min(l.size(4.4f), l.size(1000) / MenuText.width(
                        I18n.get("training.ucdmrpg.release_hint", Keys.POWER.getTranslatedKeyMessage().getString()), 1)), 1,
                UiKit.MUTED);
    }

    /** o balão com tudo sobre a raça, classe, arquétipo ou origem em que o mouse está. */
    private void balloon(GuiGraphicsExtractor g, MenuLayout l, float u, float t, CharacterSheet sheet, int mouseX,
                         int mouseY) {
        int index = this.hovered - 10;
        if (index < 0 || index > 3) {
            this.balloonTime = 0;
            return;
        }
        this.balloonTime += this.lastDelta;
        Category category = Category.values()[index];
        Category.Option option = category.byId(sheet.id(category));
        String base = category.nameKey(option);
        List<Component> blocks = new ArrayList<>();
        blocks.add(Component.translatable(category.descriptionKey(option)).withColor(0xEDE6F2));
        for (int i = 1; !I18n.get(base + ".trait" + i).equals(base + ".trait" + i); i++) {
            String[] trait = I18n.get(base + ".trait" + i).split(": ", 2);
            blocks.add(trait.length < 2 ? Component.literal(trait[0])
                    : Component.literal(trait[0] + "  ").withColor(UiKit.GOLD)
                    .append(Component.literal(trait[1]).withColor(0xCFC4D8)));
        }
        StringBuilder bonus = new StringBuilder();
        for (Attribute attribute : Attribute.values()) {
            int value = option.bonus(attribute);
            if (value != 0) {
                bonus.append(value > 0 ? "+" : "").append(value).append(' ')
                        .append(I18n.get(attribute.translationKey())).append("   ");
            }
        }
        if (!bonus.isEmpty()) {
            blocks.add(Component.literal(bonus.toString().trim()).withColor(option.color()));
        }

        int px = Math.max(1, Math.round(l.size(5.2f)));
        float width = l.size(1250);
        float inner = width - l.size(140);
        float height = l.size(240);
        for (Component block : blocks) {
            height += this.font.split(Caps.of(block), Math.max(40, (int) (inner / px))).size() * px * 11 + l.size(26);
        }
        float pop = UiKit.easeOutBack(this.balloonTime / 0.18f);
        float scale = this.minecraft.getWindow().getGuiScale();
        float x = Math.min(l.width() - width - l.size(60), mouseX * scale + l.size(90));
        float y = Mth.clamp(mouseY * scale - height / 2, l.size(60), l.height() - height - l.size(60));
        g.pose().pushMatrix();
        g.pose().translate(x, y + height / 2);
        g.pose().scale(pop, pop);
        g.pose().translate(-x, -(y + height / 2));
        UiKit.polygon(g, new float[]{x - l.size(60), y + height / 2, x + l.size(10), y + height / 2 - l.size(45),
                x + l.size(10), y + height / 2 + l.size(45)}, UiKit.solid(UiKit.PAPER));
        UiKit.panel(g, x, y, width, height, u, 21 + index, t);
        UiKit.polygon(g, UiKit.slanted(x + l.size(40), y + l.size(40), width - l.size(110), l.size(130), l.size(36)),
                UiKit.solid(UiKit.mix(option.color(), UiKit.INK, 0.45f)));
        String title = I18n.get(base);
        MenuText.draw(g, title, x + l.size(100), y + l.size(60),
                Math.min(l.size(8), (inner - l.size(100)) / MenuText.width(title, 1)), 1, UiKit.PAPER);
        float cursor = y + l.size(215);
        for (Component block : blocks) {
            cursor += UiKit.paragraph(g, block, x + l.size(70), cursor, inner, px, 0xFFFFFFFF) + l.size(26);
        }
        g.pose().popMatrix();
    }

    private static String name(CharacterSheet sheet, Category category) {
        return I18n.get(category.nameKey(category.byId(sheet.id(category))));
    }

    private static void bar(GuiGraphicsExtractor g, MenuLayout l, float x, float y, float w, float h, float fill,
                            int color) {
        UiKit.polygon(g, UiKit.slanted(l.x(x), l.y(y), l.size(w), l.size(h), l.size(h * 0.32f)), UiKit.solid(UiKit.INK));
        if (fill > 0) {
            UiKit.polygon(g, UiKit.slanted(l.x(x + 8), l.y(y + 8), l.size((w - 16) * Math.min(1, fill)),
                    l.size(h - 16), l.size((h - 16) * 0.32f)), UiKit.solid(color));
        }
    }

    private void rows(GuiGraphicsExtractor g, MenuLayout l, float u, float t, Stats stats) {
        int spent = stats.progress().spentTotal();
        for (int i = 0; i < 6; i++) {
            Attribute attribute = Attribute.values()[i];
            float in = UiKit.easeOutBack((this.openTime - 0.05f - i * 0.05f) / 0.32f);
            float x = 1560 + (1 - in) * 2400;
            float y = ROW_Y + i * ROW_H;
            float pop = this.flash[i];
            UiKit.strip(g, l.x(x - pop * 24), l.y(y), l.size(1630 + pop * 48), l.size(180), u, attribute.color(), pop,
                    0);
            MenuDraw.image(g, attribute.icon(), 11, 11, l.x(x + 170), l.y(y + 90), l.size(120 + 40 * pop),
                    l.size(120 + 40 * pop), 0, 0xFFFFFFFF);
            MenuText.draw(g, I18n.get(attribute.translationKey()), l.x(x + 270), l.y(y + 30), l.size(7), 1,
                    attribute.color());
            String effect = effect(stats, attribute);
            MenuText.draw(g, effect, l.x(x + 270), l.y(y + 115),
                    Math.min(l.size(4.2f), l.size(900) / MenuText.width(effect, 1)), 1, UiKit.MUTED);
            UiKit.title(g, Numbers.format(stats.total(attribute)), l.x(x + 1360), l.y(y + 90),
                    l.size(10 + 3 * pop), 1, pop > 0.3f ? UiKit.GOLD : UiKit.PAPER);

            int can = Stats.affordable(spent, stats.progress().tp(), AMOUNTS[this.amount]);
            boolean ok = can > 0;
            UiKit.strip(g, l.x(3220), l.y(y + 30), l.size(260), l.size(120), u, ok ? UiKit.RED : 0x555060,
                    this.hover[i], ok ? 0.3f : 0);
            UiKit.title(g, "+" + (ok ? can : AMOUNTS[this.amount]),
                    l.x(3360) + UiKit.shift(u, this.hover[i], ok ? 0.3f : 0), l.y(y + 90),
                    l.size(7), 1, ok ? UiKit.GOLD : UiKit.MUTED);
        }
    }

    private static String effect(Stats stats, Attribute attribute) {
        return switch (attribute) {
            case STRENGTH -> I18n.get("training.ucdmrpg.effect.strength", percent(stats.meleeMultiplier()));
            case RESISTANCE -> I18n.get("training.ucdmrpg.effect.resistance", percent(1 - stats.damageTaken()));
            case VITALITY -> I18n.get("training.ucdmrpg.effect.vitality", Math.round(stats.healthBonus()));
            case AGILITY -> I18n.get("training.ucdmrpg.effect.agility", percent(stats.speedMultiplier()),
                    percent(stats.attackSpeedMultiplier()));
            case ENERGY -> stats.sheet().race().equals(Cyberware.RACE)
                    ? I18n.get("training.ucdmrpg.effect.neural", Numbers.format(stats.neuralCapacity()),
                    percent(stats.skillPower() - 1))
                    : I18n.get("training.ucdmrpg.effect.energy", Numbers.format(stats.maxEnergy()),
                    percent(stats.skillPower() - 1));
            case CONTROL -> I18n.get("training.ucdmrpg.effect.control", percent(stats.critChance()),
                    percent(1 - stats.cooldownFactor()));
        };
    }

    private static String percent(float value) {
        return Math.round(value * 100) + "%";
    }

    private void footer(GuiGraphicsExtractor g, MenuLayout l, float u, float t, Stats stats) {
        String tp = I18n.get("training.ucdmrpg.points", Numbers.format(stats.progress().tp()));
        MenuDraw.image(g, kmod.com.ucdmrpg.UcdmRpg.id("textures/gui/icon/power.png"), 11, 11, l.x(1650), l.y(1800),
                l.size(120), l.size(120), Mth.sin(t * 2) * 0.15f, 0xFFFFFFFF);
        MenuText.draw(g, tp, l.x(1740), l.y(1735), Math.min(l.size(7), l.size(670) / MenuText.width(tp, 1)), 1, UiKit.GOLD);
        MenuText.draw(g, I18n.get("training.ucdmrpg.next_cost",
                        Numbers.format(Stats.cost(stats.progress().spentTotal()))), l.x(1740), l.y(1830), l.size(4.2f), 1,
                UiKit.MUTED);
        for (int i = 0; i < AMOUNTS.length; i++) {
            boolean selected = i == this.amount;
            UiKit.strip(g, l.x(2450 + i * 240), l.y(1740), l.size(180), l.size(110), u, UiKit.RUNE, this.hover[6 + i],
                    selected ? 1 : 0);
            UiKit.title(g, "x" + AMOUNTS[i], l.x(2545 + i * 240) + UiKit.shift(u, this.hover[6 + i], selected ? 1 : 0),
                    l.y(1795), l.size(6.5f), 1,
                    selected ? UiKit.GOLD : UiKit.PAPER);
        }
        UiKit.strip(g, l.x(3200), l.y(1740), l.size(320), l.size(110), u, UiKit.RED, this.hover[9], 0);
        UiKit.title(g, I18n.get("training.ucdmrpg.close"),
                l.x(3370) + UiKit.shift(u, this.hover[9], 0), l.y(1795), l.size(6.5f), 1,
                UiKit.PAPER);
    }
}
