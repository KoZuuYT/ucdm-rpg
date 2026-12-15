package kmod.com.ucdmrpg.combat;

import kmod.com.ucdmrpg.character.Characters;
import kmod.com.ucdmrpg.particle.ModParticles;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/** Luta à distância: tiro perfeito, acerto na cabeça e flecha devolvida no parry. */
public final class Ranged {
    /** ticks puxando em que o arco brilha: soltar aí é um tiro perfeito. */
    public static final int PERFECT_FROM = 20;
    public static final int PERFECT_TO = 27;
    public static final float PERFECT_DAMAGE = 1.35f;
    public static final float HEADSHOT_DAMAGE = 1.25f;
    /** quanto de postura um tiro perfeito tira de quem defende. */
    public static final float PERFECT_POSTURE = 45;

    private static final Set<Entity> PERFECT = Collections.newSetFromMap(new WeakHashMap<>());
    private static final List<Runnable> LATER = new ArrayList<>();

    private Ranged() {
    }

    public static boolean perfect(Entity projectile) {
        return projectile != null && PERFECT.contains(projectile);
    }

    public static void markPerfect(Entity projectile) {
        PERFECT.add(projectile);
    }

    /** o tiro pega na cabeça: o ponto de entrada fica no quarto de cima do alvo. */
    public static boolean headshot(Entity projectile, LivingEntity victim) {
        Vec3 from = projectile.position();
        Vec3 to = from.add(projectile.getDeltaMovement());
        Vec3 point = victim.getBoundingBox().inflate(0.3).clip(from, to).orElse(from);
        return point.y > victim.getY() + victim.getBbHeight() * 0.75;
    }

    /** multiplicador de um projétil que acertou (avisa quem atirou). */
    public static float modify(LivingEntity victim, Entity projectile, Entity shooter) {
        if (!(projectile instanceof AbstractArrow) || !(shooter instanceof ServerPlayer player)
                || !Characters.has(player)) {
            return 1;
        }
        float factor = perfect(projectile) ? PERFECT_DAMAGE : 1;
        if (headshot(projectile, victim)) {
            factor *= HEADSHOT_DAMAGE;
            Combat.callout(player, CombatPackets.HEADSHOT);
            Fx.sound(player.level(), player.position(), SoundEvents.ARROW_HIT_PLAYER, 0.8f, 0.6f);
        }
        return factor;
    }

    /** o parry devolve a flecha: a que chegou some e uma nova sai na direção de quem atirou. */
    static void reflect(LivingEntity victim, AbstractArrow arrow, Entity shooter) {
        if (arrow instanceof ThrownTrident) {
            return;
        }
        LATER.add(() -> {
            if (!(victim.level() instanceof ServerLevel level) || !victim.isAlive()) {
                return;
            }
            arrow.discard();
            Vec3 from = victim.getEyePosition().add(victim.getLookAngle().scale(0.6));
            Vec3 way = shooter == null ? victim.getLookAngle()
                    : shooter.position().add(0, shooter.getBbHeight() * 0.7, 0).subtract(from).normalize();
            Arrow back = new Arrow(level, victim, new ItemStack(Items.ARROW), null);
            back.pickup = AbstractArrow.Pickup.DISALLOWED;
            back.setPos(from.x, from.y, from.z);
            back.shoot(way.x, way.y, way.z, 2.6f, 0);
            markPerfect(back);
            level.addFreshEntity(back);
            Fx.particles(level, ModParticles.SPARK, from, 12, 0.2, 0.3);
            Fx.sound(level, from, SoundEvents.TRIDENT_RETURN, 1f, 1.6f);
        });
    }

    static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            // a flecha nasce enquanto o arco ainda está puxado: dá para saber por quanto tempo foi segurado
            if (entity instanceof AbstractArrow arrow && !(entity instanceof ThrownTrident) && arrow.tickCount == 0
                    && arrow.getOwner() instanceof ServerPlayer player && Characters.has(player)
                    && player.isUsingItem() && player.getUseItem().getItem() instanceof BowItem) {
                int held = player.getTicksUsingItem();
                if (held >= PERFECT_FROM && held <= PERFECT_TO) {
                    markPerfect(arrow);
                    Combat.callout(player, CombatPackets.PERFECT_SHOT);
                    Fx.sound(level, player.position(), SoundEvents.TRIDENT_THROW.value(), 0.9f, 1.7f);
                    Fx.particles(level, ModParticles.RUNE, player.getEyePosition().add(player.getLookAngle()), 14, 0.2,
                            0.15);
                }
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (!LATER.isEmpty()) {
                List<Runnable> now = new ArrayList<>(LATER);
                LATER.clear();
                now.forEach(Runnable::run);
            }
        });
    }
}
