package kmod.com.ucdmrpg.test;

import kmod.com.ucdmrpg.character.Attribute;
import kmod.com.ucdmrpg.character.Category;
import kmod.com.ucdmrpg.character.CharacterSheet;
import kmod.com.ucdmrpg.character.Characters;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityTypes;

/** A escolha do personagem: validação, soma dos atributos e gravação. */
public class CharacterGameTests {
    @GameTest
    public void escolhaDePersonagem(GameTestHelper context) {
        var target = context.spawn(EntityTypes.PIG, new BlockPos(1, 2, 1));
        CharacterSheet falsa = new CharacterSheet("dragao", "fighter", "hero", "village");
        CharacterSheet boa = new CharacterSheet("beast", "fighter", "rival", "caves");
        check(context, !Characters.choose(target, falsa), "aceitou uma raça que não existe");
        check(context, Characters.choose(target, boa), "recusou uma escolha válida");
        check(context, !Characters.choose(target, new CharacterSheet("human", "mystic", "sage", "lab")),
                "deixou trocar o personagem já criado");
        check(context, boa.equals(target.getAttached(Characters.SHEET)), "não salvou a escolha");
        // base 5 + fera 3 + lutador 3 + rival 2 + cavernas 2
        check(context, boa.total(Attribute.STRENGTH) == 15, "soma da força errada: " + boa.total(Attribute.STRENGTH));
        for (Category category : Category.values()) {
            for (Category.Option option : category.options()) {
                check(context, option.bonus().length == Attribute.values().length, "bônus incompletos em " + option.id());
            }
        }
        context.succeed();
    }

    private static void check(GameTestHelper context, boolean ok, String message) {
        context.assertTrue(ok, Component.literal(message));
    }
}
