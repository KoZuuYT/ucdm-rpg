package kmod.com.ucdmrpg.client.menu;

import kmod.com.ucdmrpg.client.ui.Caps;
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
        g.text(font, Caps.of(I18n.get("menu.ucdmrpg.worlds")), x + 2, getY() + 3, 0xFFFFE08A, true);

        box(g, x, listTop(), this.listWidth, listBottom() - listTop());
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
                row(g, font, this.worlds.get(i), x + 3, y, this.listWidth - 6, ROW - 3, i == this.selected, i == hover);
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
            details(g, font);
        }
        int over = -1;
        if (!this.worlds.isEmpty()) {
            String[] labels = {"menu.ucdmrpg.worlds.play", "menu.ucdmrpg.worlds.manage"};
            for (int i = 0; i < labels.length; i++) {
                int[] r = button(i);
                boolean on = inside(r, mouseX, mouseY);
                over = on ? i : over;
                g.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace(on
                        ? "widget/button_highlighted" : "widget/button"), r[0], r[1], r[2], r[3]);
                g.centeredText(font, Caps.of(I18n.get(labels[i])), r[0] + r[2] / 2, r[1] + 6, 0xFFFFFFFF);
            }
        }
        if (over != this.overButton && over >= 0) {
            MenuDraw.sound(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1.25f, 0.4f);
        }
        this.overButton = over;
    }

    private static void box(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFFC9C2C8);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, 0xF018131E);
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
        int rankBox = h;
        int nameWidth = w - rankBox - 3;
        g.fill(x, y, x + w, y + h, selected ? 0xFFFFD66A : hover ? 0xFFFFFFFF : 0xFF6E6478);
        banner(g, world, x + 1, y + 1, nameWidth, h - 2);
        // escurece a foto para o texto ficar legível
        g.fill(x + 1, y + 1, x + 1 + nameWidth, y + h - 1, selected || hover ? 0x90000000 : 0xB0000000);
        g.fill(x + nameWidth + 2, y + 1, x + w - 1, y + h - 1, 0xFF241A2E);

        int tx = x + 6;
        g.pose().pushMatrix();
        g.pose().translate(tx, y + 6);
        g.pose().scale(0.75f, 0.75f);
        g.text(font, Caps.of(playTime(world)), 0, 0, 0xFFFFD66A, true);
        g.pose().popMatrix();
        g.text(font, font.plainSubstrByWidth(world.summary.getLevelName(), nameWidth - 12), tx, y + 18, 0xFFFFFFFF, true);

        float bob = hover ? Mth.sin((Util.getMillis() % 100_000) / 120f) * 1.5f : 0;
        rankIcon(g, world.rank, x + nameWidth + 2 + (rankBox - 24) / 2, y + (h - 24) / 2 + Math.round(bob), 24);
    }

    private void details(GuiGraphicsExtractor g, Font font) {
        int x = detailsX();
        int w = getRight() - x;
        box(g, x, listTop(), w, listBottom() - listTop());
        if (this.worlds.isEmpty()) {
            return;
        }
        WorldEntry world = this.worlds.get(this.selected);
        int inner = w - 16;
        int bannerH = Mth.clamp((listBottom() - listTop()) - 150, 30, inner);
        banner(g, world, x + 8, listTop() + 8, inner, bannerH);
        int y = listTop() + 14 + bannerH;
        g.enableScissor(x + 4, y - 2, x + w - 4, button(0)[1] - 2);
        g.text(font, font.plainSubstrByWidth(world.summary.getLevelName(), inner), x + 8, y, 0xFFFFFFFF, true);
        g.text(font, world.summary.getGameMode().getShortDisplayName(), x + 8, y + 13, 0xFFC184FF, true);
        g.text(font, Caps.of(playTime(world)), x + 8, y + 26, 0xFFFFD66A, true);
        String date = DATE.format(Instant.ofEpochMilli(world.summary.getLastPlayed()).atZone(ZoneId.systemDefault()));
        int line = 0;
        for (var part : font.split(Caps.of(Component.translatable("menu.ucdmrpg.worlds.last", date)), inner)) {
            g.text(font, part, x + 8, y + 39 + line++ * 10, 0xFFBDB4C2, true);
        }
        int ry = y + 41 + line * 10;
        rankIcon(g, world.rank, x + 8, ry, 16);
        g.text(font, Caps.of(I18n.get("menu.ucdmrpg.worlds.rank", I18n.get(world.rank.translationKey()))), x + 28, ry + 4,
                0xFFFFFFFF, true);
        g.disableScissor();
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
