package kmod.com.ucdmrpg.character;

import java.util.List;
import java.util.Locale;

/**
 * As escolhas da criação de personagem. CONTEÚDO PROVISÓRIO: trocar pelas raças/classes do universo UCDM aqui
 * (ids, ícones e bônus) e nos arquivos de idioma (nomes e descrições).
 * Ordem dos bônus: força, resistência, vitalidade, agilidade, energia, controle.
 */
public enum Category {
    RACE(List.of(
            option("human", "player", 0xE8B48C, 1, 1, 1, 1, 1, 1),
            option("sprout", "race_broto", 0x3FBF5A, 0, 0, 2, 0, 3, 1),
            option("clay", "race_barro", 0xB97D4B, 2, 3, 2, -1, 0, 0),
            option("beast", "race_fera", 0xD9453B, 3, 0, 1, 3, 0, -1))),
    CLASS(List.of(
            option("fighter", "iron_sword", 0xEE2D2A, 3, 1, 1, 1, 0, 0),
            option("marksman", "bow", 0xFFB03A, 0, 0, 0, 3, 1, 2),
            option("mystic", "amethyst_shard", 0xC184FF, -1, 0, 0, 0, 4, 3),
            option("guardian", "iron_chestplate", 0x7FB2FF, 1, 3, 3, -1, 0, 0),
            option("tinker", "redstone", 0x35D0C0, 0, 1, 0, 1, 1, 3))),
    ARCHETYPE(List.of(
            option("hero", "golden_apple", 0xFFD66A, 1, 1, 2, 0, 1, 1),
            option("rival", "blaze_powder", 0xFF7A2E, 2, 0, 0, 2, 2, 0),
            option("wanderer", "compass_00", 0x8FD46A, 0, 1, 1, 3, 0, 1),
            option("sage", "book", 0xA9C7FF, 0, 0, 1, 0, 2, 3),
            option("trickster", "ender_pearl", 0x2FD6A0, 0, 0, 0, 2, 2, 2))),
    ORIGIN(List.of(
            option("village", "bread", 0xE0A85A, 0, 1, 2, 0, 0, 0),
            option("caves", "raw_iron", 0xC9B8A8, 2, 1, 0, 0, 0, 0),
            option("lab", "glass_bottle", 0x9FE8FF, 0, 0, 0, 0, 2, 1),
            option("frontier", "ender_eye", 0x9A6BFF, 0, 0, 0, 2, 1, 0)));

    /** @param icon item vanilla, "player" (rosto da skin) ou retrato em textures/gui/character */
    public record Option(String id, String icon, int color, int[] bonus) {
        public int bonus(Attribute attribute) {
            return this.bonus[attribute.ordinal()];
        }
    }

    private final List<Option> options;

    Category(List<Option> options) {
        this.options = options;
    }

    private static Option option(String id, String icon, int color, int... bonus) {
        return new Option(id, icon, color, bonus);
    }

    public List<Option> options() {
        return this.options;
    }

    public Option byId(String id) {
        for (Option option : this.options) {
            if (option.id().equals(id)) {
                return option;
            }
        }
        return null;
    }

    public String translationKey() {
        return "character.ucdmrpg." + name().toLowerCase(Locale.ROOT);
    }

    public String nameKey(Option option) {
        return translationKey() + "." + option.id();
    }

    public String descriptionKey(Option option) {
        return nameKey(option) + ".desc";
    }
}
