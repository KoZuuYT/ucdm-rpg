package kmod.com.ucdmrpg.test;

import kmod.com.ucdmrpg.character.CharacterSheet;
import kmod.com.ucdmrpg.character.Characters;
import kmod.com.ucdmrpg.combat.Combat;
import kmod.com.ucdmrpg.combat.TrainingDummy;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.level.GameType;

/** A luta: atordoamento, combo que vale cada vez menos, interrupção e o boneco de treino. */
public class FightGameTests {
    static ServerPlayer fighter(GameTestHelper context, String race) {
        ServerPlayer player = context.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setAttached(Characters.SHEET, new CharacterSheet(race, "fighter", "hero", "village", ""));
        return player;
    }

    @GameTest
    public void atordoamento(GameTestHelper context) {
        ServerPlayer player = fighter(context, "human");
        context.assertTrue(Combat.comboScale(player) == 1, Component.literal("primeiro golpe reduzido"));
        Combat.hitReaction(player, 6, false);
        check(context, Combat.stunned(player), "levar golpe não atordoou");
        Combat.light(player);
        check(context, Combat.current(player) == null, "atacou atordoado");
        check(context, Math.abs(Combat.comboScale(player) - 0.9f) < 0.001f, "segundo golpe devia valer 90%");
        for (int i = 0; i < 8; i++) {
            Combat.hitReaction(player, 6, false);
        }
        check(context, Math.abs(Combat.comboScale(player) - 0.6f) < 0.001f, "o mínimo é 60%");
        // o comando dado no fim do atordoamento sai sozinho
        context.runAfterDelay(4, () -> Combat.light(player));
        context.runAfterDelay(8, () -> {
            check(context, Combat.current(player) != null, "o comando guardado se perdeu");
            player.discard();
            context.succeed();
        });
    }

    // o jogo protege quem acabou de entrar: os testes que batem no jogador esperam essa proteção passar
    @GameTest(maxTicks = 200)
    public void interrompe(GameTestHelper context) {
        ServerPlayer player = fighter(context, "human");
        Husk husk = context.spawn(EntityTypes.HUSK, new BlockPos(1, 2, 1));
        husk.setNoAi(true);
        context.runAfterDelay(70, () -> {
            float before = player.getHealth();
            var bite = context.getLevel().damageSources().mobAttack(husk);
            Combat.stun(husk, 20, kmod.com.ucdmrpg.combat.Move.STUNNED);
            check(context, !player.hurtServer(context.getLevel(), bite, 4) && player.getHealth() == before,
                    "monstro atordoado acertou");
            context.runAfterDelay(25, () -> {
                check(context, player.hurtServer(context.getLevel(), bite, 4), "monstro livre não acertou");
                check(context, Combat.stunned(player), "o golpe do monstro não interrompeu");
                husk.discard();
                player.discard();
                context.succeed();
            });
        });
    }

    @GameTest(maxTicks = 200)
    public void boneco(GameTestHelper context) {
        ServerPlayer player = fighter(context, "human");
        TrainingDummy dummy = context.spawn(Combat.DUMMY, new BlockPos(1, 2, 1));
        dummy.hurtServer(context.getLevel(), context.getLevel().damageSources().playerAttack(player), 9999);
        check(context, dummy.isAlive() && dummy.getHealth() == dummy.getMaxHealth(), "o boneco morreu");
        check(context, dummy.hits() == 1 && dummy.total() > 50, "o boneco não contou o dano");
        context.runAfterDelay(70, () -> {
            player.snapTo(dummy.getX(), dummy.getY(), dummy.getZ() + 1.5, 180, 0);
            dummy.setYRot(0);
            float before = player.getHealth();
            dummy.swing(context.getLevel(), kmod.com.ucdmrpg.combat.Move.SWORD1);
            check(context, player.getHealth() < before && Combat.stunned(player), "o ataque do boneco não entrou");
            dummy.discard();
            player.discard();
            context.succeed();
        });
    }

    private static void check(GameTestHelper context, boolean ok, String message) {
        context.assertTrue(ok, Component.literal(message));
    }
}
