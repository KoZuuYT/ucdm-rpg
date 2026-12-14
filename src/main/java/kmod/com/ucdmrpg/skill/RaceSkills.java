package kmod.com.ucdmrpg.skill;

import kmod.com.ucdmrpg.combat.Combat;
import kmod.com.ucdmrpg.combat.Fx;
import kmod.com.ucdmrpg.combat.Move;
import kmod.com.ucdmrpg.particle.ModParticles;
import kmod.com.ucdmrpg.progress.Progression;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

/** A segunda e a terceira habilidade de cada raça. */
final class RaceSkills {
    private static final double HUNT_RANGE = 12;
    private static final double BUBBLE_RANGE = 12;

    private RaceSkills() {
    }

    /** quem as habilidades podem ferir: nunca os próprios bichos nem jogadores protegidos (PvP desligado, time). */
    static List<LivingEntity> foes(ServerPlayer player, Vec3 center, double radius) {
        List<LivingEntity> found = Skills.around(player, center, radius);
        found.removeIf(target -> target instanceof Player other && !player.canHarmPlayer(other)
                || target instanceof TamableAnimal pet && pet.getOwner() == player);
        return found;
    }

    /** as que dependem de um alvo não gastam nada quando não há ninguém. */
    static boolean hasTarget(ServerPlayer player, Skill skill) {
        return switch (skill) {
            case WILD_HUNT -> !prey(player).isEmpty();
            case BUBBLE_PRISON -> !ahead(player, BUBBLE_RANGE, 0.7).isEmpty();
            default -> true;
        };
    }

    private static Vec3 chest(LivingEntity entity) {
        return entity.position().add(0, entity.getBbHeight() * 0.6, 0);
    }

    /** criaturas à frente, da mais perto para a mais longe, sem parede no caminho. */
    private static List<LivingEntity> ahead(ServerPlayer player, double range, double cone) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        List<LivingEntity> found = foes(player, eye, range);
        found.removeIf(target -> chest(target).subtract(eye).normalize().dot(look) < cone
                || !player.hasLineOfSight(target));
        found.sort(Comparator.comparingDouble(player::distanceToSqr));
        return found;
    }

    private static List<LivingEntity> prey(ServerPlayer player) {
        List<LivingEntity> found = foes(player, player.position().add(0, 1, 0), HUNT_RANGE);
        found.removeIf(target -> !player.hasLineOfSight(target));
        found.sort(Comparator.comparingDouble(player::distanceToSqr));
        return found;
    }

    /** o chão para onde o jogador está olhando. */
    private static Vec3 aimed(ServerPlayer player, double range) {
        ServerLevel level = player.level();
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(range));
        HitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                player));
        Vec3 point = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
        // se mirou numa criatura, o ponto é o pé dela
        for (LivingEntity target : ahead(player, range, 0.985)) {
            if (target.distanceToSqr(eye) < point.distanceToSqr(eye)) {
                return target.position();
            }
        }
        Vec3 from = point.subtract(player.getLookAngle().scale(0.3));
        HitResult floor = level.clip(new ClipContext(from, from.add(0, -24, 0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        return floor.getType() == HitResult.Type.MISS ? from : floor.getLocation();
    }

    private static void debris(ServerLevel level, Vec3 pos, int count, double spread) {
        var state = level.getBlockState(BlockPos.containing(pos.x, pos.y - 0.3, pos.z));
        if (!state.isAir()) {
            Fx.particles(level, new BlockParticleOption(ParticleTypes.BLOCK, state), pos.add(0, 0.2, 0), count,
                    spread, 0.35);
        }
    }

    private static void effect(LivingEntity target, MobEffectInstance instance) {
        target.addEffect(instance);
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
            case WAR_CRY -> {
                Combat.animate(player, Move.ROAR);
                int time = (int) (240 * boost);
                for (ServerPlayer ally : level.players()) {
                    if (ally.distanceToSqr(player) < 100) {
                        effect(ally, new MobEffectInstance(MobEffects.STRENGTH, time, 0));
                        effect(ally, new MobEffectInstance(MobEffects.RESISTANCE, time, 0));
                        Fx.AURA.send(level, ally.getId(), ally.position(), Vec3.ZERO, skill.color, 1, 30);
                    }
                }
                for (LivingEntity target : foes(player, chest, 6)) {
                    Skills.harm(player, target, Skills.power(player, 3), pos, 1.4);
                    Combat.stagger(target, 40);
                }
                Fx.NOVA.send(level, id, chest, Vec3.ZERO, skill.color, 6, 16);
                Fx.SHOCKWAVE.send(level, 0, pos, Vec3.ZERO, 0xFFF2C0, 10, 22);
                Fx.particles(level, ModParticles.SPARK, chest.add(0, 0.8, 0), 24, 0.6, 0.2);
                Fx.sound(level, pos, SoundEvents.RAVAGER_ROAR, 0.8f, 1.6f);
                Fx.sound(level, pos, SoundEvents.BELL_RESONATE, 1.2f, 1.3f);
            }
            case LIMIT_BREAK -> {
                Combat.animate(player, Move.RAISE);
                int time = (int) (240 * boost);
                effect(player, new MobEffectInstance(MobEffects.SPEED, time, 1));
                effect(player, new MobEffectInstance(MobEffects.STRENGTH, time, 1));
                effect(player, new MobEffectInstance(MobEffects.HASTE, time, 1));
                effect(player, new MobEffectInstance(MobEffects.RESISTANCE, time, 0));
                Progression.refundStamina(player, 500);
                Skills.channel(player, skill, time);
                Fx.PILLAR.send(level, 0, pos, Vec3.ZERO, skill.color, 1.6f, 24);
                Fx.NOVA.send(level, id, chest, Vec3.ZERO, skill.color, 4, 18);
                Fx.particles(level, ModParticles.SPARK, chest, 50, 0.6, 0.35);
                Fx.particles(level, ParticleTypes.END_ROD, chest, 24, 0.4, 0.2);
                Fx.sound(level, pos, SoundEvents.TOTEM_USE, 0.5f, 1.4f);
                Fx.sound(level, pos, SoundEvents.TRIDENT_THUNDER.value(), 0.6f, 1.5f);
            }
            case RAIL_CANNON -> {
                Combat.animate(player, Move.AIM);
                Skills.channel(player, skill, 12);
                Fx.CHARGE.send(level, id, pos, Vec3.ZERO, skill.color, 1.2f, 10);
                Fx.sound(level, pos, SoundEvents.RESPAWN_ANCHOR_CHARGE, 1f, 1.9f);
            }
            case ORBITAL_STRIKE -> {
                Combat.animate(player, Move.RAISE);
                Skills.Channel channel = Skills.channel(player, skill, 32);
                channel.spot = aimed(player, 32);
                Fx.SIGIL.send(level, 0, channel.spot, Vec3.ZERO, skill.color, 4.5f, 30);
                Fx.sound(level, pos, SoundEvents.BEACON_ACTIVATE, 0.8f, 2f);
                Fx.sound(level, channel.spot, SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.4f, 0.7f);
            }
            case CROSS_CLAWS -> {
                Combat.animate(player, Move.CLAW);
                Combat.push(player, new Vec3(flat.x * 0.45, 0.1, flat.z * 0.45));
                Skills.Channel channel = Skills.channel(player, skill, 61);
                for (LivingEntity target : foes(player, chest.add(flat.scale(2)), 2.6)) {
                    if (Skills.harm(player, target, Skills.power(player, 7), pos, 0.5)) {
                        channel.targets.add(target);
                    }
                }
                Fx.CLAWS.send(level, 0, chest.add(flat.scale(1.8)), look, skill.color, 1.6f, 10);
                Fx.particles(level, ModParticles.PAW, chest.add(flat.scale(1.8)), 8, 0.7, 0.05);
                Fx.sound(level, pos, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 1.5f);
                Fx.sound(level, pos, SoundEvents.FOX_BITE, 1f, 1f);
            }
            case WILD_HUNT -> {
                List<LivingEntity> targets = prey(player);
                int most = Math.min(targets.size(), boost > 1 ? 7 : 5);
                Skills.Channel channel = Skills.channel(player, skill, most * 5 + 1);
                channel.targets.addAll(targets.subList(0, most));
                effect(player, new MobEffectInstance(MobEffects.RESISTANCE, most * 5 + 10, 4, false, false));
                effect(player, new MobEffectInstance(MobEffects.SPEED, 80, 1, false, false));
                Fx.sound(level, pos, SoundEvents.FOX_SCREECH, 0.8f, 1f);
                Fx.particles(level, ModParticles.PAW, chest, 16, 0.6, 0.1);
            }
            case BEAST_ROAR -> {
                Combat.animate(player, Move.ROAR);
                for (LivingEntity target : foes(player, chest, 9)) {
                    if (chest(target).subtract(chest).multiply(1, 0, 1).normalize().dot(flat) > 0.45) {
                        Skills.harm(player, target, Skills.power(player, 5), pos, 1.6);
                        Combat.stagger(target, (int) (90 * boost));
                    }
                }
                Fx.ROAR.send(level, id, player.getEyePosition(), flat, skill.color, 9, 18);
                Fx.particles(level, ParticleTypes.ANGRY_VILLAGER, chest.add(0, 0.9, 0), 4, 0.4, 0);
                Fx.sound(level, pos, SoundEvents.RAVAGER_ROAR, 1.4f, 0.7f);
                Fx.sound(level, pos, SoundEvents.ENDER_DRAGON_GROWL, 0.35f, 1.3f);
            }
            case EARTH_SPLITTER -> {
                Combat.animate(player, Move.LEAP);
                Combat.push(player, new Vec3(flat.x * 0.35, 0.72, flat.z * 0.35));
                Skills.channel(player, skill, 46);
                debris(level, pos, 24, 0.5);
                Fx.sound(level, pos, SoundEvents.GOAT_LONG_JUMP, 1.2f, 0.7f);
            }
            case BUBBLE_PRISON -> {
                Combat.animate(player, Move.CAST);
                List<LivingEntity> targets = ahead(player, BUBBLE_RANGE, 0.7);
                Skills.Channel channel = Skills.channel(player, skill, (int) (60 * boost));
                for (LivingEntity target : targets.subList(0, Math.min(3, targets.size()))) {
                    if (target.getMaxHealth() > 150) {
                        continue;
                    }
                    channel.targets.add(target);
                    Fx.BUBBLE.send(level, target.getId(), target.position(), Vec3.ZERO, skill.color,
                            Math.max(target.getBbWidth(), target.getBbHeight()) * 0.75f, channel.duration);
                    Fx.ELECTRIC.send(level, 0, chest, chest(target).subtract(chest), skill.color, 1, 8);
                }
                Fx.particles(level, ModParticles.DROP, chest.add(flat), 16, 0.4, 0.15);
                Fx.sound(level, pos, SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, 2f, 1.2f);
                Fx.sound(level, pos, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 0.6f, 1.7f);
            }
            case TSUNAMI -> {
                Combat.animate(player, Move.SLAM);
                Skills.Channel channel = Skills.channel(player, skill, 24);
                channel.spot = pos.add(flat);
                Fx.WAVE.send(level, 0, channel.spot, flat.scale(0.65), skill.color, 4.5f, 24);
                Fx.SHOCKWAVE.send(level, 0, pos, Vec3.ZERO, skill.color, 4, 12);
                Fx.sound(level, pos, SoundEvents.TRIDENT_RIPTIDE_3.value(), 1.2f, 0.7f);
                Fx.sound(level, pos, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.4f, 0.6f);
            }
            case GRAVE_GRASP -> {
                Combat.animate(player, Move.GRIP);
                int time = (int) (80 * boost);
                Skills.Channel channel = Skills.channel(player, skill, time);
                channel.spot = aimed(player, 20);
                Fx.SIGIL.send(level, 0, channel.spot, Vec3.ZERO, skill.color, 4.5f, time);
                Fx.HANDS.send(level, 0, channel.spot, Vec3.ZERO, skill.color, 4.5f, time);
                debris(level, channel.spot, 40, 2);
                Fx.sound(level, channel.spot, SoundEvents.ZOMBIE_VILLAGER_CURE, 0.5f, 0.6f);
                Fx.sound(level, channel.spot, SoundEvents.SKELETON_AMBIENT, 1.4f, 0.5f);
            }
            case SOUL_LEGION -> {
                Combat.animate(player, Move.RAISE);
                int time = (int) (200 * boost);
                Skills.channel(player, skill, time);
                Fx.SOULS.send(level, id, pos, Vec3.ZERO, skill.color, 1, time);
                Fx.particles(level, ParticleTypes.SOUL, chest, 24, 0.8, 0.05);
                Fx.particles(level, ModParticles.BONE, chest, 18, 0.5, 0.2);
                Fx.sound(level, pos, SoundEvents.SOUL_ESCAPE.value(), 2f, 0.6f);
                Fx.sound(level, pos, SoundEvents.WITHER_AMBIENT, 0.4f, 1.6f);
            }
            case SONIC_BOOM -> {
                Combat.animate(player, Move.AIM);
                Skills.channel(player, skill, 14);
                Fx.CHARGE.send(level, id, pos, Vec3.ZERO, skill.color, 1.2f, 12);
                Fx.sound(level, pos, SoundEvents.WARDEN_SONIC_CHARGE, 1f, 1.4f);
            }
            case SCULK_ERUPTION -> {
                Combat.animate(player, Move.SLAM);
                int time = (int) (100 * boost) + 1;
                Skills.channel(player, skill, time);
                Fx.SIGIL.send(level, 0, pos, Vec3.ZERO, skill.color, 7, time);
                Fx.PILLAR.send(level, 0, pos, Vec3.ZERO, skill.color, 1.2f, 16);
                Fx.sound(level, pos, SoundEvents.WARDEN_EMERGE, 0.7f, 1.6f);
                Fx.sound(level, pos, SoundEvents.SCULK_CATALYST_BLOOM, 2f, 0.8f);
            }
            default -> {
            }
        }
    }

    /** o que acontece a cada tick; true quando o efeito acabou antes da hora. */
    static boolean tick(Skills.Channel channel, ServerPlayer player, int tick) {
        ServerLevel level = player.level();
        Vec3 pos = player.position();
        Vec3 chest = pos.add(0, 1.1, 0);
        Skill skill = channel.skill;
        switch (skill) {
            case LIMIT_BREAK -> {
                if (tick % 20 == 0) {
                    Fx.AURA.send(level, player.getId(), pos, Vec3.ZERO, skill.color, 1.1f, 22);
                    Fx.sound(level, pos, SoundEvents.AMETHYST_BLOCK_CHIME, 0.5f, 0.8f);
                }
                if (tick % 3 == 0) {
                    Fx.particles(level, ModParticles.SPARK, chest, 2, 0.4, 0.05);
                }
            }
            case RAIL_CANNON -> {
                if (tick == 10) {
                    rail(player, skill);
                    return true;
                }
            }
            case SONIC_BOOM -> {
                if (tick == 12) {
                    boom(player, skill);
                    return true;
                }
            }
            case ORBITAL_STRIKE -> {
                if (tick == 24) {
                    Fx.PILLAR.send(level, 0, channel.spot, Vec3.ZERO, skill.color, 3.5f, 20);
                    Fx.sound(level, channel.spot, SoundEvents.TRIDENT_THUNDER.value(), 2f, 1.2f);
                }
                if (tick == 28) {
                    for (LivingEntity target : foes(player, channel.spot.add(0, 1, 0), 4.5)) {
                        Skills.harm(player, target, Skills.power(player, 20), channel.spot, 1.4);
                        target.igniteForSeconds(3);
                    }
                    Fx.SHOCKWAVE.send(level, 0, channel.spot, Vec3.ZERO, 0xFFFFFF, 7, 18);
                    Fx.NOVA.send(level, 0, channel.spot.add(0, 1, 0), Vec3.ZERO, skill.color, 5, 14);
                    Fx.particles(level, ParticleTypes.EXPLOSION_EMITTER, channel.spot, 1, 0, 0);
                    Fx.particles(level, ParticleTypes.ELECTRIC_SPARK, channel.spot.add(0, 1, 0), 90, 1.5, 1);
                    debris(level, channel.spot, 60, 2);
                    Fx.sound(level, channel.spot, SoundEvents.GENERIC_EXPLODE.value(), 2f, 0.8f);
                    return true;
                }
            }
            case CROSS_CLAWS -> {
                // as garras deixam sangrando
                if (tick > 0 && tick % 15 == 0) {
                    for (LivingEntity target : channel.targets) {
                        if (target.isAlive()) {
                            Skills.harm(player, target, Skills.power(player, 1.5f), pos, 0);
                            Fx.particles(level, ParticleTypes.DAMAGE_INDICATOR, chest(target), 4, 0.2, 0.1);
                            Fx.sound(level, chest(target), SoundEvents.PLAYER_ATTACK_WEAK, 0.7f, 0.6f);
                        }
                    }
                }
            }
            case WILD_HUNT -> {
                if (tick % 5 == 0 && tick / 5 < channel.targets.size()) {
                    hunt(player, channel.targets.get(tick / 5), skill);
                }
            }
            case EARTH_SPLITTER -> {
                if (tick > 5 && (player.onGround() || tick > 30) && channel.targets.isEmpty() && channel.way != null) {
                    channel.way = null;
                    channel.spot = pos;
                    channel.tick = 100;
                    channel.duration = 114;
                    Combat.animate(player, Move.SLAM);
                    Fx.FISSURE.send(level, 0, pos, Vec3.ZERO, skill.color, 8, 26);
                    Fx.sound(level, pos, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.4f, 0.7f);
                    Fx.sound(level, pos, SoundEvents.GENERIC_EXPLODE.value(), 0.9f, 0.6f);
                }
                // três ondas de tremor, cada uma mais longe
                if (channel.way == null && (tick == 100 || tick == 104 || tick == 108)) {
                    int wave = (tick - 100) / 4;
                    double reach = 3 + wave * 2.5;
                    Fx.SHOCKWAVE.send(level, 0, channel.spot, Vec3.ZERO, skill.color, (float) reach, 12);
                    for (int i = 0; i < 10 + wave * 6; i++) {
                        double angle = i * Math.PI * 2 / (10 + wave * 6);
                        debris(level, channel.spot.add(Math.cos(angle) * reach * 0.8, 0,
                                Math.sin(angle) * reach * 0.8), 8, 0.2);
                    }
                    for (LivingEntity target : foes(player, channel.spot.add(0, 1, 0), reach)) {
                        if (!channel.targets.contains(target)) {
                            channel.targets.add(target);
                            Skills.harm(player, target, Skills.power(player, 14), channel.spot, 0.6);
                            Combat.push(target, new Vec3(target.getDeltaMovement().x, 0.65,
                                    target.getDeltaMovement().z));
                        }
                    }
                }
            }
            case BUBBLE_PRISON -> {
                boolean pop = tick >= channel.duration - 1;
                for (LivingEntity target : channel.targets) {
                    if (!target.isAlive()) {
                        continue;
                    }
                    double rise = tick < 14 ? 0.11 : Math.sin(tick * 0.3) * 0.02;
                    Combat.push(target, new Vec3(0, rise, 0));
                    target.resetFallDistance();
                    if (tick % 8 == 0) {
                        Fx.particles(level, ParticleTypes.BUBBLE_POP, chest(target), 8, 0.4, 0.02);
                    }
                    if (pop) {
                        Skills.harm(player, target, Skills.power(player, 9), target.position(), 0.2);
                        Fx.particles(level, ModParticles.DROP, chest(target), 30, 0.5, 0.3);
                        Fx.particles(level, ParticleTypes.SPLASH, chest(target), 40, 0.6, 0.3);
                        Fx.sound(level, chest(target), SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 2f, 0.7f);
                        Fx.sound(level, chest(target), SoundEvents.PLAYER_SPLASH, 0.9f, 1.3f);
                    }
                }
                return channel.targets.isEmpty();
            }
            case TSUNAMI -> {
                Vec3 flat = channel.way;
                Vec3 side = new Vec3(flat.z, 0, -flat.x);
                Vec3 front = channel.spot.add(flat.scale(0.65 * tick));
                for (LivingEntity target : foes(player, front.add(0, 1, 0), 5)) {
                    Vec3 offset = target.position().subtract(front);
                    if (Math.abs(offset.dot(flat)) < 1.4 && Math.abs(offset.dot(side)) < 4.8) {
                        if (!channel.targets.contains(target)) {
                            channel.targets.add(target);
                            Skills.harm(player, target, Skills.power(player, 13), front.subtract(flat), 0.3);
                            target.clearFire();
                        }
                        if (target.getMaxHealth() <= 150) {
                            Combat.push(target, new Vec3(flat.x * 0.8, 0.25, flat.z * 0.8));
                        }
                    }
                }
                for (ServerPlayer ally : level.players()) {
                    if (ally.position().distanceToSqr(front) < 16 && !channel.targets.contains(ally)) {
                        channel.targets.add(ally);
                        ally.heal(Skills.power(player, 4));
                        ally.clearFire();
                    }
                }
                for (int i = -4; i <= 4; i += 2) {
                    Fx.particles(level, ParticleTypes.SPLASH, front.add(side.scale(i)).add(0, 0.3, 0), 6, 0.4, 0.1);
                    Fx.particles(level, ModParticles.DROP, front.add(side.scale(i)).add(0, 1.5, 0), 1, 0.5, 0.1);
                }
                if (tick % 6 == 0) {
                    Fx.sound(level, front, SoundEvents.PLAYER_SPLASH, 1f, 0.7f);
                }
            }
            case GRAVE_GRASP -> {
                if (tick % 10 == 0) {
                    for (LivingEntity target : foes(player, channel.spot.add(0, 1, 0), 4.5)) {
                        Skills.harm(player, target, Skills.power(player, 2.5f), channel.spot, 0);
                        effect(target, new MobEffectInstance(MobEffects.SLOWNESS, 14, 6, false, false));
                        Combat.push(target, new Vec3(0, Math.min(0, target.getDeltaMovement().y), 0));
                        Fx.particles(level, ModParticles.BONE, target.position().add(0, 0.4, 0), 6, 0.3, 0.1);
                    }
                    Fx.sound(level, channel.spot, SoundEvents.SOUL_SOIL_BREAK, 1.6f, 0.6f);
                }
                if (tick % 4 == 0) {
                    Fx.particles(level, ParticleTypes.SCULK_SOUL, channel.spot.add(0, 0.3, 0), 1, 2.5, 0.01);
                }
            }
            case SOUL_LEGION -> {
                if (tick % 12 == 6) {
                    List<LivingEntity> near = foes(player, chest, 10);
                    near.removeIf(target -> !player.hasLineOfSight(target));
                    near.stream().min(Comparator.comparingDouble(player::distanceToSqr)).ifPresent(target -> {
                        double angle = tick * 0.21;
                        Vec3 from = chest.add(Math.cos(angle) * 1.1, 0.5, Math.sin(angle) * 1.1);
                        Fx.SOUL.send(level, 0, from, chest(target).subtract(from), skill.color, 1, 7);
                        Skills.harm(player, target, Skills.power(player, 5), pos, 0.2);
                        player.heal(1);
                        Fx.particles(level, ParticleTypes.SOUL, chest(target), 3, 0.3, 0.03);
                        Fx.sound(level, from, SoundEvents.VEX_CHARGE, 0.5f, 0.7f);
                    });
                }
            }
            case SCULK_ERUPTION -> {
                if (tick % 20 == 10) {
                    for (LivingEntity target : foes(player, channel.spot.add(0, 1, 0), 7)) {
                        Skills.harm(player, target, Skills.power(player, 5), channel.spot, 0.3);
                        effect(target, new MobEffectInstance(MobEffects.SLOWNESS, 30, 2, false, false));
                        if (target instanceof Player) {
                            effect(target, new MobEffectInstance(MobEffects.DARKNESS, 40, 0, false, false));
                        }
                        Fx.PILLAR.send(level, 0, target.position(), Vec3.ZERO, skill.color, 0.7f, 10);
                    }
                    if (player.position().distanceToSqr(channel.spot) < 49) {
                        player.heal(1.5f);
                    }
                    Fx.SHOCKWAVE.send(level, 0, channel.spot, Vec3.ZERO, skill.color, 7, 16);
                    Fx.sound(level, channel.spot, SoundEvents.WARDEN_HEARTBEAT, 2f, 0.9f);
                    Fx.sound(level, channel.spot, SoundEvents.SCULK_CLICKING, 1.4f, 0.8f);
                }
                if (tick % 2 == 0) {
                    Fx.particles(level, ParticleTypes.SCULK_CHARGE_POP, channel.spot.add(0, 0.3, 0), 3, 3.2, 0.03);
                    Fx.particles(level, ParticleTypes.SCULK_SOUL, channel.spot.add(0, 0.2, 0), 1, 3, 0.05);
                }
            }
            default -> {
                return true;
            }
        }
        return false;
    }

    /** até onde um tiro reto vai antes de bater numa parede, acertando todos no caminho. */
    private static Vec3 line(ServerPlayer player, double range, double width, java.util.function.Consumer<LivingEntity> hit) {
        ServerLevel level = player.level();
        Vec3 start = player.getEyePosition().add(0, -0.25, 0);
        Vec3 end = start.add(player.getLookAngle().scale(range));
        HitResult wall = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                player));
        if (wall.getType() != HitResult.Type.MISS) {
            end = wall.getLocation();
        }
        for (LivingEntity target : foes(player, start.lerp(end, 0.5), start.distanceTo(end) / 2 + 1)) {
            if (target.getBoundingBox().inflate(width).clip(start, end).isPresent()) {
                hit.accept(target);
            }
        }
        return end;
    }

    private static void rail(ServerPlayer player, Skill skill) {
        ServerLevel level = player.level();
        Vec3 look = player.getLookAngle();
        Vec3 start = player.getEyePosition().add(0, -0.25, 0).add(look.scale(0.9));
        Vec3 end = line(player, 30, 0.45,
                target -> Skills.harm(player, target, Skills.power(player, 15), player.position(), 0.9));
        Fx.BEAM.send(level, 0, start, end.subtract(start), skill.color, 0.55f, 12);
        Fx.BOLT_END.send(level, 0, end, Vec3.ZERO, skill.color, 1.4f, 12);
        for (double d = 0; d < 1; d += 0.06) {
            Fx.particles(level, ModParticles.BIT, start.lerp(end, d), 1, 0.15, 0.02);
        }
        Combat.push(player, player.getDeltaMovement().add(look.multiply(-0.35, 0, -0.35)));
        Fx.sound(level, start, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.2f, 1.6f);
        Fx.sound(level, start, SoundEvents.TRIDENT_THUNDER.value(), 0.8f, 2f);
    }

    private static void boom(ServerPlayer player, Skill skill) {
        ServerLevel level = player.level();
        Vec3 look = player.getLookAngle();
        Vec3 start = player.getEyePosition().add(0, -0.25, 0).add(look.scale(0.9));
        Vec3 end = line(player, 20, 0.7, target -> {
            // o estrondo atravessa armaduras
            target.setInvulnerableTime(0);
            if (target.hurtServer(level, player.damageSources().sonicBoom(player), Skills.power(player, 14))) {
                Vec3 push = look.multiply(1, 0, 1).normalize();
                target.knockback(1.6, -push.x, -push.z, player.damageSources().sonicBoom(player), 1);
                target.syncVelocity = true;
                Fx.HEAVY_HIT.send(level, target.getId(), chest(target), push, skill.color, 1.3f, 10);
            }
        });
        Fx.RINGS.send(level, 0, start, end.subtract(start), skill.color, 1.3f, 16);
        for (double d = 0.05; d < 1; d += 0.12) {
            Fx.particles(level, ParticleTypes.SONIC_BOOM, start.lerp(end, d), 1, 0, 0);
        }
        Fx.sound(level, start, SoundEvents.WARDEN_SONIC_BOOM, 1.4f, 1.1f);
    }

    /** um salto da caçada: aparece atrás do alvo e golpeia. */
    private static void hunt(ServerPlayer player, LivingEntity target, Skill skill) {
        if (!target.isAlive() || target.level() != player.level()) {
            return;
        }
        ServerLevel level = player.level();
        Vec3 from = player.position();
        Vec3 way = target.position().subtract(from).multiply(1, 0, 1).normalize();
        Vec3 behind = target.position().add(way.scale(target.getBbWidth() / 2 + 0.8));
        if (level.noCollision(player, player.getBoundingBox().move(behind.subtract(from)))) {
            player.teleportTo(behind.x, behind.y, behind.z);
            player.resetFallDistance();
        }
        Skills.harm(player, target, Skills.power(player, 9), from, 0.4);
        Fx.ELECTRIC.send(level, 0, from.add(0, 1, 0), chest(target).subtract(from.add(0, 1, 0)), skill.color, 1, 8);
        Fx.CLAWS.send(level, 0, chest(target), way, skill.color, 1.3f, 9);
        Fx.particles(level, ModParticles.PAW, chest(target), 6, 0.4, 0.08);
        Fx.sound(level, chest(target), SoundEvents.PLAYER_ATTACK_CRIT, 1f, 1.4f);
        Fx.sound(level, chest(target), SoundEvents.ENDERMAN_TELEPORT, 0.35f, 1.9f);
    }
}
