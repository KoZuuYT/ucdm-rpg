package kmod.com.ucdmrpg.client.hud;

import kmod.com.ucdmrpg.UcdmRpg;
import kmod.com.ucdmrpg.character.Attribute;
import kmod.com.ucdmrpg.character.Category;
import kmod.com.ucdmrpg.character.CharacterSheet;
import kmod.com.ucdmrpg.character.Characters;
import kmod.com.ucdmrpg.client.Keys;
import kmod.com.ucdmrpg.client.cutscene.Cutscene;
import kmod.com.ucdmrpg.client.ui.Portrait;
import kmod.com.ucdmrpg.client.ui.UiKit;
import kmod.com.ucdmrpg.combat.Combat;
import kmod.com.ucdmrpg.progress.Progression;
import kmod.com.ucdmrpg.progress.Stats;
import kmod.com.ucdmrpg.progress.Vitals;
import kmod.com.ucdmrpg.skill.Cooldowns;
import kmod.com.ucdmrpg.skill.Skill;
import kmod.com.ucdmrpg.util.Numbers;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

/**
 * O HUD do mod, no estilo "Recorte": cartão do personagem no canto, hotbar e habilidades embaixo. Substitui
 * corações, armadura, fome, barra de experiência e hotbar do jogo quando o jogador já tem personagem.
 */
public final class RpgHud {
    /** borda das peças, em pixels da interface. */
    private static final float UNIT = 0.2f;
    private static final int SLOT = 22;

    private static float shownHealth = 1;
    private static float ghostHealth = 1;
    private static float shownEnergy = 1;
    private static float shownStamina = 1;
    private static float hurt;
    private static float lastHealth = -1;
    private static long lastTp = -1;
    private static int lastLevel = -1;
    private static long gained;
    private static float gainedTime;
    private static float levelTime;
    private static float selectTime;
    private static int lastSelected = -1;
    private static final float[] ready = new float[Skill.SLOTS];
    private static final float[] lastLeft = new float[Skill.SLOTS];
    private static long lastFrame = Util.getMillis();

    private RpgHud() {
    }

    public static boolean active() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && !mc.player.isSpectator() && Characters.has(mc.player);
    }

    public static void register() {
        hide(VanillaHudElements.HEALTH_BAR);
        hide(VanillaHudElements.ARMOR_BAR);
        hide(VanillaHudElements.FOOD_BAR);
        hide(VanillaHudElements.AIR_BAR);
        hide(VanillaHudElements.EXPERIENCE_LEVEL);
        hide(VanillaHudElements.INFO_BAR);
        replace(VanillaHudElements.HOTBAR, RpgHud::draw);
        for (Identifier element : new Identifier[]{VanillaHudElements.CROSSHAIR, VanillaHudElements.CHAT,
                VanillaHudElements.BOSS_BAR, VanillaHudElements.OVERLAY_MESSAGE, VanillaHudElements.MOB_EFFECTS,
                VanillaHudElements.HELD_ITEM_TOOLTIP}) {
            HudElementRegistry.replaceElement(element, original -> (g, delta) -> {
                if (!Cutscene.active()) {
                    original.extractRenderState(g, delta);
                }
            });
        }
    }

    private static void hide(Identifier element) {
        replace(element, (g, delta) -> {
        });
    }

    private static void replace(Identifier element, HudElement mine) {
        HudElementRegistry.replaceElement(element, original -> (g, delta) -> {
            if (Cutscene.active()) {
                return;
            }
            if (active()) {
                mine.extractRenderState(g, delta);
            } else {
                original.extractRenderState(g, delta);
            }
        });
    }

    private static void draw(GuiGraphicsExtractor g, DeltaTracker tracker) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        long now = Util.getMillis();
        float delta = Mth.clamp((now - lastFrame) / 1000f, 0, 0.1f);
        lastFrame = now;
        float t = (now % 3_600_000) / 1000f;
        Stats stats = Progression.stats(player);
        CharacterSheet sheet = stats.sheet();
        if (sheet == null) {
            return;
        }
        update(player, stats, delta);
        boolean survival = mc.gameMode != null && mc.gameMode.canHurtPlayer();
        card(g, mc.font, player, stats, sheet, survival, t);
        hotbar(g, mc, player, t);
        skills(g, mc, player, sheet, delta);
        popups(g, mc.font, t);
        battle(g, mc.font, player, delta, t);
    }

    private static float battle;

    /** a faixa "modo de luta", que entra deslizando pela direita da hotbar. */
    private static void battle(GuiGraphicsExtractor g, Font font, LocalPlayer player, float delta, float t) {
        battle = approach(battle, Combat.inBattle(player) ? 1 : 0, 12, delta);
        if (battle < 0.02f) {
            return;
        }
        String title = I18n.get("hud.ucdmrpg.battle");
        int width = font.width(title) + 22;
        int x = g.guiWidth() / 2 - width / 2;
        int y = g.guiHeight() - SLOT - 4 - 34 + Math.round((1 - battle) * 60);
        UiKit.ribbon(g, x, y, width, 13, UNIT);
        text(g, font, title, x + 11, y + 3, UiKit.mix(UiKit.GOLD, UiKit.PAPER, 0.5f + 0.5f * Mth.sin(t * 3)));
    }

    private static void update(LocalPlayer player, Stats stats, float delta) {
        float health = Mth.clamp(player.getHealth() / player.getMaxHealth(), 0, 1);
        if (lastHealth >= 0 && player.getHealth() < lastHealth - 0.01f) {
            hurt = 1;
        }
        lastHealth = player.getHealth();
        shownHealth = approach(shownHealth, health, 14, delta);
        // a barra branca atrás demora a descer: mostra o tamanho do golpe
        ghostHealth = ghostHealth < shownHealth ? shownHealth : approach(ghostHealth, shownHealth, 2.2f, delta);
        hurt = approach(hurt, 0, 4, delta);
        Vitals vitals = Progression.vitals(player);
        shownEnergy = approach(shownEnergy, vitals.energy() / stats.maxEnergy(), 10, delta);
        shownStamina = approach(shownStamina, vitals.stamina() / stats.maxStamina(), 14, delta);

        long tp = stats.progress().tp();
        if (lastTp >= 0 && tp > lastTp) {
            gained = gainedTime > 0 ? gained + tp - lastTp : tp - lastTp;
            gainedTime = 2.2f;
        }
        lastTp = tp;
        int level = stats.level();
        if (lastLevel >= 0 && level > lastLevel) {
            levelTime = 3;
        }
        lastLevel = level;
        gainedTime = Math.max(0, gainedTime - delta);
        levelTime = Math.max(0, levelTime - delta);

        int selected = player.getInventory().getSelectedSlot();
        if (selected != lastSelected) {
            lastSelected = selected;
            selectTime = 0;
        }
        selectTime += delta;
    }

    private static float approach(float value, float target, float speed, float delta) {
        return value + (target - value) * (1 - (float) Math.exp(-speed * delta));
    }

    // ------------------------------------------------------------------ cartão do personagem

    private static void card(GuiGraphicsExtractor g, Font font, LocalPlayer player, Stats stats, CharacterSheet sheet,
                             boolean survival, float t) {
        int shake = hurt > 0.05f ? Math.round(Mth.sin(t * 70) * hurt * 3) : 0;
        Category.Option clazz = Category.CLASS.byId(sheet.clazz());
        int x = 6 + shake;
        int y = 6;

        // retrato em losango, na cor da raça
        Category.Option race = sheet.subspecies() != null ? sheet.subspecies() : Category.RACE.byId(sheet.race());
        diamond(g, x + 22, y + 22, 24, UiKit.solid(UiKit.INK), 2);
        diamond(g, x + 20, y + 20, 24, UiKit.solid(UiKit.PAPER), 0);
        diamond(g, x + 20, y + 20, 21, hurt > 0.3f ? UiKit.solid(UiKit.RED) : UiKit.solid(race.color()), 0);
        diamond(g, x + 20, y + 20, 17, UiKit.solid(UiKit.mix(race.color(), UiKit.INK, 0.7f)), 0);
        Portrait.head(g, Portrait.look(sheet), x + 20, y + 19, 32, 0xFFFFFFFF);

        // placa do nível
        String level = Integer.toString(stats.level());
        int levelWidth = Math.max(18, font.width(level) + 10);
        UiKit.ribbon(g, x + 20 - levelWidth / 2f, y + 39, levelWidth, 12, UNIT);
        text(g, font, level, x + 20 - font.width(level) / 2, y + 41, UiKit.GOLD);

        int left = x + 46;
        String name = Minecraft.getInstance().getUser().getName();
        text(g, font, name, left, y - 1, UiKit.PAPER);
        small(g, font, I18n.get(Category.CLASS.nameKey(clazz)).toUpperCase(), left + font.width(name) + 5, y + 1,
                0.75f, clazz.color());

        if (survival) {
            String health = Numbers.format(Math.ceil(player.getHealth())) + " / "
                    + Numbers.format(Math.ceil(player.getMaxHealth()));
            if (player.getAbsorptionAmount() > 0) {
                health += "  +" + Numbers.format(Math.ceil(player.getAbsorptionAmount()));
            }
            int healthColor = shownHealth < 0.3f ? UiKit.mix(0xEE2D2A, 0xFF9A8A, 0.5f + 0.5f * Mth.sin(t * 8)) : 0xEE2D2A;
            bar(g, left, y + 10, 118, 11, shownHealth, ghostHealth, healthColor);
            small(g, font, health, left + 8, y + 12, 0.85f, UiKit.PAPER);
        }
        Vitals vitals = Progression.vitals(player);
        bar(g, left - 3, y + 24, 106, 9, shownEnergy, 0, 0x9B59E8);
        small(g, font, Numbers.format(vitals.energy()) + " / " + Numbers.format(stats.maxEnergy()), left + 5, y + 25,
                0.75f, UiKit.PAPER);
        bar(g, left - 6, y + 36, 90, 4, shownStamina, 0, 0x8FD46A);

        // defesa, fome, ar
        int row = y + 44;
        if (survival) {
            int defense = player.getArmorValue() + Math.round(Math.max(0,
                    stats.total(Attribute.RESISTANCE) - Attribute.BASE) * stats.progress().release() / 100f);
            int cursor = chip(g, font, left - 6, row, "resistance", Numbers.format(defense), 0x9CC0FF);
            int food = player.getFoodData().getFoodLevel();
            cursor = chip(g, font, cursor, row, "hunger", food + "/20",
                    food <= 6 ? UiKit.mix(0xEE2D2A, 0xFFD0A0, 0.5f + 0.5f * Mth.sin(t * 8)) : 0xE6A050);
            if (player.getAirSupply() < player.getMaxAirSupply()) {
                chip(g, font, cursor, row, "energy", Math.max(0, player.getAirSupply() / 20) + "s", 0x7FD8FF);
            }
        }

        // poder liberado e poder de luta
        int release = stats.progress().release();
        boolean high = release > 50;
        int py = y + 60;
        UiKit.strip(g, x, py, 92, 13, UNIT, high ? UiKit.GOLD : UiKit.RUNE, 0, 0);
        fillSlant(g, x + 8, py + 2, 80 * release / 100f, 9,
                high ? UiKit.mix(0x8A6A10, 0xC89A20, 0.5f + 0.5f * Mth.sin(t * 6)) : 0x5A2E86);
        text(g, font, release + "%", x + 12, py + 3, high ? UiKit.GOLD : UiKit.PAPER);
        small(g, font, I18n.get("hud.ucdmrpg.power", Numbers.format(stats.power())), x + 108, py + 4, 0.75f,
                UiKit.RUNE);
        String raceName = I18n.get(Category.RACE.nameKey(Category.RACE.byId(sheet.race())));
        if (sheet.subspecies() != null) {
            raceName += " · " + I18n.get(Category.RACE.nameKey(Category.RACE.byId(sheet.race())) + "." + sheet.variant());
        }
        Category.Option archetype = Category.ARCHETYPE.byId(sheet.archetype());
        small(g, font, raceName, x + 4, py + 17, 0.7f, race.color());
        small(g, font, I18n.get(Category.ARCHETYPE.nameKey(archetype)),
                x + 10 + font.width(raceName) * 0.7f, py + 17, 0.7f, archetype.color());
    }

    private static int chip(GuiGraphicsExtractor g, Font font, int x, int y, String icon, String value, int color) {
        int width = 16 + font.width(value) + 6;
        UiKit.polygon(g, UiKit.slanted(x, y, width, 12, 3), 0xD0100914);
        icon(g, UcdmRpg.id("textures/gui/icon/" + icon + ".png"), x + 3, y + 1, 11, 11);
        text(g, font, value, x + 16, y + 2, color);
        return x + width + 3;
    }

    private static void bar(GuiGraphicsExtractor g, int x, int y, int w, int h, float fill, float ghost, int color) {
        float slant = h * 0.5f;
        UiKit.polygon(g, UiKit.slanted(x - 1, y - 1, w + 2, h + 2, slant), UiKit.solid(0x8C7E98));
        UiKit.polygon(g, UiKit.slanted(x, y, w, h, slant), UiKit.solid(UiKit.INK));
        if (ghost > fill) {
            fillSlant(g, x, y, w * Mth.clamp(ghost, 0, 1), h, 0xF4EFFA);
        }
        if (fill > 0.001f) {
            float width = w * Mth.clamp(fill, 0, 1);
            fillSlant(g, x, y, width, h, color);
            fillSlant(g, x, y, width, h * 0.35f, UiKit.mix(color, 0xFFFFFF, 0.3f));
        }
    }

    private static void fillSlant(GuiGraphicsExtractor g, float x, float y, float w, float h, int color) {
        if (w >= 0.5f) {
            UiKit.polygon(g, UiKit.slanted(x, y, w, h, h * 0.5f), UiKit.solid(color));
        }
    }

    private static void diamond(GuiGraphicsExtractor g, float cx, float cy, float r, int color, int grow) {
        UiKit.polygon(g, new float[]{cx, cy - r - grow, cx + r + grow, cy, cx, cy + r + grow, cx - r - grow, cy}, color);
    }

    // ------------------------------------------------------------------ hotbar

    private static void slot(GuiGraphicsExtractor g, int x, int y, boolean selected, float t) {
        int edge = selected ? UiKit.solid(UiKit.GOLD) : UiKit.solid(0x8C7E98);
        int lean = UiKit.boil(t) % 2;
        if (selected) {
            UiKit.polygon(g, new float[]{x - 2, y - 2, x + SLOT + 2, y - 3 + lean, x + SLOT + 1, y + SLOT + 2,
                    x - 3 + lean, y + SLOT + 1}, UiKit.solid(UiKit.INK));
        }
        g.fill(x, y, x + SLOT, y + SLOT, edge);
        g.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, selected ? 0xF0362546 : 0xC81E1526);
    }

    private static void hotbar(GuiGraphicsExtractor g, Minecraft mc, LocalPlayer player, float t) {
        int width = 9 * SLOT;
        int x = (g.guiWidth() - width) / 2;
        int y = g.guiHeight() - SLOT - 4;
        UiKit.polygon(g, UiKit.slanted(x - 9, y - 3, width + 14, SLOT + 8, 6), 0xB0100914);
        int selected = player.getInventory().getSelectedSlot();
        for (int i = 0; i < 9; i++) {
            boolean on = i == selected;
            int lift = on ? Math.round(4 * UiKit.easeOutBack(selectTime / 0.18f)) : 0;
            slot(g, x + i * SLOT, y - lift, on, t);
            item(g, mc.font, player.getInventory().getItem(i), x + i * SLOT + 3, y - lift + 3);
            small(g, mc.font, Integer.toString(i + 1), x + i * SLOT + 2, y - lift + 2, 0.5f,
                    on ? UiKit.GOLD : UiKit.MUTED);
        }
        ItemStack off = player.getOffhandItem();
        if (!off.isEmpty()) {
            int ox = player.getMainArm() == HumanoidArm.RIGHT ? x - SLOT - 14 : x + width + 120;
            slot(g, ox, y, false, t);
            item(g, mc.font, off, ox + 3, y + 3);
        }
        // experiência do jogo (ainda serve para encantar)
        if (mc.gameMode != null && mc.gameMode.canHurtPlayer()) {
            g.fill(x, y - 8, x + width, y - 6, 0xC0100914);
            g.fill(x, y - 8, x + Math.round(width * player.experienceProgress), y - 6, 0xFF8FD46A);
            if (player.experienceLevel > 0) {
                String level = Integer.toString(player.experienceLevel);
                text(g, mc.font, level, x + width / 2 - mc.font.width(level) / 2, y - 17, 0x8FD46A);
            }
        }
        // carga do golpe
        float strength = player.getAttackStrengthScale(0);
        if (strength < 1) {
            int cx = g.guiWidth() / 2;
            int cy = g.guiHeight() / 2 + 10;
            g.fill(cx - 9, cy, cx + 9, cy + 3, 0xC0100914);
            g.fill(cx - 8, cy + 1, cx - 8 + Math.round(16 * strength), cy + 2, 0xFFFFD66A);
        }
    }

    private static void item(GuiGraphicsExtractor g, Font font, ItemStack stack, int x, int y) {
        if (!stack.isEmpty()) {
            g.item(stack, x, y);
            g.itemDecorations(font, stack, x, y);
        }
    }

    // ------------------------------------------------------------------ habilidades

    private static void skills(GuiGraphicsExtractor g, Minecraft mc, LocalPlayer player, CharacterSheet sheet,
                               float delta) {
        Cooldowns cooldowns = Progression.cooldowns(player);
        Vitals vitals = Progression.vitals(player);
        long time = player.level().getGameTime();
        int x = g.guiWidth() / 2 + 9 * SLOT / 2 + 24;
        int y = g.guiHeight() - 20;
        for (int i = 0; i < Skill.SLOTS; i++) {
            Skill skill = Skill.of(sheet, i);
            float left = cooldowns.left(i, time);
            if (left <= 0 && lastLeft[i] > 0) {
                ready[i] = 1;
                player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.6f, 1.4f + i * 0.2f);
            }
            lastLeft[i] = left;
            ready[i] = Math.max(0, ready[i] - 2 * delta);
            float cx = x + i * 34;
            boolean can = left <= 0 && vitals.energy() >= skill.energy;
            float grow = ready[i] * 4;
            diamond(g, cx + 2, y + 2, 16 + grow, UiKit.solid(UiKit.INK), 1);
            diamond(g, cx, y, 16 + grow, UiKit.solid(can ? UiKit.PAPER : 0x6C6078), 0);
            diamond(g, cx, y, 14 + grow, UiKit.solid(UiKit.mix(skill.color, UiKit.INK, can ? 0.55f : 0.85f)), 0);
            icon(g, UcdmRpg.id("textures/gui/skill/" + skill.key() + ".png"), cx - 8, y - 8, 16, 16);
            if (left > 0) {
                // a sombra da recarga encolhe de cima para baixo
                float top = y - 14 + 28 * (1 - left);
                float half = 14 - Math.abs(top - y);
                float[] shade = top < y
                        ? new float[]{cx - half, top, cx + half, top, cx + 14, y, cx, y + 14, cx - 14, y}
                        : new float[]{cx - half, top, cx + half, top, cx, y + 14};
                UiKit.polygon(g, shade, 0xC0000000);
                String seconds = Integer.toString(Mth.ceil((cooldowns.ready().get(i) - time) / 20f));
                text(g, mc.font, seconds, (int) cx - mc.font.width(seconds) / 2, y - 4, UiKit.PAPER);
            }
            String key = Keys.SKILLS[i].getTranslatedKeyMessage().getString().toUpperCase();
            int width = Math.max(10, mc.font.width(key) + 4);
            g.fill((int) cx - width / 2, y - 25, (int) cx + width / 2, y - 15, 0xE0100914);
            text(g, mc.font, key, (int) cx - mc.font.width(key) / 2, y - 24, can ? UiKit.GOLD : UiKit.MUTED);
        }
    }

    // ------------------------------------------------------------------ avisos

    private static void popups(GuiGraphicsExtractor g, Font font, float t) {
        if (gainedTime > 0) {
            float in = UiKit.easeOutBack((2.2f - gainedTime) / 0.2f);
            int x = Math.round(-60 + 66 * in);
            String value = I18n.get("hud.ucdmrpg.tp", Numbers.format(gained));
            UiKit.strip(g, x, 100, font.width(value) + 20, 13, UNIT, UiKit.GOLD, 0, 0);
            text(g, font, value, x + 12, 103, UiKit.GOLD);
        }
        if (levelTime > 0) {
            float in = UiKit.easeOutBack((3 - levelTime) / 0.35f);
            float out = Math.min(1, levelTime / 0.3f);
            int cx = g.guiWidth() / 2;
            float width = 170 * in * out;
            String title = I18n.get("message.ucdmrpg.level_up", lastLevel);
            UiKit.ribbon(g, cx - width / 2, 46, width, 22, UNIT * 2);
            if (width > 120) {
                g.pose().pushMatrix();
                g.pose().translate(cx, 51);
                g.pose().scale(1.5f, 1.5f);
                g.text(font, title, -font.width(title) / 2, 0, 0xFF000000 | UiKit.GOLD, true);
                g.pose().popMatrix();
            }
            for (int i = 0; i < 14; i++) {
                float angle = i * Mth.TWO_PI / 14 + t;
                float radius = 40 + 90 * (3 - levelTime) / 3;
                Identifier glyph = Identifier.withDefaultNamespace("textures/particle/sga_" + (char) ('a' + i) + ".png");
                icon(g, glyph, cx + Mth.cos(angle) * radius * 1.6f, 57 + Mth.sin(angle) * radius * 0.45f, 8, 8);
            }
        }
    }

    // ------------------------------------------------------------------ peças pequenas

    private static void text(GuiGraphicsExtractor g, Font font, String value, int x, int y, int rgb) {
        g.text(font, value, x, y, 0xFF000000 | rgb, true);
    }

    private static void small(GuiGraphicsExtractor g, Font font, String value, float x, float y, float scale, int rgb) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.text(font, value, 0, 0, 0xFF000000 | rgb, true);
        g.pose().popMatrix();
    }

    private static void icon(GuiGraphicsExtractor g, Identifier id, float x, float y, int w, int h) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0f, 0f, w, h, w, h);
        g.pose().popMatrix();
    }
}
