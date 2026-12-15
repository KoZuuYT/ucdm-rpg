package kmod.com.ucdmrpg.client.progress;

import com.mojang.blaze3d.platform.InputConstants;
import kmod.com.ucdmrpg.UcdmRpg;
import kmod.com.ucdmrpg.character.Category;
import kmod.com.ucdmrpg.character.CharacterSheet;
import kmod.com.ucdmrpg.client.Keys;
import kmod.com.ucdmrpg.client.hud.HudSounds;
import kmod.com.ucdmrpg.client.menu.MenuDraw;
import kmod.com.ucdmrpg.client.menu.MenuText;
import kmod.com.ucdmrpg.client.menu.MenuTheme;
import kmod.com.ucdmrpg.client.ui.Caps;
import kmod.com.ucdmrpg.client.ui.Portrait;
import kmod.com.ucdmrpg.client.ui.UiKit;
import kmod.com.ucdmrpg.menu.MenuLayout;
import kmod.com.ucdmrpg.progress.Progress;
import kmod.com.ucdmrpg.progress.ProgressPackets;
import kmod.com.ucdmrpg.progress.Progression;
import kmod.com.ucdmrpg.progress.Stats;
import kmod.com.ucdmrpg.skill.Skill;
import kmod.com.ucdmrpg.skill.SkillTree;
import kmod.com.ucdmrpg.util.Numbers;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/**
 * A árvore de habilidades da raça (tecla K ou botão no menu de treino): três habilidades em corrente, cada uma com um
 * galho de força e outro de fluidez. Medidas em 3840x2160.
 */
public class SkillTreeScreen extends Screen {
    private static final float ROOT_X = 420;
    private static final float ROOT_Y = 1110;
    /** centro de cada habilidade; a do meio fica mais alta para a árvore não ser uma linha reta. */
    private static final float[][] MAIN = {{1140, 1180}, {2030, 1030}, {2920, 1180}};
    private static final float BRANCH_X = 360;
    private static final float BRANCH_Y = 410;
    private static final float MAIN_R = 185;
    private static final float SMALL_R = 118;
    private static final int CLOSE = SkillTree.NODES;

    private final Screen parent;
    private final float[] hover = new float[SkillTree.NODES + 1];
    private final float[] burst = new float[SkillTree.NODES];
    private int hovered = -1;
    private int known = -1;
    private float openTime;
    private float balloonTime;
    private float delta;
    private long lastFrame = Util.getMillis();

    public SkillTreeScreen(Screen parent) {
        super(Component.translatable("tree.ucdmrpg.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        if (this.openTime == 0) {
            HudSounds.menu(true);
        }
    }

    @Override
    public void onClose() {
        HudSounds.menu(false);
        this.minecraft.gui.setScreen(this.parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private MenuLayout layout() {
        return MenuLayout.of(this.minecraft.getWindow().getWidth(), this.minecraft.getWindow().getHeight());
    }

    /** centro do nó nas medidas do desenho. */
    public static float[] position(int node) {
        float[] main = MAIN[node / 3];
        return switch (node % 3) {
            case SkillTree.POWER -> new float[]{main[0] + BRANCH_X, main[1] - BRANCH_Y};
            case SkillTree.SWIFT -> new float[]{main[0] + BRANCH_X, main[1] + BRANCH_Y};
            default -> main;
        };
    }

    /** como se usa a habilidade: a tecla da barra e o número. */
    private static String keys(int skill) {
        return Keys.SKILL_BAR.getTranslatedKeyMessage().getString() + " + " + (skill + 1);
    }

    private static float radius(int node) {
        return node % 3 == SkillTree.UNLOCK ? MAIN_R : SMALL_R;
    }

    private int zoneAt(double mouseX, double mouseY) {
        MenuLayout l = layout();
        int scale = this.minecraft.getWindow().getGuiScale();
        double x = mouseX * scale;
        double y = mouseY * scale;
        for (int node = 0; node < SkillTree.NODES; node++) {
            float[] at = position(node);
            if (Math.abs(x - l.x(at[0])) + Math.abs(y - l.y(at[1])) <= l.size(radius(node))) {
                return node;
            }
        }
        return l.over(x, y, 3200, 1890, 380, 130) ? CLOSE : -1;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        int zone = zoneAt(event.x(), event.y());
        if (zone == CLOSE) {
            MenuDraw.sound(SoundEvents.UI_BUTTON_CLICK.value(), 1f, 0.7f);
            onClose();
            return true;
        }
        if (zone < 0) {
            return false;
        }
        Progress progress = Progression.progress(this.minecraft.player);
        SkillTree.Check check = SkillTree.check(progress, zone);
        if (check == SkillTree.Check.OK) {
            ClientPlayNetworking.send(new ProgressPackets.Unlock(zone));
            MenuDraw.sound(SoundEvents.UI_BUTTON_CLICK.value(), 1.3f, 0.8f);
        } else if (check != SkillTree.Check.OWNED) {
            MenuDraw.sound(SoundEvents.VILLAGER_NO, 1.2f, 0.5f);
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (Keys.TREE.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        // desenhado junto
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        if (this.minecraft.player == null) {
            return;
        }
        Stats stats = Progression.stats(this.minecraft.player);
        CharacterSheet sheet = stats.sheet();
        if (sheet == null) {
            return;
        }
        long now = Util.getMillis();
        this.delta = Math.min(0.1f, (now - this.lastFrame) / 1000f);
        this.lastFrame = now;
        this.openTime += this.delta;
        int zone = zoneAt(mouseX, mouseY);
        if (zone != this.hovered) {
            this.balloonTime = 0;
            if (zone >= 0) {
                MenuDraw.sound(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1.45f, 0.3f);
            }
        }
        this.hovered = zone;
        this.balloonTime += this.delta;
        for (int i = 0; i < this.hover.length; i++) {
            this.hover[i] = MenuDraw.approach(this.hover[i], i == zone ? 1 : 0, 15, this.delta);
        }
        // o servidor confirmou uma compra: o nó explode em runas
        int tree = stats.progress().tree();
        if (this.known >= 0 && tree != this.known) {
            for (int node = 0; node < SkillTree.NODES; node++) {
                if (SkillTree.has(tree, node) && !SkillTree.has(this.known, node)) {
                    this.burst[node] = 1;
                    MenuDraw.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.8f, 1f);
                    MenuDraw.sound(SoundEvents.PLAYER_LEVELUP, node % 3 == 0 ? 1.4f : 1.9f, 0.6f);
                }
            }
        }
        this.known = tree;

        float t = MenuTheme.seconds();
        MenuLayout l = layout();
        float u = l.scale();
        int color = Category.RACE.byId(sheet.race()).color();
        MenuDraw.begin(g);
        g.fill(0, 0, l.width(), l.height(), MenuDraw.argb(0.93f * Math.min(1, this.openTime * 5), 0x0B070E));

        UiKit.ribbon(g, l.x(260), l.y(150), l.size(1600), l.size(130), u);
        UiKit.title(g, I18n.get("tree.ucdmrpg.title"), l.x(1080), l.y(215),
                Math.min(l.size(10), l.size(1450) / MenuText.width(I18n.get("tree.ucdmrpg.title"), 1)), 1, UiKit.PAPER);

        links(g, l, t, tree, color);
        root(g, l, u, t, sheet, color);
        Skill[] skills = Skill.race(sheet);
        for (int node = 0; node < SkillTree.NODES; node++) {
            node(g, l, u, t, stats.progress(), skills, node, color);
        }
        footer(g, l, u, stats);
        if (zone >= 0 && zone < SkillTree.NODES) {
            balloon(g, l, u, t, stats, skills, zone, mouseX, mouseY);
        }
        MenuDraw.end(g);
    }

    private void link(GuiGraphicsExtractor g, MenuLayout l, float t, float[] from, float[] to, boolean lit,
                      boolean next, int color) {
        float grow = UiKit.easeOut((this.openTime - 0.1f) / 0.5f);
        float x0 = l.x(from[0]);
        float y0 = l.y(from[1]);
        float x1 = Mth.lerp(grow, x0, l.x(to[0]));
        float y1 = Mth.lerp(grow, y0, l.y(to[1]));
        UiKit.line(g, x0, y0 + l.size(14), x1, y1 + l.size(14), l.size(42), UiKit.solid(UiKit.INK));
        UiKit.line(g, x0, y0, x1, y1, l.size(30), UiKit.solid(lit ? UiKit.PAPER : 0x4A3D5C));
        UiKit.line(g, x0, y0, x1, y1, l.size(16), UiKit.solid(lit ? color : 0x241A30));
        if (lit || next) {
            // energia correndo pelo galho
            for (int i = 0; i < 3; i++) {
                float p = (t * (lit ? 0.55f : 0.3f) + i / 3f) % 1;
                float cx = Mth.lerp(p, x0, x1);
                float cy = Mth.lerp(p, y0, y1);
                float r = l.size(lit ? 22 : 13);
                UiKit.polygon(g, new float[]{cx, cy - r, cx + r, cy, cx, cy + r, cx - r, cy},
                        UiKit.solid(lit ? UiKit.PAPER : UiKit.GOLD));
            }
        }
    }

    private void links(GuiGraphicsExtractor g, MenuLayout l, float t, int tree, int color) {
        for (int node = 0; node < SkillTree.NODES; node++) {
            int parent = SkillTree.parent(node);
            float[] from = parent < 0 ? new float[]{ROOT_X, ROOT_Y} : position(parent);
            boolean lit = SkillTree.has(tree, node);
            boolean next = !lit && (parent < 0 || SkillTree.has(tree, parent));
            link(g, l, t, from, position(node), lit, next, color);
        }
    }

    private static float[] diamond(float cx, float cy, float r) {
        return new float[]{cx, cy - r, cx + r, cy, cx, cy + r, cx - r, cy};
    }

    private void root(GuiGraphicsExtractor g, MenuLayout l, float u, float t, CharacterSheet sheet, int color) {
        float pop = UiKit.easeOutBack(this.openTime / 0.3f);
        float cx = l.x(ROOT_X);
        float cy = l.y(ROOT_Y);
        float r = l.size(250) * pop;
        UiKit.polygon(g, diamond(cx + u * 16, cy + u * 22, r), UiKit.solid(UiKit.INK));
        UiKit.polygon(g, diamond(cx, cy, r), UiKit.solid(UiKit.PAPER));
        UiKit.polygon(g, diamond(cx, cy, r - l.size(24)), UiKit.solid(UiKit.mix(color, UiKit.INK, 0.6f)));
        Portrait.head(g, Portrait.look(sheet), cx, cy + Mth.sin(t * 2) * l.size(8), l.size(250) * pop, 0xFFFFFFFF);
        String race = I18n.get(Category.RACE.nameKey(Category.RACE.byId(sheet.race())));
        UiKit.title(g, race, cx, l.y(ROOT_Y + 330), Math.min(l.size(7), l.size(560) / MenuText.width(race, 1)), 1,
                UiKit.PAPER);
    }

    private void node(GuiGraphicsExtractor g, MenuLayout l, float u, float t, Progress progress, Skill[] skills,
                      int node, int raceColor) {
        boolean main = node % 3 == SkillTree.UNLOCK;
        Skill skill = skills[node / 3];
        SkillTree.Check check = SkillTree.check(progress, node);
        boolean owned = check == SkillTree.Check.OWNED;
        boolean ready = check == SkillTree.Check.OK;
        float[] at = position(node);
        float in = UiKit.easeOutBack((this.openTime - 0.1f - node * 0.035f) / 0.3f);
        if (in <= 0) {
            return;
        }
        float on = this.hover[node];
        float cx = l.x(at[0]);
        float cy = l.y(at[1]) + (owned && main ? Mth.sin(t * 2 + node) * l.size(7) : 0);
        float r = l.size(radius(node)) * in * (1 + 0.1f * on);
        int color = main ? skill.color : raceColor;

        if (ready) {
            // pode comprar: um anel dourado que respira
            float breathe = 0.5f + 0.5f * Mth.sin(t * 4);
            UiKit.polygon(g, diamond(cx, cy, r + l.size(30 + 18 * breathe)),
                    (int) (70 + 90 * breathe) << 24 | UiKit.GOLD);
        }
        UiKit.polygon(g, diamond(cx + u * 16, cy + u * 22, r), UiKit.solid(UiKit.INK));
        UiKit.polygon(g, diamond(cx, cy, r), UiKit.solid(owned ? UiKit.PAPER : ready ? UiKit.GOLD : 0x6C6078));
        UiKit.polygon(g, diamond(cx, cy, r - l.size(main ? 22 : 16)),
                UiKit.solid(owned ? UiKit.mix(color, UiKit.INK, 0.35f)
                        : UiKit.mix(color, UiKit.INK, ready ? 0.7f : 0.87f)));

        String icon = main ? skill.key() : node % 3 == SkillTree.POWER ? "up_power" : "up_swift";
        float size = r * (main ? 1.05f : 1.0f);
        int tint = owned || ready ? 0xFFFFFFFF : 0xFF6E6478;
        MenuDraw.image(g, UcdmRpg.id("textures/gui/skill/" + icon + ".png"), 16, 16, cx, cy, size, size,
                ready ? Mth.sin(t * 3 + node) * 0.08f : 0, tint);
        if (!owned && !ready) {
            MenuDraw.image(g, UcdmRpg.id("textures/gui/skill/locked.png"), 16, 16, cx + r * 0.5f, cy + r * 0.5f,
                    r * 0.6f, r * 0.6f, 0, 0xFFFFFFFF);
        }

        // nome e estado embaixo
        String name = main ? I18n.get("skill.ucdmrpg." + skill.key())
                : I18n.get(node % 3 == SkillTree.POWER ? "tree.ucdmrpg.power" : "tree.ucdmrpg.swift");
        float below = at[1] + radius(node);
        UiKit.title(g, name, cx, l.y(below + 55), Math.min(l.size(main ? 7 : 6),
                l.size(main ? 620 : 420) / MenuText.width(name, 1)), 1, owned ? UiKit.PAPER : 0xD8CFE0);
        String state = owned ? I18n.get("tree.ucdmrpg.owned")
                : check == SkillTree.Check.LEVEL ? I18n.get("tree.ucdmrpg.level", SkillTree.level(node))
                : I18n.get("tree.ucdmrpg.cost", Numbers.format(SkillTree.cost(node)));
        UiKit.title(g, state, cx, l.y(below + 130), l.size(5.4f), 1,
                owned ? color : ready ? UiKit.GOLD : UiKit.MUTED);
        if (owned && main) {
            String key = keys(node / 3);
            float width = MenuText.width(key, l.size(5)) + l.size(70);
            float top = cy - r - l.size(70);
            UiKit.polygon(g, UiKit.slanted(cx - width / 2, top, width, l.size(80), l.size(24)),
                    UiKit.solid(UiKit.INK));
            UiKit.title(g, key, cx + l.size(12), top + l.size(40), l.size(5), 1, UiKit.GOLD);
        }

        if (this.burst[node] > 0) {
            float p = 1 - this.burst[node];
            float alpha = this.burst[node];
            UiKit.polygon(g, diamond(cx, cy, r * (1 + p * 1.4f)), (int) (alpha * 150) << 24 | 0xFFFFFF);
            for (int i = 0; i < 12; i++) {
                float angle = i * Mth.TWO_PI / 12 + p * 1.5f;
                float reach = r + l.size(380) * UiKit.easeOut(p);
                Identifier glyph = Identifier.withDefaultNamespace("textures/particle/sga_" + (char) ('a' + i) + ".png");
                MenuDraw.image(g, glyph, 8, 8, cx + Mth.cos(angle) * reach, cy + Mth.sin(angle) * reach, l.size(70),
                        l.size(70), angle, (int) (alpha * 255) << 24 | (i % 2 == 0 ? color : 0xFFFFFF));
            }
            this.burst[node] = Math.max(0, this.burst[node] - this.delta * 1.2f);
        }
    }

    private void footer(GuiGraphicsExtractor g, MenuLayout l, float u, Stats stats) {
        String points = I18n.get("tree.ucdmrpg.points", Numbers.format(stats.progress().tp()));
        MenuDraw.image(g, UcdmRpg.id("textures/gui/icon/power.png"), 11, 11, l.x(340), l.y(1945), l.size(120),
                l.size(120), 0, 0xFFFFFFFF);
        MenuText.draw(g, points, l.x(440), l.y(1885), l.size(7), 1, UiKit.GOLD);
        MenuText.draw(g, I18n.get("tree.ucdmrpg.level", stats.level()) + "  ·  " + I18n.get("tree.ucdmrpg.hint"),
                l.x(440), l.y(1980), l.size(5), 1, UiKit.MUTED);
        UiKit.strip(g, l.x(3200), l.y(1890), l.size(320), l.size(110), u, UiKit.RED, this.hover[CLOSE], 0);
        UiKit.title(g, I18n.get("tree.ucdmrpg.close"), l.x(3370) + UiKit.shift(u, this.hover[CLOSE], 0), l.y(1945),
                l.size(6.5f), 1, UiKit.PAPER);
    }

    private void balloon(GuiGraphicsExtractor g, MenuLayout l, float u, float t, Stats stats, Skill[] skills, int node,
                         int mouseX, int mouseY) {
        Skill skill = skills[node / 3];
        int kind = node % 3;
        String skillName = I18n.get("skill.ucdmrpg." + skill.key());
        String title = kind == SkillTree.UNLOCK ? skillName
                : I18n.get(kind == SkillTree.POWER ? "tree.ucdmrpg.power" : "tree.ucdmrpg.swift") + ": " + skillName;
        Component description = Component.translatable(kind == SkillTree.UNLOCK
                ? "skill.ucdmrpg." + skill.key() + ".desc"
                : kind == SkillTree.POWER ? "tree.ucdmrpg.power.desc" : "tree.ucdmrpg.swift.desc");

        int tree = stats.progress().tree();
        boolean swift = SkillTree.has(tree, node / 3, SkillTree.SWIFT);
        float cost = skill.energy * (swift ? SkillTree.SWIFT_COST : 1)
                * (stats.sheet().archetype().equals("sage") ? 0.8f : 1);
        float wait = skill.cooldown * stats.cooldownFactor() * (swift ? SkillTree.SWIFT_COOLDOWN : 1) / 20f;
        Component numbers = Component.translatable("tree.ucdmrpg.stats", Math.round(cost), Math.round(wait),
                keys(node / 3)).withColor(skill.color);

        SkillTree.Check check = SkillTree.check(stats.progress(), node);
        Component state = switch (check) {
            case OWNED -> Component.translatable("tree.ucdmrpg.owned").withColor(0x8FE08A);
            case OK -> Component.translatable("tree.ucdmrpg.buy").withColor(UiKit.GOLD);
            case POINTS -> Component.translatable("tree.ucdmrpg.need_points",
                    Numbers.format(SkillTree.cost(node) - stats.progress().tp())).withColor(0xFF7A70);
            case LEVEL -> Component.translatable("tree.ucdmrpg.need_level", SkillTree.level(node)).withColor(0xFF7A70);
            case PARENT -> Component.translatable("tree.ucdmrpg.need_parent",
                    I18n.get("skill.ucdmrpg." + skills[SkillTree.parent(node) / 3].key())).withColor(0xFF7A70);
        };
        Component[] blocks = {description.copy().withColor(0xEDE6F2), numbers, state};

        int px = Math.max(1, Math.round(l.size(5.2f)));
        float width = l.size(1150);
        float inner = width - l.size(140);
        float height = l.size(240);
        for (Component block : blocks) {
            height += this.font.split(Caps.of(block), Math.max(40, (int) (inner / px))).size() * px * 11 + l.size(26);
        }
        float scale = this.minecraft.getWindow().getGuiScale();
        float mx = mouseX * scale;
        // o balão abre para o lado em que há espaço
        float x = mx + l.size(150) + width < l.width() ? mx + l.size(150) : mx - l.size(150) - width;
        float y = Mth.clamp(mouseY * scale - height / 2, l.size(60), l.height() - height - l.size(60));
        float pop = UiKit.easeOutBack(this.balloonTime / 0.18f);
        g.pose().pushMatrix();
        g.pose().translate(x + width / 2, y + height / 2);
        g.pose().scale(pop, pop);
        g.pose().translate(-x - width / 2, -y - height / 2);
        UiKit.panel(g, x, y, width, height, u, 41 + node, t);
        UiKit.polygon(g, UiKit.slanted(x + l.size(40), y + l.size(40), width - l.size(110), l.size(130), l.size(36)),
                UiKit.solid(UiKit.mix(skill.color, UiKit.INK, 0.55f)));
        MenuText.draw(g, title, x + l.size(100), y + l.size(60),
                Math.min(l.size(7.5f), (inner - l.size(80)) / MenuText.width(title, 1)), 1, UiKit.PAPER);
        float cursor = y + l.size(215);
        for (Component block : blocks) {
            cursor += UiKit.paragraph(g, block, x + l.size(70), cursor, inner, px, 0xFFFFFFFF) + l.size(26);
        }
        g.pose().popMatrix();
    }
}
