package kmod.com.ucdmrpg.character;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * As escolhas de um jogador, salvas com ele no mundo.
 *
 * @param variant sub-espécie da raça ("" quando a raça não tem)
 */
public record CharacterSheet(String race, String clazz, String archetype, String origin, String variant) {
    public static final Codec<CharacterSheet> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("race").forGetter(CharacterSheet::race),
            Codec.STRING.fieldOf("class").forGetter(CharacterSheet::clazz),
            Codec.STRING.fieldOf("archetype").forGetter(CharacterSheet::archetype),
            Codec.STRING.fieldOf("origin").forGetter(CharacterSheet::origin),
            Codec.STRING.optionalFieldOf("variant", "").forGetter(CharacterSheet::variant)
    ).apply(i, CharacterSheet::new));

    public static final StreamCodec<ByteBuf, CharacterSheet> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(32), CharacterSheet::race,
            ByteBufCodecs.stringUtf8(32), CharacterSheet::clazz,
            ByteBufCodecs.stringUtf8(32), CharacterSheet::archetype,
            ByteBufCodecs.stringUtf8(32), CharacterSheet::origin,
            ByteBufCodecs.stringUtf8(32), CharacterSheet::variant,
            CharacterSheet::new);

    public String id(Category category) {
        return switch (category) {
            case RACE -> this.race;
            case CLASS -> this.clazz;
            case ARCHETYPE -> this.archetype;
            case ORIGIN -> this.origin;
        };
    }

    public boolean isValid() {
        for (Category category : Category.values()) {
            if (category.byId(id(category)) == null) {
                return false;
            }
        }
        Category.Option race = Category.RACE.byId(this.race);
        return race.variants().isEmpty() ? this.variant.isEmpty() : race.variant(this.variant) != null;
    }

    /** a sub-espécie escolhida, ou null. */
    public Category.Option subspecies() {
        Category.Option race = Category.RACE.byId(this.race);
        return race == null ? null : race.variant(this.variant);
    }

    /** valor final de um atributo: base + bônus de cada escolha e da sub-espécie. */
    public int total(Attribute attribute) {
        int total = Attribute.BASE;
        for (Category category : Category.values()) {
            Category.Option option = category.byId(id(category));
            if (option != null) {
                total += option.bonus(attribute);
            }
        }
        Category.Option subspecies = subspecies();
        return subspecies == null ? total : total + subspecies.bonus(attribute);
    }
}
