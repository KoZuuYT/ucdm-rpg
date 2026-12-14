package kmod.com.ucdmrpg.rank;

/** Ranques do personagem, do mais baixo ao mais alto. O ícone é um item do próprio Minecraft. */
public enum Rank {
    COAL("coal"),
    COPPER("copper_ingot"),
    IRON("iron_ingot"),
    GOLD("gold_ingot"),
    REDSTONE("redstone"),
    LAPIS("lapis_lazuli"),
    EMERALD("emerald"),
    DIAMOND("diamond"),
    NETHERITE("netherite_ingot");

    private final String item;

    Rank(String item) {
        this.item = item;
    }

    /** nome usado no comando e no arquivo. */
    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    /** nome do item vanilla usado como ícone. */
    public String item() {
        return this.item;
    }

    public String translationKey() {
        return "rank.ucdmrpg." + id();
    }

    public static Rank byId(String id) {
        for (Rank rank : values()) {
            if (rank.id().equals(id)) {
                return rank;
            }
        }
        return COAL;
    }
}
