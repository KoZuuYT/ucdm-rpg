package kmod.com.ucdmrpg.skill;

import kmod.com.ucdmrpg.character.CharacterSheet;

/** As técnicas: uma da raça, uma da classe e o disparo de energia que todos têm. */
public enum Skill {
    SECOND_WIND(25, 600, 0x7FE08A),
    OVERLOAD(35, 360, 0x35D0C0),
    POUNCE(15, 100, 0xFF9F6E),
    HORN_CHARGE(25, 160, 0xE8D8B8),
    WING_LEAP(20, 120, 0xC9577A),
    DRAGON_BREATH(40, 240, 0xB05CFF),
    TIDE_JET(30, 160, 0x3F8CFF),
    DRAIN(35, 300, 0x9CD070),
    ECHOLOCATION(20, 240, 0x2FE0D0),
    FLURRY(25, 160, 0xEE4A3A),
    TRIPLE_SHOT(30, 140, 0xFFB03A),
    ARCANE_NOVA(45, 260, 0xC184FF),
    BARRIER(35, 400, 0x7FB2FF),
    REDSTONE_BOMB(30, 180, 0xFF4030),
    KI_BLAST(12, 24, 0xFFD66A);

    /** teclas de habilidade: 0 raça, 1 classe, 2 disparo. */
    public static final int SLOTS = 3;

    public final float energy;
    public final int cooldown;
    public final int color;

    Skill(float energy, int cooldown, int color) {
        this.energy = energy;
        this.cooldown = cooldown;
        this.color = color;
    }

    public String key() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    public static Skill of(CharacterSheet sheet, int slot) {
        if (slot == 0) {
            return switch (sheet.race()) {
                case "cyberhuman" -> OVERLOAD;
                case "demihuman" -> POUNCE;
                case "beast" -> switch (sheet.variant()) {
                    case "winged" -> WING_LEAP;
                    case "draconic" -> DRAGON_BREATH;
                    default -> HORN_CHARGE;
                };
                case "ondina" -> TIDE_JET;
                case "revenant" -> DRAIN;
                case "wardenborn" -> ECHOLOCATION;
                default -> SECOND_WIND;
            };
        }
        if (slot == 1) {
            return switch (sheet.clazz()) {
                case "marksman" -> TRIPLE_SHOT;
                case "mystic" -> ARCANE_NOVA;
                case "guardian" -> BARRIER;
                case "tinker" -> REDSTONE_BOMB;
                default -> FLURRY;
            };
        }
        return KI_BLAST;
    }
}
