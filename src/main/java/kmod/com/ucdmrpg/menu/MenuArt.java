package kmod.com.ucdmrpg.menu;

/** GERADO por tools/menu/export_art.py a partir do menu.kra. Nao editar a mao. */
public final class MenuArt {
    /** nome da textura, posicao e tamanho no desenho de 3840x2160. */
    public record Sprite(String name, int x, int y, int w, int h) {
        public float cx() { return x + w / 2f; }
        public float cy() { return y + h / 2f; }
    }

    public static final Sprite TITLE = new Sprite("title", 937, 250, 2056, 674);
    public static final Sprite TITLE_WHITE = new Sprite("title_white", 937, 250, 2056, 674);
    public static final Sprite RUNE0 = new Sprite("rune0", 776, 408, 144, 120);
    public static final Sprite RUNE1 = new Sprite("rune1", 916, 372, 72, 196);
    public static final Sprite RUNE2 = new Sprite("rune2", 992, 372, 136, 156);
    public static final Sprite RUNE3 = new Sprite("rune3", 1124, 372, 148, 196);
    public static final Sprite RUNE4 = new Sprite("rune4", 2652, 384, 152, 192);
    public static final Sprite RUNE5 = new Sprite("rune5", 2800, 384, 136, 156);
    public static final Sprite RUNE6 = new Sprite("rune6", 2940, 384, 76, 192);
    public static final Sprite RUNE7 = new Sprite("rune7", 3012, 420, 148, 120);
    public static final Sprite TITLE_HALO = new Sprite("title_halo", 586, 61, 2749, 1063);
    public static final Sprite OUTLINE0 = new Sprite("outline0", 722, 197, 2477, 791);
    public static final Sprite OUTLINE1 = new Sprite("outline1", 723, 188, 2476, 788);
    public static final Sprite OUTLINE2 = new Sprite("outline2", 709, 196, 2500, 792);
    public static final Sprite SINGLE = new Sprite("single", 1272, 1117, 1339, 134);
    public static final Sprite SINGLE_WHITE = new Sprite("single_white", 1272, 1117, 1339, 134);
    public static final Sprite MULTI = new Sprite("multi", 1228, 1332, 1412, 154);
    public static final Sprite MULTI_WHITE = new Sprite("multi_white", 1228, 1332, 1412, 154);
    public static final Sprite ARROW = new Sprite("arrow", 827, 1084, 379, 190);
    public static final Sprite ARROW_WHITE = new Sprite("arrow_white", 827, 1084, 379, 190);
    public static final Sprite GEAR = new Sprite("gear", 1620, 1710, 199, 199);
    public static final Sprite GEAR_WHITE = new Sprite("gear_white", 1620, 1710, 199, 199);
    public static final Sprite ESSENTIAL = new Sprite("essential", 1868, 1716, 187, 187);
    public static final Sprite ESSENTIAL_WHITE = new Sprite("essential_white", 1868, 1716, 187, 187);
    public static final Sprite EXIT = new Sprite("exit", 2115, 1725, 177, 176);
    public static final Sprite EXIT_WHITE = new Sprite("exit_white", 2115, 1725, 177, 176);
    public static final Sprite CUBE_BOTTOM = new Sprite("cube_bottom", 34, 1895, 246, 239);
    public static final Sprite CUBE_TOP = new Sprite("cube_top", 3593, 16, 246, 239);
    public static final Sprite PAPER = new Sprite("paper", 2056, 35, 202, 139);
    public static final Sprite NOTCH = new Sprite("notch", 1196, 128, 1549, 352);
    public static final Sprite SPOTLIGHT = new Sprite("spotlight", 681, 780, 2576, 1380);
    public static final Sprite TEAM_LOGO = new Sprite("team_logo", 0, 0, 905, 713);
    public static final Sprite RAY = new Sprite("ray", 0, 0, 128, 512);

    public static final Sprite[] RUNES = {RUNE0, RUNE1, RUNE2, RUNE3, RUNE4, RUNE5, RUNE6, RUNE7};

    private MenuArt() {
    }
}
