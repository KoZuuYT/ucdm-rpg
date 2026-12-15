package kmod.com.ucdmrpg.client.menu;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import kmod.com.ucdmrpg.UcdmRpg;
import kmod.com.ucdmrpg.rank.Rank;
import kmod.com.ucdmrpg.rank.RankStore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.LevelSummary;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.stream.Stream;

/** Um mundo salvo, com o que a tela de mundos mostra. */
final class WorldEntry {
    final LevelSummary summary;
    /** tempo de jogo em segundos, ou -1 se o mundo nunca foi jogado. */
    final long playSeconds;
    final Rank rank;
    /** o herói gravado pelo mundo (ou null). */
    final JsonObject hero;
    /** foto do mundo (icon.png), se existir. */
    Identifier icon;
    int iconWidth;
    int iconHeight;
    private NativeImage pending;

    private WorldEntry(LevelSummary summary, long playSeconds, Rank rank, JsonObject hero) {
        this.summary = summary;
        this.playSeconds = playSeconds;
        this.rank = rank;
        this.hero = hero;
    }

    /** Lê os mundos em segundo plano e entrega a lista (do mais recente ao mais antigo) na thread do jogo. */
    static void load(Consumer<List<WorldEntry>> done) {
        Minecraft minecraft = Minecraft.getInstance();
        UUID player = minecraft.getUser().getProfileId();
        CompletableFuture<List<LevelSummary>> summaries;
        try {
            var source = minecraft.getLevelSource();
            summaries = source.loadLevelSummaries(source.findLevelCandidates());
        } catch (Exception e) {
            UcdmRpg.LOGGER.error("Não foi possível listar os mundos", e);
            done.accept(List.of());
            return;
        }
        Path saves = minecraft.getLevelSource().getBaseDir();
        summaries.thenApplyAsync(list -> {
            List<WorldEntry> entries = new ArrayList<>();
            for (LevelSummary summary : list) {
                Path dir = saves.resolve(summary.getLevelId());
                WorldEntry entry = new WorldEntry(summary, playTime(dir, player), RankStore.read(dir, player),
                        kmod.com.ucdmrpg.rank.HeroStore.read(dir, player));
                entry.readIcon();
                entries.add(entry);
            }
            entries.sort(Comparator.comparingLong((WorldEntry e) -> e.summary.getLastPlayed()).reversed());
            return entries;
        }).whenComplete((entries, error) -> minecraft.execute(() -> {
            if (error != null) {
                UcdmRpg.LOGGER.error("Não foi possível ler os mundos", error);
            }
            done.accept(entries == null ? List.of() : entries);
        }));
    }

    /** O jogo guarda o tempo em ticks nas estatísticas do jogador. */
    private static long playTime(Path world, UUID player) {
        Path stats = world.resolve("players").resolve("stats");
        if (!Files.isDirectory(stats)) {
            stats = world.resolve("stats");
        }
        Path file = stats.resolve(player + ".json");
        if (!Files.isRegularFile(file)) {
            // conta diferente (offline, outro launcher): usa o primeiro registro do mundo
            try (Stream<Path> files = Files.list(stats)) {
                file = files.filter(p -> p.toString().endsWith(".json")).findFirst().orElse(null);
            } catch (IOException e) {
                return -1;
            }
        }
        if (file == null) {
            return -1;
        }
        try {
            JsonObject root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject custom = root.getAsJsonObject("stats").getAsJsonObject("minecraft:custom");
            return custom.get("minecraft:play_time").getAsLong() / 20;
        } catch (IOException | RuntimeException e) {
            return -1;
        }
    }

    private void readIcon() {
        Path file = this.summary.getIcon();
        if (file != null && Files.isRegularFile(file)) {
            try (InputStream in = Files.newInputStream(file)) {
                this.pending = NativeImage.read(in);
            } catch (IOException e) {
                UcdmRpg.LOGGER.warn("Foto do mundo ilegível: {}", file, e);
            }
        }
    }

    /** envia a foto para a placa de vídeo (só na thread do jogo). */
    void upload(int index) {
        if (this.pending == null) {
            return;
        }
        this.icon = UcdmRpg.id("world_icon/" + index);
        this.iconWidth = this.pending.getWidth();
        this.iconHeight = this.pending.getHeight();
        NativeImage image = this.pending;
        this.pending = null;
        Minecraft.getInstance().getTextureManager().register(this.icon, new DynamicTexture(() -> "ucdm world icon", image));
    }

    void release() {
        if (this.icon != null) {
            Minecraft.getInstance().getTextureManager().release(this.icon);
            this.icon = null;
        }
        if (this.pending != null) {
            this.pending.close();
            this.pending = null;
        }
    }
}
