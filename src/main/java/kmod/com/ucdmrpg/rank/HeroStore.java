package kmod.com.ucdmrpg.rank;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import kmod.com.ucdmrpg.UcdmRpg;
import kmod.com.ucdmrpg.character.Attribute;
import kmod.com.ucdmrpg.character.CharacterSheet;
import kmod.com.ucdmrpg.character.Characters;
import kmod.com.ucdmrpg.progress.Progression;
import kmod.com.ucdmrpg.progress.Stats;
import kmod.com.ucdmrpg.skill.Skill;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/**
 * O herói de cada jogador (raça, equipamento, status e habilidades), guardado na pasta do mundo
 * ({@code ucdmrpg/heroes.json}) para a tela de mundos mostrar sem abrir o mundo. Grava quando o jogador sai.
 */
public final class HeroStore {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
            EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
    private static final String[] NAMES = {"head", "chest", "legs", "feet", "main", "off"};

    private HeroStore() {
    }

    private static Path file(Path worldDir) {
        return worldDir.resolve("ucdmrpg").resolve("heroes.json");
    }

    private static JsonObject load(Path worldDir) {
        Path file = file(worldDir);
        if (Files.isRegularFile(file)) {
            try {
                return JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (IOException | RuntimeException e) {
                UcdmRpg.LOGGER.warn("Arquivo de heróis ilegível: {}", file, e);
            }
        }
        return new JsonObject();
    }

    /** o herói deste jogador, ou null se ainda não foi gravado. */
    public static JsonObject read(Path worldDir, UUID player) {
        JsonObject data = load(worldDir);
        String key = player.toString();
        if (data.has(key)) {
            return data.getAsJsonObject(key);
        }
        // conta diferente (offline, outro launcher): o último herói gravado
        return data.entrySet().stream().reduce((a, b) -> b).map(e -> e.getValue().getAsJsonObject()).orElse(null);
    }

    public static JsonObject snapshot(ServerPlayer player) {
        JsonObject hero = new JsonObject();
        hero.addProperty("name", player.getGameProfile().name());
        CharacterSheet sheet = player.getAttached(Characters.SHEET);
        if (sheet == null) {
            return hero;
        }
        hero.addProperty("race", sheet.race());
        hero.addProperty("class", sheet.clazz());
        hero.addProperty("archetype", sheet.archetype());
        hero.addProperty("origin", sheet.origin());
        hero.addProperty("variant", sheet.variant());
        Stats stats = Progression.stats(player);
        hero.addProperty("level", stats.level());
        hero.addProperty("power", stats.power());
        hero.addProperty("release", stats.progress().release());
        JsonObject attributes = new JsonObject();
        for (Attribute attribute : Attribute.values()) {
            attributes.addProperty(attribute.key(), stats.total(attribute));
        }
        hero.add("attributes", attributes);
        JsonArray skills = new JsonArray();
        for (int slot = 0; slot < 6; slot++) {
            Skill skill = Skill.of(player, sheet, slot);
            skills.add(skill == null ? "" : skill.key());
        }
        hero.add("skills", skills);
        JsonObject gear = new JsonObject();
        for (int i = 0; i < SLOTS.length; i++) {
            ItemStack stack = player.getItemBySlot(SLOTS[i]);
            if (stack.isEmpty()) {
                continue;
            }
            JsonObject item = new JsonObject();
            item.addProperty("id", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            item.addProperty("glint", stack.hasFoil());
            var dyed = stack.get(DataComponents.DYED_COLOR);
            if (dyed != null) {
                item.addProperty("color", dyed.rgb());
            }
            gear.add(NAMES[i], item);
        }
        hero.add("gear", gear);
        return hero;
    }

    public static void write(ServerPlayer player) {
        Path root = player.level().getServer().getWorldPath(LevelResource.ROOT);
        JsonObject data = load(root);
        data.add(player.getUUID().toString(), snapshot(player));
        Path file = file(root);
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, data.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            UcdmRpg.LOGGER.warn("Não foi possível salvar o herói em {}", file, e);
        }
    }

    public static void register() {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            if (Characters.has(handler.getPlayer())) {
                write(handler.getPlayer());
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (Characters.has(player)) {
                    write(player);
                }
            }
        });
    }
}
