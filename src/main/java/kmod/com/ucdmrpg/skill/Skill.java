package kmod.com.ucdmrpg.skill;

import kmod.com.ucdmrpg.character.CharacterSheet;

/** As técnicas: três da raça (liberadas na árvore), uma da classe e o disparo de energia que todos têm. */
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
    KI_BLAST(12, 24, 0xFFD66A),

    // segunda e terceira habilidade de cada raça
    WAR_CRY(30, 440, 0xFFC24A),
    LIMIT_BREAK(60, 1200, 0xFFE27A),
    RAIL_CANNON(45, 260, 0x54F0E0),
    ORBITAL_STRIKE(65, 800, 0x8FF8FF),
    CROSS_CLAWS(25, 180, 0xFF7A5C),
    WILD_HUNT(55, 700, 0xFFB454),
    BEAST_ROAR(30, 320, 0xFF6A4A),
    EARTH_SPLITTER(55, 640, 0xC8884E),
    BUBBLE_PRISON(35, 360, 0x7FD0FF),
    TSUNAMI(65, 800, 0x2F6CFF),
    GRAVE_GRASP(35, 360, 0x86B06A),
    SOUL_LEGION(60, 900, 0xB4F0A0),
    SONIC_BOOM(40, 280, 0x2FE0D0),
    SCULK_ERUPTION(65, 800, 0x14B8B0);

    /** teclas de habilidade: 0 a 2 da raça, depois classe e disparo. */
    public static final int SLOTS = 5;
    public static final int CLASS_SLOT = SkillTree.SKILLS;
    public static final int BLAST_SLOT = SkillTree.SKILLS + 1;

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

    /** as três habilidades da raça, na ordem da árvore (a Beast muda a primeira pela sub-espécie). */
    public static Skill[] race(CharacterSheet sheet) {
        return switch (sheet.race()) {
            case "cyberhuman" -> new Skill[]{OVERLOAD, RAIL_CANNON, ORBITAL_STRIKE};
            case "demihuman" -> new Skill[]{POUNCE, CROSS_CLAWS, WILD_HUNT};
            case "beast" -> new Skill[]{switch (sheet.variant()) {
                case "winged" -> WING_LEAP;
                case "draconic" -> DRAGON_BREATH;
                default -> HORN_CHARGE;
            }, BEAST_ROAR, EARTH_SPLITTER};
            case "ondina" -> new Skill[]{TIDE_JET, BUBBLE_PRISON, TSUNAMI};
            case "revenant" -> new Skill[]{DRAIN, GRAVE_GRASP, SOUL_LEGION};
            case "wardenborn" -> new Skill[]{ECHOLOCATION, SONIC_BOOM, SCULK_ERUPTION};
            default -> new Skill[]{SECOND_WIND, WAR_CRY, LIMIT_BREAK};
        };
    }

    public static Skill of(CharacterSheet sheet, int slot) {
        if (slot < SkillTree.SKILLS) {
            return race(sheet)[slot];
        }
        if (slot == CLASS_SLOT) {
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
