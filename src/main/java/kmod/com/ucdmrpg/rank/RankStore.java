package kmod.com.ucdmrpg.rank;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import kmod.com.ucdmrpg.UcdmRpg;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/**
 * O ranque de cada jogador, guardado na pasta do mundo ({@code ucdmrpg/ranks.json}). É um arquivo simples para a
 * tela de mundos conseguir ler sem abrir o mundo.
 */
public final class RankStore {
    private RankStore() {
    }

    private static Path file(Path worldDir) {
        return worldDir.resolve("ucdmrpg").resolve("ranks.json");
    }

    private static JsonObject load(Path worldDir) {
        Path file = file(worldDir);
        if (Files.isRegularFile(file)) {
            try {
                return JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (IOException | RuntimeException e) {
                UcdmRpg.LOGGER.warn("Arquivo de ranques ilegível: {}", file, e);
            }
        }
        return new JsonObject();
    }

    /** Sem registro, o ranque é o primeiro (carvão). */
    public static Rank read(Path worldDir, UUID player) {
        JsonObject data = load(worldDir);
        String key = player.toString();
        return data.has(key) ? Rank.byId(data.get(key).getAsString()) : Rank.COAL;
    }

    public static boolean write(Path worldDir, UUID player, Rank rank) {
        JsonObject data = load(worldDir);
        data.addProperty(player.toString(), rank.id());
        Path file = file(worldDir);
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, data.toString(), StandardCharsets.UTF_8);
            return true;
        } catch (IOException e) {
            UcdmRpg.LOGGER.error("Não foi possível salvar o ranque em {}", file, e);
            return false;
        }
    }
}
