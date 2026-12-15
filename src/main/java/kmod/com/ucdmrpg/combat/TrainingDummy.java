package kmod.com.ucdmrpg.combat;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Boneco de treino: fica no lugar, vira para quem está perto e, conforme o modo, só apanha, defende, ataca ou tenta
 * o parry. Nunca morre e mostra em cima o combo e o dano. Clique para trocar o modo; agachado + clique para tirar.
 */
public class TrainingDummy extends PathfinderMob {
    public enum Mode {
        IDLE, BLOCK, ATTACK, PARRY;

        public String key() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private static final EntityDataAccessor<Integer> MODE =
            SynchedEntityData.defineId(TrainingDummy.class, EntityDataSerializers.INT);

    private int hits;
    private float total;
    private float last;
    private long lastHit = -1000;
    private int attackTick;
    private int combo;
    private int lower;

    public TrainingDummy(EntityType<? extends TrainingDummy> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 100)
                .add(Attributes.MOVEMENT_SPEED, 0).add(Attributes.KNOCKBACK_RESISTANCE, 0.85);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MODE, 0);
    }

    public Mode mode() {
        return Mode.values()[Math.floorMod(this.entityData.get(MODE), Mode.values().length)];
    }

    public void setMode(Mode mode) {
        this.entityData.set(MODE, mode.ordinal());
        Combat.State state = Combat.state(this);
        Combat.setBlocking(this, false);
        state.move = null;
        this.attackTick = 0;
        Combat.animate(this, Move.STOP);
        label();
    }

    public int hits() {
        return this.hits;
    }

    public float last() {
        return this.last;
    }

    public float total() {
        return this.total;
    }

    private void label() {
        Component mode = Component.translatable("dummy.ucdmrpg.mode." + mode().key());
        setCustomName(this.hits > 0
                ? Component.translatable("dummy.ucdmrpg.score", mode, this.hits, String.format("%.1f", this.total),
                String.format("%.1f", this.last))
                : Component.translatable("dummy.ucdmrpg.name", mode));
        setCustomNameVisible(true);
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurtServer(level, source, amount);
        }
        float before = getHealth();
        boolean hurt = super.hurtServer(level, source, Math.min(amount, before - 1));
        if (hurt) {
            long now = level.getGameTime();
            if (now - this.lastHit > 40) {
                this.hits = 0;
                this.total = 0;
            }
            this.lastHit = now;
            this.hits++;
            this.last = before - getHealth();
            this.total += this.last;
            setHealth(getMaxHealth());
            label();
        }
        return hurt;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && level() instanceof ServerLevel level) {
            Vec3 chest = position().add(0, 1, 0);
            if (player.isShiftKeyDown()) {
                Fx.particles(level, ParticleTypes.CLOUD, chest, 20, 0.3, 0.05);
                Fx.sound(level, chest, SoundEvents.ARMOR_STAND_BREAK, 1f, 0.9f);
                discard();
            } else {
                this.hits = 0;
                setMode(Mode.values()[(mode().ordinal() + 1) % Mode.values().length]);
                Fx.particles(level, ParticleTypes.WAX_ON, chest, 10, 0.4, 0.05);
                Fx.sound(level, chest, SoundEvents.NOTE_BLOCK_BIT.value(), 0.8f, 0.8f + mode().ordinal() * 0.2f);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel level) || !isAlive()) {
            return;
        }
        if (getCustomName() == null) {
            label();
        } else if (this.hits > 0 && level.getGameTime() - this.lastHit > 80) {
            this.hits = 0;
            label();
        }
        Player near = level.getNearestPlayer(this, 8);
        if (near != null && !Combat.stunned(this)) {
            float yaw = (float) Math.toDegrees(Math.atan2(getX() - near.getX(), near.getZ() - getZ()));
            setYRot(yaw);
            setYHeadRot(yaw);
            setYBodyRot(yaw);
        }
        Combat.State state = Combat.state(this);
        Combat.tickPosture(this);
        if (Combat.stunned(this)) {
            this.attackTick = 0;
            return;
        }
        switch (mode()) {
            case BLOCK -> guard(state, true);
            case PARRY -> parry(level, state);
            case ATTACK -> attack(level, state);
            default -> guard(state, false);
        }
    }

    private void guard(Combat.State state, boolean wanted) {
        if (state.blocking != wanted) {
            Combat.setBlocking(this, wanted);
            // defesa já erguida: não conta como parry
            state.canParry = false;
            Combat.animate(this, wanted ? Move.BLOCK : Move.STOP);
        } else if (wanted && this.tickCount % 180 == 0) {
            Combat.animate(this, Move.BLOCK);
        }
    }

    /** levanta a guarda um instante antes de o golpe do jogador chegar. */
    private void parry(ServerLevel level, Combat.State state) {
        if (this.lower > 0) {
            if (--this.lower == 0) {
                Combat.setBlocking(this, false);
                Combat.animate(this, Move.STOP);
            }
            return;
        }
        for (ServerPlayer player : level.players()) {
            Combat.State other = Combat.state(player);
            if (other.move != null && player.distanceTo(this) < 5
                    && level.getGameTime() - other.moveStart >= Math.max(1, other.move.hitTick - 2)) {
                Combat.setBlocking(this, true);
                state.canParry = true;
                this.lower = 12;
                Combat.animate(this, Move.BLOCK);
                return;
            }
        }
    }

    /** combo de três golpes e, depois, um golpe forte bem avisado. */
    private void attack(ServerLevel level, Combat.State state) {
        Player near = level.getNearestPlayer(this, 4);
        if (state.move == null) {
            this.attackTick++;
            if (near != null && !near.isCreative() && !near.isSpectator() && this.attackTick > 24) {
                boolean heavy = this.combo == 3;
                state.move = heavy ? Move.SWORD_HEAVY : Grip.SWORD.combo(this.combo);
                state.moveStart = level.getGameTime();
                this.combo = (this.combo + 1) % 4;
                this.attackTick = heavy ? 0 : 18;
                Combat.animate(this, state.move, heavy ? 0.6f : 1);
                if (heavy) {
                    Fx.sound(level, position(), SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.5f, 0.8f);
                    Fx.CHARGE.send(level, getId(), position(), Vec3.ZERO, 0xEE2D2A, 1.4f, 20);
                } else {
                    Fx.sound(level, position(), SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, 0.9f);
                }
            }
            return;
        }
        Move move = state.move;
        float speed = move.heavy() ? 0.6f : 1;
        long tick = level.getGameTime() - state.moveStart;
        if (tick == Math.round(move.hitTick / speed)) {
            swing(level, move);
        }
        if (tick >= Math.round(move.duration / speed) - 1) {
            state.move = null;
        }
    }

    public void swing(ServerLevel level, Move move) {
        Vec3 look = Vec3.directionFromRotation(0, getYRot());
        Vec3 center = position().add(0, 1.2, 0).add(look.scale(1.6));
        Fx.SLASH.send(level, move.ordinal(), center, look, 0xC9B8A8, (float) move.range, 8);
        Combat.State state = Combat.state(this);
        for (ServerPlayer player : level.players()) {
            Vec3 to = player.position().subtract(position()).multiply(1, 0, 1);
            if (to.length() > move.range || to.length() > 0.6 && to.normalize().dot(look) < move.arc
                    || Math.abs(player.getY() - getY()) > 2) {
                continue;
            }
            float damage = move.heavy() ? 6 : 2;
            state.striking = move;
            boolean hit = player.hurtServer(level, damageSources().mobAttack(this), damage);
            state.striking = null;
            if (hit) {
                Combat.hitReaction(player, move.heavy() ? 12 : 6, move.finisher());
                Fx.HIT.send(level, player.getId(), player.position().add(0, 1.2, 0), look, 0xFFFFFF, 1, 8);
                Fx.sound(level, player.position(), SoundEvents.PLAYER_ATTACK_STRONG, 0.8f, 1f);
            }
        }
    }
}
