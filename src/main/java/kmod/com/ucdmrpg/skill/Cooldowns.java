package kmod.com.ucdmrpg.skill;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Quando cada tecla de habilidade fica pronta (em tempo de jogo) e quanto durou a recarga. */
public record Cooldowns(List<Long> ready, List<Integer> length) {
    public static final Cooldowns NONE = new Cooldowns(Collections.nCopies(Skill.SLOTS, 0L),
            Collections.nCopies(Skill.SLOTS, 1));

    public static final StreamCodec<ByteBuf, Cooldowns> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list(8)), Cooldowns::ready,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(8)), Cooldowns::length,
            Cooldowns::new);

    /** fração da recarga que falta (0 = pronta). */
    public float left(int slot, long now) {
        return Math.max(0, Math.min(1, (this.ready.get(slot) - now) / (float) Math.max(1, this.length.get(slot))));
    }

    public Cooldowns with(int slot, long readyAt, int duration) {
        List<Long> times = new ArrayList<>(this.ready);
        List<Integer> lengths = new ArrayList<>(this.length);
        times.set(slot, readyAt);
        lengths.set(slot, duration);
        return new Cooldowns(List.copyOf(times), List.copyOf(lengths));
    }
}
