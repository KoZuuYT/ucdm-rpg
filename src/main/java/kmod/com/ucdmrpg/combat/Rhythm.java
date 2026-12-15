package kmod.com.ucdmrpg.combat;

import kmod.com.ucdmrpg.UcdmRpg;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * O ritmo da luta: cresce com acertos, parries e esquivas perfeitas, cai com o tempo parado e pela metade quando você
 * apanha. Cheio o bastante, a próxima habilidade custa menos energia e sai mais forte.
 */
public final class Rhythm {
    public static final AttachmentType<Float> METER = AttachmentRegistry.create(UcdmRpg.id("rhythm"),
            builder -> builder.syncWith(ByteBufCodecs.FLOAT, AttachmentSyncPredicate.targetOnly()));

    public static final float MAX = 100;
    /** a partir daqui a próxima habilidade ganha o bônus. */
    public static final float READY = 60;
    public static final float SPEND = 45;
    public static final float COST = 0.75f;
    public static final float POWER = 1.15f;
    private static final int HOLD = 60;
    private static final Map<UUID, Long> LAST = new HashMap<>();

    private Rhythm() {
    }

    public static float of(LivingEntity entity) {
        Float value = entity.getAttached(METER);
        return value == null ? 0 : value;
    }

    private static void set(ServerPlayer player, float value) {
        value = Math.max(0, Math.min(MAX, value));
        if (Math.abs(value - of(player)) > 0.01f) {
            player.setAttached(METER, value);
        }
    }

    public static void add(ServerPlayer player, float amount) {
        LAST.put(player.getUUID(), player.level().getGameTime());
        set(player, of(player) + amount);
    }

    public static boolean ready(ServerPlayer player) {
        return of(player) >= READY;
    }

    public static void spend(ServerPlayer player) {
        set(player, of(player) - SPEND);
    }

    public static void register() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (entity instanceof ServerPlayer player && taken > 0) {
                set(player, of(player) * 0.5f);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                float value = of(player);
                if (value > 0 && player.level().getGameTime() - LAST.getOrDefault(player.getUUID(), 0L) > HOLD) {
                    set(player, value - 0.45f);
                }
            }
        });
    }
}
