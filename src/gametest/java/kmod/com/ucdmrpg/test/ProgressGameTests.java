package kmod.com.ucdmrpg.test;

import kmod.com.ucdmrpg.character.Attribute;
import kmod.com.ucdmrpg.character.CharacterSheet;
import kmod.com.ucdmrpg.progress.Progress;
import kmod.com.ucdmrpg.progress.Stats;
import kmod.com.ucdmrpg.util.Numbers;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;

/** As contas do treino: preço, compra, efeitos e abreviação dos números. */
public class ProgressGameTests {
    @GameTest
    public void treino(GameTestHelper context) {
        CharacterSheet sheet = new CharacterSheet("human", "fighter", "hero", "village", "");
        Progress progress = Progress.EMPTY.withTp(100);
        Stats before = new Stats(sheet, progress);
        check(context, Stats.cost(0) == 8 && Stats.cost(0, 3) == 8 + 10 + 12, "preço errado");
        check(context, Stats.affordable(0, 100, 100) == 7, "compra errada: " + Stats.affordable(0, 100, 100));
        Progress bought = progress.plus(Attribute.STRENGTH, 6, Stats.cost(0, 6));
        Stats after = new Stats(sheet, bought);
        check(context, bought.tp() == 100 - Stats.cost(0, 6), "não descontou os pontos");
        check(context, after.total(Attribute.STRENGTH) == before.total(Attribute.STRENGTH) + 6, "não somou força");
        check(context, after.meleeMultiplier() > before.meleeMultiplier(), "força não aumentou o dano");
        check(context, after.level() == 3 && after.power() > before.power(), "nível ou poder não subiram");
        Stats full = new Stats(sheet, bought.withRelease(100));
        check(context, full.meleeMultiplier() > after.meleeMultiplier(), "liberar poder não fez diferença");
        check(context, bought.withRelease(500).release() == 100 && bought.withRelease(-3).release() == 5,
                "porcentagem fora do limite");
        check(context, Numbers.format(999).equals("999") && Numbers.format(1234).equals("1.2k")
                && Numbers.format(15000).equals("15k") && Numbers.format(999999).equals("1M")
                && Numbers.format(2_500_000_000.0).equals("2.5B"), "abreviação errada: " + Numbers.format(999999));
        context.succeed();
    }

    private static void check(GameTestHelper context, boolean ok, String message) {
        context.assertTrue(ok, Component.literal(message));
    }
}
