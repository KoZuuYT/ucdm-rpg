package kmod.com.ucdmrpg.test;

import kmod.com.ucdmrpg.rank.Rank;
import kmod.com.ucdmrpg.rank.RankStore;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/** O ranque salvo na pasta do mundo e o comando que o muda. */
public class RankGameTests {
    @GameTest
    public void ranqueSalvaELe(GameTestHelper context) {
        try {
            Path world = Files.createTempDirectory("ucdm-rank");
            UUID a = UUID.randomUUID();
            UUID b = UUID.randomUUID();
            check(context, RankStore.read(world, a) == Rank.COAL, "sem registro deveria ser carvão");
            check(context, RankStore.write(world, a, Rank.DIAMOND), "não salvou");
            check(context, RankStore.write(world, b, Rank.GOLD), "não salvou o segundo");
            check(context, RankStore.read(world, a) == Rank.DIAMOND, "o segundo jogador apagou o primeiro");
            check(context, RankStore.read(world, b) == Rank.GOLD, "ranque errado");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        check(context, context.getLevel().getServer().getCommands().getDispatcher().getRoot().getChild("ucdm") != null,
                "comando /ucdm não registrado");
        context.succeed();
    }

    private static void check(GameTestHelper context, boolean ok, String message) {
        context.assertTrue(ok, Component.literal(message));
    }
}
