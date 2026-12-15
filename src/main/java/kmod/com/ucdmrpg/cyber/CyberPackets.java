package kmod.com.ucdmrpg.cyber;

import io.netty.buffer.ByteBuf;
import kmod.com.ucdmrpg.UcdmRpg;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Mensagens da clínica do ripperdoc. */
public final class CyberPackets {
    public static final int BUY = 0;
    public static final int OPERATE = 1;
    public static final int TREAT = 2;

    /** o servidor manda abrir a clínica deste Doc. */
    public record Open(int doc) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(UcdmRpg.id("open_clinic"));
        public static final StreamCodec<ByteBuf, Open> CODEC = ByteBufCodecs.VAR_INT.map(Open::new, Open::doc);

        @Override
        public Type<Open> type() {
            return TYPE;
        }
    }

    public record Clinic(int doc, int action, int implant) implements CustomPacketPayload {
        public static final Type<Clinic> TYPE = new Type<>(UcdmRpg.id("clinic"));
        public static final StreamCodec<ByteBuf, Clinic> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Clinic::doc, ByteBufCodecs.VAR_INT, Clinic::action,
                ByteBufCodecs.VAR_INT, Clinic::implant, Clinic::new);

        @Override
        public Type<Clinic> type() {
            return TYPE;
        }
    }

    private CyberPackets() {
    }
}
