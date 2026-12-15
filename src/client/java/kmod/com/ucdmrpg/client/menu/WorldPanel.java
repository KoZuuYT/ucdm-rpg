package kmod.com.ucdmrpg.client.menu;

import kmod.com.ucdmrpg.client.hud.HudStyle;
import kmod.com.ucdmrpg.client.ui.Caps;
import kmod.com.ucdmrpg.client.ui.UiKit;
import kmod.com.ucdmrpg.rank.Rank;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Os mundos já criados, ao lado da criação de mundo: a lista (foto, tempo de jogo, nome e ranque) e, quando há
 * espaço, um quadro com os detalhes do mundo escolhido.
 */
public class WorldPanel extends AbstractWidget {
    private static final int ROW = 42;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    /** a lista vanilla aberta pelo botão "Editar / excluir" (essa não é trocada pela nossa). */
    private static Screen vanillaList;

    private final Screen owner;
    private List<WorldEntry> worlds = new ArrayList<>();
    private boolean loading;
    private int generation;
    private int selected;
    private int hovered = -1;
    private float scroll;
    private float target;
    private long lastClick;
    private int overButton = -1;
    private boolean split;
    private int listWidth;
    private final HeroCard card = new HeroCard();
    private long opened = Util.getMillis();
    private long lastFrame = Util.getMillis();
    private boolean draggingDoll;

    public WorldPanel(Screen owner) {
        super(0, 0, 0, 0, Component.translatable("menu.ucdmrpg.worlds"));
        this.owner = owner;
    }

    public static boolean isVanillaList(Screen screen) {
        return screen == vanillaList;
    }

    /** Posiciona o painel e relê os mundos (chamado ao abrir a tela e ao mudar o tamanho). */
    public void place(int x, int y, int width, int height) {
        setRectangle(width, height, x, y);
        this.split = width >= 340;
        this.listWidth = this.split ? width / 2 - 4 : width;
        reload();
    }

    private void reload() {
        if (this.loading) {
            return;
        }
        this.loading = true;
        int mine = ++this.generation;
        WorldEntry.load(list -> {
            this.loading = false;
            if (mine != this.generation) {
                list.forEach(WorldEntry::release);
                return;
            }
            release();
            this.worlds = list;
            for (int i = 0; i < list.size(); i++) {
                list.get(i).upload(i);
            }
            this.selected = Mth.clamp(this.selected, 0, Math.max(0, list.size() - 1));
        });
    }

    public void release() {
        this.worlds.forEach(WorldEntry::release);
        this.worlds = new ArrayList<>();
    }

    // ------------------------------------------------------------------ medidas

    private int listTop() {
        return getY() + 16;
    }

    /** sem espaço para o quadro ao lado, os botões ficam embaixo da lista. */
    private int listBottom() {
        return this.split ? getBottom() - 2 : getBottom() - 26;
    }

    private int detailsX() {
        return getX() + this.listWidth + 8;
    }

    private int[] button(int index) {
        if (this.split) {
            int w = getRight() - detailsX() - 16;
            return new int[]{detailsX() + 8, getBottom() - 50 + index * 23, w, 20};
        }
        int w = (getWidth() - 4) / 2;
        return new int[]{getX() + index * (w + 4), getBottom() - 22, w, 20};
    }

    private int rowAt(double mx, double my) {
        if (mx < getX() + 3 || mx >= getX() + this.listWidth - 3 || my < listTop() || my >= listBottom()) {
            return -1;
        }
        int row = (int) ((my - listTop() - 3 + this.scroll) / ROW);
        return row >= 0 && row < this.worlds.size() ? row : -1;
    }

    private static boolean inside(int[] r, double mx, double my) {
        return mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3];
    }

    // ------------------------------------------------------------------ desenho

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        Font font = Minecraft.getInstance().font;
        this.scroll = Mth.lerp(0.35f, this.scroll, this.target);
        int x = getX();
        long nowMs = Util.getMillis();
        float seconds = (nowMs - this.opened) / 1000f;
        float delta = Math.min(0.1f, (nowMs - this.lastFrame) / 1000f);
        this.lastFrame = nowMs;
        tag(g, font, I18n.get("menu.ucdmrpg.worlds"), x + 2, getY() + 1, UiKit.RED, 0);

        box(g, x, listTop(), this.listWidth, listBottom() - listTop(), UiKit.RED);
        int hover = rowAt(mouseX, mouseY);
        if (hover != this.hovered) {
            this.hovered = hover;
            if (hover >= 0) {
                MenuDraw.sound(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1.3f, 0.35f);
            }
        }
        g.enableScissor(x + 2, listTop() + 2, x + this.listWidth - 2, listBottom() - 2);
        for (int i = 0; i < this.worlds.size(); i++) {
            int y = listTop() + 3 + i * ROW - Math.round(this.scroll);
            if (y + ROW >= listTop() && y < listBottom()) {
                // as linhas entram deslizando, uma depois da outra, com um quique no fim
                float in = UiKit.easeOutBack(Mth.clamp((seconds - 0.05f - i * 0.06f) / 0.34f, 0, 1));
                int slide = Math.round((1 - in) * 60);
                row(g, font, this.worlds.get(i), x + 3 + slide, y, this.listWidth - 6, ROW - 3, i == this.selected,
                        i == hover);
            }
        }
        if (this.worlds.isEmpty()) {
            String key = this.loading ? "menu.ucdmrpg.worlds.loading" : "menu.ucdmrpg.worlds.empty";
            int line = 0;
            for (var part : font.split(Caps.of(Component.translatable(key)), this.listWidth - 16)) {
                g.text(font, part, x + 8, listTop() + 10 + line++ * 11, 0xFFBDB4C2, true);
            }
        }
        g.disableScissor();

        if (this.split) {
            details(g, font, seconds, delta, mouseX, mouseY);
        }
        int over = -1;
        if (!this.worlds.isEmpty()) {
            String[] labels = {"menu.ucdmrpg.worlds.play", "menu.ucdmrpg.worlds.manage"};
            for (int i = 0; i < labels.length; i++) {
                int[] r = button(i);
                boolean on = inside(r, mouseX, mouseY);
                over = on ? i : over;
                button(g, font, r, I18n.get(labels[i]), i == 0 ? UiKit.GOLD : UiKit.RUNE, on, seconds);
            }
        }
        if (over != this.overButton && over >= 0) {
            MenuDraw.sound(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1.25f, 0.4f);
        }
        this.overButton = over;
    }

    /** painel em recorte: sombra dura na cor de destaque, moldura branca fina e miolo escuro. */
    private static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int accent) {
        g.fill(x + 3, y + 3, x + w + 3, y + h + 3, 0xFF000000 | HudStyle.shade(accent, -0.55f));
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF0B070E);
        g.fill(x, y, x + w, y + h, 0xFFE6E0EA);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, 0xFF1B1326);
        // hachura diagonal bem discreta no fundo, como retícula de quadrinho
        g.enableScissor(x + 2, y + 2, x + w - 2, y + h - 2);
        for (int k = -h; k < w; k += 6) {
            UiKit.line(g, x + k, y + h, x + k + h, y, 0.6f, 0x0FFFFFFF);
        }
        g.disableScissor();
    }

    /** etiqueta inclinada de seção: a cor de destaque, sombra de tinta e o texto claro por cima. */
    private static void tag(GuiGraphicsExtractor g, Font font, String text, float x, float y, int accent, float tilt) {
        float w = font.width(Caps.of(text)) + 22;
        UiKit.polygon(g, UiKit.slanted(x + 2, y + 2, w, 13, 5), UiKit.solid(UiKit.INK));
        UiKit.polygon(g, UiKit.slanted(x - 1, y - 1, w + 2, 15, 5), UiKit.solid(UiKit.PAPER));
        UiKit.polygon(g, UiKit.slanted(x, y, w, 13, 5), UiKit.solid(accent));
        g.text(font, Caps.of(text), Math.round(x + 10), Math.round(y + 3), 0xFFFFFFFF, true);
    }

    private static void button(GuiGraphicsExtractor g, Font font, int[] r, String label, int accent, boolean on,
                               float seconds) {
        float lift = on ? 2.5f : 0;
        float x = r[0] + lift;
        UiKit.polygon(g, UiKit.slanted(x + 2.5f, r[1] + 2.5f, r[2], r[3], 5), UiKit.solid(UiKit.INK));
        UiKit.polygon(g, UiKit.slanted(x - 1, r[1] - 1, r[2] + 2, r[3] + 2, 5), UiKit.solid(on ? UiKit.PAPER : 0x8C7E98));
        UiKit.polygon(g, UiKit.slanted(x, r[1], r[2], r[3], 5), UiKit.solid(on ? accent : UiKit.PLUM_LIGHT));
        UiKit.polygon(g, UiKit.slanted(x, r[1], 7, r[3], 5), UiKit.solid(accent));
        int color = on ? 0xFF0B070E : 0xFFFFFFFF;
        g.text(font, Caps.of(label), Math.round(x + r[2] / 2f + 3 - font.width(Caps.of(label)) / 2f),
                r[1] + (r[3] - 8) / 2 + 1, color, !on);
    }

    /** foto do mundo cobrindo o retângulo (cortando o excesso, sem esticar). */
    private static void banner(GuiGraphicsExtractor g, WorldEntry world, int x, int y, int w, int h) {
        if (world.icon == null) {
            g.fillGradient(x, y, x + w, y + h, 0xFF4A2A58, 0xFF1D1426);
            return;
        }
        float ratio = w / (float) h;
        int vw = world.iconWidth;
        int vh = Math.max(1, Math.min(world.iconHeight, Math.round(vw / ratio)));
        if (vh == world.iconHeight) {
            vw = Math.max(1, Math.round(vh * ratio));
        }
        g.blit(RenderPipelines.GUI_TEXTURED, world.icon, x, y, (world.iconWidth - vw) / 2f, (world.iconHeight - vh) / 2f,
                w, h, vw, vh, world.iconWidth, world.iconHeight);
    }

    private static void rankIcon(GuiGraphicsExtractor g, Rank rank, int x, int y, int size) {
        Identifier texture = Identifier.withDefaultNamespace("textures/item/" + rank.item() + ".png");
        g.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0f, 0f, size, size, 16, 16, 16, 16);
    }

    private static String playTime(WorldEntry world) {
        long s = world.playSeconds;
        if (s < 0) {
            return I18n.get("menu.ucdmrpg.worlds.never");
        }
        String time = s >= 3600 ? s / 3600 + "h " + s % 3600 / 60 + "min" : s >= 60 ? s / 60 + "min" : s + "s";
        return I18n.get("menu.ucdmrpg.worlds.played", time);
    }

    private void row(GuiGraphicsExtractor g, Font font, WorldEntry world, int x, int y, int w, int h, boolean selected,
                     boolean hover) {
        int shift = selected ? 4 : hover ? 2 : 0;
        x += shift;
        w -= shift;
        int rankBox = h;
        int nameWidth = w - rankBox - 3;
        int accent = selected ? UiKit.GOLD : hover ? UiKit.PAPER : 0x6E6478;
        g.fill(x + 2, y + 2, x + w + 2, y + h + 2, selected ? 0xFF5A4410 : 0xFF0B070E);
        g.fill(x, y, x + w, y + h, 0xFF000000 | accent);
        banner(g, world, x + 1, y + 1, nameWidth, h - 2);
        // escurece a foto para o texto ficar legível
        g.fill(x + 1, y + 1, x + 1 + nameWidth, y + h - 1, selected || hover ? 0x80000000 : 0xB0000000);
        g.fill(x + nameWidth + 2, y + 1, x + w - 1, y + h - 1, 0xFF241A2E);
        if (selected) {
            // lingueta vermelha na ponta, como a seleção do menu principal
            g.fill(x - 4, y, x, y + h, 0xFF000000 | UiKit.RED);
        }

        int tx = x + 7;
        g.pose().pushMatrix();
        g.pose().translate(tx, y + 6);
        g.pose().scale(0.75f, 0.75f);
        g.text(font, Caps.of(playTime(world)), 0, 0, 0xFFFFD66A, true);
        g.pose().popMatrix();
        g.text(font, font.plainSubstrByWidth(world.summary.getLevelName(), nameWidth - 14), tx, y + 18, 0xFFFFFFFF, true);

        float bob = hover || selected ? Mth.sin((Util.getMillis() % 100_000) / 120f) * 1.5f : 0;
        rankIcon(g, world.rank, x + nameWidth + 2 + (rankBox - 24) / 2, y + (h - 24) / 2 + Math.round(bob), 24);
    }

    private void details(GuiGraphicsExtractor g, Font font, float seconds, float delta, int mouseX, int mouseY) {
        int x = detailsX();
        int w = getRight() - x;
        // o quadro desliza da direita ao abrir
        float in = UiKit.easeOutBack(Mth.clamp((seconds - 0.15f) / 0.4f, 0, 1));
        int slide = Math.round((1 - in) * 50);
        g.pose().pushMatrix();
        g.pose().translate(slide, 0);
        box(g, x, listTop(), w, listBottom() - listTop(), UiKit.RUNE);
        if (this.worlds.isEmpty()) {
            g.pose().popMatrix();
            return;
        }
        WorldEntry world = this.worlds.get(this.selected);
        int inner = w - 16;
        int bannerH = Mth.clamp((listBottom() - listTop()) / 7, 26, 46);
        banner(g, world, x + 8, listTop() + 8, inner, bannerH);
        g.fill(x + 8, listTop() + 8 + bannerH - 20, x + 8 + inner, listTop() + 8 + bannerH, 0xA0000000);
        g.text(font, font.plainSubstrByWidth(world.summary.getLevelName(), inner - 8), x + 13,
                listTop() + 8 + bannerH - 16, 0xFFFFFFFF, true);
        int y = listTop() + 14 + bannerH;
        g.enableScissor(x + 4, y - 2, x + w - 4, button(0)[1] - 2);
        // linha de dados: modo de jogo, tempo e ranque
        String mode = world.summary.getGameMode().getShortDisplayName().getString();
        int cx = x + 8;
        cx += chip(g, font, mode, cx, y, UiKit.RUNE) + 4;
        cx += chip(g, font, playTime(world), cx, y, UiKit.GOLD) + 4;
        rankIcon(g, world.rank, cx, y - 2, 14);
        g.text(font, Caps.of(I18n.get(world.rank.translationKey())), cx + 16, y + 2, 0xFFFFFFFF, true);
        String date = DATE.format(Instant.ofEpochMilli(world.summary.getLastPlayed()).atZone(ZoneId.systemDefault()));
        g.text(font, Caps.of(I18n.get("menu.ucdmrpg.worlds.last", date)), x + 8, y + 15, 0xFF9A8EA6, true);

        int cardY = y + 28;
        int cardBottom = button(0)[1] - 6;
        if (cardBottom - cardY > 60) {
            this.card.draw(g, font, world.hero, x + 8, cardY, inner, cardBottom - cardY, seconds, delta);
        }
        g.disableScissor();
        g.pose().popMatrix();
    }

    /** pílula pequena com texto; devolve a largura. */
    private static int chip(GuiGraphicsExtractor g, Font font, String text, int x, int y, int color) {
        int w = font.width(Caps.of(text)) + 10;
        UiKit.polygon(g, UiKit.slanted(x + 1, y + 1, w, 11, 3), UiKit.solid(HudStyle.shade(color, -0.7f)));
        UiKit.polygon(g, UiKit.slanted(x, y, w, 11, 3), UiKit.solid(HudStyle.shade(color, -0.25f)));
        g.text(font, Caps.of(text), x + 5, y + 2, 0xFFFFFFFF, true);
        return w;
    }

    // ------------------------------------------------------------------ interação

    private void play() {
        if (this.worlds.isEmpty()) {
            return;
        }
        WorldEntry world = this.worlds.get(this.selected);
        Minecraft minecraft = Minecraft.getInstance();
        if (world.summary.primaryActionActive()) {
            minecraft.createWorldOpenFlows().openWorld(world.summary.getLevelId(),
                    () -> minecraft.gui.setScreen(this.owner));
        } else {
            manage();
        }
    }

    private void manage() {
        vanillaList = new SelectWorldScreen(this.owner);
        Minecraft.getInstance().gui.setScreen(vanillaList);
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        if (this.split && this.card.overDoll(mx - 0, my)) {
            this.draggingDoll = true;
            this.card.press(true);
            return;
        }
        if (!this.worlds.isEmpty()) {
            for (int i = 0; i < 2; i++) {
                if (inside(button(i), mx, my)) {
                    MenuDraw.sound(SoundEvents.UI_BUTTON_CLICK.value(), 1f, 1f);
                    if (i == 0) {
                        play();
                    } else {
                        manage();
                    }
                    return;
                }
            }
        }
        int row = rowAt(mx, my);
        if (row < 0) {
            return;
        }
        long now = Util.getMillis();
        boolean again = row == this.selected && now - this.lastClick < 400;
        this.selected = row;
        this.lastClick = now;
        MenuDraw.sound(SoundEvents.UI_BUTTON_CLICK.value(), again ? 1.2f : 1f, 0.8f);
        if (again) {
            play();
        }
    }

    @Override
    protected void onDrag(MouseButtonEvent event, double dragX, double dragY) {
        if (this.draggingDoll) {
            this.card.drag(dragX);
        }
    }

    @Override
    public void onRelease(MouseButtonEvent event) {
        if (this.draggingDoll) {
            this.draggingDoll = false;
            this.card.press(false);
        }
    }

    @Override
    public void playDownSound(net.minecraft.client.sounds.SoundManager soundManager) {
        // o som é tocado só quando o clique acerta algo
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!isMouseOver(mouseX, mouseY)) {
            return false;
        }
        float max = Math.max(0, this.worlds.size() * ROW + 6 - (listBottom() - listTop()));
        this.target = Mth.clamp(this.target - (float) scrollY * ROW / 2f, 0, max);
        return true;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
