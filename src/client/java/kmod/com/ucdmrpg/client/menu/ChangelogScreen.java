package kmod.com.ucdmrpg.client.menu;

import kmod.com.ucdmrpg.client.ui.Caps;
import com.mojang.blaze3d.platform.InputConstants;
import kmod.com.ucdmrpg.UcdmRpg;
import kmod.com.ucdmrpg.menu.MenuLayout;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Novidades de cada versão (o mesmo CHANGELOG.md do projeto). */
public class ChangelogScreen extends Screen {
    private record Line(String text, int color, int indent) {
    }

    private final Screen parent;
    private final List<String> source = new ArrayList<>();
    private float scroll;
    private float target;
    private float maxScroll;
    private boolean overBack;

    public ChangelogScreen(Screen parent) {
        super(Component.translatable("menu.ucdmrpg.news"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.source.clear();
        var resource = this.minecraft.getResourceManager().getResource(UcdmRpg.id("changelog.md"));
        if (resource.isPresent()) {
            try (BufferedReader reader = resource.get().openAsReader()) {
                reader.lines().forEach(this.source::add);
            } catch (IOException e) {
                this.source.add(Component.translatable("menu.ucdmrpg.news_error").getString());
            }
        }
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.parent);
    }

    private List<Line> wrap(int width) {
        List<Line> lines = new ArrayList<>();
        for (String raw : this.source) {
            if (raw.startsWith("# ") || raw.startsWith("<!--") || raw.startsWith("Mudanças de cada")) {
                continue;
            }
            int color = 0xFFE8E2E0;
            int indent = 0;
            String text = raw.replace("**", "").replace("`", "");
            if (text.startsWith("## ")) {
                color = 0xFFFFD96A;
                text = text.substring(3);
            } else if (text.startsWith("- ")) {
                indent = 10;
                text = "• " + text.substring(2);
            }
            if (text.isBlank()) {
                lines.add(new Line("", color, 0));
                continue;
            }
            StringBuilder line = new StringBuilder();
            for (String word : text.split(" ")) {
                String candidate = line.isEmpty() ? word : line + " " + word;
                if (Caps.width(candidate) > width - indent && !line.isEmpty()) {
                    lines.add(new Line(line.toString(), color, indent));
                    line = new StringBuilder(word);
                } else {
                    line = new StringBuilder(candidate);
                }
            }
            lines.add(new Line(line.toString(), color, indent));
        }
        return lines;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        MenuLayout l = MenuLayout.of(this.minecraft.getWindow().getWidth(), this.minecraft.getWindow().getHeight());
        MenuDraw.begin(g);
        MenuTheme.checker(g, l);
        MenuTheme.frame(g, l);
        MenuDraw.end(g);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        MenuLayout l = MenuLayout.of(this.minecraft.getWindow().getWidth(), this.minecraft.getWindow().getHeight());
        int scale = this.minecraft.getWindow().getGuiScale();
        // letras em múltiplos inteiros para ficarem nítidas
        int px = Math.max(1, l.height() / 360);
        int panelW = Math.min(Math.round(l.width() * 0.72f), 520 * px);
        int x0 = (l.width() - panelW) / 2;
        int y0 = Math.round(l.size(430));
        int y1 = l.height() - Math.round(l.size(420));
        this.scroll = Mth.lerp(0.25f, this.scroll, this.target);

        MenuDraw.begin(g);
        float tp = l.size(22);
        String title = this.title.getString();
        MenuText.draw(g, title, (l.width() - MenuText.width(title, tp)) / 2, l.size(205), tp, 1f, 0xFFE08A);
        g.fill(x0 - 3, y0 - 3, x0 + panelW + 3, y1 + 3, 0xFFFFFFFF);
        g.fill(x0, y0, x0 + panelW, y1, 0xF0141018);

        int textW = panelW / px - 24;
        List<Line> lines = wrap(textW);
        int lineH = 12;
        this.maxScroll = Math.max(0, lines.size() * lineH + 16 - (y1 - y0) / (float) px);
        g.enableScissor(x0, y0, x0 + panelW, y1);
        g.pose().pushMatrix();
        g.pose().translate(x0 + 12 * px, y0 + 8 * px - this.scroll * px);
        g.pose().scale(px, px);
        for (int i = 0; i < lines.size(); i++) {
            Line line = lines.get(i);
            g.text(this.font, Caps.of(line.text()), line.indent(), i * lineH, line.color(), true);
        }
        g.pose().popMatrix();
        g.disableScissor();

        String back = Component.translatable("menu.ucdmrpg.back").getString();
        float bp = l.size(13);
        float bx = (l.width() - MenuText.width(back, bp)) / 2;
        float by = l.height() - l.size(320);
        double mx = mouseX * (double) scale;
        double my = mouseY * (double) scale;
        boolean over = mx > bx - l.size(60) && mx < bx + MenuText.width(back, bp) + l.size(60)
                && my > by - l.size(30) && my < by + bp * 9 + l.size(30);
        if (over && !this.overBack) {
            MenuDraw.sound(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1.2f, 0.55f);
        }
        this.overBack = over;
        MenuText.draw(g, over ? "> " + back + " <" : back, over ? bx - MenuText.width("> ", bp) : bx, by, bp, 1f,
                over ? 0xFFE08A : 0xD2C6C2);
        MenuDraw.end(g);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        this.target = Mth.clamp(this.target - (float) scrollY * 24, 0, this.maxScroll);
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && this.overBack) {
            MenuDraw.sound(SoundEvents.UI_BUTTON_CLICK.value(), 1f, 1f);
            onClose();
            return true;
        }
        return false;
    }
}
