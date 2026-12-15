package kmod.com.ucdmrpg.client.cyber;

import com.mojang.blaze3d.platform.InputConstants;
import kmod.com.ucdmrpg.UcdmRpg;
import kmod.com.ucdmrpg.client.Keys;
import kmod.com.ucdmrpg.client.menu.MenuDraw;
import kmod.com.ucdmrpg.client.menu.MenuText;
import kmod.com.ucdmrpg.client.menu.MenuTheme;
import kmod.com.ucdmrpg.client.ui.UiKit;
import kmod.com.ucdmrpg.cyber.Cyber;
import kmod.com.ucdmrpg.cyber.CyberPackets;
import kmod.com.ucdmrpg.cyber.Cyberware;
import kmod.com.ucdmrpg.cyber.Implant;
import kmod.com.ucdmrpg.cyber.ModCyber;
import kmod.com.ucdmrpg.menu.MenuLayout;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * A clínica do ripperdoc (botão direito no Doc) e a ficha dos implantes (tecla K, para ciber-humanos). Sem Doc, só
 * mostra o que está instalado. Medidas em 3840x2160.
 */
public class ClinicScreen extends Screen {
    private static final float CARD_W = 940;
    private static final float CARD_Y = 400;
    private static final float CARD_H = 1180;
    private static final int TREAT = 3;
    private static final int CLOSE = 4;

    /** id do Doc que atende, ou -1 quando é só a ficha. */
    private final int doc;
    private final Screen parent;
    private final float[] hover = new float[5];
    private int hovered = -1;
    private float openTime;
    private long lastFrame = Util.getMillis();
    /** cena da cirurgia: segundos que já passaram, ou -1. */
    private float surgery = -1;
    private int operating;

    public ClinicScreen(int doc, Screen parent) {
        super(Component.translatable(doc < 0 ? "clinic.ucdmrpg.body" : "clinic.ucdmrpg.title"));
        this.doc = doc;
        this.parent = parent;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        MenuDraw.sound(SoundEvents.IRON_TRAPDOOR_CLOSE, 1.3f, 0.5f);
        this.minecraft.gui.setScreen(this.parent);
    }

    private MenuLayout layout() {
        return MenuLayout.of(this.minecraft.getWindow().getWidth(), this.minecraft.getWindow().getHeight());
    }

    private static float cardX(int i) {
        return 420 + i * (CARD_W + 90);
    }

    private Cyber cyber() {
        return Cyberware.of(this.minecraft.player);
    }

    private int count(Item item) {
        int total = 0;
        var inventory = this.minecraft.player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    /** o que o botão do cartão faz: -1 nada, senão a ação do pacote. */
    private int action(Implant implant) {
        if (this.doc < 0 || cyber().has(implant)) {
            return -1;
        }
        return count(ModCyber.item(implant)) > 0 ? CyberPackets.OPERATE : CyberPackets.BUY;
    }

    private boolean can(int zone) {
        if (zone == TREAT) {
            return this.doc >= 0 && cyber().load() > 0 && count(Items.EMERALD) >= Cyberware.TREATMENT_PRICE;
        }
        Implant implant = Implant.values()[zone];
        int action = action(implant);
        return action == CyberPackets.OPERATE || action == CyberPackets.BUY && count(Items.EMERALD) >= implant.price;
    }

    private int zoneAt(double mouseX, double mouseY) {
        MenuLayout l = layout();
        int scale = this.minecraft.getWindow().getGuiScale();
        double x = mouseX * scale;
        double y = mouseY * scale;
        if (this.doc >= 0) {
            for (int i = 0; i < Implant.values().length; i++) {
                if (l.over(x, y, cardX(i) + 90, CARD_Y + CARD_H - 210, CARD_W - 180, 140)) {
                    return i;
                }
            }
            if (l.over(x, y, 1900, 1760, 700, 130)) {
                return TREAT;
            }
        }
        return l.over(x, y, 3200, 1760, 380, 130) ? CLOSE : -1;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT || this.surgery >= 0) {
            return false;
        }
        int zone = zoneAt(event.x(), event.y());
        if (zone < 0) {
            return false;
        }
        if (zone == CLOSE) {
            onClose();
            return true;
        }
        if (!can(zone)) {
            MenuDraw.sound(SoundEvents.VILLAGER_NO, 0.6f, 0.6f);
            return true;
        }
        int action = zone == TREAT ? CyberPackets.TREAT : action(Implant.values()[zone]);
        ClientPlayNetworking.send(new CyberPackets.Clinic(this.doc, action, zone == TREAT ? 0 : zone));
        MenuDraw.sound(SoundEvents.UI_BUTTON_CLICK.value(), 0.6f, 0.8f);
        if (action == CyberPackets.OPERATE) {
            this.surgery = 0;
            this.operating = zone;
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
        long now = Util.getMillis();
        float delta = Math.min(0.1f, (now - this.lastFrame) / 1000f);
        this.lastFrame = now;
        this.openTime += delta;
        int zone = this.surgery >= 0 ? -1 : zoneAt(mouseX, mouseY);
        if (zone != this.hovered && zone >= 0) {
            MenuDraw.sound(SoundEvents.NOTE_BLOCK_BIT.value(), 1.8f, 0.2f);
        }
        this.hovered = zone;
        for (int i = 0; i < this.hover.length; i++) {
            this.hover[i] = MenuDraw.approach(this.hover[i], i == zone ? 1 : 0, 15, delta);
        }

        float t = MenuTheme.seconds();
        MenuLayout l = layout();
        float u = l.scale();
        Cyber cyber = cyber();
        MenuDraw.begin(g);
        g.fill(0, 0, l.width(), l.height(), MenuDraw.argb(0.93f * Math.min(1, this.openTime * 5), 0x070B14));
        // linhas de varredura de monitor de clínica
        for (int y = (int) (t * 60) % Math.max(4, (int) l.size(40)); y < l.height(); y += Math.max(4, (int) l.size(40))) {
            g.fill(0, y, l.width(), y + 1, 0x1800E0FF);
        }

        UiKit.ribbon(g, l.x(260), l.y(150), l.size(1600), l.size(130), u);
        String title = I18n.get(this.doc < 0 ? "clinic.ucdmrpg.body" : "clinic.ucdmrpg.title");
        UiKit.title(g, title, l.x(1080), l.y(215), Math.min(l.size(10), l.size(1450) / MenuText.width(title, 1)), 1,
                UiKit.PAPER);
        if (this.doc < 0) {
            String find = I18n.get("clinic.ucdmrpg.find");
            MenuText.draw(g, find, l.x(420), l.y(1650), Math.min(l.size(6), l.size(3000) / MenuText.width(find, 1)), 1,
                    0x7FE8FF);
        }

        for (int i = 0; i < Implant.values().length; i++) {
            card(g, l, u, t, cyber, i);
        }
        footer(g, l, u, cyber);
        if (this.surgery >= 0) {
            surgery(g, l, t, delta, cyber);
        }
        MenuDraw.end(g);
    }

    private void card(GuiGraphicsExtractor g, MenuLayout l, float u, float t, Cyber cyber, int i) {
        Implant implant = Implant.values()[i];
        float in = UiKit.easeOutBack((this.openTime - 0.05f - i * 0.08f) / 0.35f);
        float x = cardX(i);
        float y = CARD_Y + (1 - in) * 1900 + (i == 1 ? -40 : 0);
        boolean installed = cyber.has(implant);
        int color = implant.skill.color;
        UiKit.panel(g, l.x(x), l.y(y), l.size(CARD_W), l.size(CARD_H), u, 61 + i, t);

        float cx = l.x(x + CARD_W / 2);
        float cy = l.y(y + 250 + (installed ? Mth.sin(t * 2 + i) * 12 : 0));
        float r = l.size(190);
        UiKit.polygon(g, new float[]{cx, cy - r, cx + r, cy, cx, cy + r, cx - r, cy},
                UiKit.solid(installed ? UiKit.PAPER : 0x6C6078));
        float inner = r - l.size(20);
        UiKit.polygon(g, new float[]{cx, cy - inner, cx + inner, cy, cx, cy + inner, cx - inner, cy},
                UiKit.solid(UiKit.mix(color, UiKit.INK, installed ? 0.35f : 0.75f)));
        MenuDraw.image(g, UcdmRpg.id("textures/gui/skill/" + implant.skill.key() + ".png"), 16, 16, cx, cy,
                l.size(210), l.size(210), 0, 0xFFFFFFFF);

        String name = I18n.get("item.ucdmrpg.implant_" + implant.id()).replaceFirst("^[^:]*: ", "");
        UiKit.title(g, name, cx, l.y(y + 520), Math.min(l.size(7), l.size(CARD_W - 120) / MenuText.width(name, 1)), 1,
                UiKit.PAPER);
        int px = Math.max(1, Math.round(l.size(5.2f)));
        float cursor = l.y(y + 610);
        cursor += UiKit.paragraph(g, Component.translatable("skill.ucdmrpg." + implant.skill.key() + ".desc"),
                l.x(x + 80), cursor, l.size(CARD_W - 160), px, 0xFFEDE6F2) + l.size(30);
        UiKit.paragraph(g, Component.translatable("clinic.ucdmrpg.load", Math.round(implant.load)), l.x(x + 80),
                cursor, l.size(CARD_W - 160), px, 0xFF000000 | 0x7FE8FF);

        int slot = cyber.implants().indexOf(implant.id());
        String state = installed ? I18n.get("clinic.ucdmrpg.installed", slot + 1)
                : this.doc < 0 ? I18n.get("clinic.ucdmrpg.missing")
                : action(implant) == CyberPackets.OPERATE ? I18n.get("clinic.ucdmrpg.operate")
                : I18n.get("clinic.ucdmrpg.buy", implant.price);
        if (installed || this.doc < 0) {
            UiKit.title(g, state, cx, l.y(y + CARD_H - 140),
                    Math.min(l.size(6), l.size(CARD_W - 120) / MenuText.width(state, 1)), 1,
                    installed ? 0x8FE08A : UiKit.MUTED);
        } else {
            boolean ok = can(i);
            float bx = l.x(x + 90);
            UiKit.strip(g, bx, l.y(y + CARD_H - 210), l.size(CARD_W - 180), l.size(140), u,
                    ok ? UiKit.RED : 0x555060, this.hover[i], ok ? 0.2f : 0);
            UiKit.title(g, state, cx + UiKit.shift(u, this.hover[i], ok ? 0.2f : 0), l.y(y + CARD_H - 140),
                    Math.min(l.size(6.5f), l.size(CARD_W - 280) / MenuText.width(state, 1)), 1,
                    ok ? UiKit.PAPER : UiKit.MUTED);
        }
    }

    private void footer(GuiGraphicsExtractor g, MenuLayout l, float u, Cyber cyber) {
        float capacity = Cyberware.capacity(this.minecraft.player);
        float part = Math.min(1.2f, cyber.load() / capacity);
        String neural = I18n.get("clinic.ucdmrpg.neural", Math.round(part * 100));
        MenuText.draw(g, neural, l.x(420), l.y(1750), l.size(6.5f), 1, part >= 0.75f ? 0xFF6A6A : 0x7FE8FF);
        UiKit.polygon(g, UiKit.slanted(l.x(420), l.y(1850), l.size(1200), l.size(60), l.size(20)),
                UiKit.solid(UiKit.INK));
        if (part > 0.01f) {
            UiKit.polygon(g, UiKit.slanted(l.x(428), l.y(1858), l.size(1184 * Math.min(1, part)), l.size(44),
                    l.size(14)), UiKit.solid(part >= 0.75f ? 0xFF2040 : part >= 0.5f ? 0xFFB02E : 0x2FE0D0));
        }
        if (this.doc >= 0) {
            boolean ok = can(TREAT);
            UiKit.strip(g, l.x(1900), l.y(1760), l.size(640), l.size(120), u, ok ? 0x2FE0D0 : 0x555060,
                    this.hover[TREAT], 0);
            String treat = I18n.get("clinic.ucdmrpg.treat", Cyberware.TREATMENT_PRICE);
            UiKit.title(g, treat, l.x(2240) + UiKit.shift(u, this.hover[TREAT], 0), l.y(1820),
                    Math.min(l.size(6), l.size(540) / MenuText.width(treat, 1)), 1, ok ? UiKit.PAPER : UiKit.MUTED);
            MenuText.draw(g, I18n.get("clinic.ucdmrpg.emeralds", count(Items.EMERALD)), l.x(2660), l.y(1790),
                    l.size(5.5f), 1, 0x6CF08A);
        }
        UiKit.strip(g, l.x(3200), l.y(1760), l.size(320), l.size(110), u, UiKit.RED, this.hover[CLOSE], 0);
        UiKit.title(g, I18n.get("tree.ucdmrpg.close"), l.x(3370) + UiKit.shift(u, this.hover[CLOSE], 0), l.y(1815),
                l.size(6.5f), 1, UiKit.PAPER);
    }

    /** a cena: a tela escurece, o monitor varre o corpo e o implante liga. */
    private void surgery(GuiGraphicsExtractor g, MenuLayout l, float t, float delta, Cyber cyber) {
        float before = this.surgery;
        this.surgery += delta;
        float total = Cyberware.SURGERY_TICKS / 20f;
        float p = Math.min(1, this.surgery / total);
        // um barulho de ferramenta a cada meio segundo
        if ((int) (before * 2) != (int) (this.surgery * 2) && p < 1) {
            MenuDraw.sound((int) (this.surgery * 2) % 2 == 0 ? SoundEvents.ANVIL_PLACE : SoundEvents.GRINDSTONE_USE,
                    1.7f, 0.35f);
        }
        if (before < total && this.surgery >= total) {
            MenuDraw.sound(SoundEvents.BEACON_ACTIVATE, 1.6f, 0.9f);
            MenuDraw.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.7f, 1f);
        }
        Implant implant = Implant.values()[this.operating];
        g.fill(0, 0, l.width(), l.height(), MenuDraw.argb(Math.min(0.97f, this.surgery * 3), 0x02040A));
        float cx = l.x(1920);
        float cy = l.y(900);
        float r = l.size(320 + (p >= 1 ? 40 * Math.max(0, 1 - (this.surgery - total) * 3) : 0));
        for (int i = 0; i < 24; i++) {
            float angle = i * Mth.TWO_PI / 24 + t * 2;
            float inner = r * 1.2f;
            float outer = r * (1.35f + (i % 3) * 0.08f);
            UiKit.line(g, cx + Mth.cos(angle) * inner, cy + Mth.sin(angle) * inner, cx + Mth.cos(angle) * outer,
                    cy + Mth.sin(angle) * outer, l.size(18),
                    UiKit.solid(i / 24f <= p ? implant.skill.color : 0x25304A));
        }
        MenuDraw.image(g, UcdmRpg.id("textures/gui/skill/" + implant.skill.key() + ".png"), 16, 16, cx, cy, r, r, 0,
                0xFFFFFFFF);
        if (p < 1) {
            float scan = cy - r + 2 * r * ((this.surgery * 1.6f) % 1);
            g.fill((int) (cx - r), (int) scan, (int) (cx + r), (int) (scan + l.size(10)), 0xB000E0FF);
        }
        String line = I18n.get(p < 1 ? "clinic.ucdmrpg.surgery" : "clinic.ucdmrpg.done");
        UiKit.title(g, line, cx, l.y(1520), l.size(9), 1, p < 1 ? 0xFF6A6A : 0x7FFFE0);
        if (p >= 1) {
            int slot = cyber.implants().indexOf(implant.id());
            if (slot >= 0) {
                UiKit.title(g, Keys.SKILL_BAR.getTranslatedKeyMessage().getString() + " + " + (slot + 1), cx,
                        l.y(1680), l.size(8), 1, UiKit.GOLD);
            }
        }
        if (this.surgery > total + 2) {
            this.surgery = -1;
        }
    }
}
