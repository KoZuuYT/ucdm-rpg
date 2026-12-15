package kmod.com.ucdmrpg.skill;

import kmod.com.ucdmrpg.character.CharacterSheet;
import kmod.com.ucdmrpg.character.Characters;
import kmod.com.ucdmrpg.combat.Combat;
import kmod.com.ucdmrpg.combat.Rhythm;
import kmod.com.ucdmrpg.combat.CombatPackets;
import kmod.com.ucdmrpg.combat.Duels;
import kmod.com.ucdmrpg.combat.Fx;
import kmod.com.ucdmrpg.combat.Move;
import kmod.com.ucdmrpg.cyber.Cyberware;
import kmod.com.ucdmrpg.cyber.Implant;
import kmod.com.ucdmrpg.particle.ModParticles;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.minecraft.world.entity.player.Player;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
        Skill skill;
    }

    /** um efeito que dura vários ticks (rajada de socos, sopro, investida, barreira). */
    static final class Channel {
        UUID owner;
        Skill skill;
        int tick;
        int duration;
        /** força comprada na árvore (vale enquanto o efeito durar). */
        float boost;
        int struggles;
        ServerLevel level;
        /** ponto, direção e alvos usados pelas habilidades de raça. */
        Vec3 spot;
        Vec3 way;
        final List<LivingEntity> targets = new ArrayList<>();
    }

    /** uma habilidade sendo preparada. */
    private static final class Cast {
        Skill skill;
        int slot;
        long at;
        int wait;
        float boost;
        Implant implant;
        float load;
    }

    private static final Map<UUID, Cast> CASTS = new HashMap<>();
    private static final List<Bolt> BOLTS = new ArrayList<>();
    private static final List<Channel> CHANNELS = new ArrayList<>();
    private static int nextBolt = 1;
    /** multiplicador de força da habilidade que está agindo agora. */
    static float boost = 1;
    /** a habilidade que está agindo agora (para o equilíbrio entre jogadores). */
    static Skill current;

    private Skills() {
    }

    public static void use(ServerPlayer player, int slot) {
        if (slot < 0 || slot >= Skill.SLOTS || !Characters.has(player) || !player.isAlive() || Combat.stunned(player)) {
            return;
        }
        CharacterSheet sheet = player.getAttached(Characters.SHEET);
        boolean cyber = Cyberware.isCyber(player);
        Skill skill = Skill.of(player, sheet, slot);
        if (skill == null) {
            if (cyber && slot < SkillTree.SKILLS) {
                player.sendOverlayMessage(Component.translatable("message.ucdmrpg.no_implant"));
            }
            return;
        }
        ServerLevel level = player.level();
        long now = level.getGameTime();
        Cooldowns cooldowns = Progression.cooldowns(player);
        if (cooldowns.ready().get(slot) > now) {
            return;
        }
        int tree = Progression.progress(player).tree();
        boolean racial = !cyber && slot < SkillTree.SKILLS;
        if (racial && !SkillTree.has(tree, slot, SkillTree.UNLOCK)) {
            player.sendOverlayMessage(Component.translatable("message.ucdmrpg.skill_locked"));
            Fx.sound(level, player.position(), SoundEvents.CHEST_LOCKED, 0.6f, 1.4f);
            return;
        }
        if (slot >= SkillTree.SKILLS && Progression.stats(player).level() < Skill.unlockLevel(slot)) {
            player.sendOverlayMessage(Component.translatable("message.ucdmrpg.skill_locked_level",
                    Skill.unlockLevel(slot)));
            Fx.sound(level, player.position(), SoundEvents.CHEST_LOCKED, 0.6f, 1.4f);
            return;
        }
        String forbidden = Duels.forbids(player, skill);
        if (forbidden != null) {
            player.sendOverlayMessage(Component.translatable(forbidden));
            Fx.sound(level, player.position(), SoundEvents.CHEST_LOCKED, 0.6f, 1.4f);
            return;
        }
        if (!Combat.cancelForSkill(player, slot)) {
            return;
        }
        if (!RaceSkills.hasTarget(player, skill)) {
            player.sendOverlayMessage(Component.translatable("message.ucdmrpg.no_target"));
            Fx.sound(level, player.position(), SoundEvents.DISPENSER_FAIL, 0.7f, 1.2f);
            return;
        }
        boolean swift = racial && SkillTree.has(tree, slot, SkillTree.SWIFT);
        // com o ritmo cheio a habilidade custa menos e sai mais forte
        boolean surge = Rhythm.ready(player);
        float cost = skill.energy * (sheet.archetype().equals("sage") ? 0.8f : 1)
                * (swift ? SkillTree.SWIFT_COST : 1) * (surge ? Rhythm.COST : 1);
        // o ciber-humano não gasta energia: paga com carga neural
        Implant implant = cyber ? Cyberware.of(player).at(slot) : null;
        // as habilidades de classe do ciber-humano também pesam na cabeça: pagam com carga neural
        boolean paysLoad = cyber && slot >= SkillTree.SKILLS;
        if (!cyber && !Progression.spendEnergy(player, cost)) {
            player.sendOverlayMessage(Component.translatable("message.ucdmrpg.no_energy"));
            Fx.sound(level, player.position(), SoundEvents.BEACON_DEACTIVATE, 0.5f, 1.8f);
            return;
        }
        int wait = Math.max(6, Math.round(skill.cooldown * Progression.stats(player).cooldownFactor()
                * (swift ? SkillTree.SWIFT_COOLDOWN : 1)));
        player.setAttached(Progression.COOLDOWNS, cooldowns.with(slot, now + wait, wait));
        Cast cast = new Cast();
        cast.skill = skill;
        cast.slot = slot;
        cast.wait = wait;
        cast.implant = implant;
        cast.load = paysLoad ? skill.energy * 0.7f : 0;
        cast.boost = (racial && SkillTree.has(tree, slot, SkillTree.POWER) ? SkillTree.POWER_BONUS : 1)
                * (surge ? Rhythm.POWER : 1);
        if (surge) {
            Rhythm.spend(player);
            Combat.callout(player, CombatPackets.RHYTHM);
            Fx.NOVA.send(level, player.getId(), player.position().add(0, 1.1, 0), Vec3.ZERO, 0xFFD66A, 2.2f, 10);
            Fx.sound(level, player.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 0.9f, 1.9f);
        }
        // emendada num golpe que acertou, sai na metade do tempo
        int windup = Combat.consumeCancel(player) ? Math.max(1, skill.windup / 2) : skill.windup;
        cast.at = now + windup;
        CASTS.put(player.getUUID(), cast);
        telegraph(player, skill, windup);
    }

    /** o aviso: pose, anel na cor da habilidade e, nas supremas, um selo no chão. */
    private static void telegraph(ServerPlayer player, Skill skill, int windup) {
        ServerLevel level = player.level();
        Vec3 pos = player.position();
        Combat.animate(player, Move.CHARGE);
        sendCasting(player, skill, windup);
        Fx.CHARGE.send(level, player.getId(), pos, Vec3.ZERO, skill.color, skill.ultimate() ? 1.8f : 1, windup);
        if (skill.ultimate()) {
            Fx.SIGIL.send(level, 0, pos, Vec3.ZERO, skill.color, 2.6f, windup + 6);
            Fx.particles(level, skill.particle(), pos.add(0, 1, 0), 24, 0.7, 0.1);
            Fx.sound(level, pos, SoundEvents.BEACON_ACTIVATE, 1f, 1.5f);
            Fx.sound(level, pos, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.6f, 0.6f);
        } else {
            Fx.sound(level, pos, SoundEvents.AMETHYST_BLOCK_CHIME, 0.9f, 0.7f + windup * 0.03f);
        }
    }

    private static void sendCasting(ServerPlayer player, Skill skill, int ticks) {
        var packet = new CombatPackets.Casting(player.getId(), skill.ordinal(), ticks);
        if (ServerPlayNetworking.canSend(player, CombatPackets.Casting.TYPE)) {
            ServerPlayNetworking.send(player, packet);
        }
        for (ServerPlayer other : PlayerLookup.tracking(player)) {
            if (other != player && ServerPlayNetworking.canSend(other, CombatPackets.Casting.TYPE)) {
                ServerPlayNetworking.send(other, packet);
            }
        }
    }

    private static void release(ServerPlayer player, Cast casting) {
        sendCasting(player, casting.skill, 0);
        if (casting.implant != null && Cyberware.misfire(player, casting.implant)) {
            return;
        }
        boost = casting.boost;
        current = casting.skill;
        cast(player, casting.skill);
        current = null;
        boost = 1;
        if (casting.implant != null) {
            Cyberware.strain(player, casting.implant.load);
        } else if (casting.load > 0) {
            Cyberware.strain(player, casting.load);
        }
        Combat.lock(player, casting.skill.ultimate() ? 10 : 6);
    }

    public static boolean casting(LivingEntity entity) {
        return CASTS.containsKey(entity.getUUID());
    }

    /** preparando uma suprema: golpe leve não interrompe. */
    public static boolean armored(LivingEntity entity) {
        Cast cast = CASTS.get(entity.getUUID());
        return cast != null && cast.skill.ultimate();
    }

    /** um golpe (ou a própria esquiva) corta o preparo; metade da recarga volta. */
    public static void interrupt(ServerPlayer player, boolean heavy) {
        if (heavy) {
            CHANNELS.removeIf(channel -> channel.skill == Skill.WILD_HUNT && channel.owner.equals(player.getUUID()));
        }
        Cast cast = CASTS.get(player.getUUID());
        if (cast == null || cast.skill.ultimate() && !heavy) {
            return;
        }
        CASTS.remove(player.getUUID());
        long now = player.level().getGameTime();
        player.setAttached(Progression.COOLDOWNS,
                Progression.cooldowns(player).with(cast.slot, now + cast.wait / 2, cast.wait));
        sendCasting(player, cast.skill, 0);
        Combat.animate(player, Move.STOP);
        Vec3 chest = player.position().add(0, 1.1, 0);
        Fx.particles(player.level(), ParticleTypes.SMOKE, chest, 16, 0.3, 0.05);
        Fx.sound(player.level(), chest, SoundEvents.FIRE_EXTINGUISH, 0.7f, 1.7f);
    }

    /** conclui o preparo na hora (usado pelos testes). */
    public static void finishCast(ServerPlayer player) {
        Cast cast = CASTS.remove(player.getUUID());
        if (cast != null) {
            release(player, cast);
        }
        Combat.lock(player, 0);
    }

    /** preso na bolha: apertar a esquiva várias vezes solta antes. */
    public static boolean struggle(ServerPlayer player) {
        for (Channel channel : CHANNELS) {
            if (channel.skill == Skill.BUBBLE_PRISON && channel.targets.contains(player)) {
                Vec3 chest = player.position().add(0, 1, 0);
                Fx.particles(player.level(), ParticleTypes.BUBBLE_POP, chest, 14, 0.5, 0.05);
                Fx.sound(player.level(), chest, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 1f, 1.4f);
                if (++channel.struggles >= 3) {
                    channel.targets.remove(player);
                    Fx.sound(player.level(), chest, SoundEvents.PLAYER_SPLASH, 0.8f, 1.6f);
                }
                return true;
            }
        }
        return false;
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
        float before = target.getHealth();
        float versus = target instanceof Player && current != null ? current.pvp() : 1;
        if (!target.hurtServer(player.level(), source, damage * Combat.comboScale(target) * versus)) {
            return false;
        }
        Combat.hitReaction(target, player, 6, false, Math.max(0, before - target.getHealth()));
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

    static void bolt(ServerPlayer player, Vec3 direction, double speed, float damage, float blast, int color,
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
        bolt.skill = current;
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
                        healed += damage * (target instanceof Player ? 0.25f : 0.5f);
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
            default -> {
                if (skill.isClassSkill()) {
                    ClassSkills.cast(player, skill);
                } else {
                    RaceSkills.cast(player, skill);
                }
            }
        }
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
        current = bolt.skill;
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
        current = null;
    }

    /** quem saiu do jogo não deixa preparo, projétil nem canal para trás (servidor longo não acumula lixo). */
    static void forget(UUID player) {
        CASTS.remove(player);
        BOLTS.removeIf(bolt -> bolt.owner.getUUID().equals(player));
        CHANNELS.removeIf(channel -> channel.owner.equals(player));
    }

    public static void register() {
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT
                .register((handler, server) -> forget(handler.getPlayer().getUUID()));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (var entry : new ArrayList<>(CASTS.entrySet())) {
                ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
                if (player == null || !player.isAlive()) {
                    CASTS.remove(entry.getKey());
                } else if (player.level().getGameTime() >= entry.getValue().at) {
                    CASTS.remove(entry.getKey());
                    release(player, entry.getValue());
                }
            }
            // cópia: um projétil pode matar e disparar eventos que mexem nas listas
            for (Bolt bolt : new ArrayList<>(BOLTS)) {
                if (!bolt.owner.isAlive() || tick(bolt)) {
                    BOLTS.remove(bolt);
                }
            }
            for (Channel channel : new ArrayList<>(CHANNELS)) {
                ServerPlayer player = server.getPlayerList().getPlayer(channel.owner);
                boost = channel.boost;
                current = channel.skill;
                boolean done = player == null || !player.isAlive() || player.level() != channel.level
                        || tick(channel, player) || channel.tick >= channel.duration;
                boost = 1;
                current = null;
                if (done) {
                    CHANNELS.remove(channel);
                }
            }
        });
    }
}
