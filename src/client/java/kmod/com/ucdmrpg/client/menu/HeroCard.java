package kmod.com.ucdmrpg.client.menu;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import kmod.com.ucdmrpg.UcdmRpg;
import kmod.com.ucdmrpg.character.Attribute;
import kmod.com.ucdmrpg.character.Category;
import kmod.com.ucdmrpg.client.hud.HudStyle;
import kmod.com.ucdmrpg.client.ui.Caps;
import kmod.com.ucdmrpg.client.ui.Doll;
import kmod.com.ucdmrpg.client.ui.UiKit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemStack;

import java.util.function.Supplier;

/**
 * O herói de um mundo: um boneco 3D que gira (arraste para virar) com equipamento, raça e traços, ao lado dos status
 * e das habilidades que ele tem equipadas. Tudo vem do que o mundo gravou ({@code HeroStore}).
 */
final class HeroCard {
    private static Supplier<net.minecraft.world.entity.player.PlayerSkin> skinLookup;

    /** giro atual em radianos; sozinho gira devagar até o jogador pegar. */
    private float yaw = 0.5f;
    private float spin = 0.4f;
    private boolean dragging;
    private float held;
    private int[] doll = new int[4];

    private static net.minecraft.world.entity.player.PlayerSkin skin() {
        if (skinLookup == null) {
            Minecraft mc = Minecraft.getInstance();
            skinLookup = mc.getSkinManager().createLookup(mc.getGameProfile(), false);
        }
        return skinLookup.get();
    }

    // ------------------------------------------------------------------ dados

    private static String text(JsonObject o, String key, String fallback) {
        JsonElement e = o.get(key);
        return e == null || e.isJsonNull() ? fallback : e.getAsString();
    }

    private static Doll.Armor armor(JsonObject gear, String slot, boolean leggings) {
        if (gear == null || !gear.has(slot)) {
            return null;
        }
        JsonObject item = gear.getAsJsonObject(slot);
        String id = text(item, "id", "");
        String path = id.substring(id.indexOf(':') + 1);
        int cut = path.lastIndexOf('_');
        if (cut < 0) {
            return null;
        }
        String material = path.substring(0, cut);
        material = switch (material) {
            case "golden" -> "gold";
            case "turtle" -> "turtle_scute";
            default -> material;
        };
        String folder = leggings ? "humanoid_leggings" : "humanoid";
        Identifier texture = Identifier.withDefaultNamespace("textures/entity/equipment/" + folder + "/" + material + ".png");
        if (Minecraft.getInstance().getResourceManager().getResource(texture).isEmpty()) {
            return null;
        }
        Identifier overlay = null;
        int tint = 0xFFFFFF;
        if (material.equals("leather")) {
            overlay = Identifier.withDefaultNamespace("textures/entity/equipment/" + folder + "/leather_overlay.png");
            tint = item.has("color") ? item.get("color").getAsInt() : 0xA06540;
        }
        return new Doll.Armor(texture, overlay, tint);
    }

    private static ItemStack stack(JsonObject gear, String slot) {
        if (gear == null || !gear.has(slot)) {
            return ItemStack.EMPTY;
        }
        Identifier id = Identifier.tryParse(text(gear.getAsJsonObject(slot), "id", ""));
        if (id == null) {
            return ItemStack.EMPTY;
        }
        ItemStack stack;
        try {
            stack = new ItemStack(BuiltInRegistries.ITEM.getValue(id));
        } catch (RuntimeException e) {
            // os itens só ficam prontos depois que um mundo é aberto
            return ItemStack.EMPTY;
        }
        if (gear.getAsJsonObject(slot).has("glint") && gear.getAsJsonObject(slot).get("glint").getAsBoolean()) {
            stack.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        }
        return stack;
    }

    private static String look(JsonObject hero) {
        Category.Option option = Category.RACE.byId(text(hero, "race", "human"));
        String variant = text(hero, "variant", "");
        if (option != null && !variant.isEmpty() && option.variant(variant) != null) {
            option = option.variant(variant);
        }
        return option == null ? "human" : option.icon().substring(option.icon().indexOf(':') + 1);
    }

    // ------------------------------------------------------------------ desenho

    boolean overDoll(double mx, double my) {
        return mx >= this.doll[0] && mx < this.doll[2] && my >= this.doll[1] && my < this.doll[3];
    }

    void press(boolean down) {
        this.dragging = down;
        this.held = down ? 1.2f : 0;
    }

    void drag(double dx) {
        this.yaw += (float) dx * 0.04f;
        this.spin = Mth.clamp((float) dx * 0.02f, -0.9f, 0.9f);
        this.held = 1.2f;
    }

    boolean dragging() {
        return this.dragging;
    }

    /** o quadro do herói dentro do retângulo; {@code hero} pode ser null (mundo sem herói gravado). */
    void draw(GuiGraphicsExtractor g, Font font, JsonObject hero, int x, int y, int w, int h, float seconds, float delta) {
        if (this.held > 0) {
            this.held -= delta;
        } else {
            // volta a girar devagar
            this.spin = Mth.lerp(0.02f, this.spin, 0.42f);
        }
        this.yaw += this.spin * delta;

        if (hero == null || !hero.has("race")) {
            empty(g, font, x, y, w, h);
            return;
        }
        Category.Option race = Category.RACE.byId(text(hero, "race", "human"));
        int color = race == null ? UiKit.RUNE : race.color();
        boolean wide = w >= 170;
        int dollW = wide ? Math.round(w * 0.42f) : w;
        int top = y;

        // cabeçalho: nome em recorte inclinado, na cor da raça
        float nameWidth = w - 4;
        UiKit.polygon(g, UiKit.slanted(x + 3, top + 2.5f, nameWidth, 15, 5), UiKit.solid(HudStyle.shade(color, -0.75f)));
        UiKit.polygon(g, UiKit.slanted(x + 1, top + 1, nameWidth, 15, 5), UiKit.solid(UiKit.INK));
        UiKit.polygon(g, UiKit.slanted(x + 2, top + 2, nameWidth - 2, 13, 5), UiKit.solid(color));
        String name = text(hero, "name", "?");
        g.text(font, Caps.of(font.plainSubstrByWidth(name, w - 90)), x + 12, top + 5, 0xFF0B070E, false);
        String level = I18n.get("menu.ucdmrpg.hero.level", hero.has("level") ? hero.get("level").getAsInt() : 1);
        int lw = font.width(Caps.of(level));
        g.text(font, Caps.of(level), x + w - lw - 14, top + 5, 0xFF0B070E, false);

        // palco do boneco: um bloco inclinado da cor da raça atrás, chão e sombra
        int stageTop = top + 22;
        int stageH = h - 22 - (wide ? 0 : 74);
        this.doll = new int[]{x, stageTop, x + dollW, stageTop + stageH};
        UiKit.polygon(g, UiKit.slanted(x + 4, stageTop + 10, dollW - 18, stageH - 14, 12),
                UiKit.solid(HudStyle.shade(color, -0.8f)));
        UiKit.polygon(g, UiKit.slanted(x + 12, stageTop + 4, dollW - 32, stageH - 22, 12),
                UiKit.solid(HudStyle.shade(color, -0.6f)));
        float floorY = stageTop + stageH - 10;
        g.fill(x + dollW / 2 - 24, (int) floorY - 2, x + dollW / 2 + 24, (int) floorY + 2, 0x66000000);
        g.fill(x + dollW / 2 - 16, (int) floorY - 3, x + dollW / 2 + 16, (int) floorY - 1, 0x55000000);

        JsonObject gear = hero.has("gear") ? hero.getAsJsonObject("gear") : null;
        var skin = skin();
        float bob = Mth.sin(seconds * 1.7f) * 0.6f;
        float swing = Mth.sin(seconds * 1.7f) * 0.1f;
        Doll.Outfit outfit = new Doll.Outfit(skin.body().texturePath(), skin.model() == PlayerModelType.SLIM, look(hero),
                armor(gear, "head", false), armor(gear, "chest", false), armor(gear, "legs", true),
                armor(gear, "feet", false));
        float height = Math.min(stageH - 34, dollW * 1.75f);
        Doll.Anchors hands = Doll.draw(g, outfit, x + dollW / 2f, floorY + bob, height, this.yaw, swing);
        ItemStack main = stack(gear, "main");
        ItemStack off = stack(gear, "off");
        float facing = Mth.cos(this.yaw);
        if (!main.isEmpty() && facing > -0.2f) {
            g.item(main, Math.round(hands.handX()) - 8, Math.round(hands.handY()) - 8);
        }
        if (!off.isEmpty() && facing > -0.2f) {
            g.item(off, Math.round(hands.offHandX()) - 8, Math.round(hands.offHandY()) - 8);
        }
        int rx = wide ? x + dollW + 6 : x + 2;
        int ry = wide ? top + 22 : stageTop + stageH + 4;
        int rw = wide ? w - dollW - 8 : w - 4;
        sheet(g, font, hero, color, rx, ry, rw);
    }

    private void sheet(GuiGraphicsExtractor g, Font font, JsonObject hero, int color, int x, int y, int w) {
        Category.Option race = Category.RACE.byId(text(hero, "race", "human"));
        Category.Option clazz = Category.CLASS.byId(text(hero, "class", ""));
        String raceName = race == null ? "?" : I18n.get(Category.RACE.nameKey(race));
        String variant = text(hero, "variant", "");
        if (race != null && !variant.isEmpty()) {
            raceName += " · " + I18n.get(Category.RACE.nameKey(race) + "." + variant);
        }
        g.text(font, Caps.of(font.plainSubstrByWidth(raceName, w)), x, y, 0xFF000000 | HudStyle.shade(color, 0.35f), true);
        String className = clazz == null ? "" : I18n.get(Category.CLASS.nameKey(clazz));
        g.text(font, Caps.of(font.plainSubstrByWidth(className, w)), x, y + 10, 0xFFBDB1C6, true);
        long power = hero.has("power") ? hero.get("power").getAsLong() : 0;
        g.text(font, Caps.of(I18n.get("hud.ucdmrpg.power", power)), x, y + 20, 0xFF000000 | UiKit.RUNE, true);

        // atributos: uma barra por atributo, a cor de cada um
        JsonObject attributes = hero.has("attributes") ? hero.getAsJsonObject("attributes") : new JsonObject();
        int rowY = y + 34;
        for (Attribute attribute : Attribute.values()) {
            int value = attributes.has(attribute.key()) ? attributes.get(attribute.key()).getAsInt() : Attribute.BASE;
            g.blit(RenderPipelines.GUI_TEXTURED, attribute.icon(), x, rowY - 1, 0f, 0f, 9, 9, 11, 11, 11, 11);
            int barX = x + 12;
            int barW = Math.max(20, w - 12 - 22);
            g.fill(barX - 1, rowY, barX + barW + 1, rowY + 8, 0xFF0B070E);
            g.fill(barX, rowY + 1, barX + barW, rowY + 7, 0xFF21172F);
            float fill = Mth.clamp((value - 5) / 45f + 0.06f, 0.06f, 1);
            g.fill(barX, rowY + 1, barX + Math.round(barW * fill), rowY + 7, 0xFF000000 | attribute.color());
            g.fill(barX, rowY + 4, barX + Math.round(barW * fill), rowY + 7,
                    0xFF000000 | HudStyle.shade(attribute.color(), -0.3f));
            String number = Integer.toString(value);
            g.text(font, number, x + w - font.width(number), rowY, 0xFFFFFFFF, true);
            rowY += 11;
        }

        // habilidades equipadas: os seis espaços das teclas ' + 1..6
        rowY += 3;
        g.text(font, Caps.of(I18n.get("menu.ucdmrpg.hero.skills")), x, rowY, 0xFFFFD66A, true);
        rowY += 11;
        var skills = hero.has("skills") ? hero.getAsJsonArray("skills") : null;
        int slot = Math.max(14, Math.min(18, (w - 5 * 3) / 6));
        for (int i = 0; i < 6; i++) {
            int sx = x + i * (slot + 3);
            String key = skills != null && i < skills.size() ? skills.get(i).getAsString() : "";
            g.fill(sx - 1, rowY - 1, sx + slot + 1, rowY + slot + 1, 0xFF0B070E);
            g.fill(sx, rowY, sx + slot, rowY + slot, key.isEmpty() ? 0xFF1A1226 : 0xFF2A1D42);
            if (!key.isEmpty()) {
                g.blit(RenderPipelines.GUI_TEXTURED, UcdmRpg.id("textures/gui/skill/" + key + ".png"), sx + 1, rowY + 1,
                        0f, 0f, slot - 2, slot - 2, 16, 16, 16, 16);
            }
            String label = Integer.toString(i + 1);
            g.text(font, label, sx + 1, rowY + slot - 7, 0xFFFFD66A, true);
        }
    }

    private static void empty(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h) {
        UiKit.polygon(g, UiKit.slanted(x + 4, y + 6, w - 8, 15, 5), UiKit.solid(0x2A1D42));
        g.text(font, Caps.of(I18n.get("menu.ucdmrpg.hero")), x + 14, y + 10, 0xFFBDB1C6, true);
        int line = 0;
        for (var part : font.split(Caps.of(net.minecraft.network.chat.Component.translatable("menu.ucdmrpg.hero.none")), w - 16)) {
            g.text(font, part, x + 8, y + 32 + line++ * 10, 0xFF9A8EA6, true);
        }
    }
}
