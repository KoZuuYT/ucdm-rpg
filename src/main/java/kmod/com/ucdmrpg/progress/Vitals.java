package kmod.com.ucdmrpg.progress;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Energia e estamina do momento (não precisam ser salvas: voltam cheias ao entrar). */
public record Vitals(float energy, float stamina) {
    public static final StreamCodec<ByteBuf, Vitals> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, Vitals::energy,
            ByteBufCodecs.FLOAT, Vitals::stamina,
            Vitals::new);
}
