package kmod.com.ucdmrpg.client.hud;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import kmod.com.ucdmrpg.UcdmRpg;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.Mth;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** O HUD do jeito que o jogador deixou, e os presets salvos (config/ucdmrpg_hud.json). */
public final class HudConfig {
    /** onde e como uma peça está. */
    public static final class Place {
        public float anchorX;
        public float anchorY;
        public float x;
        public float y;
        public float scale = 1;
        public float rotation;
        public boolean visible = true;

        Place copy() {
            Place out = new Place();
            out.anchorX = this.anchorX;
            out.anchorY = this.anchorY;
            out.x = this.x;
            out.y = this.y;
            out.scale = this.scale;
            out.rotation = this.rotation;
            out.visible = this.visible;
            return out;
        }
    }

    /** um desenho completo do HUD: tamanho geral e o lugar de cada peça. */
    public static final class Layout {
        public float size = 1;
        public Map<String, Place> pieces = new LinkedHashMap<>();

        public Place of(Piece piece) {
            return this.pieces.computeIfAbsent(piece.id(), id -> factory(piece));
        }

        public void reset(Piece piece) {
            this.pieces.put(piece.id(), factory(piece));
        }

        Layout copy() {
            Layout out = new Layout();
            out.size = this.size;
            this.pieces.forEach((id, place) -> out.pieces.put(id, place.copy()));
            return out;
        }
    }

    private static final class Saved {
        Layout current = new Layout();
        Map<String, Layout> presets = new LinkedHashMap<>();
    }

    public static final float MIN_SCALE = 0.5f;
    public static final float MAX_SCALE = 2.5f;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Saved saved;

    private HudConfig() {
    }

    private static Place factory(Piece piece) {
        Place place = new Place();
        place.anchorX = piece.anchorX;
        place.anchorY = piece.anchorY;
        place.x = piece.offsetX;
        place.y = piece.offsetY;
        return place;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("ucdmrpg_hud.json");
    }

    private static Saved saved() {
        if (saved == null) {
            saved = new Saved();
            try {
                if (Files.exists(file())) {
                    Saved read = GSON.fromJson(Files.readString(file(), StandardCharsets.UTF_8), Saved.class);
                    if (read != null && read.current != null && read.presets != null) {
                        saved = read;
                    }
                }
            } catch (IOException | RuntimeException e) {
                UcdmRpg.LOGGER.warn("não deu para ler o HUD salvo; usando o padrão", e);
            }
        }
        return saved;
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(saved()), StandardCharsets.UTF_8);
        } catch (IOException e) {
            UcdmRpg.LOGGER.warn("não deu para salvar o HUD", e);
        }
    }

    public static Layout current() {
        return saved().current;
    }

    public static Map<String, Layout> presets() {
        return saved().presets;
    }

    public static void savePreset(String name) {
        saved().presets.put(name, current().copy());
        save();
    }

    public static void usePreset(String name) {
        Layout preset = saved().presets.get(name);
        if (preset != null) {
            saved().current = preset.copy();
            save();
        }
    }

    public static void deletePreset(String name) {
        saved().presets.remove(name);
        save();
    }

    public static void resetAll() {
        saved().current = new Layout();
        save();
    }

    public static float clampScale(float value) {
        return Mth.clamp(Math.round(value * 20) / 20f, MIN_SCALE, MAX_SCALE);
    }
}
