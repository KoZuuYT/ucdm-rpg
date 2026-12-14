package kmod.com.ucdmrpg.progress;

import kmod.com.ucdmrpg.character.Characters;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Regras do personagem sobre o dano recebido. */
public final class Damage {
    private Damage() {
    }

    public static float modify(LivingEntity victim, DamageSource source, float amount) {
        if (!(victim instanceof Player player) || amount <= 0 || !Characters.has(player)
                || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return amount;
        }
        return amount * Progression.stats(player).damageTaken();
    }
}
