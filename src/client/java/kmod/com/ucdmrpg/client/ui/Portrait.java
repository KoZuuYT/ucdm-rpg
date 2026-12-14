package kmod.com.ucdmrpg.client.ui;

import kmod.com.ucdmrpg.UcdmRpg;
import kmod.com.ucdmrpg.character.Category;
import kmod.com.ucdmrpg.character.CharacterSheet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** O rosto da skin do jogador com os traços da raça (usado na criação, no treino e no HUD). */
public final class Portrait {
    private Portrait() {
    }

    /** nome das camadas de textura da raça/sub-espécie do personagem. */
    public static String look(CharacterSheet sheet) {
        Category.Option option = sheet.subspecies();
        if (option == null) {
            option = Category.RACE.byId(sheet.race());
        }
        return option == null ? "human" : option.icon().substring(option.icon().indexOf(':') + 1);
    }

    /**
     * Uma camada atrás (asas, pontas) e uma na frente (orelhas, chifres, implantes). As camadas têm 32x32 e o rosto
     * ocupa o quadrado de 16x16 que começa em (8, 11). {@code size} é o tamanho aproximado do conjunto.
     */
    public static void head(GuiGraphicsExtractor g, String look, float cx, float cy, float size, int tint) {
        int canvas = Math.max(32, Math.round(size / 32) * 32);
        int face = canvas / 2;
        int left = Math.round(cx) - canvas / 2;
        int top = Math.round(cy) - canvas / 2;
        int faceX = left + canvas / 4;
        int faceY = top + canvas * 11 / 32;
        layer(g, look + "_back", left, top, canvas, tint);
        var player = Minecraft.getInstance().player;
        if (tint != 0xFFFFFFFF) {
            g.fill(faceX, faceY, faceX + face, faceY + face, tint);
        } else if (player != null) {
            PlayerFaceExtractor.extractRenderState(g, player.getSkin(), faceX, faceY, face);
        }
        layer(g, look + "_front", left, top, canvas, tint);
    }

    private static void layer(GuiGraphicsExtractor g, String name, int left, int top, int size, int tint) {
        Identifier id = UcdmRpg.id("textures/gui/character/" + name + ".png");
        g.blit(RenderPipelines.GUI_TEXTURED, id, left, top, 0f, 0f, size, size, 32, 32, 32, 32, tint);
    }
}
