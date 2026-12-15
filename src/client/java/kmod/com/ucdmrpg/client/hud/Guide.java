package kmod.com.ucdmrpg.client.hud;

import com.google.gson.Gson;
import kmod.com.ucdmrpg.UcdmRpg;
import kmod.com.ucdmrpg.client.Keys;
import kmod.com.ucdmrpg.client.ui.UiKit;
import kmod.com.ucdmrpg.combat.CombatPackets;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.sounds.SoundEvents;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * O guia dos primeiros minutos: seis dicas, uma de cada vez, que somem sozinhas quando você faz o que elas pedem.
 * Aparece só na primeira vez (config/ucdmrpg_guide.json) e termina sozinho depois de uns 4 minutos de jogo.
 */
public final class Guide {
    public static final int STEPS = 6;
    private static final float LIMIT = 240;
    private static final Gson GSON = new Gson();

    private static final class Saved {
        boolean done;
    }

    private static boolean loaded;
    private static boolean finished;
    private static int mask;
    private static float playTime;
    private static float flash;
    private static float slide = 1;
    private static float farewell;
    private static int shownStep = -1;

    private Guide() {
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("ucdmrpg_guide.json");
    }

    private static void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        try {
            if (Files.exists(file())) {
                Saved saved = GSON.fromJson(Files.readString(file(), StandardCharsets.UTF_8), Saved.class);
                finished = saved != null && saved.done;
            }
        } catch (IOException | RuntimeException e) {
            UcdmRpg.LOGGER.warn("não deu para ler o guia salvo", e);
        }
    }

    private static void finish() {
        finished = true;
        farewell = 3;
        try {
            Saved saved = new Saved();
            saved.done = true;
            Files.writeString(file(), GSON.toJson(saved), StandardCharsets.UTF_8);
        } catch (IOException e) {
            UcdmRpg.LOGGER.warn("não deu para salvar o guia", e);
        }
    }

    /** o passo atual (o primeiro que ainda não foi feito). */
    private static int step() {
        for (int i = 0; i < STEPS; i++) {
            if ((mask & 1 << i) == 0) {
                return i;
            }
        }
        return STEPS;
    }

    private static void done(int step) {
        load();
        if (finished && farewell <= 0 || (mask & 1 << step) != 0) {
            return;
        }
        boolean current = step == step();
        mask |= 1 << step;
        if (current) {
            flash = 1;
            slide = 0;
            HudSounds.gained(step + 3);
            kmod.com.ucdmrpg.client.menu.MenuDraw.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f + step * 0.1f, 0.5f);
        }
        if (step() >= STEPS && !finished) {
            finish();
        }
    }

    // ------------------------------------------------------------------ o que o jogador faz

    /** o jogador mandou uma ação de combate ao servidor. */
    public static void sent(int kind) {
        switch (kind) {
            case CombatPackets.LIGHT -> done(0);
            case CombatPackets.HEAVY -> done(1);
            case CombatPackets.BLOCK_ON -> done(2);
            case CombatPackets.DODGE -> done(3);
            case CombatPackets.SKILL -> done(4);
            default -> {
            }
        }
    }

    public static void lock() {
        done(5);
    }

    // ------------------------------------------------------------------ desenho

    public static boolean shown() {
        load();
        return !finished || farewell > 0;
    }

    public static void update(float delta) {
        load();
        if (!finished) {
            playTime += delta;
            if (playTime > LIMIT) {
                finish();
            }
        } else {
            farewell = Math.max(0, farewell - delta);
        }
        flash = Math.max(0, flash - delta * 2.2f);
        slide = Math.min(1, slide + delta * 3.5f);
        if (step() != shownStep) {
            shownStep = step();
        }
    }

    private static String key(KeyMapping mapping) {
        return mapping.getTranslatedKeyMessage().getString();
    }

    private static String keyFor(int step) {
        var options = Minecraft.getInstance().options;
        return switch (step) {
            case 0, 1 -> key(options.keyAttack);
            case 2 -> key(options.keyUse);
            case 3 -> key(Keys.DODGE);
            case 4 -> key(Keys.SKILL_BAR);
            default -> key(Keys.LOCK);
        };
    }

    private static List<String> wrap(float px, String text, float k, float width) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String next = line.isEmpty() ? word : line + " " + word;
            if (HudStyle.width(px, next, k) > width && !line.isEmpty()) {
                lines.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(next);
            }
        }
        if (!line.isEmpty()) {
            lines.add(line.toString());
        }
        return lines;
    }

    public static void draw(GuiGraphicsExtractor g, float px, boolean preview, float t) {
        int step = preview ? 2 : Math.min(step(), STEPS - 1);
        boolean bye = !preview && finished;
        float in = preview ? 1 : UiKit.easeOutBack(slide);
        float out = bye ? Math.min(1, farewell / 0.4f) : 1;
        g.pose().pushMatrix();
        g.pose().translate((1 - in * out) * -170, 0);
        // placa inclinada com a faixa do título e as bolinhas de progresso
        HudStyle.plate(g, 2, 8, 142, 47, 4, flash > 0 ? UiKit.GOLD : UiKit.mix(UiKit.RUNE, UiKit.RED, 0.4f));
        UiKit.ribbon(g, 0, 0, 76, 10, 0.18f);
        HudStyle.text(g, px, I18n.get("guide.ucdmrpg.title"), 6, 1.4f, UiKit.PAPER, 0.84f, 0);
        for (int i = 0; i < STEPS; i++) {
            boolean did = preview ? i < 2 : (mask & 1 << i) != 0;
            float x = 84 + i * 8;
            UiKit.polygon(g, UiKit.slanted(x, 2.5f, 5.6f, 5, 1.4f), UiKit.solid(UiKit.INK));
            UiKit.polygon(g, UiKit.slanted(x + 0.7f, 3.2f, 4.2f, 3.6f, 1.1f),
                    UiKit.solid(did ? UiKit.GOLD : i == step ? UiKit.PAPER : 0x4A3E5C));
        }
        if (bye) {
            HudStyle.text(g, px, I18n.get("guide.ucdmrpg.done"), 10, 21, UiKit.GOLD, 1.2f, 0);
        } else {
            String chip = keyFor(step);
            float chipWidth = Math.max(14, HudStyle.width(px, chip, 1) + 8);
            HudStyle.plate(g, 138 - chipWidth, 12.5f, chipWidth, 10, 2, UiKit.GOLD);
            HudStyle.text(g, px, chip, 138 - chipWidth / 2, 13.8f, UiKit.GOLD, 1, 0.5f);
            HudStyle.text(g, px, I18n.get("guide.ucdmrpg.step." + step + ".title"), 9, 13, UiKit.GOLD, 1.2f, 0);
            int y = 25;
            for (String line : wrap(px, I18n.get("guide.ucdmrpg.step." + step + ".text", chip), 0.84f, 126)) {
                HudStyle.text(g, px, line, 9, y, UiKit.PAPER, 0.84f, 0);
                y += 8;
            }
        }
        if (flash > 0.05f) {
            UiKit.polygon(g, UiKit.slanted(2, 8, 142, 47, 4), (int) (flash * 120) << 24 | 0xFFE9A0);
        }
        g.pose().popMatrix();
    }
}
