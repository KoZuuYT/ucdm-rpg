package kmod.com.ucdmrpg.skill;

import kmod.com.ucdmrpg.character.Characters;
import kmod.com.ucdmrpg.combat.Combat;
import kmod.com.ucdmrpg.combat.Fx;
import kmod.com.ucdmrpg.combat.Move;
import kmod.com.ucdmrpg.progress.Progression;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

/** As habilidades de classe (teclas 4 e 5) e de arquétipo (tecla 6): valem para qualquer raça. */
final class ClassSkills {
    private ClassSkills() {
    }

    static boolean hasTarget(ServerPlayer player, Skill skill) {
        return switch (skill) {
            case CHALLENGE, SWAP -> !RaceSkills.ahead(player, 14, 0.9).isEmpty();
            default -> true;
        };
    }

    private static void effect(LivingEntity target, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> type,
                               int ticks, int level) {
        target.addEffect(new MobEffectInstance(type, ticks, level, false, true, true));
    }

    static void cast(ServerPlayer player, Skill skill) {
        ServerLevel level = player.level();
        Vec3 pos = player.position();
        Vec3 chest = pos.add(0, 1.1, 0);
        Vec3 look = player.getLookAngle();
        Vec3 flat = Skills.forward(player);
        float boost = Skills.boost;
        int id = player.getId();
        switch (skill) {
            case BREAKER -> {
                Combat.animate(player, Move.SLAM);
                Vec3 spot = pos.add(flat.scale(1.8)).add(0, 1, 0);
                for (LivingEntity target : RaceSkills.foes(player, spot, 2.4)) {
                    Skills.harm(player, target, Skills.power(player, 4), pos, 0.8);
                    Combat.damagePosture(target, 75 * boost, player);
                    Combat.stagger(target, 24);
                }
                Fx.SHOCKWAVE.send(level, 0, pos.add(flat.scale(1.8)), Vec3.ZERO, skill.color, 2.6f, 12);
                Fx.particles(level, ParticleTypes.CRIT, spot, 18, 0.5, 0.4);
                Fx.sound(level, spot, SoundEvents.ANVIL_LAND, 0.7f, 1.2f);
                Fx.sound(level, spot, SoundEvents.SHIELD_BREAK.value(), 0.9f, 1f);
            }
            case FURY -> {
                Combat.animate(player, Move.ROAR);
                int time = (int) (160 * boost);
                effect(player, MobEffects.STRENGTH, time, 1);
                effect(player, MobEffects.SPEED, time, 0);
                effect(player, MobEffects.HASTE, time, 1);
                player.heal(3);
                Fx.AURA.send(level, id, pos, Vec3.ZERO, skill.color, 1, 40);
                Fx.NOVA.send(level, id, chest, Vec3.ZERO, skill.color, 3.5f, 14);
                Fx.particles(level, ParticleTypes.FLAME, chest, 24, 0.5, 0.08);
                Fx.sound(level, pos, SoundEvents.RAVAGER_ROAR, 0.7f, 0.8f);
            }
            case VOLLEY -> {
                Combat.animate(player, Move.BLAST);
                for (int i = -2; i <= 2; i++) {
                    Vec3 way = look.yRot((float) Math.toRadians(-i * 7));
                    Skills.bolt(player, way, 2.1, Skills.power(player, 3), 0, skill.color, 0.9f, ParticleTypes.CRIT,
                            0.015, (i + 2) * 2);
                }
                Fx.sound(level, pos, SoundEvents.FIREWORK_ROCKET_BLAST, 0.7f, 1.7f);
            }
            case SNIPE -> {
                Combat.animate(player, Move.BLAST);
                Skills.bolt(player, look, 3.4, Skills.power(player, 13), 0, skill.color, 1.1f, ParticleTypes.CRIT, 0, 0);
                Fx.particles(level, ParticleTypes.END_ROD, player.getEyePosition().add(look), 10, 0.1, 0.2);
                Fx.sound(level, pos, SoundEvents.FIREWORK_ROCKET_BLAST, 1f, 0.8f);
            }
            case ARCANE_BURST -> {
                Combat.animate(player, Move.CAST);
                for (LivingEntity target : RaceSkills.foes(player, chest, 5.5)) {
                    Skills.harm(player, target, Skills.power(player, 6), pos, 1);
                    Combat.stagger(target, 20);
                }
                Fx.NOVA.send(level, id, chest, Vec3.ZERO, skill.color, 5.5f, 16);
                Fx.SIGIL.send(level, 0, pos, Vec3.ZERO, skill.color, 3f, 18);
                Fx.sound(level, pos, SoundEvents.ENCHANTMENT_TABLE_USE, 1f, 1.3f);
                Fx.sound(level, pos, SoundEvents.GENERIC_EXPLODE.value(), 0.5f, 1.6f);
            }
            case RUNE_WARD -> {
                Combat.animate(player, Move.RAISE);
                effect(player, MobEffects.ABSORPTION, (int) (300 * boost), 1);
                Fx.SIGIL.send(level, 0, pos, Vec3.ZERO, skill.color, 1.8f, 30);
                Fx.AURA.send(level, id, pos, Vec3.ZERO, skill.color, 1, 30);
                Fx.sound(level, pos, SoundEvents.BEACON_POWER_SELECT, 0.9f, 1.3f);
            }
            case BULWARK -> {
                Combat.animate(player, Move.RAISE);
                effect(player, MobEffects.RESISTANCE, (int) (140 * boost), 1);
                effect(player, MobEffects.SLOWNESS, (int) (140 * boost), 0);
                Combat.refillPosture(player);
                for (ServerPlayer ally : level.players()) {
                    if (ally != player && ally.distanceToSqr(player) < 64) {
                        effect(ally, MobEffects.RESISTANCE, 100, 0);
                        Fx.AURA.send(level, ally.getId(), ally.position(), Vec3.ZERO, skill.color, 1, 30);
                    }
                }
                Fx.NOVA.send(level, id, chest, Vec3.ZERO, skill.color, 3f, 14);
                Fx.sound(level, pos, SoundEvents.ANVIL_PLACE, 0.8f, 0.8f);
                Fx.sound(level, pos, SoundEvents.ARMOR_EQUIP_IRON.value(), 1f, 0.7f);
            }
            case PROVOKE -> {
                Combat.animate(player, Move.ROAR);
                int pulled = 0;
                for (LivingEntity target : RaceSkills.foes(player, chest, 12)) {
                    if (target instanceof Mob mob) {
                        mob.setTarget(player);
                        pulled++;
                    }
                    if (target.distanceToSqr(player) < 36) {
                        Skills.harm(player, target, Skills.power(player, 2), pos, 0.3);
                    }
                }
                effect(player, MobEffects.ABSORPTION, 200, Math.min(2, pulled / 3));
                Fx.NOVA.send(level, id, chest, Vec3.ZERO, skill.color, 7f, 16);
                Fx.sound(level, pos, SoundEvents.BELL_RESONATE, 1.2f, 0.6f);
                Fx.sound(level, pos, SoundEvents.GRINDSTONE_USE, 0.6f, 0.6f);
            }
            case PULSE_MINE -> {
                Combat.animate(player, Move.BLAST);
                Vec3 lob = new Vec3(look.x, look.y + 0.15, look.z).normalize();
                Skills.bolt(player, lob, 0.9, Skills.power(player, 6), 3.5f, skill.color, 1.4f,
                        ParticleTypes.ELECTRIC_SPARK, 0.05, 0);
                Fx.sound(level, pos, SoundEvents.FIRECHARGE_USE, 0.7f, 1.4f);
            }
            case OVERCLOCK -> {
                Combat.animate(player, Move.FOCUS);
                var sheet = player.getAttached(Characters.SHEET);
                var cooldowns = Progression.cooldowns(player);
                long now = level.getGameTime();
                for (int slot = 0; slot < Skill.SLOTS; slot++) {
                    long left = cooldowns.ready().get(slot) - now;
                    if (left > 0 && Skill.of(player, sheet, slot) != skill) {
                        cooldowns = cooldowns.with(slot, now + (long) (left * 0.55), cooldowns.length().get(slot));
                    }
                }
                player.setAttached(Progression.COOLDOWNS, cooldowns);
                Progression.refundEnergy(player, 20);
                Fx.NOVA.send(level, id, chest, Vec3.ZERO, skill.color, 3f, 14);
                Fx.AURA.send(level, id, pos, Vec3.ZERO, skill.color, 1, 24);
                Fx.particles(level, ParticleTypes.ELECTRIC_SPARK, chest, 30, 0.5, 0.6);
                Fx.sound(level, pos, SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.9f, 1.8f);
            }
            case LAST_STAND -> {
                Combat.animate(player, Move.FOCUS);
                player.heal(player.getMaxHealth() * 0.4f * boost);
                effect(player, MobEffects.RESISTANCE, 60, 2);
                Fx.HEAL.send(level, id, pos, Vec3.ZERO, skill.color, 1.6f, 28);
                Fx.particles(level, ParticleTypes.TOTEM_OF_UNDYING, chest, 40, 0.4, 0.4);
                Fx.sound(level, pos, SoundEvents.TOTEM_USE, 0.8f, 1.5f);
            }
            case CHALLENGE -> {
                Combat.animate(player, Move.ROAR);
                List<LivingEntity> ahead = RaceSkills.ahead(player, 14, 0.9);
                if (!ahead.isEmpty()) {
                    LivingEntity target = ahead.get(0);
                    effect(target, MobEffects.GLOWING, 200, 0);
                    effect(target, MobEffects.WEAKNESS, 200, 0);
                    if (target instanceof Mob mob) {
                        mob.setTarget(player);
                    }
                    Vec3 head = target.position().add(0, target.getBbHeight() * 0.6, 0);
                    Fx.DRAIN.send(level, id, head, chest.subtract(head), skill.color, 1, 16);
                    Fx.NOVA.send(level, target.getId(), head, Vec3.ZERO, skill.color, 2f, 12);
                }
                effect(player, MobEffects.STRENGTH, (int) (200 * boost), 0);
                Fx.AURA.send(level, id, pos, Vec3.ZERO, skill.color, 1, 30);
                Fx.sound(level, pos, SoundEvents.BELL_RESONATE, 1f, 1.4f);
            }
            case LONG_STEP -> {
                Combat.animate(player, Move.DASH);
                Vec3 eye = player.getEyePosition();
                Vec3 end = eye.add(flat.scale(9));
                HitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE, player));
                double reach = hit.getType() == HitResult.Type.MISS ? 9 : Math.max(0, eye.distanceTo(hit.getLocation()) - 0.7);
                Vec3 spot = pos;
                for (double d = reach; d > 0.4; d -= 0.5) {
                    Vec3 candidate = pos.add(flat.scale(d));
                    if (level.noCollision(player, player.getBoundingBox().move(candidate.subtract(pos)))) {
                        spot = candidate;
                        break;
                    }
                }
                Fx.DASH.send(level, id, pos, flat, skill.color, 1.4f, 10);
                Fx.particles(level, ParticleTypes.CLOUD, chest, 12, 0.3, 0.04);
                player.teleportTo(level, spot.x, spot.y, spot.z, Set.of(), player.getYRot(), player.getXRot(), true);
                player.fallDistance = 0;
                effect(player, MobEffects.SPEED, 40, 1);
                Fx.DASH.send(level, id, spot, flat, skill.color, 1.4f, 10);
                Fx.particles(level, ParticleTypes.CLOUD, spot.add(0, 1.1, 0), 12, 0.3, 0.04);
                Fx.sound(level, spot, SoundEvents.ENDERMAN_TELEPORT, 0.5f, 1.8f);
            }
            case MEDITATE -> {
                Combat.animate(player, Move.FOCUS);
                if (!kmod.com.ucdmrpg.cyber.Cyberware.isCyber(player)) {
                    Progression.refundEnergy(player, 60);
                }
                player.heal(3);
                player.removeEffect(MobEffects.POISON);
                player.removeEffect(MobEffects.WEAKNESS);
                player.removeEffect(MobEffects.SLOWNESS);
                player.removeEffect(MobEffects.NAUSEA);
                player.removeEffect(MobEffects.BLINDNESS);
                effect(player, MobEffects.REGENERATION, 100, 0);
                Fx.HEAL.send(level, id, pos, Vec3.ZERO, skill.color, 1.4f, 30);
                Fx.particles(level, ParticleTypes.ENCHANT, chest, 40, 0.5, 0.6);
                Fx.sound(level, pos, SoundEvents.BEACON_ACTIVATE, 0.7f, 1.8f);
            }
            case SWAP -> {
                Combat.animate(player, Move.CAST);
                List<LivingEntity> ahead = RaceSkills.ahead(player, 14, 0.9);
                if (!ahead.isEmpty()) {
                    LivingEntity target = ahead.get(0);
                    Vec3 there = target.position();
                    target.teleportTo(level, pos.x, pos.y, pos.z, Set.of(), target.getYRot(), target.getXRot(), true);
                    player.teleportTo(level, there.x, there.y, there.z, Set.of(), player.getYRot(), player.getXRot(),
                            true);
                    Combat.stagger(target, 24);
                    Fx.NOVA.send(level, id, there.add(0, 1, 0), Vec3.ZERO, skill.color, 2.5f, 12);
                    Fx.NOVA.send(level, target.getId(), pos.add(0, 1, 0), Vec3.ZERO, skill.color, 2.5f, 12);
                    Fx.particles(level, ParticleTypes.PORTAL, there.add(0, 1, 0), 30, 0.4, 0.6);
                    Fx.particles(level, ParticleTypes.PORTAL, pos.add(0, 1, 0), 30, 0.4, 0.6);
                    Fx.sound(level, there, SoundEvents.ENDERMAN_TELEPORT, 0.9f, 1.3f);
                    Fx.sound(level, pos, SoundEvents.ENDERMAN_TELEPORT, 0.9f, 0.9f);
                }
            }
            default -> {
            }
        }
    }
}
