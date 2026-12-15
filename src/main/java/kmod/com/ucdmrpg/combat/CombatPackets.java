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

    /** a postura de um lutador (0 a 1) e por quantos ticks a guarda dele ainda está quebrada. */
    public record Status(int entity, float posture, int broken) implements CustomPacketPayload {
        public static final Type<Status> TYPE = new Type<>(UcdmRpg.id("combat_status"));
        public static final StreamCodec<ByteBuf, Status> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Status::entity, ByteBufCodecs.FLOAT, Status::posture,
                ByteBufCodecs.VAR_INT, Status::broken, Status::new);

        @Override
        public Type<Status> type() {
            return TYPE;
        }
    }

    /** para quem bate: quantos golpes seguidos o alvo levou e o dano somado. */
    public record Hits(int entity, int hits, float damage) implements CustomPacketPayload {
        public static final Type<Hits> TYPE = new Type<>(UcdmRpg.id("combat_hits"));
        public static final StreamCodec<ByteBuf, Hits> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Hits::entity, ByteBufCodecs.VAR_INT, Hits::hits,
                ByteBufCodecs.FLOAT, Hits::damage, Hits::new);

        @Override
        public Type<Hits> type() {
            return TYPE;
        }
    }

    public static final int PARRY = 0;
    public static final int PARRIED = 1;
    public static final int BREAK = 2;
    public static final int BROKEN = 3;
    public static final int PERFECT_DODGE = 4;
    public static final int BURST = 5;
    public static final int PERFECT_SHOT = 6;
    public static final int HEADSHOT = 7;
    /** a próxima habilidade sai com o bônus do ritmo. */
    public static final int RHYTHM = 8;

    /** um lance importante, carimbado na tela. */
    public record Callout(int kind) implements CustomPacketPayload {
        public static final Type<Callout> TYPE = new Type<>(UcdmRpg.id("combat_callout"));
        public static final StreamCodec<ByteBuf, Callout> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Callout::kind, Callout::new);

        @Override
        public Type<Callout> type() {
            return TYPE;
        }
    }

    /** alguém começou (ou, com ticks 0, parou) de preparar uma habilidade. */
    public record Casting(int entity, int skill, int ticks) implements CustomPacketPayload {
        public static final Type<Casting> TYPE = new Type<>(UcdmRpg.id("casting"));
        public static final StreamCodec<ByteBuf, Casting> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Casting::entity, ByteBufCodecs.VAR_INT, Casting::skill,
                ByteBufCodecs.VAR_INT, Casting::ticks, Casting::new);

        @Override
        public Type<Casting> type() {
            return TYPE;
        }
    }

    private CombatPackets() {
    }
}
