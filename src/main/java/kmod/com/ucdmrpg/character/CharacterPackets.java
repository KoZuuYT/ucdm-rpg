package kmod.com.ucdmrpg.character;

import io.netty.buffer.ByteBuf;
import kmod.com.ucdmrpg.UcdmRpg;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Mensagens entre servidor e cliente. */
public final class CharacterPackets {
    /** servidor -> cliente: este jogador ainda não tem personagem, abra a criação. */
    public record Open() implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(UcdmRpg.id("open_character_creation"));
        public static final StreamCodec<ByteBuf, Open> CODEC = StreamCodec.unit(new Open());

        @Override
        public Type<Open> type() {
            return TYPE;
        }
    }

    /** cliente -> servidor: as escolhas feitas. */
    public record Choose(CharacterSheet sheet) implements CustomPacketPayload {
        public static final Type<Choose> TYPE = new Type<>(UcdmRpg.id("choose_character"));
        public static final StreamCodec<ByteBuf, Choose> CODEC =
                CharacterSheet.STREAM_CODEC.map(Choose::new, Choose::sheet);

        @Override
        public Type<Choose> type() {
            return TYPE;
        }
    }

    private CharacterPackets() {
    }
}
