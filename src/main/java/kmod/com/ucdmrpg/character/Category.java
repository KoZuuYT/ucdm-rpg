package kmod.com.ucdmrpg.character;

import java.util.List;
import java.util.Locale;

/**
 * As escolhas da criação de personagem. As raças foram passadas pelo usuário; os bônus delas, as sub-espécies de
 * Beast e as classes, arquétipos e origens são PROVISÓRIOS (ajustar aqui e nos arquivos de idioma).
 * Ordem dos bônus: força, resistência, vitalidade, agilidade, energia, controle.
 */
public enum Category {
    // ícone "head:x" = rosto do jogador com os traços da raça (textures/gui/character/x_back e x_front)
    RACE(List.of(
            option("human", "head:human", 0xE8B48C, 1, 1, 1, 1, 1, 1),
            option("cyberhuman", "head:cyberhuman", 0x35D0C0, 1, 2, 0, 1, 0, 2),
            race("demihuman", "head:demihuman_cat", 0xFF9F6E, List.of(
                            option("dog", "head:demihuman_dog", 0xD99A5B, 0, 1, 0, 0, 0, 0),
                            option("cat", "head:demihuman_cat", 0xFF9F6E, 0, 0, 0, 1, 0, 0),
                            option("fox", "head:demihuman_fox", 0xFF7A2E, 0, 0, 0, 0, 0, 1)),
                    0, 0, 1, 3, 0, 2),
            race("beast", "head:beast_horned", 0xD9453B, List.of(
                            option("horned", "head:beast_horned", 0xD9453B, 1, 0, 0, 0, 0, 0),
                            option("winged", "head:beast_winged", 0xC9577A, 0, 0, 0, 1, 0, 0),
                            option("draconic", "head:beast_draconic", 0x8E3FBF, 0, 0, 0, 0, 1, 0)),
                    3, 1, 2, 0, 0, 0),
            option("ondina", "head:ondina", 0x3F8CFF, 0, 0, 1, 2, 2, 1),
            option("revenant", "head:revenant", 0x7FA36B, 1, 3, 2, -1, 1, 0),
            option("wardenborn", "head:wardenborn", 0x12A6A6, 3, 1, 0, 0, 3, -1))),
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

    /**
     * @param icon item vanilla ou "head:x" (rosto do jogador com os traços da raça)
     * @param variants sub-espécies (vazio quando a opção não tem)
     */
    public record Option(String id, String icon, int color, int[] bonus, List<Option> variants) {
        public int bonus(Attribute attribute) {
            return this.bonus[attribute.ordinal()];
        }

        public Option variant(String id) {
            for (Option variant : this.variants) {
                if (variant.id().equals(id)) {
                    return variant;
                }
            }
            return null;
        }
    }

    private final List<Option> options;

    Category(List<Option> options) {
        this.options = options;
    }

    private static Option option(String id, String icon, int color, int... bonus) {
        return new Option(id, icon, color, bonus, List.of());
    }

    private static Option race(String id, String icon, int color, List<Option> variants, int... bonus) {
        return new Option(id, icon, color, bonus, variants);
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
