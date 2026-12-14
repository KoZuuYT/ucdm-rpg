package kmod.com.ucdmrpg.skill;

import kmod.com.ucdmrpg.character.CharacterSheet;
import kmod.com.ucdmrpg.character.Characters;
import kmod.com.ucdmrpg.combat.Combat;
import kmod.com.ucdmrpg.combat.CombatPackets;
import kmod.com.ucdmrpg.combat.Fx;
import kmod.com.ucdmrpg.combat.Move;
import kmod.com.ucdmrpg.progress.Progression;
import kmod.com.ucdmrpg.progress.Stats;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** O que cada habilidade faz. */
public final class Skills {
    /** um projétil simulado só no servidor (o cliente desenha o rastro). */
    private static final class Bolt {
        ServerPlayer owner;
        ServerLevel level;
        Vec3 pos;
        Vec3 velocity;
        float damage;
        float blast;
        double gravity;
        int color;
        int life;
        int id;
        int delay;
        ParticleOptions trail;
    }

    /** um efeito que dura vários ticks (rajada de socos, sopro, investida, barreira). */
    static final class Channel {
        UUID owner;
        Skill skill;
        int tick;
        int duration;
        /** força comprada na árvore (vale enquanto o efeito durar). */
        float boost;
        ServerLevel level;
        /** ponto, direção e alvos usados pelas habilidades de raça. */
        Vec3 spot;
        Vec3 way;
        final List<LivingEntity> targets = new ArrayList<>();
    }

    private static final List<Bolt> BOLTS = new ArrayList<>();
    private static final List<Channel> CHANNELS = new ArrayList<>();
    /** quanto a barreira de cada jogador ainda aguenta. */
    private static final java.util.Map<UUID, Float> BARRIERS = new java.util.HashMap<>();
    private static int nextBolt = 1;
    /** multiplicador de força da habilidade que está agindo agora. */
    static float boost = 1;

    private Skills() {
    }

    public static void use(ServerPlayer player, int slot) {
        if (slot < 0 || slot >= Skill.SLOTS || !Characters.has(player) || !player.isAlive()) {
            return;
        }
        CharacterSheet sheet = player.getAttached(Characters.SHEET);
        Skill skill = Skill.of(sheet, slot);
        ServerLevel level = player.level();
        long now = level.getGameTime();
        Cooldowns cooldowns = Progression.cooldowns(player);
        if (cooldowns.ready().get(slot) > now) {
            return;
        }
        int tree = Progression.progress(player).tree();
        boolean racial = slot < SkillTree.SKILLS;
        if (racial && !SkillTree.has(tree, slot, SkillTree.UNLOCK)) {
            player.sendOverlayMessage(Component.translatable("message.ucdmrpg.skill_locked"));
            Fx.sound(level, player.position(), SoundEvents.CHEST_LOCKED, 0.6f, 1.4f);
            return;
        }
        if (!RaceSkills.hasTarget(player, skill)) {
            player.sendOverlayMessage(Component.translatable("message.ucdmrpg.no_target"));
            Fx.sound(level, player.position(), SoundEvents.DISPENSER_FAIL, 0.7f, 1.2f);
            return;
        }
        boolean swift = racial && SkillTree.has(tree, slot, SkillTree.SWIFT);
        float cost = skill.energy * (sheet.archetype().equals("sage") ? 0.8f : 1)
                * (swift ? SkillTree.SWIFT_COST : 1);
        if (!Progression.spendEnergy(player, cost)) {
            player.sendOverlayMessage(Component.translatable("message.ucdmrpg.no_energy"));
            Fx.sound(level, player.position(), SoundEvents.BEACON_DEACTIVATE, 0.5f, 1.8f);
            return;
        }
        int wait = Math.max(6, Math.round(skill.cooldown * Progression.stats(player).cooldownFactor()
                * (swift ? SkillTree.SWIFT_COOLDOWN : 1)));
        player.setAttached(Progression.COOLDOWNS, cooldowns.with(slot, now + wait, wait));
        boost = racial && SkillTree.has(tree, slot, SkillTree.POWER) ? SkillTree.POWER_BONUS : 1;
        cast(player, skill);
        boost = 1;
    }

    static Vec3 forward(ServerPlayer player) {
        return player.getLookAngle().multiply(1, 0, 1).normalize();
    }

    static float power(ServerPlayer player, float base) {
        Stats stats = Progression.stats(player);
        return base * boost * stats.skillPower() * (1 + Math.max(0, stats.meleeMultiplier()) * 0.3f);
    }

    static List<LivingEntity> around(ServerPlayer player, Vec3 center, double radius) {
        List<LivingEntity> found = new ArrayList<>();
        for (Entity entity : player.level().getEntities(player, new AABB(center, center).inflate(radius))) {
            if (entity instanceof LivingEntity living && living.isAlive() && !(entity instanceof ArmorStand)
                    && living.position().add(0, living.getBbHeight() / 2, 0).distanceTo(center)
                    <= radius + living.getBbWidth() / 2) {
                found.add(living);
            }
        }
        return found;
    }

    static boolean harm(ServerPlayer player, LivingEntity target, float damage, Vec3 from, double knockback) {
        var source = player.damageSources().playerAttack(player);
        target.setInvulnerableTime(0);
        if (!target.hurtServer(player.level(), source, damage)) {
            return false;
        }
        Vec3 push = target.position().subtract(from).multiply(1, 0, 1).normalize();
        if (knockback > 0) {
            target.knockback(knockback, -push.x, -push.z, source, damage);
            target.syncVelocity = true;
        }
        Vec3 point = target.position().add(0, target.getBbHeight() * 0.6, 0);
        Fx.HIT.send(player.level(), target.getId(), point, push, 0xFFFFFF, 1, 8);
        return true;
    }

    static Channel channel(ServerPlayer player, Skill skill, int duration) {
        Channel channel = new Channel();
        channel.owner = player.getUUID();
        channel.skill = skill;
        channel.duration = duration;
        channel.boost = boost;
        channel.level = player.level();
        channel.spot = player.position();
        channel.way = forward(player);
        CHANNELS.add(channel);
        return channel;
    }

    private static void bolt(ServerPlayer player, Vec3 direction, double speed, float damage, float blast, int color,
                             float size, ParticleOptions trail, double gravity, int delay) {
        Bolt bolt = new Bolt();
        bolt.owner = player;
        bolt.level = player.level();
        bolt.pos = player.getEyePosition().add(direction.scale(0.8)).add(0, -0.2, 0);
        bolt.velocity = direction.scale(speed);
        bolt.damage = damage;
        bolt.blast = blast;
        bolt.color = color;
        bolt.gravity = gravity;
        bolt.trail = trail;
        bolt.life = 40;
        bolt.delay = delay;
        bolt.id = nextBolt++;
        BOLTS.add(bolt);
        if (delay == 0) {
            launch(bolt, size);
        }
    }

    private static void launch(Bolt bolt, float size) {
        Fx.BOLT.send(bolt.level, bolt.id, bolt.pos, bolt.velocity, bolt.color, size, bolt.life);
        Fx.sound(bolt.level, bolt.pos, SoundEvents.FIRECHARGE_USE, 0.6f, 1.6f);
        Fx.sound(bolt.level, bolt.pos, SoundEvents.AMETHYST_BLOCK_CHIME, 0.7f, 0.8f);
    }

    private static void cast(ServerPlayer player, Skill skill) {
        ServerLevel level = player.level();
        Vec3 pos = player.position();
        Vec3 chest = pos.add(0, 1.1, 0);
        Vec3 look = player.getLookAngle();
        Vec3 flat = forward(player);
        switch (skill) {
            case SECOND_WIND -> {
                Combat.animate(player, Move.FOCUS);
                player.heal(power(player, 6));
                Progression.refundStamina(player, 200);
                Fx.HEAL.send(level, player.getId(), pos, Vec3.ZERO, skill.color, 1.2f, 24);
                Fx.particles(level, ParticleTypes.HAPPY_VILLAGER, chest, 18, 0.5, 0.1);
                Fx.sound(level, pos, SoundEvents.BEACON_POWER_SELECT, 0.8f, 1.6f);
            }
            case OVERLOAD -> {
                Combat.animate(player, Move.SLAM);
                for (LivingEntity target : RaceSkills.foes(player, chest, 5)) {
                    harm(player, target, power(player, 5), pos, 0.6);
                    Combat.stagger(target, 40);
                    Fx.ELECTRIC.send(level, target.getId(), chest,
                            target.position().add(0, target.getBbHeight() / 2, 0).subtract(chest), skill.color, 1, 10);
                }
                player.addEffect(new MobEffectInstance(MobEffects.SPEED, (int) (100 * boost), 1, false, false));
                player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, (int) (100 * boost), 0, false, false));
                Fx.NOVA.send(level, player.getId(), chest, Vec3.ZERO, skill.color, 5, 14);
                Fx.particles(level, ParticleTypes.ELECTRIC_SPARK, chest, 60, 0.8, 1.2);
                Fx.sound(level, pos, SoundEvents.TRIDENT_THUNDER.value(), 0.5f, 1.8f);
                Fx.sound(level, pos, SoundEvents.RESPAWN_ANCHOR_CHARGE, 1f, 1.6f);
            }
            case POUNCE -> {
                Combat.animate(player, Move.LEAP);
                Combat.push(player, new Vec3(flat.x * 1.25, 0.45, flat.z * 1.25));
                channel(player, skill, 14);
                Fx.DASH.send(level, player.getId(), pos, flat, skill.color, 1, 14);
                Fx.sound(level, pos, SoundEvents.FOX_AGGRO, 0.9f, 1.2f);
            }
            case HORN_CHARGE -> {
                Combat.animate(player, Move.DASH);
                channel(player, skill, 12);
                Fx.DASH.send(level, player.getId(), pos, flat, skill.color, 1.5f, 12);
                Fx.sound(level, pos, SoundEvents.RAVAGER_ROAR, 0.8f, 1.2f);
            }
            case WING_LEAP -> {
                Combat.animate(player, Move.LEAP);
                Combat.push(player, new Vec3(flat.x * 0.7, 1.15, flat.z * 0.7));
                player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, (int) (120 * boost), 0, false, false));
                Fx.SHOCKWAVE.send(level, 0, pos, Vec3.ZERO, skill.color, 3, 12);
                Fx.particles(level, ParticleTypes.GUST, pos, 2, 0.3, 0);
                for (LivingEntity target : RaceSkills.foes(player, chest, 3.5)) {
                    harm(player, target, power(player, 4), pos, 1.1);
                }
                Fx.sound(level, pos, SoundEvents.ENDER_DRAGON_FLAP, 1f, 1.3f);
            }
            case DRAGON_BREATH -> {
                Combat.animate(player, Move.BREATH);
                channel(player, skill, 28);
                Fx.BREATH.send(level, player.getId(), player.getEyePosition(), look, skill.color, 1, 28);
                Fx.sound(level, pos, SoundEvents.ENDER_DRAGON_GROWL, 0.5f, 1.7f);
            }
            case TIDE_JET -> {
                Combat.animate(player, Move.BLAST);
                float damage = power(player, player.isInWater() ? 11 : 7);
                bolt(player, look, 1.3, damage, 2.5f, skill.color, 1.5f, ParticleTypes.SPLASH, 0, 0);
                Fx.sound(level, pos, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 0.8f, 1.2f);
            }
            case DRAIN -> {
                Combat.animate(player, Move.CAST);
                float healed = 0;
                for (LivingEntity target : RaceSkills.foes(player, chest, 6)) {
                    float damage = power(player, 5);
                    if (harm(player, target, damage, pos, 0)) {
                        healed += damage * 0.5f;
                        Fx.DRAIN.send(level, player.getId(), target.position().add(0, target.getBbHeight() / 2, 0),
                                chest.subtract(target.position().add(0, target.getBbHeight() / 2, 0)), skill.color, 1, 16);
                        Fx.particles(level, ParticleTypes.SOUL, target.position().add(0, 1, 0), 6, 0.3, 0.05);
                    }
                }
                player.heal(Math.min(healed, player.getMaxHealth() * 0.6f));
                Fx.NOVA.send(level, player.getId(), chest, Vec3.ZERO, skill.color, 6, 16);
                Fx.sound(level, pos, SoundEvents.SOUL_ESCAPE.value(), 1.6f, 0.7f);
                Fx.sound(level, pos, SoundEvents.WARDEN_HEARTBEAT, 1f, 0.8f);
            }
            case ECHOLOCATION -> {
                Combat.animate(player, Move.FOCUS);
                List<Integer> ids = new ArrayList<>();
                for (LivingEntity target : around(player, chest, 32)) {
                    ids.add(target.getId());
                }
                if (ServerPlayNetworking.canSend(player, CombatPackets.Reveal.TYPE)) {
                    ServerPlayNetworking.send(player, new CombatPackets.Reveal(ids, (int) (160 * boost)));
                }
                Fx.SONIC.send(level, player.getId(), chest, Vec3.ZERO, skill.color, 32, 30);
                Fx.particles(level, ParticleTypes.SCULK_SOUL, chest, 12, 0.6, 0.05);
                Fx.sound(level, pos, SoundEvents.WARDEN_SONIC_CHARGE, 0.6f, 1.6f);
                Fx.sound(level, pos, SoundEvents.SCULK_SHRIEKER_SHRIEK, 0.4f, 1.5f);
            }
            case FLURRY -> {
                Combat.animate(player, Move.FLURRY);
                channel(player, skill, 28);
                Fx.AURA.send(level, player.getId(), pos, Vec3.ZERO, skill.color, 1, 28);
            }
            case TRIPLE_SHOT -> {
                Combat.animate(player, Move.BLAST);
                for (int i = 0; i < 3; i++) {
                    bolt(player, look.yRot((i - 1) * 0.09f), 1.8, power(player, 6), 0, skill.color, 0.7f,
                            ParticleTypes.CRIT, 0, i * 3);
                }
            }
            case ARCANE_NOVA -> {
                Combat.animate(player, Move.SLAM);
                for (LivingEntity target : RaceSkills.foes(player, chest, 6)) {
                    harm(player, target, power(player, 10), pos, 1.3);
                }
                Fx.NOVA.send(level, player.getId(), chest, Vec3.ZERO, skill.color, 6.5f, 18);
                Fx.SHOCKWAVE.send(level, 0, pos, Vec3.ZERO, skill.color, 6.5f, 18);
                Fx.particles(level, ParticleTypes.WITCH, chest, 80, 2.5, 0.3);
                Fx.particles(level, ParticleTypes.ENCHANT, chest, 60, 2, 0.8);
                Fx.sound(level, pos, SoundEvents.ILLUSIONER_CAST_SPELL, 1f, 0.8f);
                Fx.sound(level, pos, SoundEvents.GENERIC_EXPLODE.value(), 0.5f, 1.6f);
            }
            case BARRIER -> {
                Combat.animate(player, Move.FOCUS);
                BARRIERS.put(player.getUUID(), power(player, 12));
                channel(player, skill, 160);
                Fx.BARRIER.send(level, player.getId(), pos, Vec3.ZERO, skill.color, 1.2f, 160);
                Fx.sound(level, pos, SoundEvents.BEACON_ACTIVATE, 0.9f, 1.5f);
            }
            case REDSTONE_BOMB -> {
                Combat.animate(player, Move.BLAST);
                bolt(player, look.add(0, 0.25, 0).normalize(), 0.85, power(player, 12), 4, skill.color, 1.3f,
                        ParticleTypes.SMOKE, 0.045, 0);
                Fx.sound(level, pos, SoundEvents.TNT_PRIMED, 0.8f, 1.5f);
            }
            case KI_BLAST -> {
                Combat.animate(player, Move.BLAST);
                float damage = power(player, 5);
                if (player.getAttached(Characters.SHEET).clazz().equals("marksman")) {
                    damage *= 1.2f;
                }
                int color = Progression.stats(player).progress().release() > 50 ? 0xFFD66A : 0x7FD8FF;
                bolt(player, look, 1.6, damage, 0, color, 1, ParticleTypes.END_ROD, 0, 0);
            }
            default -> RaceSkills.cast(player, skill);
        }
    }

    /** a barreira engole o dano; devolve o que passa. */
    public static float absorb(ServerPlayer player, float amount) {
        Float left = BARRIERS.get(player.getUUID());
        if (left == null) {
            return amount;
        }
        ServerLevel level = player.level();
        float rest = left - amount;
        Fx.sound(level, player.position(), SoundEvents.AMETHYST_BLOCK_HIT, 1f, 0.8f);
        if (rest > 0) {
            BARRIERS.put(player.getUUID(), rest);
            return 0;
        }
        BARRIERS.remove(player.getUUID());
        Fx.sound(level, player.position(), SoundEvents.GLASS_BREAK, 1f, 0.8f);
        // o efeito com tamanho 0 apaga a barreira no cliente
        Fx.BARRIER.send(level, player.getId(), player.position(), Vec3.ZERO, Skill.BARRIER.color, 0, 1);
        return -rest;
    }

    private static boolean tick(Channel channel, ServerPlayer player) {
        ServerLevel level = player.level();
        int tick = channel.tick++;
        Vec3 chest = player.position().add(0, 1.1, 0);
        Vec3 flat = forward(player);
        switch (channel.skill) {
            case POUNCE -> {
                for (LivingEntity target : RaceSkills.foes(player, chest.add(flat.scale(0.8)), 1.4)) {
                    harm(player, target, power(player, 8), player.position(), 0.7);
                    Combat.stagger(target, 20);
                    Fx.HEAVY_HIT.send(level, target.getId(), target.position().add(0, 1, 0), flat, 0xFF9F6E, 1.3f, 8);
                    return true;
                }
            }
            case HORN_CHARGE -> {
                Combat.push(player, new Vec3(flat.x * 0.95, Math.min(0, player.getDeltaMovement().y), flat.z * 0.95));
                Fx.particles(level, ParticleTypes.CLOUD, player.position(), 3, 0.3, 0.02);
                for (LivingEntity target : RaceSkills.foes(player, chest.add(flat.scale(1)), 1.5)) {
                    if (target.hurtTime == 0) {
                        harm(player, target, power(player, 9), player.position(), 1.6);
                        Combat.stagger(target, 30);
                        Fx.sound(level, chest, SoundEvents.MACE_SMASH_GROUND, 0.8f, 1.2f);
                    }
                }
            }
            case DRAGON_BREATH -> {
                Vec3 look = player.getLookAngle();
                Vec3 mouth = player.getEyePosition().add(0, -0.15, 0);
                for (int i = 0; i < 6; i++) {
                    Vec3 way = look.add(random(0.25), random(0.18), random(0.25)).normalize();
                    level.sendParticles(ParticleTypes.PORTAL, mouth.x + way.x, mouth.y + way.y, mouth.z + way.z, 0,
                            way.x, way.y, way.z, 0.8);
                }
                if (tick % 6 == 0) {
                    for (LivingEntity target : RaceSkills.foes(player, mouth.add(look.scale(3.5)), 3.5)) {
                        Vec3 to = target.getEyePosition().subtract(mouth).normalize();
                        if (to.dot(look) > 0.75) {
                            harm(player, target, power(player, 3.5f), player.position(), 0.15);
                            target.igniteForSeconds(2);
                        }
                    }
                    Fx.sound(level, mouth, SoundEvents.FIRE_AMBIENT, 1.4f, 0.6f);
                }
            }
            case FLURRY -> {
                if (tick % 4 == 0) {
                    for (LivingEntity target : RaceSkills.foes(player, chest.add(flat.scale(1.6)), 1.8)) {
                        harm(player, target, power(player, 3), player.position(), 0.05);
                        Combat.stagger(target, 8);
                    }
                    Vec3 point = chest.add(flat.scale(1.4)).add(random(0.6), random(0.5), random(0.6));
                    Fx.HIT.send(level, 0, point, flat, 0xEE4A3A, 1.1f, 6);
                    Fx.sound(level, point, SoundEvents.PLAYER_ATTACK_WEAK, 1f, 0.8f + (float) Math.random() * 0.5f);
                    if (player.onGround()) {
                        Combat.push(player, flat.scale(0.22));
                    }
                }
            }
            case BARRIER -> {
                return !BARRIERS.containsKey(player.getUUID());
            }
            default -> {
                return RaceSkills.tick(channel, player, tick);
            }
        }
        return false;
    }

    static double random(double range) {
        return (ThreadLocalRandom.current().nextDouble() - 0.5) * range;
    }

    /** avança um projétil; true quando acabou. */
    private static boolean tick(Bolt bolt) {
        if (bolt.delay > 0) {
            if (--bolt.delay == 0) {
                launch(bolt, 0.7f);
            }
            return false;
        }
        Vec3 next = bolt.pos.add(bolt.velocity);
        HitResult wall = bolt.level.clip(new ClipContext(bolt.pos, next, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, bolt.owner));
        Vec3 end = wall.getType() == HitResult.Type.MISS ? next : wall.getLocation();
        LivingEntity hit = null;
        for (Entity entity : bolt.level.getEntities(bolt.owner, new AABB(bolt.pos, end).inflate(1))) {
            if (entity instanceof LivingEntity living && living.isAlive() && !(entity instanceof ArmorStand)
                    && entity.getBoundingBox().inflate(0.35).clip(bolt.pos, end).isPresent()) {
                hit = living;
                end = living.position().add(0, living.getBbHeight() / 2, 0);
                break;
            }
        }
        for (double d = 0; d < 1; d += 0.34) {
            Fx.particles(bolt.level, bolt.trail, bolt.pos.lerp(end, d), 1, 0.05, 0.01);
        }
        bolt.pos = end;
        bolt.velocity = bolt.velocity.add(0, -bolt.gravity, 0);
        boolean done = hit != null || wall.getType() != HitResult.Type.MISS || --bolt.life <= 0;
        if (done) {
            explode(bolt, hit);
        }
        return done;
    }

    private static void explode(Bolt bolt, LivingEntity hit) {
        Fx.BOLT_END.send(bolt.level, bolt.id, bolt.pos, Vec3.ZERO, bolt.color, Math.max(1, bolt.blast), 12);
        if (bolt.blast > 0) {
            for (LivingEntity target : RaceSkills.foes(bolt.owner, bolt.pos, bolt.blast)) {
                harm(bolt.owner, target, bolt.damage, bolt.pos, 1.1);
            }
            Fx.SHOCKWAVE.send(bolt.level, 0, bolt.pos, Vec3.ZERO, bolt.color, bolt.blast, 12);
            Fx.particles(bolt.level, ParticleTypes.EXPLOSION, bolt.pos, 3, 0.6, 0);
            Fx.sound(bolt.level, bolt.pos, SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 1.3f);
        } else {
            if (hit != null) {
                harm(bolt.owner, hit, bolt.damage, bolt.pos.subtract(bolt.velocity), 0.4);
            }
            Fx.particles(bolt.level, bolt.trail, bolt.pos, 14, 0.25, 0.18);
            Fx.sound(bolt.level, bolt.pos, SoundEvents.FIREWORK_ROCKET_BLAST, 0.8f, 1.4f);
        }
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            // cópia: um projétil pode matar e disparar eventos que mexem nas listas
            for (Bolt bolt : new ArrayList<>(BOLTS)) {
                if (!bolt.owner.isAlive() || tick(bolt)) {
                    BOLTS.remove(bolt);
                }
            }
            for (Channel channel : new ArrayList<>(CHANNELS)) {
                ServerPlayer player = server.getPlayerList().getPlayer(channel.owner);
                boost = channel.boost;
                boolean done = player == null || !player.isAlive() || player.level() != channel.level
                        || tick(channel, player) || channel.tick >= channel.duration;
                boost = 1;
                if (done) {
                    CHANNELS.remove(channel);
                    if (channel.skill == Skill.BARRIER) {
                        BARRIERS.remove(channel.owner);
                    }
                }
            }
        });
    }
}
