package kmod.com.ucdmrpg.combat;

import io.netty.buffer.ByteBuf;
import kmod.com.ucdmrpg.UcdmRpg;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Mensagens do combate. */
public final class CombatPackets {
    public static final int LIGHT = 1;
    public static final int CHARGE = 2;
    public static final int HEAVY = 3;
    public static final int BLOCK_ON = 4;
    public static final int BLOCK_OFF = 5;
    /** arg: 0 frente, 1 trás, 2 esquerda, 3 direita. */
    public static final int DODGE = 6;
    /** arg: qual tecla de habilidade. */
    public static final int SKILL = 7;

    public record Action(int kind, int arg) implements CustomPacketPayload {
        public static final Type<Action> TYPE = new Type<>(UcdmRpg.id("combat_action"));
        public static final StreamCodec<ByteBuf, Action> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Action::kind, ByteBufCodecs.VAR_INT, Action::arg, Action::new);

        @Override
        public Type<Action> type() {
            return TYPE;
        }
    }

    /** alguém começou um movimento (quem está perto vê a animação, na velocidade dada). */
    public record Animate(int entity, int move, float speed) implements CustomPacketPayload {
        public static final Type<Animate> TYPE = new Type<>(UcdmRpg.id("animate"));
        public static final StreamCodec<ByteBuf, Animate> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Animate::entity, ByteBufCodecs.VAR_INT, Animate::move,
                ByteBufCodecs.FLOAT, Animate::speed, Animate::new);

        @Override
        public Type<Animate> type() {
            return TYPE;
        }
    }

    /**
     * Um efeito para o cliente desenhar.
     *
     * @param kind   ordinal de {@link Fx}
     * @param id     número do efeito (para parar um projétil) ou da entidade que ele segue
     * @param pos    onde começa
     * @param motion direção ou velocidade
     */
    public record Effect(int kind, int id, Vec3 pos, Vec3 motion, int color, float size, int ticks)
            implements CustomPacketPayload {
        public static final Type<Effect> TYPE = new Type<>(UcdmRpg.id("effect"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Effect> CODEC = StreamCodec.of((buf, e) -> {
            buf.writeVarInt(e.kind);
            buf.writeVarInt(e.id);
            Vec3.STREAM_CODEC.encode(buf, e.pos);
            Vec3.STREAM_CODEC.encode(buf, e.motion);
            buf.writeInt(e.color);
            buf.writeFloat(e.size);
            buf.writeVarInt(e.ticks);
        }, buf -> new Effect(buf.readVarInt(), buf.readVarInt(), Vec3.STREAM_CODEC.decode(buf), Vec3.STREAM_CODEC.decode(buf), buf.readInt(),
                buf.readFloat(), buf.readVarInt()));

        @Override
        public Type<Effect> type() {
            return TYPE;
        }
    }

    /** criaturas que só este jogador passa a ver contornadas. */
    public record Reveal(List<Integer> entities, int ticks) implements CustomPacketPayload {
        public static final Type<Reveal> TYPE = new Type<>(UcdmRpg.id("reveal"));
        public static final StreamCodec<ByteBuf, Reveal> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(256)), Reveal::entities,
                ByteBufCodecs.VAR_INT, Reveal::ticks, Reveal::new);

        @Override
        public Type<Reveal> type() {
            return TYPE;
        }
    }

    private CombatPackets() {
    }
}
