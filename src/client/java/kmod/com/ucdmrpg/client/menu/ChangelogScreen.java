package kmod.com.ucdmrpg.client.menu;

import com.mojang.blaze3d.platform.InputConstants;
import kmod.com.ucdmrpg.UcdmRpg;
import kmod.com.ucdmrpg.client.ui.Caps;
import kmod.com.ucdmrpg.client.ui.UiKit;
import kmod.com.ucdmrpg.menu.MenuLayout;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.io.BufferedReader;
import java.io.IOException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Novidades de cada versão (o mesmo CHANGELOG.md do projeto), organizadas por versão e por assunto: lista de versões
 * à esquerda, a versão aberta à direita, busca por texto e filtro por assunto.
 */
public class ChangelogScreen extends Screen {
    private record Bullet(String lead, String body) {
    }

    private record Entry(String version, String title, List<String> tags, List<Bullet> bullets, String haystack) {
    }

    private static final int[] PALETTE = {0xEE2D2A, 0x35D0C0, 0xC184FF, 0xFFB02E, 0x8FE06A, 0xFFD66A, 0x6CB4FF, 0xFF8CB0};

    private final Screen parent;
    private final List<Entry> entries = new ArrayList<>();
    private final List<String> tags = new ArrayList<>();
    private List<Entry> shown = new ArrayList<>();
    private String query = "";
    private String tag;
    private int selected;
    private float listScroll;
    private float listTarget;
    private float bodyScroll;
    private float bodyTarget;
    private float maxBody;
    private float maxList;
    private float time;
    private float switched;
    private boolean overBack;
    private int hoverRow = -1;
    private int hoverChip = -2;
    private final List<float[]> chipBoxes = new ArrayList<>();
    private final List<float[]> rowBoxes = new ArrayList<>();
    private float[] backBox = new float[4];

    public ChangelogScreen(Screen parent) {
        super(Component.translatable("menu.ucdmrpg.news"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.entries.clear();
        this.tags.clear();
        List<String> source = new ArrayList<>();
        var resource = this.minecraft.getResourceManager().getResource(UcdmRpg.id("changelog.md"));
        if (resource.isPresent()) {
            try (BufferedReader reader = resource.get().openAsReader()) {
                reader.lines().forEach(source::add);
            } catch (IOException e) {
                source.add("## ? — " + Component.translatable("menu.ucdmrpg.news_error").getString());
            }
        }
        parse(source);
        Set<String> all = new LinkedHashSet<>();
        this.entries.forEach(entry -> all.addAll(entry.tags));
        this.tags.addAll(all);
        refilter();
    }

    private void parse(List<String> lines) {
        String version = null;
        String title = "";
        List<String> tags = new ArrayList<>();
        List<Bullet> bullets = new ArrayList<>();
        for (String raw : lines) {
            if (raw.startsWith("## ")) {
                flush(version, title, tags, bullets);
                String head = raw.substring(3);
                int dash = head.indexOf('—');
                version = (dash < 0 ? head : head.substring(0, dash)).trim();
                title = dash < 0 ? "" : head.substring(dash + 1).trim();
                tags = new ArrayList<>();
                bullets = new ArrayList<>();
            } else if (raw.startsWith("<!-- tags:")) {
                for (String t : raw.substring(10).replace("-->", "").split(",")) {
                    if (!t.isBlank()) {
                        tags.add(t.trim().toLowerCase(Locale.ROOT));
                    }
                }
            } else if (raw.startsWith("- ") && version != null) {
                String text = raw.substring(2).replace("`", "");
                String lead = "";
                String body = text;
                if (text.startsWith("**")) {
                    int end = text.indexOf("**", 2);
                    if (end > 0) {
                        lead = text.substring(2, end).replaceAll("[:.]$", "").trim();
                        body = text.substring(end + 2).replaceFirst("^[:.]?\\s*", "");
                    }
                }
                bullets.add(new Bullet(lead, body.replace("**", "")));
            }
        }
        flush(version, title, tags, bullets);
    }

    private void flush(String version, String title, List<String> tags, List<Bullet> bullets) {
        if (version == null) {
            return;
        }
        StringBuilder all = new StringBuilder(version + " " + title + " " + String.join(" ", tags));
        for (Bullet bullet : bullets) {
            all.append(' ').append(bullet.lead).append(' ').append(bullet.body);
        }
        this.entries.add(new Entry(version, title, tags, bullets, plain(all.toString())));
    }

    private static String plain(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    private void refilter() {
        String needle = plain(this.query.trim());
        this.shown = new ArrayList<>();
        for (Entry entry : this.entries) {
            if ((this.tag == null || entry.tags.contains(this.tag)) && (needle.isEmpty() || entry.haystack.contains(needle))) {
                this.shown.add(entry);
            }
        }
        this.selected = Mth.clamp(this.selected, 0, Math.max(0, this.shown.size() - 1));
        this.listTarget = 0;
        this.bodyTarget = 0;
        this.switched = 0;
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.parent);
    }

    // ------------------------------------------------------------------ cores e ícones

    private static int color(String tag) {
        return PALETTE[Math.floorMod(tag.hashCode(), PALETTE.length)];
    }

    /** o item do assunto, ou vazio se o jogo ainda não liberou itens (antes de abrir um mundo). */
    private static ItemStack icon(String tag) {
        try {
            return item(tag);
        } catch (RuntimeException e) {
            return ItemStack.EMPTY;
        }
    }

    private static ItemStack item(String tag) {
        return new ItemStack(switch (tag) {
            case "combate" -> Items.DIAMOND_SWORD;
            case "pvp" -> Items.SHIELD;
            case "hud", "interface" -> Items.COMPASS;
            case "menu", "menus" -> Items.BOOK;
            case "habilidades", "poderes" -> Items.ENCHANTED_BOOK;
            case "correção", "correcao" -> Items.ANVIL;
            case "raças", "racas", "personagem" -> Items.PLAYER_HEAD;
            case "ciber", "cyber" -> Items.REDSTONE;
            case "colaboração", "colaboracao" -> Items.WRITABLE_BOOK;
            default -> Items.PAPER;
        });
    }

    // ------------------------------------------------------------------ desenho

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        MenuLayout l = MenuLayout.of(this.minecraft.getWindow().getWidth(), this.minecraft.getWindow().getHeight());
        MenuDraw.begin(g);
        MenuTheme.checker(g, l);
        // cunha diagonal vermelha atrás da lista, como a criação de mundo
        UiKit.polygon(g, new float[]{l.x(230), l.y(0), l.x(1500), l.y(0), l.x(1330), l.y(2160), l.x(60), l.y(2160)},
                0x30EE2D2A);
        MenuTheme.frame(g, l);
        MenuDraw.end(g);
    }

    private static float pop(float t, float delay) {
        return UiKit.easeOutBack(Mth.clamp((t - delay) / 0.4f, 0, 1));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        MenuLayout l = MenuLayout.of(this.minecraft.getWindow().getWidth(), this.minecraft.getWindow().getHeight());
        int scale = this.minecraft.getWindow().getGuiScale();
        double mx = mouseX * (double) scale;
        double my = mouseY * (double) scale;
        float delta = Math.min(0.1f, this.minecraft.getDeltaTracker().getRealtimeDeltaTicks() / 20f);
        this.time += delta;
        this.switched += delta;
        this.listScroll = Mth.lerp(0.25f, this.listScroll, this.listTarget);
        this.bodyScroll = Mth.lerp(0.25f, this.bodyScroll, this.bodyTarget);
        float u = l.size(1);
        int px = Math.max(1, l.height() / 360);

        MenuDraw.begin(g);
        // título que chega de cima com quique
        float tp = l.size(18);
        String title = this.title.getString();
        float drop = (1 - pop(this.time, 0f)) * -l.size(160);
        MenuText.draw(g, title, l.x(330), l.size(150) + drop, tp, 1f, 0xFFE08A);
        searchBox(g, l, u, px, mx, my);
        chips(g, l, u, px, mx, my);
        list(g, l, u, px, mx, my);
        detail(g, l, u, px);
        back(g, l, mx, my);
        MenuDraw.end(g);
    }

    private void searchBox(GuiGraphicsExtractor g, MenuLayout l, float u, int px, double mx, double my) {
        float in = pop(this.time, 0.12f);
        float x = l.x(2330) + (1 - in) * l.size(500);
        float y = l.size(170);
        float w = l.size(1180);
        float h = l.size(120);
        float slant = h * 0.3f;
        UiKit.polygon(g, UiKit.slanted(x + u * 14, y + u * 14, w, h, slant), UiKit.solid(UiKit.INK));
        UiKit.polygon(g, UiKit.slanted(x - u * 6, y - u * 6, w + u * 12, h + u * 12, slant), UiKit.solid(UiKit.PAPER));
        UiKit.polygon(g, UiKit.slanted(x, y, w, h, slant), UiKit.solid(0x120C1A));
        UiKit.polygon(g, UiKit.slanted(x, y, u * 56, h, slant), UiKit.solid(UiKit.RED));
        // lupa: aro e cabo
        float cx = x + u * 150;
        float cy = y + h / 2 - u * 8;
        float r = u * 26;
        UiKit.polygon(g, new float[]{cx, cy - r, cx + r, cy, cx, cy + r, cx - r, cy}, UiKit.solid(UiKit.PAPER));
        UiKit.polygon(g, new float[]{cx, cy - r + u * 9, cx + r - u * 9, cy, cx, cy + r - u * 9, cx - r + u * 9, cy},
                UiKit.solid(0x120C1A));
        UiKit.line(g, cx + r * 0.6f, cy + r * 0.6f, cx + r * 1.7f, cy + r * 1.7f, u * 10, UiKit.solid(UiKit.PAPER));
        boolean empty = this.query.isEmpty();
        String text = empty ? I18n.get("menu.ucdmrpg.news.search") : this.query;
        boolean caret = (int) (this.time * 2) % 2 == 0;
        float tpx = l.size(8);
        float room = w - u * 290;
        while (MenuText.width(text, tpx) > room && text.length() > 1) {
            text = empty ? text.substring(0, text.length() - 1) : text.substring(1);
        }
        MenuText.draw(g, text + (!empty && caret ? "|" : ""), x + u * 230, y + h / 2 - tpx * 4.5f, tpx, 1f,
                empty ? 0x8C7E98 : 0xFFFFFF);
    }

    private void chips(GuiGraphicsExtractor g, MenuLayout l, float u, int px, double mx, double my) {
        this.chipBoxes.clear();
        float x = l.x(330);
        float y = l.size(360);
        float h = l.size(88);
        float spx = l.size(7);
        float limit = l.x(3510);
        this.hoverChip = -2;
        List<String> labels = new ArrayList<>();
        labels.add(I18n.get("menu.ucdmrpg.news.all"));
        labels.addAll(this.tags);
        for (int i = 0; i < labels.size(); i++) {
            String label = labels.get(i);
            boolean all = i == 0;
            boolean on = all ? this.tag == null : label.equals(this.tag);
            float w = MenuText.width(label.toUpperCase(Locale.ROOT), spx) + l.size(120);
            if (x + w > limit) {
                break;
            }
            float in = pop(this.time, 0.2f + i * 0.05f);
            float yy = y + (1 - in) * l.size(120);
            boolean hover = mx >= x && mx < x + w && my >= yy && my < yy + h;
            if (hover) {
                this.hoverChip = i - 1;
            }
            int accent = all ? UiKit.PAPER : color(label);
            float lift = hover || on ? u * 6 : 0;
            float slant = h * 0.3f;
            UiKit.polygon(g, UiKit.slanted(x + u * 10, yy + u * 10, w, h, slant), UiKit.solid(UiKit.INK));
            UiKit.polygon(g, UiKit.slanted(x - u * 5, yy - u * 5 - lift, w + u * 10, h + u * 10, slant),
                    UiKit.solid(on || hover ? UiKit.PAPER : 0x8C7E98));
            UiKit.polygon(g, UiKit.slanted(x, yy - lift, w, h, slant), UiKit.solid(on ? accent : UiKit.PLUM));
            int textColor = on ? (all ? 0x120C1A : 0xFFFFFF) : 0xD8CFE0;
            if (!all) {
                UiKit.polygon(g, UiKit.slanted(x, yy - lift, u * 22, h, slant), UiKit.solid(accent));
            }
            MenuText.draw(g, label.toUpperCase(Locale.ROOT), x + l.size(54), yy - lift + h / 2 - spx * 4.5f, spx, 1f,
                    textColor);
            this.chipBoxes.add(new float[]{x, yy, w, h});
            x += w + l.size(36);
        }
    }

    private void list(GuiGraphicsExtractor g, MenuLayout l, float u, int px, double mx, double my) {
        this.rowBoxes.clear();
        float x = l.x(330);
        float top = l.size(520);
        float bottom = l.size(1770);
        float w = l.size(1000);
        float rowH = l.size(176);
        float gap = l.size(24);
        this.maxList = Math.max(0, this.shown.size() * (rowH + gap) - (bottom - top));
        this.listTarget = Mth.clamp(this.listTarget, 0, this.maxList);
        this.hoverRow = -1;
        g.enableScissor(0, Math.round(top - u * 30), l.width(), Math.round(bottom + u * 10));
        if (this.shown.isEmpty()) {
            float spx = l.size(8);
            MenuText.draw(g, I18n.get("menu.ucdmrpg.news.none"), x + l.size(40), top + l.size(60), spx, 1f, 0xBDB1C6);
        }
        for (int i = 0; i < this.shown.size(); i++) {
            Entry entry = this.shown.get(i);
            float in = pop(this.time, 0.25f + i * 0.07f);
            float y = top + i * (rowH + gap) - this.listScroll;
            if (y + rowH < top - u * 30 || y > bottom) {
                continue;
            }
            float slide = (1 - in) * -l.size(700);
            boolean hover = mx >= x && mx < x + w && my >= y && my < y + rowH && my >= top && my < bottom;
            if (hover) {
                this.hoverRow = i;
            }
            boolean sel = i == this.selected;
            int accent = entry.tags.isEmpty() ? UiKit.GOLD : color(entry.tags.get(0));
            float hv = hover ? 1 : 0;
            float shift = UiKit.shift(u, hv, sel ? 1 : 0);
            UiKit.strip(g, x + slide, y, w - u * 60, rowH, u, accent, hv, sel ? 1 : 0);
            float tx = x + slide + shift + l.size(86);
            float vpx = l.size(9);
            MenuText.draw(g, entry.version, tx, y + l.size(20), vpx, 1f, sel ? 0xFFE08A : 0xFFFFFF);
            // o assunto, em letras pequenas, e as cores dos assuntos em pontas
            String sub = entry.title;
            float spx = l.size(6);
            while (MenuText.width(sub, spx) > w - l.size(300) && sub.length() > 4) {
                sub = sub.substring(0, sub.length() - 2);
            }
            MenuText.draw(g, sub, tx, y + l.size(112), spx, 1f, sel ? 0xFFFFFF : 0xBDB1C6);
            for (int k = 0; k < Math.min(3, entry.tags.size()); k++) {
                float dx = x + slide + shift + w - l.size(160) - k * l.size(52);
                float dy = y + l.size(30);
                float r = l.size(18);
                UiKit.polygon(g, new float[]{dx, dy - r, dx + r, dy, dx, dy + r, dx - r, dy}, UiKit.solid(UiKit.INK));
                float q = r - u * 5;
                UiKit.polygon(g, new float[]{dx, dy - q, dx + q, dy, dx, dy + q, dx - q, dy},
                        UiKit.solid(color(entry.tags.get(k))));
            }
            this.rowBoxes.add(new float[]{i, x, y, w, rowH});
        }
        g.disableScissor();
        // barra de rolagem fina
        if (this.maxList > 0) {
            float track = bottom - top;
            float thumb = Math.max(l.size(80), track * track / (track + this.maxList));
            float ty = top + (track - thumb) * (this.listScroll / this.maxList);
            MenuDraw.rect(g, x + w + u * 10, top, x + w + u * 22, bottom, 0x40FFFFFF);
            MenuDraw.rect(g, x + w + u * 10, ty, x + w + u * 22, ty + thumb, 0xFFFFFFFF);
        }
    }

    private void detail(GuiGraphicsExtractor g, MenuLayout l, float u, int px) {
        float x = l.x(1450);
        float top = l.size(520);
        float w = l.size(2060);
        float bottom = l.size(1770);
        float in = pop(this.time, 0.3f);
        float slide = (1 - in) * l.size(500);
        x += slide;
        UiKit.polygon(g, UiKit.moved(UiKit.slanted(x, top, w, bottom - top, 0), u * 16, u * 20), UiKit.solid(0x7D0000));
        g.fill(Math.round(x - u * 6), Math.round(top - u * 6), Math.round(x + w + u * 6), Math.round(bottom + u * 6),
                0xFF0B070E);
        g.fill(Math.round(x), Math.round(top), Math.round(x + w), Math.round(bottom), 0xFFE6E0EA);
        g.fill(Math.round(x + u * 8), Math.round(top + u * 8), Math.round(x + w - u * 8), Math.round(bottom - u * 8),
                0xFF1B1326);
        if (this.shown.isEmpty()) {
            return;
        }
        Entry entry = this.shown.get(this.selected);
        float pad = l.size(70);
        // cabeçalho da versão: número grande e o assunto ao lado, numa faixa vermelha
        float headH = l.size(210);
        UiKit.polygon(g, UiKit.slanted(x + u * 8, top + u * 8, w - u * 16, headH, headH * 0.18f), UiKit.solid(UiKit.RED));
        UiKit.polygon(g, UiKit.slanted(x + u * 8, top + u * 8 + headH - u * 16, w - u * 16, u * 16, 0), UiKit.solid(UiKit.RED_DARK));
        float bump = UiKit.easeOutBack(Mth.clamp(this.switched / 0.35f, 0, 1));
        float vpx = l.size(18);
        MenuText.draw(g, entry.version, x + pad + (1 - bump) * l.size(120), top + l.size(40), vpx, 1f, 0xFFFFFF);
        float tx = x + pad + MenuText.width(entry.version, vpx) + l.size(70);
        String sub = entry.title;
        float spx = l.size(7);
        float iconRoom = entry.tags.size() * l.size(120) + l.size(20);
        while (MenuText.width(sub, spx) > x + w - tx - pad - iconRoom && sub.length() > 4) {
            sub = sub.substring(0, sub.length() - 2);
        }
        MenuText.draw(g, sub, tx, top + l.size(100), spx, 1f, 0xFFE9C8);
        // ícones dos assuntos, no canto
        float ix = x + w - pad - l.size(60);
        for (String tag : entry.tags) {
            g.pose().pushMatrix();
            g.pose().translate(ix, top + l.size(28));
            float s = l.size(100) / 16f;
            g.pose().scale(s, s);
            ItemStack stack = icon(tag);
            if (!stack.isEmpty()) {
                g.item(stack, 0, 0);
            } else {
                // sem item disponível: um losango na cor do assunto, com a inicial
                UiKit.polygon(g, new float[]{8, 0, 16, 8, 8, 16, 0, 8}, UiKit.solid(UiKit.INK));
                UiKit.polygon(g, new float[]{8, 2, 14, 8, 8, 14, 2, 8}, UiKit.solid(color(tag)));
            }
            g.pose().popMatrix();
            ix -= l.size(150);
        }

        // lista de mudanças
        float areaTop = top + headH + u * 30;
        float areaBottom = bottom - u * 16;
        int textUnits = Math.max(40, Math.round((w - pad * 2 - l.size(90)) / px));
        float y = areaTop + l.size(40) - this.bodyScroll;
        float contentHeight = l.size(40);
        g.enableScissor(Math.round(x + u * 8), Math.round(areaTop), Math.round(x + w - u * 8), Math.round(areaBottom));
        int index = 0;
        for (Bullet bullet : entry.bullets) {
            float appear = UiKit.easeOut(Mth.clamp((this.switched - 0.12f - index * 0.05f) / 0.3f, 0, 1));
            index++;
            List<net.minecraft.util.FormattedCharSequence> lines = this.font.split(Caps.of(bullet.body), textUnits);
            float lineH = 11f * px;
            float lead = bullet.lead.isEmpty() ? 0 : 12f * px;
            float height = lead + lines.size() * lineH + l.size(46);
            float cardY = y + (1 - appear) * l.size(60);
            if (cardY + height > areaTop && cardY < areaBottom) {
                int alpha = Math.round(appear * 255) << 24;
                int accent = entry.tags.isEmpty() ? UiKit.GOLD : color(entry.tags.get(0));
                // marcador em losango
                float mx = x + pad;
                float my = cardY + l.size(26) + (bullet.lead.isEmpty() ? lineH / 2f : lead / 2f);
                float r = l.size(17);
                UiKit.polygon(g, new float[]{mx, my - r, mx + r, my, mx, my + r, mx - r, my},
                        UiKit.solid(accent));
                float tx2 = x + pad + l.size(56);
                g.pose().pushMatrix();
                g.pose().translate(Math.round(tx2), Math.round(cardY + l.size(14)));
                g.pose().scale(px, px);
                if (!bullet.lead.isEmpty()) {
                    g.text(this.font, Caps.of(bullet.lead), 0, 0, 0xFFFFD66A | (alpha == 0 ? 0 : 0), true);
                }
                float off = bullet.lead.isEmpty() ? 0 : 12;
                for (int i = 0; i < lines.size(); i++) {
                    g.text(this.font, lines.get(i), 0, Math.round(off + i * 11), 0xFFE8E2E0, true);
                }
                g.pose().popMatrix();
            }
            y += height;
            contentHeight += height;
        }
        g.disableScissor();
        this.maxBody = Math.max(0, contentHeight - (areaBottom - areaTop) + l.size(30));
        this.bodyTarget = Mth.clamp(this.bodyTarget, 0, this.maxBody);
        if (this.maxBody > 0) {
            float track = areaBottom - areaTop;
            float thumb = Math.max(l.size(80), track * track / (track + this.maxBody));
            float ty = areaTop + (track - thumb) * (this.bodyScroll / this.maxBody);
            MenuDraw.rect(g, x + w - u * 30, areaTop, x + w - u * 18, areaBottom, 0x40FFFFFF);
            MenuDraw.rect(g, x + w - u * 30, ty, x + w - u * 18, ty + thumb, 0xFFFFFFFF);
        }
    }

    private void back(GuiGraphicsExtractor g, MenuLayout l, double mx, double my) {
        String back = Component.translatable("menu.ucdmrpg.back").getString();
        float bp = l.size(13);
        float bx = (l.width() - MenuText.width(back, bp)) / 2;
        float by = l.height() - l.size(320);
        boolean over = mx > bx - l.size(60) && mx < bx + MenuText.width(back, bp) + l.size(60)
                && my > by - l.size(30) && my < by + bp * 9 + l.size(30);
        if (over && !this.overBack) {
            MenuDraw.sound(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1.2f, 0.55f);
        }
        this.overBack = over;
        MenuText.draw(g, over ? "> " + back + " <" : back, over ? bx - MenuText.width("> ", bp) : bx, by, bp, 1f,
                over ? 0xFFE08A : 0xD2C6C2);
    }

    // ------------------------------------------------------------------ entrada

    private void select(int index) {
        if (index != this.selected && index >= 0 && index < this.shown.size()) {
            this.selected = index;
            this.bodyTarget = 0;
            this.bodyScroll = 0;
            this.switched = 0;
            MenuDraw.sound(SoundEvents.BOOK_PAGE_TURN, 1.1f, 0.8f);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int scale = this.minecraft.getWindow().getGuiScale();
        MenuLayout l = MenuLayout.of(this.minecraft.getWindow().getWidth(), this.minecraft.getWindow().getHeight());
        if (mouseX * scale < l.x(1400)) {
            this.listTarget = Mth.clamp(this.listTarget - (float) scrollY * l.size(120), 0, this.maxList);
        } else {
            this.bodyTarget = Mth.clamp(this.bodyTarget - (float) scrollY * l.size(120), 0, this.maxBody);
        }
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        if (this.overBack) {
            MenuDraw.sound(SoundEvents.UI_BUTTON_CLICK.value(), 1f, 1f);
            onClose();
            return true;
        }
        if (this.hoverChip >= -1 && this.hoverChip < this.tags.size()) {
            String next = this.hoverChip < 0 ? null : this.tags.get(this.hoverChip);
            this.tag = next != null && next.equals(this.tag) ? null : next;
            MenuDraw.sound(SoundEvents.UI_BUTTON_CLICK.value(), 1.3f, 0.8f);
            refilter();
            return true;
        }
        if (this.hoverRow >= 0) {
            select(this.hoverRow);
            return true;
        }
        return false;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (this.query.length() < 40 && event.isAllowedChatCharacter()) {
            this.query += event.codepointAsString();
            MenuDraw.sound(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1.6f, 0.4f);
            refilter();
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_BACKSPACE && !this.query.isEmpty()) {
            this.query = this.query.substring(0, this.query.length() - 1);
            refilter();
            return true;
        }
        if (event.key() == InputConstants.KEY_ESCAPE && !this.query.isEmpty()) {
            this.query = "";
            refilter();
            return true;
        }
        if (event.key() == InputConstants.KEY_DOWN) {
            select(this.selected + 1);
            return true;
        }
        if (event.key() == InputConstants.KEY_UP) {
            select(this.selected - 1);
            return true;
        }
        return super.keyPressed(event);
    }
}
