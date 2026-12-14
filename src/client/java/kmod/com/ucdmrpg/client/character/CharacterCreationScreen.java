package kmod.com.ucdmrpg.client.character;

import com.mojang.blaze3d.platform.InputConstants;
import kmod.com.ucdmrpg.UcdmRpg;
import kmod.com.ucdmrpg.character.Attribute;
import kmod.com.ucdmrpg.character.Category;
import kmod.com.ucdmrpg.character.CharacterPackets;
import kmod.com.ucdmrpg.character.CharacterSheet;
import kmod.com.ucdmrpg.client.menu.MenuDraw;
import kmod.com.ucdmrpg.client.menu.MenuTheme;
import kmod.com.ucdmrpg.client.menu.MenuText;
import kmod.com.ucdmrpg.client.menu.UcdmTitleScreen;
import kmod.com.ucdmrpg.client.ui.UiKit;
import kmod.com.ucdmrpg.menu.MenuArt;
import kmod.com.ucdmrpg.menu.MenuLayout;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * A criação do personagem, na primeira entrada em um mundo: um passo para cada escolha (raça, classe, arquétipo,
 * origem) e a ficha no fim. Medidas em 3840x2160, como o menu principal.
 */
public class CharacterCreationScreen extends Screen {
    private static final Category[] STEPS = Category.values();
    private static final int SUMMARY = STEPS.length;
    private static final float ROW_Y = 560;
    private static final float ROW_STEP = 200;
    private static final float CENTER_X = 1900;
    private static final float CENTER_Y = 1040;

    /** um botão da tela, nas medidas do desenho. */
    private record Zone(String id, int index, float x, float y, float w, float h) {
    }

    private final int[] choice = new int[STEPS.length];
    /** sub-espécie lembrada para cada raça. */
    private final int[] variant = new int[Category.RACE.options().size()];
    private final float[] hover = new float[32];
    private final Runnable onDone;
    private final Random random = new Random();
    private int step;
    private int hovered = -1;
    private float stepTime;
    private float leaving = -1;
    private float spin;
    private float[] radar;
    private long lastFrame = Util.getMillis();
    private int lastMouseX = -1;
    private int lastMouseY = -1;

    public CharacterCreationScreen(Runnable onDone) {
        super(Component.translatable("character.ucdmrpg.title"));
        this.onDone = onDone;
    }

    @Override
    public boolean isPauseScreen() {
        return this.leaving < 0;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    private MenuLayout layout() {
        return MenuLayout.of(this.minecraft.getWindow().getWidth(), this.minecraft.getWindow().getHeight());
    }

    private Category.Option picked(int category) {
        return STEPS[category].options().get(this.choice[category]);
    }

    private CharacterSheet sheet() {
        Category.Option subspecies = subspecies();
        return new CharacterSheet(picked(0).id(), picked(1).id(), picked(2).id(), picked(3).id(),
                subspecies == null ? "" : subspecies.id());
    }

    /** a sub-espécie escolhida para a raça atual, ou null se ela não tem. */
    private Category.Option subspecies() {
        List<Category.Option> variants = picked(0).variants();
        return variants.isEmpty() ? null : variants.get(this.variant[this.choice[0]]);
    }

    /** o que se vê na tela: na raça, a sub-espécie manda na cor e no retrato. */
    private Category.Option shown(int category) {
        Category.Option subspecies = category == 0 ? subspecies() : null;
        return subspecies == null ? picked(category) : subspecies;
    }

    private String shownName(int category) {
        String name = I18n.get(STEPS[category].nameKey(picked(category)));
        Category.Option subspecies = category == 0 ? subspecies() : null;
        return subspecies == null ? name
                : name + " · " + I18n.get(STEPS[category].nameKey(picked(category)) + "." + subspecies.id());
    }

    private boolean choosingVariant() {
        return this.step == 0 && !picked(0).variants().isEmpty();
    }

    // ------------------------------------------------------------------ botões

    private List<Zone> zones() {
        List<Zone> zones = new ArrayList<>();
        for (int i = 0; i <= SUMMARY; i++) {
            zones.add(new Zone("tab", i, 260 + i * 672, 350, 620, 110));
        }
        if (this.step < SUMMARY) {
            for (int i = 0; i < STEPS[this.step].options().size(); i++) {
                zones.add(new Zone("option", i, 250, ROW_Y + i * rowStep(), 860, rowStep() - 30));
            }
            if (choosingVariant()) {
                for (int i = 0; i < picked(0).variants().size(); i++) {
                    zones.add(new Zone("variant", i, 1345 + i * 375, 1600, 360, 140));
                }
            }
            zones.add(new Zone("next", 0, 2000, 1810, 700, 140));
        } else {
            for (int i = 0; i < SUMMARY; i++) {
                zones.add(new Zone("edit", i, 250, ROW_Y + i * 280, 860, 230));
            }
            zones.add(new Zone("begin", 0, 1600, 1800, 1200, 170));
        }
        if (this.step > 0) {
            zones.add(new Zone("back", 0, 250, 1810, 520, 140));
        }
        zones.add(new Zone("random", 0, 860, 1810, 560, 140));
        zones.add(new Zone("leave", 0, 3060, 170, 520, 100));
        return zones;
    }

    private float rowStep() {
        return STEPS[this.step].options().size() > 5 ? 172 : ROW_STEP;
    }

    private static int slot(Zone zone) {
        return switch (zone.id) {
            case "tab" -> zone.index;
            case "option" -> 6 + zone.index;
            case "variant" -> 26 + zone.index;
            case "edit" -> 14 + zone.index;
            case "next" -> 20;
            case "begin" -> 21;
            case "back" -> 22;
            case "random" -> 23;
            default -> 24;
        };
    }

    private Zone zoneAt(double mouseX, double mouseY) {
        MenuLayout l = layout();
        int scale = this.minecraft.getWindow().getGuiScale();
        for (Zone zone : zones()) {
            if (l.over(mouseX * scale, mouseY * scale, zone.x, zone.y, zone.w, zone.h)) {
                return zone;
            }
        }
        return null;
    }

    private void goTo(int target) {
        target = Mth.clamp(target, 0, SUMMARY);
        if (target != this.step) {
            this.step = target;
            this.stepTime = 0;
            MenuDraw.sound(SoundEvents.BOOK_PAGE_TURN, 1.1f, 0.9f);
        }
    }

    private void select(int option) {
        int size = STEPS[this.step].options().size();
        option = Math.floorMod(option, size);
        if (option != this.choice[this.step]) {
            this.choice[this.step] = option;
            this.spin = 1;
            MenuDraw.sound(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 0.9f + option * 0.1f, 0.6f);
            MenuDraw.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.1f + option * 0.12f, 0.5f);
        }
    }

    private void selectVariant(int index) {
        index = Math.floorMod(index, picked(0).variants().size());
        if (index != this.variant[this.choice[0]]) {
            this.variant[this.choice[0]] = index;
            this.spin = 1;
            MenuDraw.sound(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1.2f + index * 0.12f, 0.6f);
            MenuDraw.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.5f + index * 0.15f, 0.5f);
        }
    }

    private void activate(Zone zone) {
        if (this.leaving >= 0) {
            return;
        }
        switch (zone.id) {
            case "tab", "edit" -> goTo(zone.index);
            case "option" -> {
                if (zone.index == this.choice[this.step]) {
                    goTo(this.step + 1);
                } else {
                    select(zone.index);
                }
            }
            case "variant" -> selectVariant(zone.index);
            case "next" -> goTo(this.step + 1);
            case "back" -> goTo(this.step - 1);
            case "random" -> randomize();
            case "begin" -> confirm();
            case "leave" -> leaveWorld();
            default -> {
            }
        }
    }

    private void randomize() {
        for (int i = 0; i < STEPS.length; i++) {
            if (this.step == SUMMARY || this.step == i) {
                this.choice[i] = this.random.nextInt(STEPS[i].options().size());
                if (i == 0 && !picked(0).variants().isEmpty()) {
                    this.variant[this.choice[0]] = this.random.nextInt(picked(0).variants().size());
                }
            }
        }
        this.spin = 1;
        MenuDraw.sound(SoundEvents.ENCHANTMENT_TABLE_USE, 1.6f, 0.7f);
    }

    private void confirm() {
        ClientPlayNetworking.send(new CharacterPackets.Choose(sheet()));
        this.leaving = 0;
        MenuDraw.sound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 0.8f);
        MenuDraw.sound(SoundEvents.ENCHANTMENT_TABLE_USE, 0.8f, 1f);
    }

    private void leaveWorld() {
        this.onDone.run();
        this.minecraft.disconnectWithSavingScreen();
        this.minecraft.gui.setScreen(new UcdmTitleScreen());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        Zone zone = zoneAt(event.x(), event.y());
        if (zone == null) {
            return false;
        }
        MenuDraw.sound(SoundEvents.UI_BUTTON_CLICK.value(), 1f, 0.8f);
        activate(zone);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.leaving >= 0) {
            return true;
        }
        if (event.isUp() && this.step < SUMMARY) {
            select(this.choice[this.step] - 1);
        } else if (event.isDown() && this.step < SUMMARY) {
            select(this.choice[this.step] + 1);
        } else if (choosingVariant() && (event.key() == InputConstants.KEY_Q || event.key() == InputConstants.KEY_E)) {
            selectVariant(this.variant[this.choice[0]] + (event.key() == InputConstants.KEY_E ? 1 : -1));
        } else if (event.isLeft()) {
            goTo(this.step - 1);
        } else if (event.isRight()) {
            goTo(this.step + 1);
        } else if (event.isConfirmation() || event.isSelection()) {
            if (this.step == SUMMARY) {
                confirm();
            } else {
                goTo(this.step + 1);
            }
        } else {
            return super.keyPressed(event);
        }
        return true;
    }

    // ------------------------------------------------------------------ desenho

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        // tudo é desenhado junto
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        long now = Util.getMillis();
        float delta = Math.min(0.1f, (now - this.lastFrame) / 1000f);
        this.lastFrame = now;
        this.stepTime += delta;
        this.spin = MenuDraw.approach(this.spin, 0, 5, delta);
        if (this.leaving >= 0) {
            this.leaving += delta;
            if (this.leaving > 1.3f) {
                this.onDone.run();
                this.minecraft.gui.setScreen(null);
                return;
            }
        }
        float t = MenuTheme.seconds();
        MenuLayout l = layout();
        float u = l.scale();

        if (mouseX != this.lastMouseX || mouseY != this.lastMouseY) {
            this.lastMouseX = mouseX;
            this.lastMouseY = mouseY;
            Zone zone = zoneAt(mouseX, mouseY);
            int slot = zone == null ? -1 : slot(zone);
            if (slot != this.hovered && slot >= 0) {
                MenuDraw.sound(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1.45f, 0.3f);
            }
            this.hovered = slot;
        }
        for (int i = 0; i < this.hover.length; i++) {
            this.hover[i] = MenuDraw.approach(this.hover[i], i == this.hovered ? 1 : 0, 15, delta);
        }

        MenuDraw.begin(g);
        MenuTheme.checker(g, l);
        MenuTheme.frame(g, l);
        header(g, l, u, t);
        if (this.step < SUMMARY) {
            options(g, l, u, t);
            emblem(g, l, u, t);
            details(g, l, u, t);
        } else {
            summary(g, l, u, t);
        }
        footer(g, l, u, t);
        if (this.leaving >= 0) {
            burst(g, l, u);
        }
        MenuDraw.end(g);
    }

    private void header(GuiGraphicsExtractor g, MenuLayout l, float u, float t) {
        String title = I18n.get("character.ucdmrpg.title");
        UiKit.ribbon(g, l.x(260), l.y(180), l.size(1500), l.size(120), u);
        UiKit.title(g, title, l.x(1030), l.y(240), Math.min(l.size(11), l.size(1320) / MenuText.width(title, 1)), 1,
                UiKit.PAPER);
        for (Zone zone : zones()) {
            if (!zone.id.equals("tab")) {
                continue;
            }
            int i = zone.index;
            float h = this.hover[slot(zone)];
            boolean current = i == this.step;
            UiKit.strip(g, l.x(zone.x), l.y(zone.y), l.size(zone.w - 46), l.size(zone.h - 20), u,
                    current ? UiKit.GOLD : UiKit.RUNE, h, current ? 1 : 0);
            String name = I18n.get(i == SUMMARY ? "character.ucdmrpg.summary" : STEPS[i].translationKey());
            String text = (i + 1) + "  " + name.toUpperCase();
            UiKit.title(g, text, l.x(zone.x + 340 + 40 * (current ? 1 : h)), l.y(zone.y + 45), l.size(6.5f), 1,
                    current ? UiKit.GOLD : UiKit.PAPER);
        }
    }

    private void options(GuiGraphicsExtractor g, MenuLayout l, float u, float t) {
        Category category = STEPS[this.step];
        for (int i = 0; i < category.options().size(); i++) {
            Category.Option option = category.options().get(i);
            // cada opção entra da esquerda, uma depois da outra
            float in = UiKit.easeOutBack((this.stepTime - i * 0.05f) / 0.32f);
            float x = 250 - (1 - in) * 1300;
            float row = rowStep();
            float y = ROW_Y + i * row;
            float tall = row > 180 ? 140 : 124;
            boolean selected = i == this.choice[this.step];
            float h = this.hover[6 + i];
            UiKit.strip(g, l.x(x), l.y(y), l.size(800), l.size(tall), u, option.color(), h, selected ? 1 : 0);
            float slide = 46 * Math.max(h, selected ? 1 : 0);
            float bob = selected ? Mth.sin(t * 4) * 6 : 0;
            icon(g, category == Category.RACE && selected ? shown(0) : option, l.x(x + 170 + slide),
                    l.y(y + tall / 2 + bob), l.size(tall - 28));
            String name = I18n.get(category.nameKey(option));
            float px = Math.min(l.size(row > 180 ? 10 : 9), l.size(520) / MenuText.width(name, 1));
            MenuText.draw(g, name, l.x(x + 280 + slide), l.y(y + tall / 2) - px * 4.5f, px, 1,
                    selected ? UiKit.GOLD : UiKit.PAPER);
        }
        MenuArt.Sprite arrow = MenuArt.ARROW;
        float row = ROW_Y + this.choice[this.step] * rowStep() + (rowStep() > 180 ? 70 : 62);
        MenuDraw.image(g, arrow, l.x(170 + Mth.sin(t * 4.5f) * 16), l.y(row), l.size(arrow.w() * 0.55f),
                l.size(arrow.h() * 0.55f), 0, 0xFFFFFFFF);
    }

    /** o emblema grande do meio: recorte, anel de runas girando e o ícone que "bate" ao trocar. */
    private void emblem(GuiGraphicsExtractor g, MenuLayout l, float u, float t) {
        Category category = STEPS[this.step];
        Category.Option option = shown(this.step);
        float in = UiKit.easeOutBack(this.stepTime / 0.4f);
        boolean chips = choosingVariant();
        float cx = l.x(CENTER_X);
        float cy = l.y(chips ? 960 : CENTER_Y);
        float size = l.size(chips ? 660 : 760) * in * (1 + 0.1f * this.spin);
        int frame = UiKit.boil(t);
        float turn = 0.04f * Mth.sin(t * 0.7f) + this.spin * 0.25f;
        diamond(g, cx + l.size(30), cy + l.size(36), size * 0.56f, turn, 11 + frame, UiKit.solid(UiKit.INK));
        diamond(g, cx, cy, size * 0.56f, turn, 11 + frame, UiKit.solid(UiKit.PAPER));
        diamond(g, cx, cy, size * 0.50f, turn, 23 + frame, UiKit.solid(option.color()));
        diamond(g, cx, cy, size * 0.40f, -turn, 37 + frame, UiKit.solid(UiKit.mix(option.color(), UiKit.INK, 0.72f)));

        for (int i = 0; i < 18; i++) {
            float angle = t * 0.35f + i * Mth.TWO_PI / 18;
            float radius = l.size((chips ? 435 : 500) + 18 * Mth.sin(t * 2 + i));
            Identifier glyph = Identifier.withDefaultNamespace(
                    "textures/particle/sga_" + (char) ('a' + (i * 7 + this.step * 5) % 26) + ".png");
            MenuDraw.image(g, glyph, 8, 8, cx + Mth.cos(angle) * radius, cy + Mth.sin(angle) * radius,
                    l.size(56), l.size(56), 0, MenuDraw.argb(0.45f + 0.35f * Mth.sin(t * 3 + i * 1.7f), UiKit.RUNE));
        }
        float bob = l.size(Mth.sin(t * 2.2f) * 18);
        float big = l.size(chips ? 380 : 430) * in;
        icon(g, option, cx + l.size(18), cy + bob + l.size(22), big, 0x90000000);
        icon(g, option, cx, cy + bob, big);

        String name = I18n.get(category.nameKey(picked(this.step))).toUpperCase();
        float px = Math.min(l.size(13), l.size(900) / MenuText.width(name, 1));
        float ribbon = chips ? 1415 : 1580;
        UiKit.ribbon(g, l.x(CENTER_X - 520), l.y(ribbon), l.size(1000), l.size(150), u);
        UiKit.title(g, name, l.x(CENTER_X), l.y(ribbon + 75), px, 1, UiKit.PAPER);
        if (chips) {
            variants(g, l, u, t);
        }
    }

    /** as sub-espécies da raça, em tiras lado a lado embaixo do nome. */
    private void variants(GuiGraphicsExtractor g, MenuLayout l, float u, float t) {
        for (Zone zone : zones()) {
            if (!zone.id.equals("variant")) {
                continue;
            }
            Category.Option option = picked(0).variants().get(zone.index);
            boolean selected = zone.index == this.variant[this.choice[0]];
            float h = this.hover[slot(zone)];
            float in = UiKit.easeOutBack((this.stepTime - 0.1f - zone.index * 0.06f) / 0.3f);
            float y = zone.y + (1 - in) * 500 - (selected ? 14 : 0);
            UiKit.strip(g, l.x(zone.x), l.y(y), l.size(zone.w - 40), l.size(zone.h - 20), u, option.color(), h,
                    selected ? 1 : 0);
            String name = I18n.get(Category.RACE.nameKey(picked(0)) + "." + option.id()).toUpperCase();
            // acompanha a tira, que anda para o lado quando escolhida
            float middle = zone.x + zone.w / 2 - 14 + 46 * Math.max(h, selected ? 1 : 0);
            UiKit.title(g, name, l.x(middle), l.y(y + 60),
                    Math.min(l.size(6.5f), l.size(zone.w - 110) / MenuText.width(name, 1)), 1,
                    selected ? UiKit.GOLD : UiKit.PAPER);
        }
        UiKit.title(g, I18n.get("character.ucdmrpg.subspecies_keys"), l.x(CENTER_X), l.y(1765), l.size(4.2f), 1,
                UiKit.MUTED);
    }

    private static void diamond(GuiGraphicsExtractor g, float cx, float cy, float radius, float turn, int seed,
                                int color) {
        Random random = new Random(seed);
        float[] xy = new float[16];
        for (int i = 0; i < 8; i++) {
            float angle = turn - Mth.HALF_PI + i * Mth.PI / 4;
            float r = radius * (i % 2 == 0 ? 1.12f : 0.82f) * (0.94f + random.nextFloat() * 0.12f);
            xy[i * 2] = cx + Mth.cos(angle) * r;
            xy[i * 2 + 1] = cy + Mth.sin(angle) * r;
        }
        UiKit.polygon(g, xy, color);
    }

    private void details(GuiGraphicsExtractor g, MenuLayout l, float u, float t) {
        Category category = STEPS[this.step];
        Category.Option option = picked(this.step);
        int accent = shown(this.step).color();
        float in = UiKit.easeOut(this.stepTime / 0.35f);
        float x = 2450 + (1 - in) * 1400;
        UiKit.panel(g, l.x(x), l.y(520), l.size(1220), l.size(1240), u, 3, t);

        // faixa da frase, na cor da opção
        String base = category.nameKey(option);
        String tag = I18n.get(base + ".tag").toUpperCase();
        float tagPx = Math.min(l.size(7.2f), l.size(1080) / MenuText.width(tag, 1));
        UiKit.polygon(g, UiKit.slanted(l.x(x + 40), l.y(560), l.size(1140), l.size(110), l.size(34)),
                UiKit.solid(UiKit.mix(accent, UiKit.INK, 0.55f)));
        UiKit.polygon(g, UiKit.slanted(l.x(x + 40), l.y(560), l.size(26), l.size(110), l.size(34)), UiKit.solid(accent));
        UiKit.title(g, tag, l.x(x + 630), l.y(615), tagPx, 1, UiKit.GOLD);

        int px = Math.max(1, Math.round(l.size(5.6f)));
        float y = l.y(705);
        y += UiKit.paragraph(g, Component.translatable(category.descriptionKey(option)), l.x(x + 70), y, l.size(1080),
                px, UiKit.solid(0xEDE6F2));
        y += l.size(22);
        // traços: losango na cor da opção, nome em dourado e o que faz
        for (int i = 1; !I18n.get(base + ".trait" + i).equals(base + ".trait" + i); i++) {
            String[] trait = I18n.get(base + ".trait" + i).split(": ", 2);
            float pop = UiKit.easeOutBack((this.stepTime - 0.08f * i) / 0.3f);
            diamond(g, l.x(x + 84), y + px * 4, l.size(26) * pop, t * 0.8f, 60 + i, UiKit.solid(accent));
            diamond(g, l.x(x + 84), y + px * 4, l.size(11) * pop, t * 0.8f, 60 + i, UiKit.solid(UiKit.PAPER));
            Component text = trait.length < 2 ? Component.literal(trait[0])
                    : Component.literal(trait[0] + "  ").withColor(UiKit.GOLD)
                    .append(Component.literal(trait[1]).withColor(0xCFC4D8));
            y += UiKit.paragraph(g, text, l.x(x + 130), y, l.size(1020), px, 0xFFFFFFFF) + l.size(18);
        }
        hexagon(g, l, u, x + 610, 1440, 170, t);
    }

    /** gráfico de seis pontas com os totais; a parte dourada é o que a escolha atual acrescenta. */
    private void hexagon(GuiGraphicsExtractor g, MenuLayout l, float u, float centerX, float centerY, float radius,
                         float t) {
        CharacterSheet sheet = sheet();
        Attribute[] attributes = Attribute.values();
        if (this.radar == null) {
            this.radar = new float[attributes.length];
        }
        float max = 16;
        float cx = l.x(centerX);
        float cy = l.y(centerY);
        float[] outer = new float[12];
        float[] inner = new float[12];
        for (int i = 0; i < 6; i++) {
            this.radar[i] = Mth.lerp(0.18f, this.radar[i], sheet.total(attributes[i]));
            float angle = -Mth.HALF_PI + i * Mth.PI / 3;
            float value = l.size(radius) * Mth.clamp(this.radar[i] / max, 0.08f, 1);
            outer[i * 2] = cx + Mth.cos(angle) * l.size(radius);
            outer[i * 2 + 1] = cy + Mth.sin(angle) * l.size(radius);
            inner[i * 2] = cx + Mth.cos(angle) * value;
            inner[i * 2 + 1] = cy + Mth.sin(angle) * value;
        }
        UiKit.polygon(g, outer, UiKit.solid(UiKit.INK));
        for (int i = 0; i < 6; i++) {
            int j = (i + 1) % 6;
            UiKit.line(g, outer[i * 2], outer[i * 2 + 1], outer[j * 2], outer[j * 2 + 1], l.size(9), 0xFF8C7E98);
            UiKit.line(g, cx, cy, outer[i * 2], outer[i * 2 + 1], l.size(4), 0x66FFFFFF);
        }
        UiKit.polygon(g, inner, 0xC0FFD66A);
        for (int i = 0; i < 6; i++) {
            int j = (i + 1) % 6;
            UiKit.line(g, inner[i * 2], inner[i * 2 + 1], inner[j * 2], inner[j * 2 + 1], l.size(12), 0xFFFFFFFF);
        }
        for (int i = 0; i < 6; i++) {
            float angle = -Mth.HALF_PI + i * Mth.PI / 3;
            float tx = cx + Mth.cos(angle) * l.size(radius + (i % 3 == 0 ? 70 : 205));
            float ty = cy + Mth.sin(angle) * l.size(radius + 62);
            int bonus = this.step < SUMMARY ? picked(this.step).bonus(attributes[i]) : 0;
            if (this.step == 0 && subspecies() != null) {
                bonus += subspecies().bonus(attributes[i]);
            }
            String name = I18n.get(attributes[i].translationKey()).toUpperCase();
            String value = sheet.total(attributes[i]) + (bonus == 0 ? "" : bonus > 0 ? " +" + bonus : " " + bonus);
            int color = bonus > 0 ? UiKit.GOLD : bonus < 0 ? 0xFF7A72 : UiKit.PAPER;
            float nameSize = l.size(4.4f);
            float wide = Math.max(MenuText.width(name, nameSize), MenuText.width(value, l.size(6.5f)));
            float icon = l.size(66) * (bonus > 0 ? 1.12f + 0.06f * Mth.sin(t * 5 + i) : 1);
            // topo e base: ícone ao lado; laterais: ícone voltado para o gráfico
            float ix = i % 3 == 0 ? tx - wide / 2 - l.size(48)
                    : tx + (i < 3 ? -1 : 1) * (wide / 2 + l.size(46));
            icon(g, attributes[i], ix, ty, icon);
            UiKit.title(g, name, tx, ty - l.size(28), nameSize, 1, attributes[i].color());
            UiKit.title(g, value, tx, ty + l.size(28), l.size(6.5f), 1, color);
        }
    }

    private static void icon(GuiGraphicsExtractor g, Attribute attribute, float cx, float cy, float size) {
        MenuDraw.image(g, attribute.icon(), 11, 11, cx, cy, size, size, 0, 0xFFFFFFFF);
    }

    private void summary(GuiGraphicsExtractor g, MenuLayout l, float u, float t) {
        for (int i = 0; i < SUMMARY; i++) {
            Category.Option option = shown(i);
            float in = UiKit.easeOutBack((this.stepTime - i * 0.09f) / 0.34f);
            float x = 250 - (1 - in) * 1300;
            float y = ROW_Y + i * 280;
            float h = this.hover[14 + i];
            UiKit.strip(g, l.x(x), l.y(y), l.size(800), l.size(220), u, option.color(), h, 0);
            icon(g, option, l.x(x + 190 + 46 * h), l.y(y + 110), l.size(160));
            MenuText.draw(g, I18n.get(STEPS[i].translationKey()).toUpperCase(), l.x(x + 330 + 46 * h), l.y(y + 40),
                    l.size(5), 1, UiKit.MUTED);
            String name = shownName(i);
            MenuText.draw(g, name, l.x(x + 330 + 46 * h), l.y(y + 115),
                    Math.min(l.size(9.5f), l.size(440) / MenuText.width(name, 1)), 1, UiKit.PAPER);
        }
        // retrato: o rosto da skin do jogador dentro do recorte
        float in = UiKit.easeOutBack(this.stepTime / 0.45f);
        float cx = l.x(CENTER_X + 100);
        float cy = l.y(1090);
        int frame = UiKit.boil(t);
        diamond(g, cx + l.size(30), cy + l.size(36), l.size(470) * in, 0, 11 + frame, UiKit.solid(UiKit.INK));
        diamond(g, cx, cy, l.size(470) * in, 0, 11 + frame, UiKit.solid(UiKit.PAPER));
        diamond(g, cx, cy, l.size(420) * in, 0, 23 + frame, UiKit.solid(picked(1).color()));
        icon(g, shown(0), cx, cy + l.size(Mth.sin(t * 2.2f) * 14), l.size(560) * in);
        String name = this.minecraft.getUser().getName();
        UiKit.ribbon(g, l.x(CENTER_X - 390), l.y(1560), l.size(900), l.size(140), u);
        UiKit.title(g, name, l.x(CENTER_X + 80), l.y(1630), Math.min(l.size(12), l.size(780) / MenuText.width(name, 1)),
                1, UiKit.PAPER);

        float slide = (1 - UiKit.easeOut(this.stepTime / 0.35f)) * 1400;
        UiKit.panel(g, l.x(2620 + slide), l.y(540), l.size(960), l.size(1190), u, 5, t);
        hexagon(g, l, u, 3100 + slide, 1130, 210, t);
    }

    private void footer(GuiGraphicsExtractor g, MenuLayout l, float u, float t) {
        for (Zone zone : zones()) {
            String key = switch (zone.id) {
                case "next" -> "character.ucdmrpg.next";
                case "back" -> "character.ucdmrpg.back";
                case "random" -> "character.ucdmrpg.random";
                case "begin" -> "character.ucdmrpg.begin";
                case "leave" -> "character.ucdmrpg.leave";
                default -> null;
            };
            if (key == null) {
                continue;
            }
            float h = this.hover[slot(zone)];
            boolean main = zone.id.equals("next") || zone.id.equals("begin");
            float pulse = zone.id.equals("begin") ? 0.5f + 0.5f * Mth.sin(t * 4) : 0;
            UiKit.strip(g, l.x(zone.x), l.y(zone.y), l.size(zone.w - 60), l.size(zone.h - 20), u,
                    main ? UiKit.RED : UiKit.RUNE, h, main ? 0.45f + 0.55f * pulse : 0);
            String text = I18n.get(key).toUpperCase();
            float px = Math.min(l.size(zone.id.equals("begin") ? 11 : zone.id.equals("leave") ? 5.5f : 8),
                    l.size(zone.w - 150) / MenuText.width(text, 1));
            UiKit.title(g, text, l.x(zone.x + zone.w / 2 + 30 * h), l.y(zone.y + (zone.h - 20) / 2), px, 1,
                    main ? UiKit.GOLD : UiKit.PAPER);
        }
    }

    /** ao confirmar: runas explodindo do centro e um clarão que fecha a tela. */
    private void burst(GuiGraphicsExtractor g, MenuLayout l, float u) {
        float p = this.leaving / 1.3f;
        Random fixed = new Random(9);
        for (int i = 0; i < 90; i++) {
            float angle = fixed.nextFloat() * Mth.TWO_PI;
            float speed = 500 + fixed.nextFloat() * 2000;
            float x = l.x(2000) + Mth.cos(angle) * l.size(speed * UiKit.easeOut(p));
            float y = l.y(1090) + Mth.sin(angle) * l.size(speed * UiKit.easeOut(p));
            Identifier glyph = Identifier.withDefaultNamespace(
                    "textures/particle/sga_" + (char) ('a' + i % 26) + ".png");
            float size = l.size(50 + fixed.nextFloat() * 90);
            MenuDraw.image(g, glyph, 8, 8, x, y, size, size, p * 6, MenuDraw.argb(1 - p, i % 2 == 0 ? UiKit.GOLD : UiKit.RUNE));
        }
        g.nextStratum();
        float flash = p < 0.3f ? p / 0.3f * 0.7f : p < 0.6f ? 0.7f * (1 - (p - 0.3f) / 0.3f) : 0;
        g.fill(0, 0, l.width(), l.height(), MenuDraw.argb(flash, UiKit.PAPER));
        g.fill(0, 0, l.width(), l.height(), MenuDraw.argb(Mth.clamp((p - 0.65f) / 0.35f, 0, 1), UiKit.INK));
    }

    // ------------------------------------------------------------------ ícones

    private void icon(GuiGraphicsExtractor g, Category.Option option, float cx, float cy, float size) {
        icon(g, option, cx, cy, size, 0xFFFFFFFF);
    }

    /** item vanilla ou a cabeça da raça. {@code tint} escurece para fazer sombra. */
    private void icon(GuiGraphicsExtractor g, Category.Option option, float cx, float cy, float size, int tint) {
        if (size < 2) {
            return;
        }
        String icon = option.icon();
        if (icon.startsWith("head:")) {
            head(g, icon.substring(5), cx, cy, size, tint);
            return;
        }
        int pixels = Math.max(16, Math.round(size / 16) * 16);
        g.blit(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("textures/item/" + icon + ".png"),
                Math.round(cx) - pixels / 2, Math.round(cy) - pixels / 2, 0f, 0f, pixels, pixels, 16, 16, 16, 16, tint);
    }

    /**
     * O rosto da skin do jogador com os traços da raça: uma camada atrás (asas, pontas) e uma na frente (orelhas,
     * chifres, implantes). As camadas têm 32x32 e o rosto ocupa o quadrado de 16x16 que começa em (8, 11).
     */
    private void head(GuiGraphicsExtractor g, String look, float cx, float cy, float size, int tint) {
        int canvas = Math.max(32, Math.round(size * 1.4f / 32) * 32);
        int face = canvas / 2;
        int left = Math.round(cx) - canvas / 2;
        int top = Math.round(cy) - canvas / 2;
        int faceX = left + canvas / 4;
        int faceY = top + canvas * 11 / 32;
        layer(g, look + "_back", left, top, canvas, tint);
        if (tint != 0xFFFFFFFF) {
            g.fill(faceX, faceY, faceX + face, faceY + face, tint);
        } else if (this.minecraft.player != null) {
            PlayerFaceExtractor.extractRenderState(g, this.minecraft.player.getSkin(), faceX, faceY, face);
        }
        layer(g, look + "_front", left, top, canvas, tint);
    }

    private static void layer(GuiGraphicsExtractor g, String name, int left, int top, int size, int tint) {
        g.blit(RenderPipelines.GUI_TEXTURED, UcdmRpg.id("textures/gui/character/" + name + ".png"), left, top, 0f, 0f,
                size, size, 32, 32, 32, 32, tint);
    }
}
