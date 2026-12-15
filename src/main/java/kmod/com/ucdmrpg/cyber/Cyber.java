package kmod.com.ucdmrpg.cyber;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.List;

/**
 * O corpo de um ciber-humano: os implantes (na ordem das teclas 1 a 6), a carga neural acumulada e se ele está em
 * ciberpsicose.
 */
public record Cyber(List<String> implants, float load, boolean psychotic) {
    public static final Cyber EMPTY = new Cyber(List.of(), 0, false);

    public static final Codec<Cyber> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.listOf().fieldOf("implants").forGetter(Cyber::implants),
            Codec.FLOAT.optionalFieldOf("load", 0f).forGetter(Cyber::load),
            Codec.BOOL.optionalFieldOf("psychotic", false).forGetter(Cyber::psychotic)
    ).apply(i, Cyber::new));

    public static final StreamCodec<ByteBuf, Cyber> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(32).apply(ByteBufCodecs.list(16)), Cyber::implants,
            ByteBufCodecs.FLOAT, Cyber::load,
            ByteBufCodecs.BOOL, Cyber::psychotic,
            Cyber::new);

    public Implant at(int slot) {
        return slot >= 0 && slot < this.implants.size() ? Implant.byId(this.implants.get(slot)) : null;
    }

    public boolean has(Implant implant) {
        return this.implants.contains(implant.id());
    }

    public Cyber with(Implant implant) {
        List<String> next = new ArrayList<>(this.implants);
        next.add(implant.id());
        return new Cyber(List.copyOf(next), this.load, this.psychotic);
    }

    /**
     * Muda a carga. Passar do limite dispara a ciberpsicose, que só acaba quando a carga desce bem (70% do limite);
     * a carga nunca passa de 120% do limite.
     */
    public Cyber withLoad(float value, float capacity) {
        float next = Math.max(0, Math.min(capacity * 1.2f, value));
        boolean crazy = next >= capacity || this.psychotic && next >= capacity * 0.7f;
        return new Cyber(this.implants, next, crazy);
    }

    /** 0 estável, 1 instável (metade do limite), 2 surtando (três quartos), 3 ciberpsicose. */
    public int stage(float capacity) {
        if (this.psychotic) {
            return 3;
        }
        float part = this.load / capacity;
        return part >= 0.75f ? 2 : part >= 0.5f ? 1 : 0;
    }
}
