package kmod.com.ucdmrpg.progress;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import kmod.com.ucdmrpg.character.Attribute;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * O treino de um jogador: pontos já gastos em cada atributo, pontos de treino guardados e a porcentagem do poder
 * que está liberada.
 */
public record Progress(List<Integer> spent, long tp, int release) {
    public static final int DEFAULT_RELEASE = 50;
    public static final Progress EMPTY = new Progress(Collections.nCopies(Attribute.values().length, 0), 0,
            DEFAULT_RELEASE);

    public static final Codec<Progress> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.listOf().fieldOf("spent").forGetter(Progress::spent),
            Codec.LONG.fieldOf("tp").forGetter(Progress::tp),
            Codec.INT.optionalFieldOf("release", DEFAULT_RELEASE).forGetter(Progress::release)
    ).apply(i, Progress::new));

    public static final StreamCodec<ByteBuf, Progress> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(16)), Progress::spent,
            ByteBufCodecs.VAR_LONG, Progress::tp,
            ByteBufCodecs.VAR_INT, Progress::release,
            Progress::new);

    public int spent(Attribute attribute) {
        return attribute.ordinal() < this.spent.size() ? this.spent.get(attribute.ordinal()) : 0;
    }

    public int spentTotal() {
        int total = 0;
        for (int value : this.spent) {
            total += value;
        }
        return total;
    }

    public Progress withTp(long value) {
        return new Progress(this.spent, Math.max(0, value), this.release);
    }

    public Progress withRelease(int value) {
        return new Progress(this.spent, this.tp, Math.max(5, Math.min(100, value)));
    }

    public Progress plus(Attribute attribute, int amount, long cost) {
        List<Integer> next = new ArrayList<>(Attribute.values().length);
        for (Attribute a : Attribute.values()) {
            next.add(spent(a) + (a == attribute ? amount : 0));
        }
        return new Progress(List.copyOf(next), this.tp - cost, this.release);
    }
}
