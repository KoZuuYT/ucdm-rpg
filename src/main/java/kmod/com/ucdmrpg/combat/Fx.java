package kmod.com.ucdmrpg.combat;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Os efeitos visuais do mod: o servidor diz o que aconteceu e cada cliente desenha. */
public enum Fx {
    SLASH,
    HIT,
    HEAVY_HIT,
    SHOCKWAVE,
    BOLT,
    BOLT_END,
    AURA,
    BARRIER,
    NOVA,
    BREATH,
    SONIC,
    DASH,
    HEAL,
    ELECTRIC,
    DRAIN,
    PARRY,
    DODGE,
    CHARGE,
    /** alguém liberando poder: o tamanho é a porcentagem (0 a 1). */
    RELEASE;

    private static final double RANGE = 64;

    public void send(ServerLevel level, int id, Vec3 pos, Vec3 motion, int color, float size, int ticks) {
        var packet = new CombatPackets.Effect(ordinal(), id, pos, motion, color, size, ticks);
        for (ServerPlayer player : level.players()) {
            if (player.position().distanceToSqr(pos) < RANGE * RANGE
                    && ServerPlayNetworking.canSend(player, CombatPackets.Effect.TYPE)) {
                ServerPlayNetworking.send(player, packet);
            }
        }
    }

    public static void particles(ServerLevel level, ParticleOptions particle, Vec3 pos, int count, double spread,
                                 double speed) {
        level.sendParticles(particle, pos.x, pos.y, pos.z, count, spread, spread, spread, speed);
    }

    public static void sound(ServerLevel level, Vec3 pos, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, pos.x, pos.y, pos.z, sound, SoundSource.PLAYERS, volume, pitch);
    }
}
