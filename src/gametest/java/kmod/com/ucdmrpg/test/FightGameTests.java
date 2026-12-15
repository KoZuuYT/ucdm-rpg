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
        context.runAfterDelay(3, () -> Combat.light(player));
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

    @GameTest(maxTicks = 200)
    public void defesa(GameTestHelper context) {
        ServerPlayer player = fighter(context, "human");
        TrainingDummy dummy = context.spawn(Combat.DUMMY, new BlockPos(1, 2, 1));
        var sword = kmod.com.ucdmrpg.combat.Move.SWORD1;
        context.runAfterDelay(70, () -> {
            player.snapTo(dummy.getX(), dummy.getY(), dummy.getZ() + 1.5, 180, 0);
            player.setYHeadRot(180);
            dummy.setYRot(0);
            float full = player.getHealth();
            // defesa recém-erguida: parry
            Combat.block(player, true);
            dummy.swing(context.getLevel(), sword);
            check(context, player.getHealth() == full && Combat.stunned(dummy), "o parry não saiu");
            check(context, Combat.posture(player) == Combat.MAX_POSTURE, "parry gastou postura");
            context.runAfterDelay(30, () -> {
                player.snapTo(dummy.getX(), dummy.getY(), dummy.getZ() + 1.5, 180, 0);
                Combat.block(player, true);
                context.runAfterDelay(10, () -> {
                    float health = player.getHealth();
                    dummy.swing(context.getLevel(), sword);
                    check(context, player.getHealth() == health, "a defesa deixou passar");
                    check(context, Combat.posture(player) < Combat.MAX_POSTURE, "a defesa não gastou postura");
                    for (int i = 0; i < 6; i++) {
                        dummy.swing(context.getLevel(), sword);
                    }
                    check(context, Combat.broken(player) && Combat.stunned(player), "a guarda não quebrou");
                    dummy.discard();
                    player.discard();
                    context.succeed();
                });
            });
        });
    }

    @GameTest
    public void esquiva(GameTestHelper context) {
        CharacterSheet sheet = new CharacterSheet("human", "fighter", "hero", "village", "");
        check(context, Combat.dodgeCost(sheet, false) == 25 && Combat.dodgeCost(sheet, true) == 37.5f, "custo");
        ServerPlayer player = fighter(context, "human");
        // explosão: só presa num combo
        check(context, !Combat.burst(player), "explosão sem combo");
        Combat.hitReaction(player, 6, false);
        Combat.hitReaction(player, 6, false);
        check(context, Combat.burst(player) && !Combat.stunned(player), "a explosão não soltou");
        check(context, !Combat.burst(player), "explosão sem espera");
        player.discard();
        context.succeed();
    }

    @GameTest
    public void sequencias(GameTestHelper context) {
        var sword = kmod.com.ucdmrpg.combat.Grip.SWORD;
        var move = kmod.com.ucdmrpg.combat.Move.class;
        check(context, Combat.special(sword, 1, false, false) == sword.heavy, "forte simples");
        check(context, Combat.special(sword, 2, false, false).name().equals("LUNGE"), "investida");
        check(context, Combat.special(sword, 3, false, false).name().equals("LAUNCHER"), "lançador");
        check(context, Combat.special(sword, 3, true, false).name().equals("PLUNGE"), "golpe descendente");
        check(context, Combat.special(sword, 1, false, true).name().equals("SWEEP"), "rasteira");
        check(context, kmod.com.ucdmrpg.combat.Grip.FIST.length() == 5 && sword.length() == 3, "tamanho do combo");
        context.succeed();
    }

    @GameTest(maxTicks = 200)
    public void distancia(GameTestHelper context) {
        check(context, kmod.com.ucdmrpg.combat.Grip.of(new net.minecraft.world.item.ItemStack(
                net.minecraft.world.item.Items.BOW)) == kmod.com.ucdmrpg.combat.Grip.RANGED, "arco");
        ServerPlayer player = fighter(context, "human");
        TrainingDummy dummy = context.spawn(Combat.DUMMY, new BlockPos(1, 2, 1));
        context.runAfterDelay(70, () -> {
            player.snapTo(dummy.getX(), dummy.getY(), dummy.getZ() + 3, 180, 0);
            player.setYHeadRot(180);
            var level = context.getLevel();
            var arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(level, dummy,
                    new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null);
            arrow.setPos(player.getX(), player.getY() + 1.7, player.getZ() - 0.5);
            arrow.setDeltaMovement(0, 0, 1);
            check(context, kmod.com.ucdmrpg.combat.Ranged.headshot(arrow, player), "cabeça");
            arrow.setPos(player.getX(), player.getY() + 0.6, player.getZ() - 0.5);
            check(context, !kmod.com.ucdmrpg.combat.Ranged.headshot(arrow, player), "barriga não é cabeça");
            float health = player.getHealth();
            Combat.block(player, true);
            check(context, !player.hurtServer(level, level.damageSources().arrow(arrow, dummy), 6)
                    && player.getHealth() == health, "o parry não parou a flecha");
            // a flecha devolvida voa de volta e acerta quem atirou
            context.runAfterDelay(8, () -> {
                check(context, dummy.hits() > 0, "a flecha não voltou");
                dummy.discard();
                player.discard();
                context.succeed();
            });
        });
    }

    @GameTest
    public void preparo(GameTestHelper context) {
        ServerPlayer player = fighter(context, "human");
        player.setAttached(kmod.com.ucdmrpg.progress.Progression.PROGRESS,
                new kmod.com.ucdmrpg.progress.Progress(java.util.Collections.nCopies(6, 0), 0, 50, 511));
        kmod.com.ucdmrpg.skill.Skills.use(player, 0);
        check(context, kmod.com.ucdmrpg.skill.Skills.casting(player), "a habilidade saiu sem preparo");
        Combat.light(player);
        check(context, Combat.current(player) == null, "atacou preparando");
        Combat.hitReaction(player, 6, false);
        check(context, !kmod.com.ucdmrpg.skill.Skills.casting(player), "o golpe não interrompeu");
        // a suprema aguenta golpe leve, mas não o forte
        ServerPlayer other = fighter(context, "human");
        other.setAttached(kmod.com.ucdmrpg.progress.Progression.PROGRESS,
                new kmod.com.ucdmrpg.progress.Progress(java.util.Collections.nCopies(6, 0), 0, 50, 511));
        kmod.com.ucdmrpg.skill.Skills.use(other, 2);
        Combat.hitReaction(other, 6, false);
        check(context, kmod.com.ucdmrpg.skill.Skills.casting(other), "golpe leve cancelou a suprema");
        Combat.hitReaction(other, 12, true);
        check(context, !kmod.com.ucdmrpg.skill.Skills.casting(other), "golpe forte não cancelou a suprema");
        player.discard();
        other.discard();
        context.succeed();
    }

    @GameTest(maxTicks = 400)
    public void duelo(GameTestHelper context) {
        var duels = kmod.com.ucdmrpg.combat.Duels.class;
        ServerPlayer a = fighter(context, "human");
        ServerPlayer b = fighter(context, "wardenborn");
        check(context, kmod.com.ucdmrpg.combat.Duels.Rules.FAIR.needed() == 2
                && kmod.com.ucdmrpg.combat.Duels.Rules.FREE.needed() == 1, "rodadas");
        for (var skill : kmod.com.ucdmrpg.skill.Skill.values()) {
            check(context, skill.pvp() >= 0.5f && skill.pvp() <= 1, "equilíbrio fora da faixa: " + skill);
        }
        check(context, !kmod.com.ucdmrpg.combat.Duels.active(a), "duelo sem convite");
        var rules = new kmod.com.ucdmrpg.combat.Duels.Rules(1, 1, 2, 1, 1);
        kmod.com.ucdmrpg.combat.Duels.challenge(a, b.getUUID(), rules);
        kmod.com.ucdmrpg.combat.Duels.answer(b, true);
        check(context, kmod.com.ucdmrpg.combat.Duels.active(a) && kmod.com.ucdmrpg.combat.Duels.active(b), "não começou");
        check(context, kmod.com.ucdmrpg.combat.Duels.equalAttributes(a), "atributos não igualaram");
        check(context, kmod.com.ucdmrpg.progress.Progression.stats(a).total(kmod.com.ucdmrpg.character.Attribute.STRENGTH)
                == kmod.com.ucdmrpg.progress.Progression.stats(a).total(kmod.com.ucdmrpg.character.Attribute.STRENGTH),
                "estatística");
        check(context, kmod.com.ucdmrpg.combat.Duels.frozen(a), "a contagem não protege");
        check(context, kmod.com.ucdmrpg.combat.Duels.forbids(a, kmod.com.ucdmrpg.skill.Skill.POUNCE) != null,
                "poder proibido passou");
        var level = context.getLevel();
        float before = a.getHealth();
        a.hurtServer(level, level.damageSources().playerAttack(b), 5);
        check(context, a.getHealth() == before, "levou dano na contagem");
        context.runAfterDelay(80, () -> {
            check(context, !kmod.com.ucdmrpg.combat.Duels.frozen(a), "a luta não começou");
            a.hurtServer(level, level.damageSources().playerAttack(b), 9999);
            check(context, a.isAlive() && a.getHealth() == a.getMaxHealth(), "morreu no duelo");
            context.runAfterDelay(120, () -> {
                check(context, !kmod.com.ucdmrpg.combat.Duels.active(a), "o duelo não acabou");
                a.discard();
                b.discard();
                context.succeed();
            });
        });
    }

    private static void check(GameTestHelper context, boolean ok, String message) {
        context.assertTrue(ok, Component.literal(message));
    }
}
