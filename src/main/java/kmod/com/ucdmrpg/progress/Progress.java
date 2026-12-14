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
public record Progress(List<Integer> spent, long tp, int release, int tree) {
    public static final int DEFAULT_RELEASE = 50;
    public static final Progress EMPTY = new Progress(Collections.nCopies(Attribute.values().length, 0), 0,
            DEFAULT_RELEASE, 0);

    public static final Codec<Progress> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.listOf().fieldOf("spent").forGetter(Progress::spent),
            Codec.LONG.fieldOf("tp").forGetter(Progress::tp),
            Codec.INT.optionalFieldOf("release", DEFAULT_RELEASE).forGetter(Progress::release),
            Codec.INT.optionalFieldOf("tree", 0).forGetter(Progress::tree)
    ).apply(i, Progress::new));

    public static final StreamCodec<ByteBuf, Progress> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(16)), Progress::spent,
            ByteBufCodecs.VAR_LONG, Progress::tp,
            ByteBufCodecs.VAR_INT, Progress::release,
            ByteBufCodecs.VAR_INT, Progress::tree,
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
        return new Progress(this.spent, Math.max(0, value), this.release, this.tree);
    }

    public Progress withRelease(int value) {
        return new Progress(this.spent, this.tp, Math.max(5, Math.min(100, value)), this.tree);
    }

    public Progress plus(Attribute attribute, int amount, long cost) {
        List<Integer> next = new ArrayList<>(Attribute.values().length);
        for (Attribute a : Attribute.values()) {
            next.add(spent(a) + (a == attribute ? amount : 0));
        }
        return new Progress(List.copyOf(next), this.tp - cost, this.release, this.tree);
    }

    /** compra um nó da árvore de habilidades. */
    public Progress withNode(int node, long cost) {
        return new Progress(this.spent, this.tp - cost, this.release, this.tree | 1 << node);
    }

    /** esvazia a árvore, devolvendo os pontos. */
    public Progress withoutTree(long refund) {
        return new Progress(this.spent, this.tp + refund, this.release, 0);
    }
}
