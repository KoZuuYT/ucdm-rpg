package kmod.com.ucdmrpg.client.hud;

import kmod.com.ucdmrpg.character.Attribute;
import kmod.com.ucdmrpg.character.Category;
import kmod.com.ucdmrpg.character.CharacterSheet;
import kmod.com.ucdmrpg.character.Characters;
import kmod.com.ucdmrpg.client.Keys;
import kmod.com.ucdmrpg.client.cutscene.Cutscene;
import kmod.com.ucdmrpg.client.ui.Portrait;
import kmod.com.ucdmrpg.client.ui.UiKit;
import kmod.com.ucdmrpg.client.vfx.ReleaseVfx;
import kmod.com.ucdmrpg.client.combat.CombatClient;
import kmod.com.ucdmrpg.client.combat.LockOn;
import kmod.com.ucdmrpg.client.combat.SkillBar;
import kmod.com.ucdmrpg.cyber.Cyber;
import kmod.com.ucdmrpg.cyber.Cyberware;
import kmod.com.ucdmrpg.progress.Progression;
import kmod.com.ucdmrpg.progress.Stats;
import kmod.com.ucdmrpg.progress.Vitals;
import kmod.com.ucdmrpg.skill.Cooldowns;
import kmod.com.ucdmrpg.skill.Skill;
import kmod.com.ucdmrpg.skill.SkillTree;
import kmod.com.ucdmrpg.util.Numbers;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

/**
 * O HUD do mod, no estilo "Recorte". Cada {@link Piece} é desenhada no seu próprio espaço (em unidades do HUD) e
 * levada à tela conforme o desenho escolhido pelo jogador ({@link HudConfig}). Substitui corações, armadura, fome,
 * ar, experiência e hotbar do jogo quando o jogador já tem personagem.
 */
public final class RpgHud {
    private static final int SLOT = 22;
    private static final float CARD_W = 27;
    private static final float CARD_H = 22;

    /** onde uma peça está na tela agora: centro, pixels por unidade e giro (graus). */
    public record Spot(float x, float y, float px, float rotation) {
    }

    private static float shownHealth = 1;
    private static float ghostHealth = 1;
    private static float shownEnergy = 1;
    private static float shownStamina = 1;
    private static float staminaAlpha;
    private static float hurt;
    private static float healed;
    private static float lastHealth = -1;
    private static long lastTp = -1;
    private static int lastLevel = -1;
    private static int lastArmor = -1;
    private static float armorPop;
    private static long gained;
    private static float gainedTime;
    private static float levelTime;
    private static float selectTime;
    private static int lastSelected = -1;
    private static float battle;
    private static float shownRhythm;
    private static int raceTint = 0x8C7E98;
    private static float barOpen;
    private static float shownLoad;
    private static final float[] ready = new float[Skill.SLOTS];
    private static final float[] lastLeft = new float[Skill.SLOTS];
    private static long lastFrame = Util.getMillis();
    private static boolean wasExhausted;
    private static float heartbeat;
    private static int streak;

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
        hide(VanillaHudElements.HELD_ITEM_TOOLTIP);
        replace(VanillaHudElements.HOTBAR, (g, delta) -> {
            if (!(Minecraft.getInstance().gui.screen() instanceof HudEditorScreen)) {
                render(g, false);
            }
        });
        for (Identifier element : new Identifier[]{VanillaHudElements.CROSSHAIR, VanillaHudElements.CHAT,
                VanillaHudElements.BOSS_BAR, VanillaHudElements.MOB_EFFECTS}) {
            HudElementRegistry.replaceElement(element, original -> (g, delta) -> {
                if (!Cutscene.active()) {
                    original.extractRenderState(g, delta);
                }
            });
        }
        // a mensagem acima da hotbar sobe para não cair em cima das barras
        HudElementRegistry.replaceElement(VanillaHudElements.OVERLAY_MESSAGE, original -> (g, delta) -> {
            if (Cutscene.active()) {
                return;
            }
            if (!active()) {
                original.extractRenderState(g, delta);
                return;
            }
            var window = Minecraft.getInstance().getWindow();
            float up = Math.max(0, 92f * unit() / window.getGuiScale() - 60);
            g.pose().pushMatrix();
            g.pose().translate(0, -up);
            original.extractRenderState(g, delta);
            g.pose().popMatrix();
        });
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

    // ------------------------------------------------------------------ lugar das peças

    /** pixels reais por unidade do HUD, antes do tamanho escolhido pelo jogador: inteiro, para o texto ficar nítido. */
    public static float unit() {
        var window = Minecraft.getInstance().getWindow();
        // acompanha a escala automática do jogo, para não ficar miúdo em telas grandes
        return Math.max(2, Math.min(window.getHeight() / 270, window.getWidth() / 430));
    }

    public static Spot spot(Piece piece) {
        var window = Minecraft.getInstance().getWindow();
        HudConfig.Layout layout = HudConfig.current();
        HudConfig.Place place = layout.of(piece);
        float unit = unit() * piece.base();
        float px = unit * layout.size * place.scale;
        float x = place.anchorX * window.getWidth() + place.x * unit - (place.anchorX - 0.5f) * piece.width * px;
        float y = place.anchorY * window.getHeight() + place.y * unit - (place.anchorY - 0.5f) * piece.height * px;
        return new Spot(x, y, px, place.rotation);
    }

    private interface Painter {
        void paint(float px);
    }

    private static void piece(GuiGraphicsExtractor g, Piece piece, boolean preview, Painter painter) {
        HudConfig.Place place = HudConfig.current().of(piece);
        if (!place.visible && !preview) {
            return;
        }
        Spot spot = spot(piece);
        float k = 1f / Minecraft.getInstance().getWindow().getGuiScale();
        g.pose().pushMatrix();
        g.pose().scale(k, k);
        if (spot.rotation() == 0) {
            g.pose().translate(Math.round(spot.x() - piece.width * spot.px() / 2),
                    Math.round(spot.y() - piece.height * spot.px() / 2));
            g.pose().scale(spot.px(), spot.px());
        } else {
            g.pose().translate(spot.x(), spot.y());
            g.pose().rotate(spot.rotation() * Mth.DEG_TO_RAD);
            g.pose().scale(spot.px(), spot.px());
            g.pose().translate(-piece.width / 2, -piece.height / 2);
        }
        painter.paint(spot.px());
        g.pose().popMatrix();
    }

    // ------------------------------------------------------------------ desenho

    /** @param preview mostra todas as peças (inclusive as que só aparecem de vez em quando), para o editor. */
    public static void render(GuiGraphicsExtractor g, boolean preview) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        long now = Util.getMillis();
        float delta = Mth.clamp((now - lastFrame) / 1000f, 0, 0.1f);
        lastFrame = now;
        float t = (now % 3_600_000) / 1000f;
        Stats stats = Progression.stats(player);
        CharacterSheet sheet = stats.sheet();
        if (sheet == null) {
            return;
        }
        raceTint = race(sheet).color();
        update(player, stats, delta);
        boolean survival = preview || mc.gameMode != null && mc.gameMode.canHurtPlayer();
        Font font = mc.font;

        if (!preview) {
            vignette(g, sheet, stats, t);
        }
        piece(g, Piece.CARD, preview, px -> card(g, px, stats, sheet, t));
        piece(g, Piece.POWER, preview, px -> power(g, px, stats, sheet, t));
        if (survival) {
            piece(g, Piece.HEALTH, preview, px -> health(g, px, player, t));
            piece(g, Piece.ENERGY, preview, px -> energy(g, px, player, stats, t));
            if (preview || player.getArmorValue() > 0) {
                piece(g, Piece.ARMOR, preview, px -> armor(g, px, player, stats));
            }
            piece(g, Piece.FOOD, preview, px -> food(g, px, player, t));
            if (preview || player.getAirSupply() < player.getMaxAirSupply()) {
                piece(g, Piece.AIR, preview, px -> air(g, px, player, t));
            }
            piece(g, Piece.XP, preview, px -> experience(g, px, player));
            if (preview || staminaAlpha > 0.05f) {
                piece(g, Piece.STAMINA, preview, px -> stamina(g, preview ? 0.7f : shownStamina, t));
            }
        }
        piece(g, Piece.HOTBAR, preview, px -> hotbar(g, font, px, player, preview, t));
        piece(g, Piece.SKILLS, preview, px -> skills(g, px, player, sheet, delta, preview, t));
        if (preview || gainedTime > 0) {
            piece(g, Piece.GAINS, preview, px -> gains(g, px, preview));
        }
        Guide.update(delta);
        if (preview || Guide.shown()) {
            piece(g, Piece.GUIDE, preview, px -> Guide.draw(g, px, preview, t));
        }
        if (preview || levelTime > 0) {
            piece(g, Piece.LEVEL_UP, preview, px -> levelUp(g, px, preview, t));
        }
        CombatHud.update(delta);
        if (preview || CombatHud.postureShown()) {
            piece(g, Piece.POSTURE, preview, px -> CombatHud.posture(g, px, preview, t));
        }
        if (preview || CombatHud.comboShown()) {
            piece(g, Piece.COMBO, preview, px -> CombatHud.combo(g, px, preview, t));
        }
        if (preview || CombatHud.calloutShown()) {
            piece(g, Piece.CALLOUT, preview, px -> CombatHud.stamp(g, px, preview, t));
        }
        if (preview || kmod.com.ucdmrpg.client.duel.DuelClient.active()) {
            piece(g, Piece.DUEL, preview, px -> kmod.com.ucdmrpg.client.duel.DuelClient.banner(g, px, preview, t));
        }
        if (!preview) {
            kmod.com.ucdmrpg.client.duel.DuelClient.center(g, t);
            kmod.com.ucdmrpg.client.duel.DuelClient.invite(g, t);
        }
        if (preview || CombatHud.castShown()) {
            piece(g, Piece.CAST, preview, px -> CombatHud.cast(g, px, preview, t));
        }
        if (preview || LockOn.target() != null) {
            piece(g, Piece.TARGET, preview, px -> CombatHud.target(g, px, preview ? null : LockOn.target(), preview, t));
        }
        if (!preview && LockOn.target() != null) {
            CombatHud.reticle(g, t);
        }
        if (!preview) {
            CombatHud.bowGlint(g, player);
            kmod.com.ucdmrpg.client.vfx.Impact.draw(g, unit());
        }
        battle = approach(battle, CombatClient.fighting() ? 1 : 0, 6, delta);
        if (!preview) {
            attackCharge(g, player);
        }
    }

    private static void update(LocalPlayer player, Stats stats, float delta) {
        float health = Mth.clamp(player.getHealth() / player.getMaxHealth(), 0, 1);
        if (lastHealth >= 0 && player.getHealth() < lastHealth - 0.01f) {
            hurt = 1;
        } else if (lastHealth >= 0 && player.getHealth() > lastHealth + 0.4f) {
            healed = 1;
        }
        lastHealth = player.getHealth();
        shownHealth = approach(shownHealth, health, 14, delta);
        // a barra branca atrás demora a descer: mostra o tamanho do golpe
        ghostHealth = ghostHealth < shownHealth ? shownHealth : approach(ghostHealth, shownHealth, 2.2f, delta);
        hurt = approach(hurt, 0, 4, delta);
        healed = approach(healed, 0, 3, delta);
        Vitals vitals = Progression.vitals(player);
        shownEnergy = approach(shownEnergy, vitals.energy() / stats.maxEnergy(), 10, delta);
        float stamina = vitals.stamina() / stats.maxStamina();
        shownStamina = approach(shownStamina, stamina, 14, delta);
        staminaAlpha = approach(staminaAlpha, stamina < 0.995f ? 1 : 0, 6, delta);
        if (player.getArmorValue() != lastArmor) {
            armorPop = lastArmor >= 0 ? 1 : 0;
            lastArmor = player.getArmorValue();
        }
        armorPop = approach(armorPop, 0, 6, delta);

        long tp = stats.progress().tp();
        if (lastTp >= 0 && tp > lastTp) {
            streak = gainedTime > 0 ? streak + 1 : 0;
            HudSounds.gained(streak);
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

        heartbeat -= delta;
        if (health < 0.3f && player.isAlive() && !player.isCreative() && heartbeat <= 0) {
            heartbeat = 0.55f + health * 2;
            HudSounds.heartbeat(health);
        }
        if (stamina < 0.08f && !wasExhausted) {
            wasExhausted = true;
            HudSounds.exhausted();
        } else if (stamina > 0.4f) {
            wasExhausted = false;
        }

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

    /** a moldura de todas as peças puxa a cor da raça; em luta ela vira vermelha. */
    private static int rim() {
        return UiKit.mix(UiKit.mix(0x8C7E98, raceTint, 0.55f), UiKit.RED, battle);
    }

    // ------------------------------------------------------------------ ficha e poder

    private static Category.Option race(CharacterSheet sheet) {
        return sheet.subspecies() != null ? sheet.subspecies() : Category.RACE.byId(sheet.race());
    }

    private static void card(GuiGraphicsExtractor g, float px, Stats stats, CharacterSheet sheet, float t) {
        int color = race(sheet).color();
        float shake = hurt > 0.05f ? Mth.sin(t * 70) * hurt * 2 : 0;
        g.pose().pushMatrix();
        g.pose().translate(shake, 0);

        // placa do nome e das linhas, atrás do retrato
        HudStyle.plate(g, 30, 3, 116, 46, 6, rim());
        HudStyle.gradient(g, 32, 4.5f, 112, 13, 5, UiKit.solid(HudStyle.shade(color, -0.35f)),
                UiKit.solid(HudStyle.shade(color, -0.7f)));
        String name = Minecraft.getInstance().getUser().getName();
        float room = 92 / Math.max(1f, HudStyle.width(px, name, 1.34f));
        HudStyle.text(g, px, name, 48, 6.5f, UiKit.PAPER, Math.min(1.34f, 1.34f * room), 0);

        Category.Option raceBase = Category.RACE.byId(sheet.race());
        String raceName = I18n.get(Category.RACE.nameKey(raceBase));
        if (sheet.subspecies() != null) {
            raceName += " · " + I18n.get(Category.RACE.nameKey(raceBase) + "." + sheet.variant());
        }
        HudStyle.text(g, px, raceName, 48, 19.5f, HudStyle.shade(color, 0.25f), 1, 0);
        Category.Option clazz = Category.CLASS.byId(sheet.clazz());
        Category.Option archetype = Category.ARCHETYPE.byId(sheet.archetype());
        float w = HudStyle.text(g, px, I18n.get(Category.CLASS.nameKey(clazz)), 46, 29,
                HudStyle.shade(clazz.color(), 0.25f), 0.84f, 0);
        HudStyle.text(g, px, I18n.get(Category.ARCHETYPE.nameKey(archetype)), 50 + w, 29,
                HudStyle.shade(archetype.color(), 0.25f), 0.84f, 0);

        // retrato: octógono com anel na cor da raça
        UiKit.polygon(g, HudStyle.octagon(24f, 25.2f, 23), UiKit.solid(HudStyle.shade(color, -0.7f)));
        UiKit.polygon(g, HudStyle.octagon(22, 22.5f, 23), UiKit.solid(UiKit.INK));
        int ring = hurt > 0.3f ? UiKit.RED : healed > 0.3f ? 0x8FD46A : color;
        UiKit.polygon(g, HudStyle.octagon(22, 22.5f, 21.8f), UiKit.solid(0xF4EFFA));
        UiKit.polygon(g, HudStyle.octagon(22, 22.5f, 20.2f), UiKit.solid(ring));
        UiKit.polygon(g, HudStyle.octagon(22, 22.5f, 17), UiKit.solid(HudStyle.shade(color, -0.72f)));
        Portrait.head(g, Portrait.look(sheet), 22, 22, 32, 0xFFFFFFFF);

        // nível
        String level = Integer.toString(stats.level());
        float lw = Math.max(16, HudStyle.width(px, level, 1) + 8);
        HudStyle.plate(g, 22 - lw / 2 - 1, 39, lw, 10, 2.5f, UiKit.GOLD);
        HudStyle.text(g, px, level, 22, 40.5f, UiKit.GOLD, 1, 0.5f);

        // pontos de treino guardados
        HudStyle.image(g, HudStyle.icon("power"), 49, 41.5f, 9, 9, 11, 11);
        HudStyle.text(g, px, I18n.get("hud.ucdmrpg.stored", Numbers.format(stats.progress().tp())), 56, 38.5f,
                UiKit.GOLD, 0.84f, 0);
        g.pose().popMatrix();
    }

    private static void chevron(GuiGraphicsExtractor g, float x, float y, float w, float h, int top, int bottom) {
        UiKit.gradient(g, new float[]{x, y, x + w - 3, y, x + w + 1, y + h / 2, x + w - 3, y + h, x, y + h,
                x + 4, y + h / 2}, top, bottom);
    }

    private static void power(GuiGraphicsExtractor g, float px, Stats stats, CharacterSheet sheet, float t) {
        int color = race(sheet).color();
        int release = stats.progress().release();
        boolean over = release > 50;
        HudStyle.plate(g, 2, 2, 143, 15, 4, over ? UiKit.GOLD : rim());
        HudStyle.text(g, px, release + "%", 19, 5, over ? UiKit.GOLD : UiKit.PAPER, 1.34f, 0.5f);
        for (int i = 0; i < 10; i++) {
            float fill = Mth.clamp(release / 10f - i, 0, 1);
            float x = 36 + i * 10.6f;
            float wave = over ? Mth.sin(t * 9 - i * 0.7f) : 0;
            chevron(g, x - 0.7f, 3.8f, 11, 11.4f, UiKit.solid(UiKit.INK), UiKit.solid(UiKit.INK));
            chevron(g, x, 4.5f, 9.6f, 10, UiKit.solid(HudStyle.shade(color, -0.82f)),
                    UiKit.solid(HudStyle.shade(color, -0.65f)));
            if (fill > 0) {
                int lit = i >= 5 ? UiKit.mix(0xFFB92E, 0xFFF0A0, 0.5f + 0.5f * wave) : color;
                chevron(g, x, 4.5f + 10 * (1 - fill), 9.6f, 10 * fill, UiKit.solid(HudStyle.shade(lit, 0.35f)),
                        UiKit.solid(HudStyle.shade(lit, -0.35f)));
            }
        }
        // marca dos 50%: acima disso o poder gasta energia
        UiKit.polygon(g, new float[]{85.5f, 0, 92.5f, 0, 89, 5}, UiKit.solid(UiKit.PAPER));
        HudStyle.text(g, px, I18n.get("hud.ucdmrpg.power", Numbers.format(stats.power())), 36, 19, 0xE2CBFF, 1, 0);
        if (over) {
            HudStyle.text(g, px, I18n.get("hud.ucdmrpg.overdrive"), 36, 28, UiKit.GOLD, 0.84f, 0);
        }
    }

    // ------------------------------------------------------------------ vida, energia, armadura, fome, ar

    /** etiqueta inclinada da barra (ícone sobre a cor da peça): sombra dura, tinta, cor e miolo escuro. */
    private static void emblem(GuiGraphicsExtractor g, float cx, float cy, int color, String icon, float grow) {
        float w = 12 + grow * 2;
        float h = 14 + grow * 2;
        float x = cx - w / 2 - 1.5f;
        float y = cy - h / 2;
        UiKit.polygon(g, UiKit.slanted(x + 1.3f, y + 1.6f, w, h, 3), UiKit.solid(HudStyle.shade(color, -0.7f)));
        UiKit.polygon(g, UiKit.slanted(x - 1, y - 1, w + 2, h + 2, 3), UiKit.solid(UiKit.INK));
        UiKit.polygon(g, UiKit.slanted(x, y, w, h, 3), UiKit.solid(color));
        UiKit.polygon(g, UiKit.slanted(x + 1.3f, y + 1.3f, w - 2.6f, h - 2.6f, 2.4f),
                UiKit.solid(HudStyle.shade(color, -0.8f)));
        HudStyle.image(g, HudStyle.icon(icon), cx, cy, 9, 9, 11, 11);
    }

    private static void health(GuiGraphicsExtractor g, float px, LocalPlayer player, float t) {
        boolean low = shownHealth < 0.3f;
        int color = low ? UiKit.mix(0xD81F2A, 0xFF6A5A, 0.5f + 0.5f * Mth.sin(t * 8)) : 0xE0262E;
        if (player.isSprinting() && healed > 0.3f) {
            color = UiKit.mix(color, 0xFF8A70, healed);
        }
        float shake = hurt > 0.05f ? Mth.sin(t * 80) * hurt * 1.6f : 0;
        g.pose().pushMatrix();
        g.pose().translate(0, shake);
        // a vida é a peça principal: larga e alta; a estamina é um fio colado embaixo dela
        HudStyle.plate(g, 12, 0, 102, 17, 3, low ? UiKit.RED : rim());
        HudStyle.gauge(g, 15, 2.2f, 96, 12.6f, 2.5f, shownHealth, ghostHealth, color, t, false);
        if (healed > 0.05f) {
            UiKit.polygon(g, UiKit.slanted(15, 2.2f, 96 * shownHealth, 12.6f, 2.5f),
                    (int) (healed * 110) << 24 | 0x9CFF8A);
        }
        String value = Numbers.format(Math.ceil(player.getHealth())) + " / "
                + Numbers.format(Math.ceil(player.getMaxHealth()));
        if (player.getAbsorptionAmount() > 0) {
            UiKit.polygon(g, UiKit.slanted(15, 11.6f, 96 * Math.min(1, player.getAbsorptionAmount()
                    / player.getMaxHealth()), 3, 0.5f), 0xFFFFD040);
            value += " +" + Numbers.format(Math.ceil(player.getAbsorptionAmount()));
        }
        HudStyle.text(g, px, value, 64, 4f, UiKit.PAPER, 1.34f, 0.5f);
        boolean tired = shownStamina < 0.25f;
        int tone = tired ? UiKit.mix(0xEE4A3A, 0xFFB090, 0.5f + 0.5f * Mth.sin(t * 10)) : 0x8FE06A;
        HudStyle.gauge(g, 16.5f, 18.6f, 92, 2.6f, 1f, shownStamina, 0, tone, t, false);
        emblem(g, 6, 8, 0xEE2D2A, "vitality", hurt * 1.5f);
        rhythm(g, player, t);
        g.pose().popMatrix();
    }

    /** o ritmo da luta: um fio dourado em cima da vida; ao passar da marca, pisca (a próxima habilidade ganha bônus). */
    private static void rhythm(GuiGraphicsExtractor g, LocalPlayer player, float t) {
        Float meter = player.getAttached(kmod.com.ucdmrpg.combat.Rhythm.METER);
        shownRhythm += ((meter == null ? 0 : meter) - shownRhythm) * 0.25f;
        if (shownRhythm < 0.8f) {
            return;
        }
        float fill = Mth.clamp(shownRhythm / kmod.com.ucdmrpg.combat.Rhythm.MAX, 0, 1);
        boolean ready = shownRhythm >= kmod.com.ucdmrpg.combat.Rhythm.READY;
        int tone = ready ? UiKit.mix(UiKit.GOLD, 0xFFFFFF, 0.5f + 0.5f * Mth.sin(t * 12)) : 0xC9A24A;
        HudStyle.gauge(g, 16, -4.2f, 96, 2.6f, 1f, fill, 0, tone, t, false);
        float mark = 16 + 96 * kmod.com.ucdmrpg.combat.Rhythm.READY / kmod.com.ucdmrpg.combat.Rhythm.MAX;
        UiKit.line(g, mark + 1, -5.4f, mark - 0.5f, -1, 0.8f, 0xFFFFFFFF);
    }

    /** no lugar da energia, o ciber-humano vê a carga neural subindo. */
    private static void neural(GuiGraphicsExtractor g, float px, LocalPlayer player, float t) {
        Cyber cyber = Cyberware.of(player);
        float capacity = Cyberware.capacity(player);
        float part = Mth.clamp(cyber.load() / capacity, 0, 1.2f);
        shownLoad += (part - shownLoad) * 0.15f;
        int stage = cyber.stage(capacity);
        int color = stage >= 2 ? 0xFF2040 : stage == 1 ? 0xFFB02E : 0x2FE0D0;
        float jitter = stage >= 2 ? Mth.sin(t * 90) * (stage - 1) * 0.7f : 0;
        g.pose().pushMatrix();
        g.pose().translate(jitter, 0);
        HudStyle.plate(g, 1, 1, 86, 12, 3, stage >= 2 ? UiKit.RED : rim());
        HudStyle.gauge(g, 3.5f, 3, 81, 8, 2, Math.min(1, shownLoad), 0, color, t, true);
        String value = stage == 3 ? I18n.get("hud.ucdmrpg.psychosis")
                : I18n.get("hud.ucdmrpg.neural", Math.round(part * 100));
        HudStyle.text(g, px, value, 44, 3.5f, stage == 3 && (int) (t * 6) % 2 == 0 ? 0xFF8090 : UiKit.PAPER, 1, 0.5f);
        emblem(g, 88, 7, color, "energy", 0);
        g.pose().popMatrix();
    }

    private static void energy(GuiGraphicsExtractor g, float px, LocalPlayer player, Stats stats, float t) {
        if (Cyberware.isCyber(player)) {
            neural(g, px, player, t);
            return;
        }
        Vitals vitals = Progression.vitals(player);
        HudStyle.plate(g, 1, 1, 86, 12, 3, rim());
        HudStyle.gauge(g, 3.5f, 3, 81, 8, 2, shownEnergy, 0, 0x8E4FE8, t, true);
        HudStyle.text(g, px, Numbers.format(vitals.energy()) + " / " + Numbers.format(stats.maxEnergy()), 44, 3.5f,
                UiKit.PAPER, 1, 0.5f);
        emblem(g, 88, 7, 0xB070FF, "energy", 0);
    }

    /** os ícones são os do Minecraft: armadura, comida e bolhas; o resto do HUD é que é do UCDM. */
    private static void pips(GuiGraphicsExtractor g, String kind, float x, float value, boolean mirror, float shake,
                             float pop) {
        for (int i = 0; i < 10; i++) {
            float amount = value - i * 2;
            String state;
            if (kind.equals("air")) {
                // uma bolha por 2 pontos: cheia, estourando (a que está esvaziando) ou nenhuma
                state = amount >= 2 ? "air" : amount > 0 ? "air_bursting" : null;
            } else {
                state = kind + (amount >= 1.5f ? "_full" : amount >= 0.5f ? "_half" : "_empty");
            }
            if (state == null) {
                continue;
            }
            float at = mirror ? x + (9 - i) * 8 : x + i * 8;
            float jump = shake > 0 ? Mth.sin(shake * 40 + i * 1.7f) * 0.8f : 0;
            float grow = state.endsWith("_empty") ? 0 : pop * 2;
            g.pose().pushMatrix();
            g.pose().translate(at + 4.5f, 5.5f + jump);
            g.pose().translate(-0f, 0f);
            float k = (9 + grow) / 9f * 1.1f;
            g.pose().scale(k, k);
            g.pose().translate(-4.5f, -4.5f);
            g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,
                    net.minecraft.resources.Identifier.withDefaultNamespace("hud/" + state), 0, 0, 9, 9);
            g.pose().popMatrix();
        }
    }

    private static void armor(GuiGraphicsExtractor g, float px, LocalPlayer player, Stats stats) {
        int defense = player.getArmorValue() + Math.round(Math.max(0,
                stats.total(Attribute.RESISTANCE) - Attribute.BASE) * stats.progress().release() / 100f);
        pips(g, "armor", 15, player.getArmorValue(), false, 0, armorPop);
        HudStyle.text(g, px, Numbers.format(defense), 13, 2, 0xBFD4FF, 1, 1);
    }

    private static void food(GuiGraphicsExtractor g, float px, LocalPlayer player, float t) {
        int food = player.getFoodData().getFoodLevel();
        boolean starving = food <= 6;
        pips(g, "food", 0, food, true, starving ? t : 0, 0);
        HudStyle.text(g, px, Integer.toString(food), 83, 2,
                starving ? UiKit.mix(0xEE2D2A, 0xFFD0A0, 0.5f + 0.5f * Mth.sin(t * 8)) : 0xFFC880, 1, 0);
    }

    private static void air(GuiGraphicsExtractor g, float px, LocalPlayer player, float t) {
        float value = 20f * Math.max(0, player.getAirSupply()) / player.getMaxAirSupply();
        pips(g, "air", 0, Mth.ceil(value), true, value <= 6 ? t : 0, 0);
        HudStyle.text(g, px, Math.max(0, player.getAirSupply() / 20) + "s", 83, 2, 0x9FE4FF, 1, 0);
    }

    private static void experience(GuiGraphicsExtractor g, float px, LocalPlayer player) {
        HudStyle.gauge(g, 0, 2, 196, 3, 1.5f, player.experienceProgress, 0, 0x7ED957, 0, false);
        if (player.experienceLevel > 0) {
            HudStyle.text(g, px, Integer.toString(player.experienceLevel), 99, -0.5f, 0xB8FF8A, 1, 0.5f);
        }
    }

    /** arco de estamina ao lado da mira: só aparece enquanto não está cheio. */
    private static void stamina(GuiGraphicsExtractor g, float fill, float t) {
        boolean low = fill < 0.25f;
        for (int i = 0; i < 9; i++) {
            float y = 33 - i * 4;
            float x = 1 + 3.5f * Mth.sin((i + 0.5f) / 9f * Mth.PI);
            boolean on = fill * 9 > i + 0.15f;
            int color = low ? UiKit.mix(0xEE4A3A, 0xFFB090, 0.5f + 0.5f * Mth.sin(t * 10)) : 0x8FE06A;
            UiKit.polygon(g, UiKit.slanted(x - 0.7f, y - 0.2f, 5.4f, 4, 1.2f), 0xD00B070E);
            HudStyle.gradient(g, x, y + 0.5f, 4, 2.6f, 0.8f,
                    on ? UiKit.solid(HudStyle.shade(color, 0.35f)) : 0x90403050,
                    on ? UiKit.solid(HudStyle.shade(color, -0.25f)) : 0x90201828);
        }
    }

    // ------------------------------------------------------------------ hotbar

    private static void slot(GuiGraphicsExtractor g, float x, float y, boolean selected, float t) {
        if (selected) {
            float blink = 0.5f + 0.5f * Mth.sin(t * 5);
            g.fill((int) x - 2, (int) y - 2, (int) x + SLOT + 2, (int) y + SLOT + 2, 0xFF0B070E);
            g.fill((int) x - 1, (int) y - 1, (int) x + SLOT + 1, (int) y + SLOT + 1,
                    0xFF000000 | UiKit.mix(UiKit.GOLD, 0xFFF6D0, blink * 0.6f));
        } else {
            g.fill((int) x, (int) y, (int) x + SLOT, (int) y + SLOT, 0xFF5A4A70);
        }
        // miolo afundado: chapado, com uma faixa de sombra em cima
        g.fill((int) x + 1, (int) y + 1, (int) x + SLOT - 1, (int) y + SLOT - 1, selected ? 0xFF2A1D42 : 0xFF1C1430);
        g.fill((int) x + 1, (int) y + 1, (int) x + SLOT - 1, (int) y + 4, selected ? 0xFF1D1330 : 0xFF140D20);
    }

    private static void item(GuiGraphicsExtractor g, Font font, ItemStack stack, int x, int y) {
        if (!stack.isEmpty()) {
            g.item(stack, x, y);
            g.itemDecorations(font, stack, x, y);
        }
    }

    private static void hotbar(GuiGraphicsExtractor g, Font font, float px, LocalPlayer player, boolean preview,
                               float t) {
        HudStyle.plate(g, -3, -1, 204, 26, 2, rim());
        int selected = player.getInventory().getSelectedSlot();
        for (int i = 0; i < 9; i++) {
            boolean on = i == selected;
            int lift = on ? Math.round(3 * UiKit.easeOutBack(selectTime / 0.18f)) : 0;
            slot(g, i * SLOT, 1 - lift, on, t);
            item(g, font, player.getInventory().getItem(i), i * SLOT + 3, 4 - lift);
            HudStyle.text(g, px, Integer.toString(i + 1), i * SLOT + 1.5f, 1.5f - lift, on ? UiKit.GOLD : UiKit.MUTED,
                    0.67f, 0);
        }
        ItemStack off = player.getOffhandItem();
        if (preview || !off.isEmpty()) {
            float ox = player.getMainArm() == HumanoidArm.RIGHT ? -30 : 204;
            HudStyle.plate(g, ox - 1, 0, 24, 24, 2, rim());
            slot(g, ox, 1, false, t);
            item(g, font, off, (int) ox + 3, 4);
        }
        ItemStack held = player.getInventory().getSelectedItem();
        float fade = Mth.clamp((2.4f - selectTime) * 2.5f, 0, 1);
        if (!held.isEmpty() && fade > 0.05f) {
            float rise = (1 - UiKit.easeOut(selectTime / 0.2f)) * 4;
            HudStyle.text(g, px, held.getHoverName().getString(), 99, -55 + rise, UiKit.PAPER, 1, 0.5f);
        }
    }

    // ------------------------------------------------------------------ habilidades

    /** uma carta de habilidade: sombra dura na cor dela, tinta, moldura (clara quando pode usar) e miolo em dois tons. */
    private static void card(GuiGraphicsExtractor g, float x, float y, int color, boolean glow, float life) {
        float slant = 4;
        UiKit.polygon(g, UiKit.slanted(x + 1.6f, y + 2f, CARD_W, CARD_H, slant),
                UiKit.solid(HudStyle.shade(color, -0.75f)));
        UiKit.polygon(g, UiKit.slanted(x - 1.2f, y - 1.2f, CARD_W + 2.4f, CARD_H + 2.4f, slant), UiKit.solid(UiKit.INK));
        UiKit.polygon(g, UiKit.slanted(x, y, CARD_W, CARD_H, slant),
                glow ? UiKit.solid(UiKit.GOLD) : life >= 1 ? 0xFFF4EFFA : UiKit.solid(HudStyle.shade(color, -0.5f)));
        UiKit.polygon(g, UiKit.slanted(x + 1.3f, y + 1.3f, CARD_W - 2.6f, CARD_H - 2.6f, slant * 0.9f),
                UiKit.solid(HudStyle.shade(color, life >= 1 ? -0.6f : -0.85f)));
        UiKit.polygon(g, UiKit.slanted(x + 1.3f, y + CARD_H * 0.62f, CARD_W - 2.6f, CARD_H * 0.38f - 1.3f, slant * 0.4f),
                UiKit.solid(HudStyle.shade(color, life >= 1 ? -0.78f : -0.92f)));
    }

    private static void skills(GuiGraphicsExtractor g, float px, LocalPlayer player, CharacterSheet sheet, float delta,
                               boolean preview, float t) {
        Cooldowns cooldowns = Progression.cooldowns(player);
        Vitals vitals = Progression.vitals(player);
        long time = player.level().getGameTime();
        int tree = Progression.progress(player).tree();
        int level = Progression.stats(player).level();
        boolean cyber = Cyberware.isCyber(player);
        barOpen = approach(barOpen, preview || SkillBar.open() ? 1 : 0, 16, delta);
        // aberta, a barra inteira cresce a partir da base para chamar os olhos
        float zoom = 1 + 0.24f * (preview ? 0 : barOpen);
        g.pose().translate(0, 70);
        g.pose().scale(zoom, zoom);
        g.pose().translate(0, -70);
        for (int i = 0; i < Skill.SLOTS; i++) {
            Skill skill = Skill.of(player, sheet, i);
            float left = skill == null ? 0 : cooldowns.left(i, time);
            if (left <= 0 && lastLeft[i] > 0) {
                ready[i] = 1;
                player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.6f, 1.4f + i * 0.1f);
            }
            lastLeft[i] = left;
            ready[i] = Math.max(0, ready[i] - 2 * delta);
            // duas fileiras de cartas, a de baixo deslocada para o lado (1 a 3 em cima, 4 a 6 embaixo)
            boolean top = i < 3;
            float x = top ? 3 + i * 31 : 18 + (i - 3) * 31;
            float y = top ? 10 : 36;
            // com a barra aberta, cada carta salta em sequência
            float hop = barOpen * (2.5f + Mth.sin(t * 6 - i * 0.7f) * 0.8f);
            y -= hop;
            boolean byLevel = skill != null && i >= SkillTree.SKILLS && level < Skill.unlockLevel(i);
            boolean locked = byLevel || !cyber && skill != null && i < SkillTree.SKILLS
                    && !SkillTree.has(tree, i, SkillTree.UNLOCK);
            float cost = skill == null || cyber ? 0 : skill.energy
                    * (SkillTree.has(tree, i, SkillTree.SWIFT) ? SkillTree.SWIFT_COST : 1);
            boolean can = skill != null && !locked && left <= 0 && vitals.energy() >= cost;
            if (skill == null) {
                if (!preview && barOpen < 0.05f) {
                    continue;
                }
                card(g, x, y, 0x453858, false, 0.4f);
            } else {
                if (ready[i] > 0) {
                    float grow = (1 - ready[i]) * 5;
                    UiKit.polygon(g, UiKit.slanted(x - grow, y - grow, CARD_W + grow * 2, CARD_H + grow * 2, 4),
                            (int) (ready[i] * 170) << 24 | 0xFFFFFF);
                }
                int base = locked ? 0x4A3E5C : skill.color;
                card(g, x, y, base, can && barOpen > 0.05f, can ? 1 : 0.55f);
                String icon = locked ? "locked" : skill.key();
                float size = locked ? 11 : 15;
                HudStyle.image(g, kmod.com.ucdmrpg.UcdmRpg.id("textures/gui/skill/" + icon + ".png"),
                        x + CARD_W / 2 + 2, y + CARD_H / 2, size, size, 16, 16);
                if (left > 0) {
                    // a sombra da recarga sobe: some de baixo para cima, na inclinação da carta
                    float f = left;
                    UiKit.polygon(g, new float[]{x + 4, y, x + CARD_W + 4, y,
                            x + CARD_W + 4 * (1 - f), y + CARD_H * f, x + 4 * (1 - f), y + CARD_H * f}, 0xC8000000);
                    String seconds = Integer.toString(Mth.ceil((cooldowns.ready().get(i) - time) / 20f));
                    HudStyle.text(g, px, seconds, x + CARD_W / 2 + 2, y + 6, UiKit.PAPER, 1.34f, 0.5f);
                } else if (byLevel) {
                    HudStyle.text(g, px, I18n.get("hud.ucdmrpg.unlock_level", Skill.unlockLevel(i)),
                            x + CARD_W / 2 + 2, y + CARD_H - 8, UiKit.MUTED, 0.84f, 0.5f);
                } else if (!can && !locked) {
                    HudStyle.text(g, px, Integer.toString(Mth.ceil(cost)), x + CARD_W / 2 + 2, y + CARD_H - 8,
                            0xFF7A70, 0.84f, 0.5f);
                }
            }
            boolean lit = barOpen > 0.5f && skill != null;
            HudStyle.plate(g, x - 2.5f, y - 4, 9, 8.5f, 2, lit ? UiKit.GOLD : 0x6C6078);
            HudStyle.text(g, px, Integer.toString(i + 1), x + 2, y - 3,
                    lit ? UiKit.GOLD : UiKit.MUTED, 1, 0.5f);
        }
        // a tecla que abre a barra
        String key = Keys.SKILL_BAR.getTranslatedKeyMessage().getString();
        float width = Math.max(11, HudStyle.width(px, key, 1) + 6);
        HudStyle.plate(g, -2, 41, width, 11, 3, barOpen > 0.5f ? UiKit.GOLD : UiKit.RUNE);
        HudStyle.text(g, px, key, -2 + width / 2, 42.5f, barOpen > 0.5f ? UiKit.GOLD : UiKit.PAPER, 1, 0.5f);
    }

    // ------------------------------------------------------------------ avisos

    private static void gains(GuiGraphicsExtractor g, float px, boolean preview) {
        float in = preview ? 1 : UiKit.easeOutBack((2.2f - gainedTime) / 0.2f);
        g.pose().pushMatrix();
        g.pose().translate(-70 * (1 - in), 0);
        String value = I18n.get("hud.ucdmrpg.tp", Numbers.format(preview ? 25 : gained));
        HudStyle.plate(g, 2, 1, HudStyle.width(px, value, 1) + 20, 12, 3, UiKit.GOLD);
        HudStyle.image(g, HudStyle.icon("power"), 9, 7, 9, 9, 11, 11);
        HudStyle.text(g, px, value, 16, 3, UiKit.GOLD, 1, 0);
        g.pose().popMatrix();
    }

    private static void levelUp(GuiGraphicsExtractor g, float px, boolean preview, float t) {
        float in = preview ? 1 : UiKit.easeOutBack((3 - levelTime) / 0.35f);
        float out = preview ? 1 : Math.min(1, levelTime / 0.3f);
        float width = 170 * in * out;
        String title = I18n.get("message.ucdmrpg.level_up", Math.max(1, lastLevel));
        UiKit.ribbon(g, 95 - width / 2, 3, width, 20, 0.4f);
        if (width > 120) {
            HudStyle.text(g, px, title, 95, 6.5f, UiKit.GOLD, 1.67f, 0.5f);
        }
        if (!preview) {
            for (int i = 0; i < 14; i++) {
                float angle = i * Mth.TWO_PI / 14 + t;
                float radius = 40 + 90 * (3 - levelTime) / 3;
                Identifier glyph = Identifier.withDefaultNamespace("textures/particle/sga_" + (char) ('a' + i) + ".png");
                HudStyle.image(g, glyph, 95 + Mth.cos(angle) * radius * 1.6f, 13 + Mth.sin(angle) * radius * 0.45f, 8,
                        8, 8, 8);
            }
        }
    }

    /** bordas da tela na cor da raça enquanto o poder é liberado, e vermelhas com a vida no fim. */
    private static void vignette(GuiGraphicsExtractor g, CharacterSheet sheet, Stats stats, float t) {
        float power = ReleaseVfx.local();
        if (power > 0.02f) {
            edges(g, ReleaseVfx.color(sheet), power * (0.55f + 0.1f * Mth.sin(t * 9)), 0.09f + 0.06f * power);
        }
        if (shownHealth < 0.3f) {
            edges(g, 0xD01820, 0.35f + 0.2f * Mth.sin(t * 5), 0.12f);
        }
    }

    private static void edges(GuiGraphicsExtractor g, int color, float alpha, float depth) {
        float w = g.guiWidth();
        float h = g.guiHeight();
        float d = h * depth;
        int strong = (int) (Mth.clamp(alpha, 0, 1) * 255) << 24 | color;
        int none = color;
        UiKit.gradient(g, new float[]{0, 0, w, 0, w, d, 0, d}, strong, none);
        UiKit.gradient(g, new float[]{0, h - d, w, h - d, w, h, 0, h}, none, strong);
        for (int i = 0; i < 6; i++) {
            float x = d * i / 6;
            int side = (int) (Mth.clamp(alpha, 0, 1) * 255 * (1 - i / 6f) * 0.55f) << 24 | color;
            UiKit.polygon(g, new float[]{x, 0, x + d / 6, 0, x + d / 6, h, x, h}, side);
            UiKit.polygon(g, new float[]{w - x - d / 6, 0, w - x, 0, w - x, h, w - x - d / 6, h}, side);
        }
    }

    /** a carga do golpe, logo abaixo da mira. */
    private static void attackCharge(GuiGraphicsExtractor g, LocalPlayer player) {
        float strength = player.getAttackStrengthScale(0);
        if (strength < 1) {
            int cx = g.guiWidth() / 2;
            int cy = g.guiHeight() / 2 + 10;
            g.fill(cx - 9, cy, cx + 9, cy + 3, 0xC0100914);
            g.fill(cx - 8, cy + 1, cx - 8 + Math.round(16 * strength), cy + 2, 0xFFFFD66A);
        }
    }
}
