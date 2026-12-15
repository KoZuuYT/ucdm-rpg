package kmod.com.ucdmrpg.client.hud;

import kmod.com.ucdmrpg.client.ui.UiKit;
import kmod.com.ucdmrpg.combat.CombatPackets;
import kmod.com.ucdmrpg.combat.Ranged;
import kmod.com.ucdmrpg.skill.Skill;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.Map;

/**
 * As peças de luta do HUD: a lâmina de postura embaixo da mira, o contador de combo e os carimbos ("Parry!",
 * "Guarda quebrada!"). Mesmo estilo "Recorte" do resto.
 */
public final class CombatHud {
    /** postura e guarda quebrada de cada lutador visto. */
    private record Guard(float posture, long brokenUntil) {
    }

    private static final Map<Integer, Guard> GUARDS = new HashMap<>();
    private static float shown = 1;
    private static float alpha;
    private static float jolt;
    private static int comboHits;
    private static float comboDamage;
    private static float comboTime;
    private static float comboPop;
    private static int call = -1;
    private static float callTime;

    /** quem está preparando o quê. */
    private record Preparing(Skill skill, long from, long until) {
    }

    private static final Map<Integer, Preparing> CASTS = new HashMap<>();
    private static final float COMBO_LIFE = 1.6f;
    private static final float CALL_LIFE = 1.1f;

    private CombatHud() {
    }

    private static long now() {
        var level = Minecraft.getInstance().level;
        return level == null ? 0 : level.getGameTime();
    }

    private static void sound(SoundEvent event, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(event, pitch, volume));
    }

    public static void status(CombatPackets.Status status) {
        Guard before = GUARDS.put(status.entity(), new Guard(status.posture(), now() + status.broken()));
        var player = Minecraft.getInstance().player;
        if (player != null && status.entity() == player.getId() && before != null
                && status.posture() < before.posture() - 0.05f) {
            jolt = 1;
        }
    }

    /** postura (0 a 1) de um lutador, para a placa do alvo travado. */
    public static float postureOf(int entity) {
        Guard guard = GUARDS.get(entity);
        return guard == null ? 1 : guard.posture();
    }

    public static boolean brokenOf(int entity) {
        Guard guard = GUARDS.get(entity);
        return guard != null && now() < guard.brokenUntil();
    }

    public static void hits(CombatPackets.Hits hits) {
        comboHits = hits.hits();
        comboDamage = hits.damage();
        if (comboHits >= 2) {
            comboTime = COMBO_LIFE;
            comboPop = 0;
            sound(SoundEvents.NOTE_BLOCK_HAT.value(), Math.min(2, 0.8f + comboHits * 0.1f), 0.35f);
        }
    }

    public static void callout(int kind) {
        call = kind;
        callTime = CALL_LIFE;
        boolean bad = kind == CombatPackets.BROKEN || kind == CombatPackets.PARRIED;
        sound(bad ? SoundEvents.NOTE_BLOCK_BASS.value() : SoundEvents.NOTE_BLOCK_BELL.value(), bad ? 0.6f : 1.4f, 0.5f);
    }

    public static void casting(CombatPackets.Casting cast) {
        if (cast.ticks() <= 0 || cast.skill() < 0 || cast.skill() >= Skill.values().length) {
            CASTS.remove(cast.entity());
        } else {
            CASTS.put(cast.entity(), new Preparing(Skill.values()[cast.skill()], now(), now() + cast.ticks()));
        }
    }

    private static Preparing preparing(int entity) {
        Preparing cast = CASTS.get(entity);
        return cast != null && now() <= cast.until() ? cast : null;
    }

    static boolean castShown() {
        var player = Minecraft.getInstance().player;
        return player != null && preparing(player.getId()) != null;
    }

    /** barra do preparo: a habilidade enchendo na cor dela. */
    static void cast(GuiGraphicsExtractor g, float px, boolean preview, float t) {
        var player = Minecraft.getInstance().player;
        Preparing cast = preview || player == null ? null : preparing(player.getId());
        Skill skill = cast == null ? Skill.POUNCE : cast.skill();
        float fill = cast == null ? 0.6f : Mth.clamp((now()
                + Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false) - cast.from())
                / Math.max(1f, cast.until() - cast.from()), 0, 1);
        HudStyle.gauge(g, 8, 11, 84, 5, 4, fill, fill, skill.color, t, false);
        HudStyle.diamond(g, 8, 13.5f, 6, UiKit.solid(UiKit.INK), UiKit.solid(UiKit.INK));
        HudStyle.diamond(g, 8, 13.5f, 4.2f, UiKit.solid(HudStyle.shade(skill.color, 0.5f)),
                UiKit.solid(HudStyle.shade(skill.color, -0.4f)));
        HudStyle.text(g, px, I18n.get("skill.ucdmrpg." + skill.key()), 50, 0,
                skill.ultimate() ? UiKit.GOLD : UiKit.PAPER, 1, 0.5f);
    }

    public static void clear() {
        CASTS.clear();
        GUARDS.clear();
        comboTime = 0;
        callTime = 0;
    }

    private static float ownPosture() {
        var player = Minecraft.getInstance().player;
        return player == null ? 1 : postureOf(player.getId());
    }

    static void update(float delta) {
        float posture = ownPosture();
        shown = Mth.lerp(1 - (float) Math.exp(-14 * delta), shown, posture);
        alpha = Mth.lerp(1 - (float) Math.exp(-8 * delta), alpha, posture < 0.995f ? 1 : 0);
        jolt = Math.max(0, jolt - delta * 5);
        comboTime = Math.max(0, comboTime - delta);
        comboPop += delta;
        callTime = Math.max(0, callTime - delta);
    }

    static boolean postureShown() {
        return alpha > 0.05f;
    }

    static boolean comboShown() {
        return comboTime > 0;
    }

    static boolean calloutShown() {
        return callTime > 0;
    }

    /** duas lâminas que saem do losango central e encurtam conforme a postura acaba. */
    static void posture(GuiGraphicsExtractor g, float px, boolean preview, float t) {
        float value = preview ? 0.6f : shown;
        var player = Minecraft.getInstance().player;
        boolean broken = !preview && player != null && brokenOf(player.getId());
        int color = broken ? UiKit.RED : UiKit.mix(UiKit.RED, UiKit.GOLD, Mth.clamp((value - 0.2f) * 1.6f, 0, 1));
        float shake = Mth.sin(t * 80) * jolt * 2.5f + (value < 0.3f ? Mth.sin(t * 40) * 0.6f : 0);
        float length = 42 * Mth.clamp(value, 0, 1);
        g.pose().pushMatrix();
        g.pose().translate(shake, 0);
        // trilho
        UiKit.polygon(g, new float[]{4, 6, 46, 3.5f, 54, 3.5f, 96, 6, 54, 8.5f, 46, 8.5f}, 0xD00B070E);
        if (length > 0.5f) {
            for (int side = -1; side <= 1; side += 2) {
                float in = 50 + side * 4;
                float out = in + side * length;
                UiKit.gradient(g, new float[]{in, 4, out + side * 2, 6, in, 8},
                        UiKit.solid(HudStyle.shade(color, 0.45f)), UiKit.solid(HudStyle.shade(color, -0.35f)));
                UiKit.line(g, in, 5.2f, out, 6, 0.6f, 0xB0FFFFFF);
            }
        }
        HudStyle.diamond(g, 50, 6, 5.5f, UiKit.solid(UiKit.INK), UiKit.solid(UiKit.INK));
        HudStyle.diamond(g, 50, 6, 3.8f, UiKit.solid(HudStyle.shade(color, 0.5f)),
                UiKit.solid(HudStyle.shade(color, -0.4f)));
        if (broken) {
            // rachaduras no losango
            UiKit.line(g, 47, 2, 51, 6, 0.8f, 0xFFFFFFFF);
            UiKit.line(g, 51, 6, 49, 11, 0.8f, 0xFFFFFFFF);
        }
        g.pose().popMatrix();
    }

    /** a placa do alvo travado: nome, vida e a lâmina de postura dele. */
    static void target(GuiGraphicsExtractor g, float px, LivingEntity target, boolean preview, float t) {
        float health = preview || target == null ? 0.7f : Mth.clamp(target.getHealth() / target.getMaxHealth(), 0, 1);
        float posture = preview || target == null ? 0.5f : postureOf(target.getId());
        boolean broken = target != null && brokenOf(target.getId());
        String name = preview || target == null ? I18n.get("entity.ucdmrpg.training_dummy")
                : target instanceof net.minecraft.world.entity.player.Player player ? player.getGameProfile().name()
                : target.getType().getDescription().getString();
        HudStyle.plate(g, 8, 3, 130, 22, 8, broken ? UiKit.RED : 0x8C7E98);
        HudStyle.text(g, px, name, 75, 4, UiKit.PAPER, 1, 0.5f);
        HudStyle.gauge(g, 18, 14, 110, 5, 3, health, health, UiKit.RED, t, false);
        // postura: enche do centro para fora, por baixo da placa
        float half = 55 * Mth.clamp(posture, 0, 1);
        int color = broken ? UiKit.RED : UiKit.mix(UiKit.RED, UiKit.GOLD, Mth.clamp((posture - 0.2f) * 1.6f, 0, 1));
        UiKit.polygon(g, new float[]{16, 24.5f, 75, 22, 134, 24.5f, 75, 27}, UiKit.solid(UiKit.INK));
        if (half > 0.5f) {
            UiKit.polygon(g, new float[]{75 - half, 24.5f, 75, 23, 75 + half, 24.5f, 75, 26}, UiKit.solid(color));
        }
        HudStyle.diamond(g, 75, 24.5f, 3, UiKit.solid(HudStyle.shade(color, 0.5f)),
                UiKit.solid(HudStyle.shade(color, -0.4f)));
        Preparing cast = target == null ? null : preparing(target.getId());
        if (cast != null) {
            // o aviso do que vem vindo, piscando
            boolean blink = (int) (t * 8) % 2 == 0;
            HudStyle.text(g, px, I18n.get("skill.ucdmrpg." + cast.skill().key()), 75, 28,
                    blink ? UiKit.PAPER : cast.skill().color, 1, 0.5f);
        } else if (broken) {
            HudStyle.text(g, px, I18n.get("combat.ucdmrpg.broken"), 75, 28, UiKit.RED, 1, 0.5f);
        }
    }

    /** quatro cantos de recorte girando em volta da mira travada. */
    static void reticle(GuiGraphicsExtractor g, float t) {
        float size = 13 + Mth.sin(t * 4) * 1.5f;
        g.pose().pushMatrix();
        g.pose().translate(g.guiWidth() / 2f, g.guiHeight() / 2f);
        g.pose().rotate(t * 0.9f);
        for (int i = 0; i < 4; i++) {
            g.pose().pushMatrix();
            g.pose().rotate(i * Mth.HALF_PI);
            UiKit.polygon(g, new float[]{size - 1, -5, size + 4, 0, size - 1, 5, size + 1.5f, 0}, UiKit.solid(UiKit.INK));
            UiKit.polygon(g, new float[]{size, -3.5f, size + 2.8f, 0, size, 3.5f, size + 1.2f, 0},
                    UiKit.solid(i % 2 == 0 ? UiKit.RED : UiKit.PAPER));
            g.pose().popMatrix();
        }
        g.pose().popMatrix();
    }

    /** enquanto o arco está no ponto, quatro pontas douradas fecham em volta da mira. */
    static void bowGlint(GuiGraphicsExtractor g, LocalPlayer player) {
        if (!player.isUsingItem() || !(player.getUseItem().getItem() instanceof BowItem)) {
            return;
        }
        float held = player.getTicksUsingItem()
                + Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        if (held < Ranged.PERFECT_FROM - 8 || held > Ranged.PERFECT_TO) {
            return;
        }
        boolean ready = held >= Ranged.PERFECT_FROM;
        float far = ready ? 7 : 7 + (Ranged.PERFECT_FROM - held) * 1.6f;
        int color = ready ? UiKit.GOLD : UiKit.PAPER;
        g.pose().pushMatrix();
        g.pose().translate(g.guiWidth() / 2f, g.guiHeight() / 2f);
        for (int i = 0; i < 4; i++) {
            g.pose().pushMatrix();
            g.pose().rotate(i * Mth.HALF_PI + Mth.HALF_PI / 2);
            UiKit.polygon(g, new float[]{far - 1.5f, 0, far + 5, -3.5f, far + 3, 0, far + 5, 3.5f},
                    UiKit.solid(UiKit.INK));
            UiKit.polygon(g, new float[]{far, 0, far + 4, -2.2f, far + 2.6f, 0, far + 4, 2.2f}, UiKit.solid(color));
            g.pose().popMatrix();
        }
        g.pose().popMatrix();
    }

    static void combo(GuiGraphicsExtractor g, float px, boolean preview, float t) {
        int hits = preview ? 4 : comboHits;
        float in = preview ? 1 : UiKit.easeOutBack(Math.min(1, comboPop / 0.18f));
        float leaving = preview ? 0 : 1 - Math.min(1, comboTime / 0.25f);
        g.pose().pushMatrix();
        g.pose().translate(38 + leaving * 40, 22);
        g.pose().rotate(-7 * Mth.DEG_TO_RAD);
        // recorte atrás do número
        float[] paper = UiKit.ragged(-30, -18, 60, 42, 2.5f, 11, UiKit.boil(t));
        UiKit.polygon(g, UiKit.moved(paper, 2, 3), UiKit.solid(UiKit.INK));
        UiKit.polygon(g, paper, UiKit.solid(UiKit.PAPER));
        UiKit.polygon(g, UiKit.ragged(-28, -16, 56, 38, 1, 18, UiKit.boil(t)), UiKit.solid(UiKit.PLUM));
        g.pose().pushMatrix();
        float punch = 1 + (1 - in) * 0.8f;
        g.pose().scale(punch, punch);
        HudStyle.text(g, px, String.valueOf(hits), 0, -14, hits >= 6 ? UiKit.RED : UiKit.GOLD, 2.4f, 0.5f);
        g.pose().popMatrix();
        UiKit.ribbon(g, -24, 6, 48, 9, 0.16f);
        HudStyle.text(g, px, I18n.get("combat.ucdmrpg.hits"), 0, 6.5f, UiKit.PAPER, 0.9f, 0.5f);
        HudStyle.text(g, px, I18n.get("combat.ucdmrpg.damage", String.format("%.0f", preview ? 27f : comboDamage)),
                0, 17, UiKit.MUTED, 0.9f, 0.5f);
        // o tempo que resta para continuar o combo
        float left = preview ? 0.7f : comboTime / COMBO_LIFE;
        UiKit.polygon(g, UiKit.slanted(-24, 4, 48 * left, 1.4f, 1), UiKit.solid(UiKit.RUNE));
        g.pose().popMatrix();
    }

    static void stamp(GuiGraphicsExtractor g, float px, boolean preview, float t) {
        int kind = preview ? CombatPackets.PARRY : call;
        float age = preview ? 1 : CALL_LIFE - callTime;
        float in = UiKit.easeOutBack(Math.min(1, age / 0.16f));
        float out = preview ? 1 : Math.min(1, callTime / 0.2f);
        String text = I18n.get("combat.ucdmrpg.call." + kind);
        float width = (HudStyle.width(px, text, 1.67f) + 30) * in * out;
        if (width < 4) {
            return;
        }
        boolean bad = kind == CombatPackets.BROKEN || kind == CombatPackets.PARRIED;
        int color = bad ? UiKit.RED : switch (kind) {
            case CombatPackets.PERFECT_DODGE, CombatPackets.BURST, CombatPackets.HEADSHOT -> UiKit.RUNE;
            case CombatPackets.RHYTHM -> 0xFFE9A0;
            default -> UiKit.GOLD;
        };
        g.pose().pushMatrix();
        g.pose().translate(75, 12);
        g.pose().rotate((bad ? 3 : -4) * Mth.DEG_TO_RAD);
        float[] slab = UiKit.slanted(-width / 2, -9, width, 18, 6);
        UiKit.polygon(g, UiKit.moved(slab, 2, 3), UiKit.solid(UiKit.INK));
        UiKit.polygon(g, UiKit.slanted(-width / 2 - 1.5f, -10.5f, width + 3, 21, 6.5f), UiKit.solid(UiKit.PAPER));
        UiKit.gradient(g, slab, UiKit.solid(HudStyle.shade(color, -0.45f)), UiKit.solid(HudStyle.shade(color, -0.75f)));
        UiKit.polygon(g, UiKit.slanted(-width / 2, -9, 7, 18, 6), UiKit.solid(color));
        if (width > 30) {
            HudStyle.text(g, px, text, 3, -7, color, 1.67f, 0.5f);
        }
        // faíscas de recorte nos cantos, na entrada
        if (age < 0.3f) {
            float far = 4 + age * 40;
            for (int i = 0; i < 6; i++) {
                float angle = i * Mth.TWO_PI / 6 + 0.4f;
                float x = Mth.cos(angle) * (width / 2 + far);
                float y = Mth.sin(angle) * (9 + far * 0.6f);
                HudStyle.diamond(g, x, y, 2.5f * (1 - age / 0.3f), UiKit.solid(UiKit.PAPER), UiKit.solid(color));
            }
        }
        g.pose().popMatrix();
    }
}
