package kmod.com.ucdmrpg.client.hud;

/**
 * As peças do HUD. Cada uma tem um tamanho e um lugar de fábrica; o jogador pode mover, redimensionar e girar todas.
 * O lugar é uma âncora na tela (0, 0.5 ou 1 em cada eixo) mais um deslocamento em unidades do HUD.
 */
public enum Piece {
    CARD(152, 51, 0, 0, 6, 6),
    POWER(152, 36, 0, 0, 6, 60),
    GAINS(96, 14, 0, 0, 6, 100),
    HOTBAR(198, 24, 0.5f, 1, 0, -2),
    XP(198, 7, 0.5f, 1, 0, -29),
    HEALTH(116, 21, 0.5f, 1, -61, -36),
    ENERGY(96, 14, 0.5f, 1, 51, -41),
    ARMOR(96, 11, 0.5f, 1, -61, -60),
    FOOD(96, 11, 0.5f, 1, 51, -60),
    AIR(96, 11, 0.5f, 1, 51, -72),
    SKILLS(116, 70, 0.5f, 1, 168, -2),
    STAMINA(10, 38, 0.5f, 0.5f, 18, 0),
    LEVEL_UP(190, 26, 0.5f, 0, 0, 44),
    POSTURE(100, 12, 0.5f, 0.5f, 0, 30),
    COMBO(76, 44, 1, 0.5f, -16, -22),
    CALLOUT(150, 24, 0.5f, 0.5f, 0, -52),
    TARGET(150, 30, 0.5f, 0, 0, 34),
    CAST(100, 18, 0.5f, 0.5f, 0, 48),
    DUEL(170, 22, 0.5f, 0, 0, 4),
    GUIDE(146, 58, 0, 0.5f, 6, -30);

    public final float width;
    public final float height;
    public final float anchorX;
    public final float anchorY;
    public final float offsetX;
    public final float offsetY;

    Piece(float width, float height, float anchorX, float anchorY, float offsetX, float offsetY) {
        this.width = width;
        this.height = height;
        this.anchorX = anchorX;
        this.anchorY = anchorY;
        this.offsetX = offsetX;
        this.offsetY = offsetY;
    }

    /** o bloco de baixo (hotbar e o que fica em volta) é desenhado um pouco menor. */
    public float base() {
        return switch (this) {
            case HOTBAR, XP, HEALTH, ENERGY, ARMOR, FOOD, AIR, SKILLS -> 0.8f;
            default -> 1;
        };
    }

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
