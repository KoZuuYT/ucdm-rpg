package kmod.com.ucdmrpg.combat;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Os números de dano: o servidor avisa quanto custou cada golpe em que há um jogador, e o cliente desenha. */
public final class Impact {
    /** cores: golpe comum, golpe pesado (um quarto da vida do alvo ou mais) e dano em quem joga. */
    public static final int NORMAL = 0xFFFFFF;
    public static final int BIG = 0xFFD66A;
    public static final int HURT = 0xFF5A4A;

    private Impact() {
    }

    public static int color(float damage, float maxHealth, boolean victimIsPlayer) {
        if (victimIsPlayer) {
            return HURT;
        }
        return damage >= maxHealth * 0.25f ? BIG : NORMAL;
    }

    public static void register() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (taken < 0.5f || !(entity.level() instanceof ServerLevel level)) {
                return;
            }
            if (!(source.getEntity() instanceof ServerPlayer) && !(entity instanceof ServerPlayer)) {
                return;
            }
            Vec3 head = entity.position().add(0, entity.getBbHeight() + 0.25, 0);
            Fx.NUMBER.send(level, entity.getId(), head, Vec3.ZERO,
                    color(taken, entity.getMaxHealth(), entity instanceof ServerPlayer), taken, 24);
        });
    }
}
