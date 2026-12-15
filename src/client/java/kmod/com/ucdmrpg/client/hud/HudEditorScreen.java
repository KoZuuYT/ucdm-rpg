package kmod.com.ucdmrpg.client.hud;

import com.mojang.blaze3d.platform.InputConstants;
import kmod.com.ucdmrpg.client.Keys;
import kmod.com.ucdmrpg.client.menu.MenuDraw;
import kmod.com.ucdmrpg.client.ui.Caps;
import kmod.com.ucdmrpg.client.ui.UiKit;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * Personalização do HUD: arrastar move, o quadrado do canto (ou a roda do mouse) muda o tamanho, a bolinha de cima
 * (ou Shift + roda) gira. O painel do meio salva e aplica presets e restaura o padrão.
 */
public class HudEditorScreen extends Screen {
    private static final int PANEL_W = 214;
    private static final int PANEL_H = 188;
    private static final int PRESETS_SHOWN = 4;

    private enum Drag { NONE, MOVE, SCALE, ROTATE, PANEL }

    private record Button(float x, float y, float w, float h, String label, int color, Runnable action) {
    }

    private final List<Button> buttons = new ArrayList<>();
    private Piece selected;
    private Piece hovered;
    private Drag drag = Drag.NONE;
    private float grabX;
    private float grabY;
    private float startScale;
    private float startDistance;
    private float panelDx;
    private float panelDy;
    private int overButton = -1;
    private boolean knobBelow;
    private EditBox name;

    public HudEditorScreen() {
        super(Component.translatable("hud.ucdmrpg.editor.title"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int panelX() {
        return Mth.clamp(Math.round((this.width - PANEL_W) / 2f + this.panelDx), 0, Math.max(0, this.width - PANEL_W));
    }

    private int panelY() {
        return Mth.clamp(Math.round((this.height - PANEL_H) / 2f - 16 + this.panelDy), 0,
                Math.max(0, this.height - PANEL_H));
    }

    @Override
    protected void init() {
        String old = this.name == null ? "" : this.name.getValue();
        this.name = new EditBox(this.font, 0, 0, PANEL_W - 76, 16, Component.translatable("hud.ucdmrpg.editor.name"));
        this.name.setMaxLength(20);
        this.name.setValue(old);
        this.name.setHint(Caps.of(I18n.get("hud.ucdmrpg.editor.name")));
        addRenderableWidget(this.name);
    }

    @Override
    public void onClose() {
        HudConfig.save();
        MenuDraw.sound(SoundEvents.BOOK_PAGE_TURN, 0.8f, 1f);
        super.onClose();
    }

    // ------------------------------------------------------------------ geometria

    private float guiScale() {
        return this.minecraft.getWindow().getGuiScale();
    }

    /** ponto do mouse no espaço da peça (0..largura, 0..altura). */
    private float[] local(Piece piece, double mouseX, double mouseY) {
        RpgHud.Spot spot = RpgHud.spot(piece);
        float dx = (float) mouseX * guiScale() - spot.x();
        float dy = (float) mouseY * guiScale() - spot.y();
        float angle = -spot.rotation() * Mth.DEG_TO_RAD;
        float x = dx * Mth.cos(angle) - dy * Mth.sin(angle);
        float y = dx * Mth.sin(angle) + dy * Mth.cos(angle);
        return new float[]{x / spot.px() + piece.width / 2, y / spot.px() + piece.height / 2};
    }

    /** ponto (em coordenadas da tela da interface) de um lugar da peça. */
    private float[] world(Piece piece, float lx, float ly) {
        RpgHud.Spot spot = RpgHud.spot(piece);
        float x = (lx - piece.width / 2) * spot.px();
        float y = (ly - piece.height / 2) * spot.px();
        float angle = spot.rotation() * Mth.DEG_TO_RAD;
        return new float[]{(spot.x() + x * Mth.cos(angle) - y * Mth.sin(angle)) / guiScale(),
                (spot.y() + x * Mth.sin(angle) + y * Mth.cos(angle)) / guiScale()};
    }

    private Piece pieceAt(double mouseX, double mouseY) {
        Piece best = null;
        float area = Float.MAX_VALUE;
        for (Piece piece : Piece.values()) {
            float[] p = local(piece, mouseX, mouseY);
            if (p[0] >= 0 && p[1] >= 0 && p[0] <= piece.width && p[1] <= piece.height
                    && piece.width * piece.height < area) {
                best = piece;
                area = piece.width * piece.height;
            }
        }
        return best;
    }

    private float[] scaleHandle(Piece piece) {
        return world(piece, piece.width, piece.height);
    }

    private float[] rotateHandle(Piece piece) {
        float px = RpgHud.spot(piece).px();
        float gap = 12 * guiScale() / px;
        return world(piece, piece.width / 2, rotateBelow(piece) ? piece.height + gap : -gap);
    }

    /** perto do topo da tela a bolinha de girar passa para baixo da peça. */
    private boolean rotateBelow(Piece piece) {
        return world(piece, piece.width / 2, 0)[1] < 18;
    }

    private static boolean near(float[] point, double x, double y) {
        return Math.abs(point[0] - x) <= 6 && Math.abs(point[1] - y) <= 6;
    }

    private boolean overPanel(double x, double y) {
        return x >= panelX() && x < panelX() + PANEL_W && y >= panelY() && y < panelY() + PANEL_H;
    }

    /** move a peça para um centro em pixels reais, prendendo-a ao canto mais próximo da tela. */
    private void moveTo(Piece piece, float x, float y) {
        var window = this.minecraft.getWindow();
        HudConfig.Place place = HudConfig.current().of(piece);
        float unit = RpgHud.unit() * piece.base();
        float px = RpgHud.spot(piece).px();
        x = Mth.clamp(x, 0, window.getWidth());
        y = Mth.clamp(y, 0, window.getHeight());
        // gruda no meio da tela quando passa perto
        if (Math.abs(x - window.getWidth() / 2f) < 4 * unit) {
            x = window.getWidth() / 2f;
        }
        place.anchorX = x < window.getWidth() / 3f ? 0 : x > window.getWidth() * 2 / 3f ? 1 : 0.5f;
        place.anchorY = y < window.getHeight() / 3f ? 0 : y > window.getHeight() * 2 / 3f ? 1 : 0.5f;
        place.x = (x - place.anchorX * window.getWidth() + (place.anchorX - 0.5f) * piece.width * px) / unit;
        place.y = (y - place.anchorY * window.getHeight() + (place.anchorY - 0.5f) * piece.height * px) / unit;
    }

    /** muda o tamanho ou o giro sem deixar o centro sair do lugar. */
    private void transform(Piece piece, float scale, float rotation) {
        RpgHud.Spot before = RpgHud.spot(piece);
        HudConfig.Place place = HudConfig.current().of(piece);
        place.scale = HudConfig.clampScale(scale);
        place.rotation = Mth.wrapDegrees(rotation);
        moveTo(piece, before.x(), before.y());
    }

    // ------------------------------------------------------------------ interação

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double x = event.x();
        double y = event.y();
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            if (this.selected != null && !overPanel(x, y)) {
                if (near(scaleHandle(this.selected), x, y)) {
                    RpgHud.Spot spot = RpgHud.spot(this.selected);
                    this.drag = Drag.SCALE;
                    this.startScale = HudConfig.current().of(this.selected).scale;
                    this.startDistance = Math.max(8, (float) Math.hypot(x * guiScale() - spot.x(),
                            y * guiScale() - spot.y()));
                    return true;
                }
                if (near(rotateHandle(this.selected), x, y)) {
                    this.drag = Drag.ROTATE;
                    this.knobBelow = rotateBelow(this.selected);
                    return true;
                }
            }
            if (overPanel(x, y)) {
                for (Button button : this.buttons) {
                    if (x >= button.x && x < button.x + button.w && y >= button.y && y < button.y + button.h) {
                        MenuDraw.sound(SoundEvents.UI_BUTTON_CLICK.value(), 1f, 0.8f);
                        button.action.run();
                        return true;
                    }
                }
                if (y < panelY() + 18) {
                    this.drag = Drag.PANEL;
                    this.grabX = (float) x - this.panelDx;
                    this.grabY = (float) y - this.panelDy;
                    return true;
                }
                return super.mouseClicked(event, doubleClick);
            }
        }
        Piece piece = pieceAt(x, y);
        if (piece != this.selected && piece != null) {
            MenuDraw.sound(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1.3f, 0.7f);
        }
        this.selected = piece;
        setFocused(null);
        if (piece == null) {
            return true;
        }
        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
            HudConfig.current().reset(piece);
            MenuDraw.sound(SoundEvents.GRINDSTONE_USE, 1.6f, 0.4f);
            return true;
        }
        RpgHud.Spot spot = RpgHud.spot(piece);
        this.drag = Drag.MOVE;
        this.grabX = (float) x * guiScale() - spot.x();
        this.grabY = (float) y * guiScale() - spot.y();
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        double x = event.x();
        double y = event.y();
        switch (this.drag) {
            case PANEL -> {
                this.panelDx = (float) x - this.grabX;
                this.panelDy = (float) y - this.grabY;
                return true;
            }
            case MOVE -> moveTo(this.selected, (float) x * guiScale() - this.grabX,
                    (float) y * guiScale() - this.grabY);
            case SCALE -> {
                RpgHud.Spot spot = RpgHud.spot(this.selected);
                float distance = (float) Math.hypot(x * guiScale() - spot.x(), y * guiScale() - spot.y());
                transform(this.selected, this.startScale * distance / this.startDistance, spot.rotation());
            }
            case ROTATE -> {
                RpgHud.Spot spot = RpgHud.spot(this.selected);
                float angle = (float) Math.atan2(y * guiScale() - spot.y(), x * guiScale() - spot.x())
                        * Mth.RAD_TO_DEG + (this.knobBelow ? -90 : 90);
                // de 15 em 15 graus; com Shift, livre
                if (!this.minecraft.hasShiftDown()) {
                    angle = Math.round(angle / 15) * 15;
                }
                transform(this.selected, HudConfig.current().of(this.selected).scale, angle);
            }
            default -> {
                return super.mouseDragged(event, dragX, dragY);
            }
        }
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.drag != Drag.NONE) {
            if (this.drag != Drag.PANEL) {
                HudConfig.save();
                MenuDraw.sound(SoundEvents.ITEM_FRAME_ADD_ITEM, 1.2f, 0.6f);
            }
            this.drag = Drag.NONE;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        Piece piece = overPanel(mouseX, mouseY) ? null : pieceAt(mouseX, mouseY);
        if (piece == null) {
            piece = this.selected;
        }
        if (piece == null) {
            return false;
        }
        this.selected = piece;
        double amount = scrollY != 0 ? scrollY : scrollX;
        HudConfig.Place place = HudConfig.current().of(piece);
        if (this.minecraft.hasShiftDown()) {
            transform(piece, place.scale, place.rotation + (amount > 0 ? 5 : -5));
        } else {
            transform(piece, place.scale + (amount > 0 ? 0.05f : -0.05f), place.rotation);
        }
        MenuDraw.sound(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1.1f + place.scale * 0.4f, 0.4f);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.name.isFocused()) {
            if (event.key() == InputConstants.KEY_RETURN) {
                savePreset();
                return true;
            }
            return super.keyPressed(event);
        }
        if (Keys.HUD.matches(event)) {
            onClose();
            return true;
        }
        if (this.selected != null) {
            int step = this.minecraft.hasShiftDown() ? 10 : 1;
            int dx = event.key() == InputConstants.KEY_LEFT ? -step : event.key() == InputConstants.KEY_RIGHT ? step : 0;
            int dy = event.key() == InputConstants.KEY_UP ? -step : event.key() == InputConstants.KEY_DOWN ? step : 0;
            if (dx != 0 || dy != 0) {
                RpgHud.Spot spot = RpgHud.spot(this.selected);
                moveTo(this.selected, spot.x() + dx * RpgHud.unit(), spot.y() + dy * RpgHud.unit());
                HudConfig.save();
                return true;
            }
        }
        return super.keyPressed(event);
    }

    private void savePreset() {
        String value = this.name.getValue().trim();
        if (value.isEmpty()) {
            value = I18n.get("hud.ucdmrpg.editor.preset", HudConfig.presets().size() + 1);
        }
        HudConfig.savePreset(value);
        this.name.setValue("");
        setFocused(null);
        MenuDraw.sound(SoundEvents.ENCHANTMENT_TABLE_USE, 1.4f, 0.6f);
    }

    // ------------------------------------------------------------------ desenho

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        // o jogo continua visível
    }

    private void outline(GuiGraphicsExtractor g, Piece piece, int color, float width) {
        float[][] c = {world(piece, 0, 0), world(piece, piece.width, 0), world(piece, piece.width, piece.height),
                world(piece, 0, piece.height)};
        for (int i = 0; i < 4; i++) {
            float[] a = c[i];
            float[] b = c[(i + 1) % 4];
            UiKit.line(g, a[0], a[1], b[0], b[1], width, color);
        }
    }

    private void label(GuiGraphicsExtractor g, String value, float x, float y, int color, boolean centre) {
        g.text(this.font, Caps.of(value), Math.round(centre ? x - Caps.width(value) / 2f : x), Math.round(y),
                0xFF000000 | color, true);
    }

    private void button(GuiGraphicsExtractor g, float x, float y, float w, String label, int color, int mouseX,
                        int mouseY, Runnable action) {
        boolean over = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 15;
        if (over && this.overButton != this.buttons.size()) {
            this.overButton = this.buttons.size();
            MenuDraw.sound(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1.45f, 0.3f);
        }
        this.buttons.add(new Button(x, y, w, 15, label, color, action));
        HudStyle.plate(g, x, y, w, 15, 2, over ? UiKit.PAPER : color);
        if (over) {
            HudStyle.gradient(g, x + 1, y + 1, w - 2, 13, 2, UiKit.solid(color), UiKit.solid(HudStyle.shade(color, -0.5f)));
        }
        label(g, label, x + w / 2 + 1, y + 4, UiKit.PAPER, true);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, 0x50000000);
        // guia do meio
        g.fill(this.width / 2, 0, this.width / 2 + 1, this.height, this.drag == Drag.MOVE ? 0x80FFD66A : 0x20FFFFFF);
        RpgHud.render(g, true);
        g.nextStratum();

        this.hovered = overPanel(mouseX, mouseY) ? null : pieceAt(mouseX, mouseY);
        for (Piece piece : Piece.values()) {
            if (piece != this.selected) {
                outline(g, piece, piece == this.hovered ? 0xE0FFFFFF : 0x50FFFFFF, piece == this.hovered ? 1.2f : 0.7f);
            }
        }
        if (this.selected != null) {
            outline(g, this.selected, UiKit.solid(UiKit.GOLD), 1.5f);
            float[] corner = scaleHandle(this.selected);
            float[] top = world(this.selected, this.selected.width / 2, rotateBelow(this.selected) ? this.selected.height : 0);
            float[] knob = rotateHandle(this.selected);
            UiKit.line(g, top[0], top[1], knob[0], knob[1], 1, UiKit.solid(UiKit.GOLD));
            HudStyle.diamond(g, corner[0], corner[1], 6, UiKit.solid(UiKit.INK), UiKit.solid(UiKit.INK));
            HudStyle.diamond(g, corner[0], corner[1], 4.5f, UiKit.solid(0xFFF2C0), UiKit.solid(UiKit.GOLD));
            UiKit.polygon(g, HudStyle.octagon(knob[0], knob[1], 5.5f), UiKit.solid(UiKit.INK));
            UiKit.polygon(g, HudStyle.octagon(knob[0], knob[1], 4), UiKit.solid(UiKit.RUNE));
        }
        g.nextStratum();
        panel(g, mouseX, mouseY);
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    private void panel(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        this.buttons.clear();
        float x = panelX();
        float y = panelY();
        HudStyle.plate(g, x, y, PANEL_W - 3, PANEL_H, 3, 0x8C7E98);
        UiKit.ribbon(g, x + 8, y + 4, PANEL_W - 24, 12, 0.2f);
        label(g, this.title.getString(), x + PANEL_W / 2f, y + 6, UiKit.PAPER, true);

        float row = y + 22;
        label(g, this.selected == null ? I18n.get("hud.ucdmrpg.editor.pick")
                : I18n.get("hud.ucdmrpg.piece." + this.selected.id()), x + 8, row, UiKit.GOLD, false);
        row += 12;
        if (this.selected != null) {
            Piece piece = this.selected;
            HudConfig.Place place = HudConfig.current().of(piece);
            label(g, I18n.get("hud.ucdmrpg.editor.values", Math.round(place.scale * 100), Math.round(place.rotation)),
                    x + 8, row + 4, UiKit.MUTED, false);
            button(g, x + 104, row, 22, "-", 0x8C7E98, mouseX, mouseY,
                    () -> change(piece, -0.05f, 0));
            button(g, x + 129, row, 22, "+", 0x8C7E98, mouseX, mouseY, () -> change(piece, 0.05f, 0));
            button(g, x + 154, row, 26, "<°", UiKit.RUNE, mouseX, mouseY, () -> change(piece, 0, -15));
            button(g, x + 183, row, 22, "°>", UiKit.RUNE, mouseX, mouseY, () -> change(piece, 0, 15));
            row += 18;
            button(g, x + 8, row, 96, I18n.get(place.visible ? "hud.ucdmrpg.editor.hide" : "hud.ucdmrpg.editor.show"),
                    0x8C7E98, mouseX, mouseY, () -> {
                        place.visible = !place.visible;
                        HudConfig.save();
                    });
            button(g, x + 108, row, 97, I18n.get("hud.ucdmrpg.editor.reset_one"), 0x8C7E98, mouseX, mouseY, () -> {
                HudConfig.current().reset(piece);
                HudConfig.save();
            });
        } else {
            label(g, I18n.get("hud.ucdmrpg.editor.help1"), x + 8, row, UiKit.MUTED, false);
            label(g, I18n.get("hud.ucdmrpg.editor.help2"), x + 8, row + 11, UiKit.MUTED, false);
            label(g, I18n.get("hud.ucdmrpg.editor.help3"), x + 8, row + 22, UiKit.MUTED, false);
        }

        row = y + 74;
        HudConfig.Layout layout = HudConfig.current();
        label(g, I18n.get("hud.ucdmrpg.editor.size", Math.round(layout.size * 100)), x + 8, row + 4, UiKit.PAPER, false);
        button(g, x + 154, row, 26, "-", 0x8C7E98, mouseX, mouseY, () -> resize(-0.1f));
        button(g, x + 183, row, 22, "+", 0x8C7E98, mouseX, mouseY, () -> resize(0.1f));

        row += 21;
        this.name.setX(Math.round(x + 9));
        this.name.setY(Math.round(row));
        button(g, x + PANEL_W - 64, row, 55, I18n.get("hud.ucdmrpg.editor.save"), 0x4E9A3E, mouseX, mouseY,
                this::savePreset);
        row += 20;
        int shown = 0;
        List<String> names = new ArrayList<>(HudConfig.presets().keySet());
        // os mais novos primeiro
        for (int i = names.size() - 1; i >= 0 && shown < PRESETS_SHOWN; i--, shown++) {
            String preset = names.get(i);
            button(g, x + 8, row + shown * 16, 172, preset, 0x5A3E86, mouseX, mouseY,
                    () -> HudConfig.usePreset(preset));
            button(g, x + 183, row + shown * 16, 22, "x", UiKit.RED, mouseX, mouseY,
                    () -> HudConfig.deletePreset(preset));
        }
        if (names.isEmpty()) {
            label(g, I18n.get("hud.ucdmrpg.editor.no_presets"), x + 8, row + 4, UiKit.MUTED, false);
        }

        float bottom = y + PANEL_H - 19;
        button(g, x + 8, bottom, 120, I18n.get("hud.ucdmrpg.editor.reset_all"), UiKit.RED, mouseX, mouseY,
                HudConfig::resetAll);
        button(g, x + 132, bottom, 73, I18n.get("hud.ucdmrpg.editor.done"), 0x4E9A3E, mouseX, mouseY, this::onClose);
        if (this.buttons.stream().noneMatch(b -> mouseX >= b.x && mouseX < b.x + b.w && mouseY >= b.y
                && mouseY < b.y + b.h)) {
            this.overButton = -1;
        }
    }

    private void change(Piece piece, float scale, float rotation) {
        HudConfig.Place place = HudConfig.current().of(piece);
        transform(piece, place.scale + scale, place.rotation + rotation);
        HudConfig.save();
    }

    private void resize(float amount) {
        HudConfig.Layout layout = HudConfig.current();
        layout.size = Mth.clamp(Math.round((layout.size + amount) * 10) / 10f, 0.6f, 1.6f);
        HudConfig.save();
    }
}
