package kmod.com.ucdmrpg.cyber;

import kmod.com.ucdmrpg.skill.Skill;

/**
 * Os implantes dos ciber-humanos. Cada um dá um poder e, a cada uso, soma carga neural. Preços em esmeraldas e cargas
 * são PROVISÓRIOS. Novos implantes (de outros NPCs e missões) entram aqui.
 */
public enum Implant {
    OVERLOAD(Skill.OVERLOAD, 12, 24),
    RAIL_CANNON(Skill.RAIL_CANNON, 28, 34),
    ORBITAL_UPLINK(Skill.ORBITAL_STRIKE, 48, 52);

    public final Skill skill;
    /** quanto o Doc cobra pela peça. */
    public final int price;
    /** carga neural somada a cada uso. */
    public final float load;

    Implant(Skill skill, int price, float load) {
        this.skill = skill;
        this.price = price;
        this.load = load;
    }

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    public static Implant byId(String id) {
        for (Implant implant : values()) {
            if (implant.id().equals(id)) {
                return implant;
            }
        }
        return null;
    }
}
