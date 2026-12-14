package kmod.com.ucdmrpg.client.hud;

import kmod.com.ucdmrpg.client.menu.MenuDraw;
import net.minecraft.sounds.SoundEvents;

/** Os avisos sonoros do HUD e das teclas do mod (cada um em camadas, com tom próprio). */
public final class HudSounds {
    private HudSounds() {
    }

    public static void battle(boolean on) {
        if (on) {
            MenuDraw.sound(SoundEvents.TRIDENT_RETURN, 1.5f, 0.6f);
            MenuDraw.sound(SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 0.8f, 0.8f);
            MenuDraw.sound(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 0.7f, 0.9f);
        } else {
            MenuDraw.sound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 0.8f, 0.8f);
            MenuDraw.sound(SoundEvents.NOTE_BLOCK_HAT.value(), 0.6f, 0.5f);
        }
    }

    /** tecla sem efeito: sem energia, sem estamina ou ainda recarregando. */
    public static void denied() {
        MenuDraw.sound(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6f, 0.7f);
        MenuDraw.sound(SoundEvents.DISPENSER_FAIL, 1.4f, 0.35f);
    }

    /** coração batendo quando a vida está no fim. */
    public static void heartbeat(float health) {
        MenuDraw.sound(SoundEvents.WARDEN_HEARTBEAT, 1.1f, 0.35f + (0.3f - health) * 1.6f);
    }

    public static void exhausted() {
        MenuDraw.sound(SoundEvents.PLAYER_BREATH, 0.7f, 0.9f);
    }

    public static void gained(int streak) {
        MenuDraw.sound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.3f + Math.min(streak, 8) * 0.07f, 0.18f);
    }

    public static void menu(boolean open) {
        MenuDraw.sound(SoundEvents.BOOK_PAGE_TURN, open ? 1.1f : 0.8f, 0.9f);
        MenuDraw.sound(SoundEvents.AMETHYST_BLOCK_CHIME, open ? 1.3f : 0.8f, 0.6f);
    }
}
