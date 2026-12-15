package kmod.com.ucdmrpg.progress;

import kmod.com.ucdmrpg.character.CharacterSheet;
import kmod.com.ucdmrpg.character.Characters;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Regras do personagem sobre o dano: o que ele causa e o que recebe (passivas de raça, classe e arquétipo). */
public final class Damage {
    private Damage() {
    }

    public static float modify(LivingEntity victim, DamageSource source, float amount) {
        if (amount <= 0 || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return amount;
        }
        if (kmod.com.ucdmrpg.combat.Combat.broken(victim)) {
            amount *= kmod.com.ucdmrpg.combat.Combat.BREAK_DAMAGE;
        }
        if (source.getDirectEntity() != source.getEntity()) {
            amount *= kmod.com.ucdmrpg.combat.Ranged.modify(victim, source.getDirectEntity(), source.getEntity());
        }
        if (source.getEntity() instanceof ServerPlayer attacker && attacker != victim && Characters.has(attacker)) {
            amount *= dealt(attacker.getAttached(Characters.SHEET), attacker, victim, source);
        }
        if (victim instanceof Player player && Characters.has(player)) {
            amount *= Progression.stats(player).damageTaken();
            if (kmod.com.ucdmrpg.combat.Duels.equalEquipment(player)) {
                amount *= kmod.com.ucdmrpg.combat.Duels.EQUAL_ARMOR;
            }
            CharacterSheet sheet = player.getAttached(Characters.SHEET);
            if (sheet.race().equals("cyberhuman") && source.is(DamageTypeTags.IS_PROJECTILE)) {
                amount *= 0.75f;
            }
            if (sheet.archetype().equals("hero") && player.getHealth() < player.getMaxHealth() * 0.35f) {
                amount *= 0.8f;
            }
        }
        return amount;
    }

    private static float dealt(CharacterSheet sheet, ServerPlayer attacker, LivingEntity victim, DamageSource source) {
        float factor = 1;
        boolean melee = source.getDirectEntity() == attacker;
        boolean versus = victim instanceof Player;
        if (melee && sheet.race().equals("wardenborn")) {
            // entre jogadores o bônus da raça é menor: as habilidades dela já são fortes
            factor *= versus ? 1.05f : 1.1f;
        }
        if (melee && sheet.clazz().equals("fighter")) {
            factor *= 1.1f;
        }
        if (!melee && sheet.clazz().equals("marksman")) {
            factor *= 1.2f;
        }
        if (sheet.archetype().equals("rival") && victim.getHealth() > attacker.getHealth()) {
            factor *= 1.15f;
        }
        if (sheet.archetype().equals("trickster") && behind(attacker, victim)) {
            factor *= 1.4f;
        }
        return factor;
    }

    /** o atacante está nas costas do alvo. */
    public static boolean behind(LivingEntity attacker, LivingEntity victim) {
        Vec3 facing = Vec3.directionFromRotation(0, victim.yBodyRot);
        Vec3 to = victim.position().subtract(attacker.position()).multiply(1, 0, 1).normalize();
        return facing.dot(to) > 0.5;
    }
}
