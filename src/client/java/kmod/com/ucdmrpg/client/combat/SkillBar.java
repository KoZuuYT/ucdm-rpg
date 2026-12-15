package kmod.com.ucdmrpg.client.combat;

import kmod.com.ucdmrpg.client.Keys;
import kmod.com.ucdmrpg.client.menu.MenuDraw;
import kmod.com.ucdmrpg.skill.Skill;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;

/**
 * A barra de habilidades: a tecla (') abre, um número de 1 a 6 usa. Aberta, os números não trocam o item da mão.
 * Toque curto na tecla deixa a barra aberta até usar; segurando a tecla dá para usar várias seguidas.
 */
public final class SkillBar {
    private static final int TIMEOUT = 20 * 5;

    private static boolean open;
    private static int age;

    private SkillBar() {
    }

    public static boolean open() {
        return open;
    }

    public static void close() {
        open = false;
    }

    private static void toggle(boolean on) {
        open = on;
        age = 0;
        MenuDraw.sound(on ? SoundEvents.AMETHYST_BLOCK_RESONATE : SoundEvents.UI_BUTTON_CLICK.value(), on ? 1.7f : 0.7f,
                on ? 0.9f : 0.35f);
        if (on) {
            MenuDraw.sound(SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1.6f, 0.5f);
        }
    }

    static void tick(Minecraft mc, boolean free) {
        while (Keys.SKILL_BAR.consumeClick()) {
            if (free) {
                toggle(!open);
            }
        }
        if (open && (!free || !Keys.SKILL_BAR.isDown() && ++age > TIMEOUT)) {
            open = false;
        }
    }

    /** chamado antes de o jogo olhar as teclas: com a barra aberta, os números são das habilidades. */
    public static void numbers(Minecraft mc) {
        if (!open || mc.player == null) {
            return;
        }
        for (int i = 0; i < Skill.SLOTS; i++) {
            boolean pressed = false;
            while (mc.options.keyHotbarSlots[i].consumeClick()) {
                pressed = true;
            }
            if (pressed) {
                CombatClient.skill(mc, i);
                age = 0;
                if (!Keys.SKILL_BAR.isDown()) {
                    open = false;
                    return;
                }
            }
        }
    }
}
