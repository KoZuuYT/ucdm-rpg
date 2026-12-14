package kmod.com.ucdmrpg.character;

import kmod.com.ucdmrpg.UcdmRpg;
import net.minecraft.resources.Identifier;

/** Atributos do personagem. Todos começam em {@link #BASE}. */
public enum Attribute {
    STRENGTH(0xFF7A6E), RESISTANCE(0x9CC0FF), VITALITY(0xFF8CB0), AGILITY(0xA8E870), ENERGY(0xCB98FF),
    CONTROL(0x6CE8DE);

    public static final int BASE = 5;

    private final int color;

    Attribute(int color) {
        this.color = color;
    }

    /** cor do atributo na interface (RGB). */
    public int color() {
        return this.color;
    }

    public String key() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    public Identifier icon() {
        return UcdmRpg.id("textures/gui/icon/" + key() + ".png");
    }

    public String translationKey() {
        return "attribute.ucdmrpg." + key();
    }
}
