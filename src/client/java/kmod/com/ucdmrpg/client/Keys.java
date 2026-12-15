package kmod.com.ucdmrpg.client;

import com.mojang.blaze3d.platform.InputConstants;
import kmod.com.ucdmrpg.UcdmRpg;
import kmod.com.ucdmrpg.character.Characters;
import kmod.com.ucdmrpg.client.combat.LockOn;
import kmod.com.ucdmrpg.client.cyber.ClinicScreen;
import kmod.com.ucdmrpg.client.hud.HudEditorScreen;
import kmod.com.ucdmrpg.cyber.Cyberware;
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

    public static final KeyMapping TRAINING = key("menu", InputConstants.KEY_M);
    public static final KeyMapping POWER = key("power", InputConstants.KEY_G);
    public static final KeyMapping HUD = key("hud", InputConstants.KEY_H);

    public static final KeyMapping TREE = key("tree", InputConstants.KEY_K);

    /** abre a barra de habilidades; a tecla à esquerda do 1 (' no teclado brasileiro). */
    public static final KeyMapping SKILL_BAR = key("skills", InputConstants.KEY_GRAVE);

    public static final KeyMapping DODGE = key("dodge", InputConstants.KEY_LALT);
    /** abre o desafio de duelo recebido. */
    public static final KeyMapping DUEL = key("duel", InputConstants.KEY_J);
    public static final KeyMapping LOCK = key("lock", InputConstants.KEY_R);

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
                // ciber-humano não tem árvore: vê os implantes
                mc.gui.setScreen(Cyberware.isCyber(mc.player) ? new ClinicScreen(-1, null) : new SkillTreeScreen(null));
            }
        }
        while (DUEL.consumeClick()) {
            if (mc.gui.screen() == null && kmod.com.ucdmrpg.client.duel.DuelClient.pending()) {
                mc.gui.setScreen(new kmod.com.ucdmrpg.client.duel.DuelInviteScreen());
            }
        }
        while (LOCK.consumeClick()) {
            if (mc.gui.screen() == null) {
                LockOn.toggle(mc);
                kmod.com.ucdmrpg.client.hud.Guide.lock();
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
