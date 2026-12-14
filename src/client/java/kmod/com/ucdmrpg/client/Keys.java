package kmod.com.ucdmrpg.client;

import com.mojang.blaze3d.platform.InputConstants;
import kmod.com.ucdmrpg.UcdmRpg;
import kmod.com.ucdmrpg.character.Characters;
import kmod.com.ucdmrpg.client.hud.HudEditorScreen;
import kmod.com.ucdmrpg.client.menu.MenuDraw;
import kmod.com.ucdmrpg.client.progress.SkillTreeScreen;
import kmod.com.ucdmrpg.client.progress.TrainingScreen;
import kmod.com.ucdmrpg.progress.ProgressPackets;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;

/** As teclas do mod (todas podem ser trocadas em Opções > Controles). */
public final class Keys {
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(UcdmRpg.id("main"));

    public static final KeyMapping TRAINING = key("training", InputConstants.KEY_V);
    public static final KeyMapping POWER = key("power", InputConstants.KEY_G);
    public static final KeyMapping HUD = key("hud", InputConstants.KEY_H);

    public static final KeyMapping TREE = key("tree", InputConstants.KEY_K);

    /** as três da raça, a da classe e o disparo (na ordem das teclas de habilidade). */
    public static final KeyMapping[] SKILLS = {key("skill_1", InputConstants.KEY_Z),
            key("skill_2", InputConstants.KEY_X), key("skill_3", InputConstants.KEY_C),
            key("class_skill", InputConstants.KEY_B), key("blast", InputConstants.KEY_N)};

    public static final KeyMapping BATTLE = key("battle", InputConstants.KEY_R);
    public static final KeyMapping DODGE = key("dodge", InputConstants.KEY_LALT);

    private static int sentCharge;

    private Keys() {
    }

    public static KeyMapping key(String name, int code) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping("key.ucdmrpg." + name, code, CATEGORY));
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(Keys::tick);
    }

    private static void tick(Minecraft mc) {
        if (mc.player == null || !Characters.has(mc.player)) {
            sentCharge = 0;
            while (TRAINING.consumeClick()) {
                // sem personagem não há o que treinar
            }
            return;
        }
        while (TRAINING.consumeClick()) {
            if (mc.gui.screen() == null) {
                mc.gui.setScreen(new TrainingScreen());
            }
        }
        while (TREE.consumeClick()) {
            if (mc.gui.screen() == null) {
                mc.gui.setScreen(new SkillTreeScreen(null));
            }
        }
        while (HUD.consumeClick()) {
            if (mc.gui.screen() == null) {
                MenuDraw.sound(SoundEvents.BOOK_PAGE_TURN, 1.2f, 1f);
                mc.gui.setScreen(new HudEditorScreen());
            }
        }
        int charge = mc.gui.screen() == null && POWER.isDown() ? mc.player.isShiftKeyDown() ? -1 : 1 : 0;
        if (charge != sentCharge) {
            sentCharge = charge;
            ClientPlayNetworking.send(new ProgressPackets.Charge(charge));
        }
    }
}
