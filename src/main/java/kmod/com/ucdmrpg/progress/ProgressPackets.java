package kmod.com.ucdmrpg.progress;

import io.netty.buffer.ByteBuf;
import kmod.com.ucdmrpg.UcdmRpg;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Pedidos do cliente sobre o treino. */
public final class ProgressPackets {
    /** comprar até {@code amount} pontos de um atributo. */
    public record Buy(int attribute, int amount) implements CustomPacketPayload {
        public static final Type<Buy> TYPE = new Type<>(UcdmRpg.id("buy_attribute"));
        public static final StreamCodec<ByteBuf, Buy> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Buy::attribute, ByteBufCodecs.VAR_INT, Buy::amount, Buy::new);

        @Override
        public Type<Buy> type() {
            return TYPE;
        }
    }

    /** liberar poder: +1 segurando a tecla, -1 segurando agachado, 0 ao soltar. */
    public record Charge(int direction) implements CustomPacketPayload {
        public static final Type<Charge> TYPE = new Type<>(UcdmRpg.id("charge_power"));
        public static final StreamCodec<ByteBuf, Charge> CODEC =
                ByteBufCodecs.VAR_INT.map(Charge::new, Charge::direction);

        @Override
        public Type<Charge> type() {
            return TYPE;
        }
    }

    /** comprar um nó da árvore de habilidades. */
    public record Unlock(int node) implements CustomPacketPayload {
        public static final Type<Unlock> TYPE = new Type<>(UcdmRpg.id("unlock_skill"));
        public static final StreamCodec<ByteBuf, Unlock> CODEC =
                ByteBufCodecs.VAR_INT.map(Unlock::new, Unlock::node);

        @Override
        public Type<Unlock> type() {
            return TYPE;
        }
    }

    private ProgressPackets() {
    }
}
