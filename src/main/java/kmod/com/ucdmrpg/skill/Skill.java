package kmod.com.ucdmrpg.skill;

import kmod.com.ucdmrpg.character.CharacterSheet;

/** As técnicas de raça (liberadas na árvore). Usadas com a tecla de habilidades e um número de 1 a 6. */
public enum Skill {
    SECOND_WIND(25, 600, 0x7FE08A, 8),
    OVERLOAD(35, 360, 0x35D0C0, 4),
    POUNCE(15, 100, 0xFF9F6E, 6),
    HORN_CHARGE(25, 160, 0xE8D8B8, 6),
    WING_LEAP(20, 120, 0xC9577A, 8),
    DRAGON_BREATH(40, 240, 0xB05CFF, 10),
    TIDE_JET(30, 160, 0x3F8CFF, 6),
    DRAIN(35, 300, 0x9CD070, 8),
    ECHOLOCATION(20, 240, 0x2FE0D0, 8),
    // segunda e terceira habilidade de cada raça
    WAR_CRY(30, 440, 0xFFC24A, 8),
    LIMIT_BREAK(60, 1200, 0xFFE27A, 20),
    RAIL_CANNON(45, 260, 0x54F0E0, 10),
    ORBITAL_STRIKE(65, 800, 0x8FF8FF, 20),
    CROSS_CLAWS(25, 180, 0xFF7A5C, 4),
    WILD_HUNT(55, 700, 0xFFB454, 20),
    BEAST_ROAR(30, 320, 0xFF6A4A, 4),
    EARTH_SPLITTER(55, 640, 0xC8884E, 20),
    BUBBLE_PRISON(35, 360, 0x7FD0FF, 8),
    TSUNAMI(65, 800, 0x2F6CFF, 20),
    GRAVE_GRASP(35, 360, 0x86B06A, 8),
    SOUL_LEGION(60, 900, 0xB4F0A0, 20),
    SONIC_BOOM(40, 280, 0x2FE0D0, 10),
    SCULK_ERUPTION(65, 800, 0x14B8B0, 20),
    // classes (teclas 4 e 5)
    BREAKER(30, 260, 0xFF5A3C, 8),
    FURY(35, 500, 0xE02A3A, 6),
    VOLLEY(30, 240, 0xFFB03A, 8),
    SNIPE(40, 420, 0xFFE08A, 14),
    ARCANE_BURST(35, 320, 0xC184FF, 10),
    RUNE_WARD(30, 520, 0x9F6BFF, 6),
    BULWARK(30, 520, 0x7FB2FF, 6),
    PROVOKE(25, 360, 0xFFD06A, 6),
    PULSE_MINE(30, 300, 0x35E0A0, 8),
    OVERCLOCK(40, 900, 0x4FC8F0, 6),
    // arquétipos (tecla 6)
    LAST_STAND(30, 1200, 0xFFD66A, 10),
    CHALLENGE(25, 600, 0xFF7A2E, 8),
    LONG_STEP(20, 200, 0x8FD46A, 4),
    MEDITATE(15, 700, 0xA9C7FF, 14),
    SWAP(30, 480, 0x2FD6A0, 6);

    /** quantas teclas de habilidade existem (1 a 6); as raças usam as três primeiras. */
    public static final int SLOTS = 6;

    public final float energy;
    public final int cooldown;
    public final int color;

    /** ticks de preparo, em que dá para reagir. */
    public final int windup;

    Skill(float energy, int cooldown, int color, int windup) {
        this.energy = energy;
        this.cooldown = cooldown;
        this.color = color;
        this.windup = windup;
    }

    /**
     * Multiplicador do dano da habilidade contra outros jogadores. Estimativa do dano por segundo de cada uma
     * (dano total / recarga) puxada para o mesmo teto, para nenhuma raça sair na frente. PROVISÓRIO: ajustar jogando.
     */
    public float pvp() {
        return switch (this) {
            case SOUL_LEGION -> 0.62f;
            case SNIPE -> 0.8f;
            case VOLLEY, ARCANE_BURST, BREAKER -> 0.88f;
            case POUNCE -> 0.7f;
            case CROSS_CLAWS -> 0.78f;
            case WILD_HUNT -> 0.86f;
            case RAIL_CANNON, DRAGON_BREATH -> 0.95f;
            default -> 1;
        };
    }

    /** as supremas: preparo longo, e golpe leve não as cancela. */
    public boolean ultimate() {
        return this.windup >= 20;
    }

    /** o jeito de cada raça brilhar: nenhuma usa as runas (que ficam para o Místico e para os menus). */
    public net.minecraft.core.particles.SimpleParticleType particle() {
        return switch (this) {
            case SECOND_WIND, WAR_CRY, LIMIT_BREAK -> kmod.com.ucdmrpg.particle.ModParticles.SPARK;
            case OVERLOAD, RAIL_CANNON, ORBITAL_STRIKE -> kmod.com.ucdmrpg.particle.ModParticles.BIT;
            case POUNCE, CROSS_CLAWS, WILD_HUNT -> kmod.com.ucdmrpg.particle.ModParticles.PAW;
            case HORN_CHARGE, WING_LEAP, DRAGON_BREATH, BEAST_ROAR, EARTH_SPLITTER ->
                    kmod.com.ucdmrpg.particle.ModParticles.PUFF;
            case TIDE_JET, BUBBLE_PRISON, TSUNAMI -> kmod.com.ucdmrpg.particle.ModParticles.DROP;
            case DRAIN, GRAVE_GRASP, SOUL_LEGION -> kmod.com.ucdmrpg.particle.ModParticles.BONE;
            case ARCANE_BURST, RUNE_WARD -> kmod.com.ucdmrpg.particle.ModParticles.RUNE;
            case BREAKER, FURY, LAST_STAND, CHALLENGE -> kmod.com.ucdmrpg.particle.ModParticles.SPARK;
            case PULSE_MINE, OVERCLOCK -> kmod.com.ucdmrpg.particle.ModParticles.BIT;
            case LONG_STEP, BULWARK, PROVOKE -> kmod.com.ucdmrpg.particle.ModParticles.PUFF;
            case MEDITATE -> kmod.com.ucdmrpg.particle.ModParticles.WISP;
            default -> kmod.com.ucdmrpg.particle.ModParticles.SHARD;
        };
    }

    /** habilidade de classe ou de arquétipo (a raça não importa). */
    public boolean isClassSkill() {
        return ordinal() >= BREAKER.ordinal();
    }

    /** nível em que as teclas 4, 5 e 6 liberam (as de raça liberam pela árvore). */
    public static int unlockLevel(int slot) {
        return switch (slot) {
            case 3 -> 3;
            case 4 -> 8;
            case 5 -> 12;
            default -> 1;
        };
    }

    /** as duas habilidades da classe (teclas 4 e 5). */
    public static Skill[] ofClass(CharacterSheet sheet) {
        return switch (sheet.clazz()) {
            case "marksman" -> new Skill[]{VOLLEY, SNIPE};
            case "mystic" -> new Skill[]{ARCANE_BURST, RUNE_WARD};
            case "guardian" -> new Skill[]{BULWARK, PROVOKE};
            case "tinker" -> new Skill[]{PULSE_MINE, OVERCLOCK};
            default -> new Skill[]{BREAKER, FURY};
        };
    }

    /** a habilidade do arquétipo (tecla 6). */
    public static Skill ofArchetype(CharacterSheet sheet) {
        return switch (sheet.archetype()) {
            case "rival" -> CHALLENGE;
            case "wanderer" -> LONG_STEP;
            case "sage" -> MEDITATE;
            case "trickster" -> SWAP;
            default -> LAST_STAND;
        };
    }

    /** a partícula da habilidade que usa esta cor (as runas, quando a cor não é de nenhuma). */
    public static net.minecraft.core.particles.SimpleParticleType particleFor(int color) {
        for (Skill skill : values()) {
            if (skill.color == (color & 0xFFFFFF)) {
                return skill.particle();
            }
        }
        return kmod.com.ucdmrpg.particle.ModParticles.RUNE;
    }

    public String key() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    /** as três habilidades da raça, na ordem da árvore (a Beast muda a primeira pela sub-espécie). */
    public static Skill[] race(CharacterSheet sheet) {
        return switch (sheet.race()) {
            // ciber-humano não aprende por nível: os poderes vêm dos implantes
            case "cyberhuman" -> new Skill[]{null, null, null};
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

    /** a habilidade da tecla para este jogador: nos ciber-humanos quem manda são os implantes. */
    public static Skill of(net.minecraft.world.entity.LivingEntity player, CharacterSheet sheet, int slot) {
        if (sheet.race().equals(kmod.com.ucdmrpg.cyber.Cyberware.RACE) && slot < SkillTree.SKILLS) {
            var implant = kmod.com.ucdmrpg.cyber.Cyberware.of(player).at(slot);
            return implant == null ? null : implant.skill;
        }
        return of(sheet, slot);
    }

    /** a habilidade de raça da tecla, ou null quando não há nada nela. */
    public static Skill of(CharacterSheet sheet, int slot) {
        if (slot < 0 || slot >= SLOTS) {
            return null;
        }
        if (slot < SkillTree.SKILLS) {
            return race(sheet)[slot];
        }
        return slot == 5 ? ofArchetype(sheet) : ofClass(sheet)[slot - 3];
    }
}
