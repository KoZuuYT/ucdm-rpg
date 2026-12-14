package kmod.com.ucdmrpg.character;

/** Atributos do personagem (proposta do GDD). Todos começam em {@link #BASE}. */
public enum Attribute {
    STRENGTH, RESISTANCE, VITALITY, AGILITY, ENERGY, CONTROL;

    public static final int BASE = 5;

    public String translationKey() {
        return "attribute.ucdmrpg." + name().toLowerCase(java.util.Locale.ROOT);
    }
}
