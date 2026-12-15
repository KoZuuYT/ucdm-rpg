package kmod.com.ucdmrpg.client.duel;

import kmod.com.ucdmrpg.client.hud.HudSounds;
import kmod.com.ucdmrpg.client.menu.MenuDraw;
import kmod.com.ucdmrpg.client.ui.Caps;
import kmod.com.ucdmrpg.client.ui.UiKit;
import kmod.com.ucdmrpg.combat.Duels;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/** O lado do jogador no duelo: o placar no alto, a contagem no meio e o convite que chega. */
public final class DuelClient {
    private static int phase;
    private static String opponent = "";
    private static int mine;
    private static int theirs;
    private static Duels.Rules rules = Duels.Rules.FREE;
    private static int winner = -1;
    private static long phaseStart;
    private static int countdown;

    private static String inviteFrom;
    private static Duels.Rules inviteRules = Duels.Rules.FREE;
    private static long inviteUntil;
    private static long inviteStart;

    private DuelClient() {
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(Duels.State.TYPE, (payload, context) -> state(payload));
        ClientPlayNetworking.registerGlobalReceiver(Duels.Invite.TYPE,
                (payload, context) -> invited(payload.from(), payload.rules()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
    }

    public static void invited(String from, Duels.Rules rules) {
        inviteFrom = from;
        inviteRules = rules;
        inviteStart = Util.getMillis();
        inviteUntil = inviteStart + 60_000;
        MenuDraw.sound(SoundEvents.NOTE_BLOCK_BELL.value(), 1.2f, 0.9f);
        MenuDraw.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.8f, 1f);
    }

    public static void clear() {
        phase = 0;
        inviteFrom = null;
        Duels.clientEqual = false;
    }

    public static void state(Duels.State state) {
        int before = phase;
        phase = state.phase();
        opponent = state.opponent();
        mine = state.mine();
        theirs = state.theirs();
        rules = state.rules();
        winner = state.winner();
        countdown = state.count();
        Duels.clientEqual = phase >= Duels.COUNT && phase <= Duels.ROUND_END && rules.attributes() == 1;
        if (phase != before || phase == Duels.COUNT) {
            phaseStart = phase != before ? Util.getMillis() : phaseStart;
            switch (phase) {
                case Duels.FIGHT -> {
                    MenuDraw.sound(SoundEvents.RAVAGER_ROAR, 1.4f, 0.8f);
                    MenuDraw.sound(SoundEvents.ANVIL_LAND, 1.5f, 0.5f);
                }
                case Duels.ROUND_END -> MenuDraw.sound(winner == 1 ? SoundEvents.PLAYER_LEVELUP
                        : SoundEvents.NOTE_BLOCK_BASS.value(), winner == 1 ? 1.4f : 0.6f, 0.8f);
                case Duels.OVER -> MenuDraw.sound(winner == 1 ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE
                        : SoundEvents.NOTE_BLOCK_BASS.value(), winner == 1 ? 1f : 0.5f, 1f);
                default -> {
                }
            }
        }
    }

    public static boolean active() {
        return phase != Duels.NONE;
    }

    public static boolean pending() {
        return inviteFrom != null && Util.getMillis() < inviteUntil;
    }

    public static String inviteFrom() {
        return inviteFrom;
    }

    public static Duels.Rules inviteRules() {
        return inviteRules;
    }

    public static void answer(boolean accept) {
        ClientPlayNetworking.send(new Duels.Answer(accept));
        inviteFrom = null;
    }

    public static void quit() {
        ClientPlayNetworking.send(new Duels.Answer(false));
    }

    // ------------------------------------------------------------------ desenho

    private static void pips(GuiGraphicsExtractor g, float x, int score, int needed, boolean mirror, int color) {
        for (int i = 0; i < needed; i++) {
            float px = x + (mirror ? -i * 7 : i * 7);
            boolean on = i < score;
            UiKit.gradient(g, new float[]{px, 0, px + 3, 3, px, 6, px - 3, 3}, UiKit.solid(UiKit.INK),
                    UiKit.solid(UiKit.INK));
            UiKit.gradient(g, new float[]{px, 1, px + 2, 3, px, 5, px - 2, 3},
                    UiKit.solid(on ? color : 0x3A2E48), UiKit.solid(on ? UiKit.mix(color, UiKit.INK, 0.4f) : 0x241A30));
        }
    }

    /** o placar: nomes dos dois lados, losangos de rodada ganha e um "VS" no meio. */
    public static void banner(GuiGraphicsExtractor g, float px, boolean preview, float t) {
        String me = preview ? "VOCÊ" : Minecraft.getInstance().getUser().getName();
        String them = preview ? "RIVAL" : opponent;
        int score = preview ? 1 : mine;
        int other = preview ? 0 : theirs;
        int needed = preview ? 2 : rules.needed();
        float in = preview ? 1 : UiKit.easeOutBack((Util.getMillis() - phaseStart) / 350f + 0.5f);
        g.pose().pushMatrix();
        g.pose().translate(0, (1 - Mth.clamp(in, 0, 1)) * -20);
        kmod.com.ucdmrpg.client.hud.HudStyle.plate(g, 2, 3, 70, 15, 5, UiKit.GOLD);
        kmod.com.ucdmrpg.client.hud.HudStyle.plate(g, 98, 3, 70, 15, 5, UiKit.RED);
        kmod.com.ucdmrpg.client.hud.HudStyle.text(g, px, me, 36, 7, UiKit.PAPER, 1, 0.5f);
        kmod.com.ucdmrpg.client.hud.HudStyle.text(g, px, them, 133, 7, UiKit.PAPER, 1, 0.5f);
        pips(g, 8, score, needed, false, UiKit.GOLD);
        pips(g, 162, other, needed, true, UiKit.RED);
        // losango central
        float pulse = 1 + 0.06f * Mth.sin(t * 5);
        float r = 11 * pulse;
        UiKit.polygon(g, new float[]{85, 10.5f - r, 85 + r, 10.5f, 85, 10.5f + r, 85 - r, 10.5f}, UiKit.solid(UiKit.INK));
        UiKit.polygon(g, new float[]{85, 10.5f - r + 1.5f, 85 + r - 1.5f, 10.5f, 85, 10.5f + r - 1.5f,
                85 - r + 1.5f, 10.5f}, UiKit.solid(UiKit.RED));
        kmod.com.ucdmrpg.client.hud.HudStyle.text(g, px, "VS", 85, 6.5f, UiKit.PAPER, 1.2f, 0.5f);
        g.pose().popMatrix();
    }

    /** o número grande da contagem e o resultado de cada rodada, no meio da tela. */
    public static void center(GuiGraphicsExtractor g, float t) {
        if (phase == Duels.NONE) {
            return;
        }
        float age = (Util.getMillis() - phaseStart) / 1000f;
        String text;
        int color = UiKit.GOLD;
        float pop;
        switch (phase) {
            case Duels.COUNT -> {
                int number = Mth.clamp((countdown + 19) / 20, 1, 3);
                text = String.valueOf(number);
                pop = 1 - ((countdown - 1) % 20) / 20f;
                color = number == 1 ? UiKit.RED : UiKit.PAPER;
            }
            case Duels.FIGHT -> {
                if (age > 1.2f) {
                    return;
                }
                text = I18n.get("duel.ucdmrpg.fight");
                pop = Math.min(1, age / 0.25f);
                color = UiKit.RED;
            }
            case Duels.ROUND_END -> {
                text = I18n.get(winner == 1 ? "duel.ucdmrpg.round_won" : "duel.ucdmrpg.round_lost");
                pop = Math.min(1, age / 0.3f);
                color = winner == 1 ? UiKit.GOLD : UiKit.RED;
            }
            default -> {
                text = I18n.get(winner == 1 ? "duel.ucdmrpg.won" : winner == 0 ? "duel.ucdmrpg.lost"
                        : "duel.ucdmrpg.draw");
                pop = Math.min(1, age / 0.4f);
                color = winner == 1 ? UiKit.GOLD : UiKit.MUTED;
            }
        }
        float scale = Math.max(2, Minecraft.getInstance().getWindow().getHeight() / 270f)
                / Minecraft.getInstance().getWindow().getGuiScale();
        float k = UiKit.easeOutBack(pop) * (phase == Duels.COUNT ? 1.6f - 0.6f * pop : 1);
        g.pose().pushMatrix();
        g.pose().translate(g.guiWidth() / 2f, g.guiHeight() * 0.33f);
        g.pose().scale(scale, scale);
        float size = phase == Duels.COUNT ? 9 : 3;
        float width = kmod.com.ucdmrpg.client.hud.HudStyle.width(1, text, size) + 40;
        g.pose().rotate(-3 * Mth.DEG_TO_RAD);
        g.pose().scale(Math.max(0.01f, k), Math.max(0.01f, k));
        float[] slab = UiKit.slanted(-width / 2, -size * 2.2f, width, size * 4.4f, 10);
        UiKit.polygon(g, UiKit.moved(slab, 3, 4), UiKit.solid(UiKit.INK));
        UiKit.polygon(g, UiKit.slanted(-width / 2 - 2, -size * 2.2f - 2, width + 4, size * 4.4f + 4, 11), UiKit.solid(UiKit.PAPER));
        UiKit.polygon(g, slab, UiKit.solid(UiKit.mix(color, UiKit.INK, 0.8f)));
        UiKit.polygon(g, UiKit.slanted(-width / 2, -size * 2.2f, 9, size * 4.4f, 10), UiKit.solid(color));
        kmod.com.ucdmrpg.client.hud.HudStyle.text(g, 1, text, 4, -size * 1.4f, color, size, 0.5f);
        g.pose().popMatrix();
    }

    /** o convite recebido: uma faixa no alto, pulsando, até ser respondido. */
    public static void invite(GuiGraphicsExtractor g, float t) {
        if (!pending()) {
            return;
        }
        float age = (Util.getMillis() - inviteStart) / 1000f;
        float in = UiKit.easeOutBack(age / 0.3f);
        float scale = Math.max(2, Minecraft.getInstance().getWindow().getHeight() / 270f)
                / Minecraft.getInstance().getWindow().getGuiScale();
        String text = I18n.get("duel.ucdmrpg.invited", inviteFrom);
        String key = I18n.get("duel.ucdmrpg.invite_key", kmod.com.ucdmrpg.client.Keys.DUEL.getTranslatedKeyMessage().getString());
        g.pose().pushMatrix();
        g.pose().translate(g.guiWidth() - 6 * scale, 6 * scale);
        g.pose().scale(scale, scale);
        g.pose().translate(0, -30 * (1 - Mth.clamp(in, 0, 1)));
        float width = Math.max(kmod.com.ucdmrpg.client.hud.HudStyle.width(1, text, 1.2f),
                kmod.com.ucdmrpg.client.hud.HudStyle.width(1, key, 1)) + 22;
        kmod.com.ucdmrpg.client.hud.HudStyle.plate(g, -width, 0, width, 24, 6,
                UiKit.mix(UiKit.GOLD, UiKit.RED, 0.5f + 0.5f * Mth.sin(t * 6)));
        kmod.com.ucdmrpg.client.hud.HudStyle.text(g, 1, text, -width / 2, 4, UiKit.PAPER, 1.2f, 0.5f);
        kmod.com.ucdmrpg.client.hud.HudStyle.text(g, 1, key, -width / 2, 14, UiKit.GOLD, 1, 0.5f);
        g.pose().popMatrix();
    }
}
