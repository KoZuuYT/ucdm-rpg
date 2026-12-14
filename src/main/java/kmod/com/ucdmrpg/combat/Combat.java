package kmod.com.ucdmrpg.combat;

import kmod.com.ucdmrpg.UcdmRpg;
import kmod.com.ucdmrpg.character.CharacterSheet;
import kmod.com.ucdmrpg.character.Characters;
import kmod.com.ucdmrpg.progress.Progression;
import kmod.com.ucdmrpg.progress.Stats;
import kmod.com.ucdmrpg.skill.Skills;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** O combate no servidor: sequência de golpes, golpe forte, defesa, contra-golpe e esquiva. */
public final class Combat {
    /** o jogador está em modo de luta (os cliques viram golpes). */
    public static final AttachmentType<Boolean> BATTLE = AttachmentRegistry.create(UcdmRpg.id("battle"),
            builder -> builder.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

    /** ticks depois de um golpe em que o próximo ainda continua a sequência. */
    private static final int COMBO_WINDOW = 12;
    private static final int PARRY_WINDOW = 6;
    private static final int DODGE_IFRAMES = 8;
    private static final int PERFECT_WINDOW = 5;

    public static final class State {
        Move move;
        long moveStart;
        boolean queued;
        int comboStep;
        long comboUntil;
        boolean charging;
        long chargeStart;
        boolean blocking;
        long blockStart;
        long dodgeStart = -100;
        boolean stance;
        int stanceTick;
        int dodgeCooldown;
        boolean perfectUsed;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    private Combat() {
    }

    public static State state(ServerPlayer player) {
        return STATES.computeIfAbsent(player.getUUID(), id -> new State());
    }

    public static boolean inBattle(LivingEntity player) {
        return Boolean.TRUE.equals(player.getAttached(BATTLE));
    }

    private static boolean canAct(ServerPlayer player) {
        return Characters.has(player) && player.isAlive() && !player.isSpectator();
    }

    public static void animate(ServerPlayer player, Move move) {
        var packet = new CombatPackets.Animate(player.getId(), move.ordinal());
        if (ServerPlayNetworking.canSend(player, CombatPackets.Animate.TYPE)) {
            ServerPlayNetworking.send(player, packet);
        }
        for (ServerPlayer other : PlayerLookup.tracking(player)) {
            if (other != player && ServerPlayNetworking.canSend(other, CombatPackets.Animate.TYPE)) {
                ServerPlayNetworking.send(other, packet);
            }
        }
    }

    /** pose de liberar poder, a da raça. Não atrapalha um golpe em andamento. */
    public static void stance(ServerPlayer player, boolean on) {
        State state = state(player);
        CharacterSheet sheet = player.getAttached(Characters.SHEET);
        if (sheet == null || state.move != null || state.charging || state.blocking) {
            state.stance = false;
            return;
        }
        if (on && (!state.stance || player.tickCount - state.stanceTick > 180)) {
            state.stance = true;
            state.stanceTick = player.tickCount;
            animate(player, Move.valueOf("POWER_" + sheet.race().toUpperCase(java.util.Locale.ROOT)));
        } else if (!on && state.stance) {
            state.stance = false;
            animate(player, Move.STOP);
        }
    }

    public static void setBattle(ServerPlayer player, boolean battle) {
        if (inBattle(player) == battle) {
            return;
        }
        player.setAttached(BATTLE, battle);
        State state = state(player);
        state.move = null;
        state.charging = false;
        state.blocking = false;
        animate(player, Move.STOP);
        ServerLevel level = player.level();
        Fx.sound(level, player.position(), battle ? SoundEvents.ARMOR_EQUIP_NETHERITE.value()
                : SoundEvents.ARMOR_EQUIP_LEATHER.value(), 0.9f, battle ? 1.1f : 0.9f);
        if (battle) {
            Fx.AURA.send(level, player.getId(), player.position(), Vec3.ZERO, 0xEE2D2A, 1, 14);
        }
    }

    // ------------------------------------------------------------------ golpes

    public static void light(ServerPlayer player) {
        if (!canAct(player)) {
            return;
        }
        State state = state(player);
        if (state.blocking || state.charging) {
            return;
        }
        if (state.move != null) {
            state.queued = true;
            return;
        }
        long now = player.level().getGameTime();
        if (now > state.comboUntil) {
            state.comboStep = 0;
        }
        Move move = Grip.of(player.getMainHandItem()).combo(state.comboStep);
        if (start(player, move)) {
            state.comboStep = (state.comboStep + 1) % 3;
        }
    }

    public static void charge(ServerPlayer player) {
        State state = state(player);
        if (!canAct(player) || state.blocking) {
            return;
        }
        state.charging = true;
        state.queued = false;
        state.chargeStart = player.level().getGameTime();
        state.move = null;
        animate(player, Move.CHARGE);
        Fx.sound(player.level(), player.position(), SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.25f, 1.6f);
        Fx.CHARGE.send(player.level(), player.getId(), player.position(), Vec3.ZERO, 0xFFD66A, 1, 20);
    }

    public static void heavy(ServerPlayer player) {
        State state = state(player);
        if (!canAct(player) || !state.charging) {
            return;
        }
        state.charging = false;
        if (!start(player, Grip.of(player.getMainHandItem()).heavy)) {
            animate(player, Move.STOP);
        }
    }

    private static boolean start(ServerPlayer player, Move move) {
        if (!Progression.spendStamina(player, move.stamina)) {
            Fx.sound(player.level(), player.position(), SoundEvents.PLAYER_BREATH, 0.8f, 1.2f);
            return false;
        }
        State state = state(player);
        state.move = move;
        state.moveStart = player.level().getGameTime();
        state.queued = false;
        animate(player, move);
        float pitch = move.heavy() ? 0.7f : 0.95f + state.comboStep * 0.12f;
        Fx.sound(player.level(), player.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, pitch);
        return true;
    }

    /** acerta tudo o que estiver no arco do golpe. Devolve quantos levaram. */
    public static int strike(ServerPlayer player, Move move, float multiplier) {
        ServerLevel level = player.level();
        Stats stats = Progression.stats(player);
        Vec3 look = player.getLookAngle().multiply(1, 0, 1).normalize();
        Vec3 origin = player.position().add(0, player.getBbHeight() * 0.6, 0);
        Grip grip = Grip.of(player.getMainHandItem());
        double base = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        if (grip == Grip.FIST) {
            base += 2 * (1 + stats.meleeMultiplier());
        }
        boolean aerial = !player.onGround() && player.getDeltaMovement().y < -0.1;
        int hits = 0;
        for (Entity entity : level.getEntities(player, player.getBoundingBox().inflate(move.range + 1),
                e -> e instanceof LivingEntity living && living.isAlive() && !(e instanceof ArmorStand))) {
            LivingEntity target = (LivingEntity) entity;
            Vec3 to = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(origin);
            double flat = Math.sqrt(to.x * to.x + to.z * to.z);
            if (flat - target.getBbWidth() / 2 > move.range || Math.abs(to.y) > 2.5) {
                continue;
            }
            double facing = flat < 0.6 ? 1 : (to.x * look.x + to.z * look.z) / flat;
            if (facing < move.arc || !player.hasLineOfSight(target)) {
                continue;
            }
            boolean crit = aerial || player.getRandom().nextFloat() < stats.critChance();
            float damage = (float) (base * move.damage * multiplier * (crit ? 1.5 : 1));
            DamageSource source = player.damageSources().playerAttack(player);
            target.setInvulnerableTime(0);
            if (!target.hurtServer(level, source, damage)) {
                continue;
            }
            hits++;
            Vec3 push = flat < 0.1 ? look : new Vec3(to.x / flat, 0, to.z / flat);
            if (move.knockback > 0) {
                target.knockback(move.knockback * 0.5, -push.x, -push.z, source, damage);
                target.syncVelocity = true;
            }
            if (move.stagger > 0) {
                stagger(target, move.stagger);
            }
            Vec3 point = target.position().add(0, target.getBbHeight() * 0.6, 0).subtract(push.scale(0.3));
            boolean big = move.finisher() || crit;
            (big ? Fx.HEAVY_HIT : Fx.HIT).send(level, target.getId(), point, push, crit ? 0xFFD66A : 0xFFFFFF,
                    big ? 1.4f : 0.9f, 8);
            if (crit) {
                Fx.particles(level, ParticleTypes.CRIT, point, 10, 0.2, 0.3);
                Fx.sound(level, point, SoundEvents.PLAYER_ATTACK_CRIT, 0.9f, 1f);
            }
            Fx.particles(level, ParticleTypes.DAMAGE_INDICATOR, point, Math.min(8, 1 + (int) (damage / 4)), 0.2, 0.1);
            Fx.sound(level, point, grip == Grip.FIST ? SoundEvents.PLAYER_ATTACK_STRONG
                    : SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.9f, big ? 0.7f : 1.1f);
        }
        if (hits > 0 && grip != Grip.FIST) {
            player.getMainHandItem().hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        }
        return hits;
    }

    public static void stagger(LivingEntity target, int ticks) {
        if (target.getMaxHealth() > 150) {
            ticks /= 3;
        }
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, ticks >= 20 ? 4 : 2, false, false));
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 0, false, false));
    }

    private static void arcEffect(ServerPlayer player, Move move) {
        ServerLevel level = player.level();
        Vec3 look = player.getLookAngle();
        Vec3 flat = look.multiply(1, 0, 1).normalize();
        Vec3 center = player.position().add(0, player.getBbHeight() * 0.65, 0).add(flat.scale(move.range * 0.45));
        int color = Progression.stats(player).progress().release() > 50 ? 0xFFD66A : 0xF4EFFA;
        // o número do efeito carrega o movimento: o cliente escolhe o desenho do corte
        Fx.SLASH.send(level, move.ordinal(), center, look, color, (float) move.range, move.finisher() ? 9 : 7);
        if (move.name().startsWith("SWORD") || move.name().startsWith("AXE")) {
            Fx.particles(level, ParticleTypes.SWEEP_ATTACK, center, 1, 0, 0);
        }
        if (move == Move.BLUNT_HEAVY || move == Move.AXE_HEAVY || move == Move.FIST_HEAVY) {
            Vec3 ground = player.position().add(flat.scale(1.6));
            Fx.SHOCKWAVE.send(level, 0, ground, Vec3.ZERO, 0xE8D8B8, move == Move.BLUNT_HEAVY ? 4 : 2.8f, 12);
            Fx.particles(level, ParticleTypes.DUST_PLUME, ground, 16, 0.7, 0.1);
            Fx.sound(level, ground, SoundEvents.MACE_SMASH_GROUND, 0.7f, 1f);
        }
    }

    // ------------------------------------------------------------------ defesa e esquiva

    public static void block(ServerPlayer player, boolean wanted) {
        State state = state(player);
        boolean blocking = wanted && canAct(player) && Progression.vitals(player).stamina() > 0;
        if (blocking == state.blocking) {
            return;
        }
        state.blocking = blocking;
        if (blocking) {
            state.blockStart = player.level().getGameTime();
            state.move = null;
            state.charging = false;
            animate(player, Move.BLOCK);
            Fx.sound(player.level(), player.position(), SoundEvents.ARMOR_EQUIP_IRON.value(), 0.6f, 1.4f);
        } else {
            animate(player, Move.STOP);
        }
    }

    public static void dodge(ServerPlayer player, int direction) {
        State state = state(player);
        if (!canAct(player) || state.dodgeCooldown > 0 || player.isPassenger()) {
            return;
        }
        CharacterSheet sheet = player.getAttached(Characters.SHEET);
        float cost = sheet.archetype().equals("wanderer") ? 13 : 20;
        if (!Progression.spendStamina(player, cost)) {
            return;
        }
        state.dodgeStart = player.level().getGameTime();
        state.dodgeCooldown = 16;
        state.perfectUsed = false;
        state.blocking = false;
        state.charging = false;
        state.move = null;
        Vec3 look = player.getLookAngle().multiply(1, 0, 1).normalize();
        Vec3 side = new Vec3(look.z, 0, -look.x);
        Vec3 way = switch (direction) {
            case 1 -> look.scale(-1);
            case 2 -> side;
            case 3 -> side.scale(-1);
            default -> look;
        };
        push(player, new Vec3(way.x * 1.05, player.onGround() ? 0.22 : 0.05, way.z * 1.05));
        animate(player, Move.byId(Move.DODGE_FORWARD.ordinal() + Math.floorMod(direction, 4)));
        ServerLevel level = player.level();
        Fx.sound(level, player.position(), SoundEvents.PLAYER_ATTACK_NODAMAGE, 0.8f, 0.7f);
        Fx.particles(level, ParticleTypes.CLOUD, player.position().add(0, 0.2, 0), 6, 0.25, 0.04);
        Fx.DODGE.send(level, player.getId(), player.position(), way, 0xC184FF, 1, 10);
    }

    public static void push(LivingEntity entity, Vec3 velocity) {
        entity.setDeltaMovement(velocity);
        entity.syncVelocity = true;
    }

    /** defesa, contra-golpe e esquiva: devolve false quando o golpe não entra. */
    private static boolean allowDamage(LivingEntity victim, DamageSource source, float amount) {
        if (!(victim instanceof ServerPlayer player) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return true;
        }
        State state = STATES.get(player.getUUID());
        if (state == null) {
            return true;
        }
        long now = player.level().getGameTime();
        ServerLevel level = player.level();
        Vec3 chest = player.position().add(0, 1.1, 0);
        Entity attacker = source.getEntity();

        long since = now - state.dodgeStart;
        if (since >= 0 && since <= DODGE_IFRAMES && attacker != null) {
            if (since <= PERFECT_WINDOW && !state.perfectUsed) {
                state.perfectUsed = true;
                state.dodgeCooldown = 4;
                Progression.refundStamina(player, 30);
                if (attacker instanceof LivingEntity living) {
                    stagger(living, 25);
                }
                Fx.sound(level, chest, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.8f);
                Fx.sound(level, chest, SoundEvents.ENDERMAN_TELEPORT, 0.5f, 1.8f);
                Fx.DODGE.send(level, player.getId(), player.position(), Vec3.ZERO, 0xFFD66A, 1.8f, 16);
                Fx.particles(level, ParticleTypes.END_ROD, chest, 14, 0.4, 0.12);
            }
            return false;
        }

        if (state.blocking && attacker != null) {
            Vec3 to = attacker.position().subtract(player.position()).multiply(1, 0, 1).normalize();
            if (to.dot(player.getLookAngle().multiply(1, 0, 1).normalize()) > 0.2) {
                Vec3 point = chest.add(to.scale(0.7));
                if (now - state.blockStart <= PARRY_WINDOW) {
                    animate(player, Move.PARRY);
                    state.blocking = false;
                    if (attacker instanceof LivingEntity living && !source.is(DamageTypeTags.IS_PROJECTILE)) {
                        stagger(living, 35);
                        living.knockback(0.7, -to.x, -to.z, player.damageSources().playerAttack(player), 1);
                        living.syncVelocity = true;
                    }
                    Fx.sound(level, point, SoundEvents.ANVIL_PLACE, 0.6f, 1.9f);
                    Fx.sound(level, point, SoundEvents.SHIELD_BLOCK.value(), 1f, 1.4f);
                    Fx.PARRY.send(level, player.getId(), point, to, 0xFFD66A, 1.6f, 12);
                    Fx.particles(level, ParticleTypes.ELECTRIC_SPARK, point, 18, 0.2, 0.6);
                    return false;
                }
                boolean guardian = player.getAttached(Characters.SHEET).clazz().equals("guardian");
                float cost = 6 + amount * (guardian ? 2 : 4);
                if (Progression.spendStamina(player, cost)) {
                    Fx.sound(level, point, SoundEvents.SHIELD_BLOCK.value(), 1f, 0.9f);
                    Fx.PARRY.send(level, player.getId(), point, to, 0x9CC0FF, 0.9f, 8);
                    Fx.particles(level, ParticleTypes.CRIT, point, 8, 0.2, 0.2);
                    push(player, to.scale(-0.25).add(0, 0.05, 0));
                    return false;
                }
                // sem estamina: a guarda quebra
                state.blocking = false;
                animate(player, Move.STOP);
                player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 3, false, false));
                Fx.sound(level, point, SoundEvents.SHIELD_BREAK.value(), 1f, 1f);
            }
        }
        return true;
    }

    private static void tick(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        if (state == null) {
            return;
        }
        if (state.dodgeCooldown > 0) {
            state.dodgeCooldown--;
        }
        if (!canAct(player)) {
            state.move = null;
            state.blocking = false;
            state.charging = false;
            return;
        }
        long now = player.level().getGameTime();
        if (state.charging) {
            long held = now - state.chargeStart;
            if (held % 6 == 0) {
                Fx.particles(player.level(), ParticleTypes.END_ROD, player.position().add(0, 1, 0), 3, 0.5, 0.02);
            }
            if (held == 20) {
                Fx.sound(player.level(), player.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 0.8f, 1.6f);
                Fx.CHARGE.send(player.level(), player.getId(), player.position(), Vec3.ZERO, 0xFFFFFF, 1.6f, 10);
            }
        }
        if (state.move == null) {
            return;
        }
        long tick = now - state.moveStart;
        Move move = state.move;
        if (tick == move.hitTick) {
            // golpe forte carregado por mais tempo bate mais
            float charged = move.heavy() ? 1 + Math.min(0.5f, (state.moveStart - state.chargeStart) / 60f) : 1;
            if (move.heavy() && player.onGround()) {
                Vec3 step = player.getLookAngle().multiply(1, 0, 1).normalize().scale(0.45);
                push(player, step);
            }
            arcEffect(player, move);
            strike(player, move, charged);
        }
        if (tick >= move.duration - 1) {
            state.move = null;
            state.comboUntil = now + COMBO_WINDOW;
            if (state.queued) {
                light(player);
            }
        }
    }

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(CombatPackets.Action.TYPE, CombatPackets.Action.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(CombatPackets.Animate.TYPE, CombatPackets.Animate.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(CombatPackets.Effect.TYPE, CombatPackets.Effect.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(CombatPackets.Reveal.TYPE, CombatPackets.Reveal.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(CombatPackets.Action.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            if (!canAct(player)) {
                return;
            }
            switch (payload.kind()) {
                case CombatPackets.TOGGLE -> setBattle(player, !inBattle(player));
                case CombatPackets.LIGHT -> light(player);
                case CombatPackets.CHARGE -> charge(player);
                case CombatPackets.HEAVY -> heavy(player);
                case CombatPackets.BLOCK_ON -> block(player, true);
                case CombatPackets.BLOCK_OFF -> block(player, false);
                case CombatPackets.DODGE -> dodge(player, payload.arg());
                case CombatPackets.SKILL -> Skills.use(player, payload.arg());
                default -> {
                }
            }
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(Combat::allowDamage);
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                tick(player);
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                STATES.remove(handler.getPlayer().getUUID()));
    }
}
