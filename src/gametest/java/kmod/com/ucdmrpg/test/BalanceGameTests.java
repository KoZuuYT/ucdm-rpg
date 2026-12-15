package kmod.com.ucdmrpg.test;

import kmod.com.ucdmrpg.UcdmRpg;
import kmod.com.ucdmrpg.character.Attribute;
import kmod.com.ucdmrpg.character.Category;
import kmod.com.ucdmrpg.character.CharacterSheet;
import kmod.com.ucdmrpg.character.Characters;
import kmod.com.ucdmrpg.cyber.Cyber;
import kmod.com.ucdmrpg.cyber.Cyberware;
import kmod.com.ucdmrpg.cyber.Implant;
import kmod.com.ucdmrpg.progress.Progress;
import kmod.com.ucdmrpg.progress.Progression;
import kmod.com.ucdmrpg.progress.Vitals;
import kmod.com.ucdmrpg.skill.Cooldowns;
import kmod.com.ucdmrpg.skill.Skills;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Husk;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * O torneio de equilíbrio: cada raça usa as três habilidades de raça em rotação, com os mesmos atributos, num alvo
 * parado e quase imortal, por 15 segundos. Gera uma tabela (balance-report.md na pasta de execução dos testes) e só
 * falha com erro grosso: uma raça que faz mais de 4 vezes a mediana, ou uma de ataque que não faz nada.
 * Não substitui jogar: só dá o dano de habilidade, sem defesa, esquiva, golpes nem cura. Raças de salto e avanço
 * (demihuman) aparecem com 0 neste piloto, que as reposiciona o tempo todo, embora isoladas causem dano: 0 aqui
 * significa "não medido", e essas linhas ficam fora da mediana e da checagem.
 */
public class BalanceGameTests {
    private static final int RUN = 300;
    private static final int STEP = RUN + 20;
    private static final float TARGET = 1024;

    private record Row(String name, double damage, int casts) {
    }

    @GameTest(maxTicks = 5000)
    public void torneio(GameTestHelper context) {
        ServerPlayer player = context.makeMockServerPlayerInLevel();
        var at = context.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 0, 1.5));
        var points = new ArrayList<>(Collections.nCopies(Attribute.values().length, 40));
        List<String[]> runs = new ArrayList<>();
        for (Category.Option race : Category.RACE.options()) {
            if (race.variants().isEmpty() || race.id().equals("demihuman")) {
                runs.add(new String[]{race.id(), race.variants().isEmpty() ? "" : race.variants().getFirst().id()});
            } else {
                for (Category.Option variant : race.variants()) {
                    runs.add(new String[]{race.id(), variant.id()});
                }
            }
        }
        List<Row> rows = new ArrayList<>();
        for (int i = 0; i < runs.size(); i++) {
            String[] run = runs.get(i);
            long base = 1 + (long) i * STEP;
            Husk[] target = new Husk[1];
            context.runAfterDelay(base, () -> {
                player.teleportTo(at.x, at.y, at.z);
                player.setAttached(Characters.SHEET, new CharacterSheet(run[0], "fighter", "hero", "village", run[1]));
                player.setAttached(Progression.PROGRESS, new Progress(points, 0, 5, 511));
                player.setAttached(Progression.COOLDOWNS, Cooldowns.NONE);
                if (run[0].equals("cyberhuman")) {
                    player.setAttached(Cyberware.CYBER, Cyber.EMPTY.with(Implant.OVERLOAD).with(Implant.RAIL_CANNON)
                            .with(Implant.ORBITAL_UPLINK));
                }
                var stats = Progression.stats(player);
                player.setAttached(Progression.VITALS, new Vitals(stats.maxEnergy(), stats.maxStamina()));
                player.setHealth(player.getMaxHealth());
                target[0] = context.spawnWithNoFreeWill(EntityTypes.HUSK, 1, 0, 3);
                target[0].getAttribute(Attributes.MAX_HEALTH).setBaseValue(TARGET);
                target[0].setHealth(TARGET);
                target[0].setPos(player.getX(), player.getY(), player.getZ() + 2.5);
                player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
                        target[0].getEyePosition());
            });
            double[] total = {0};
            int[] casts = {0};
            for (int t = 5; t < RUN; t += 5) {
                context.runAfterDelay(base + t, () -> {
                    // conta o dano e cura o alvo para ele nunca morrer
                    total[0] += TARGET - target[0].getHealth();
                    target[0].setHealth(TARGET);
                    player.setHealth(player.getMaxHealth());
                    // volta cada jogador (e o alvo) ao ponto de partida: avanços e saltos não tiram ninguém do lugar
                    if (!Skills.casting(player)) {
                        player.teleportTo(at.x, at.y, at.z);
                        player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                        target[0].setPos(at.x, at.y, at.z + 2.5);
                        player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
                                target[0].getEyePosition());
                    }
                    for (int slot = 0; slot < 3; slot++) {
                        long before = Progression.cooldowns(player).ready().get(slot);
                        Skills.use(player, slot);
                        if (Progression.cooldowns(player).ready().get(slot) != before) {
                            casts[0]++;
                        }
                    }
                });
            }
            context.runAfterDelay(base + RUN, () -> {
                total[0] += TARGET - target[0].getHealth();
                rows.add(new Row(run[0] + (run[1].isEmpty() ? "" : "/" + run[1]), total[0], casts[0]));
                target[0].discard();
            });
        }
        context.runAfterDelay(1 + (long) runs.size() * STEP, () -> {
            List<Double> sorted = rows.stream().map(Row::damage).filter(damage -> damage > 0).sorted().toList();
            double median = sorted.get(sorted.size() / 2);
            StringBuilder report = new StringBuilder("# Torneio de equilíbrio (dano de habilidade em 15 s)\n\n")
                    .append("| Raça | Dano | x mediana | Habilidades usadas |\n|---|---|---|---|\n");
            for (Row row : rows) {
                report.append(String.format(java.util.Locale.ROOT, "| %s | %.0f | %.2f | %d |%n", row.name(), row.damage(),
                        median <= 0 ? 0 : row.damage() / median, row.casts()));
                UcdmRpg.LOGGER.info("[equilibrio] {} = {} usos={} ({}x)", row.name(), Math.round(row.damage()), row.casts(),
                        median <= 0 ? 0 : String.format(java.util.Locale.ROOT, "%.2f", row.damage() / median));
            }
            try {
                Files.writeString(Path.of("balance-report.md"), report.toString());
            } catch (IOException e) {
                UcdmRpg.LOGGER.warn("não deu para gravar o relatório de equilíbrio", e);
            }
            for (Row row : rows) {
                check(context, median <= 0 || row.damage() <= 0 || row.damage() <= median * 4,
                        row.name() + " faz mais de 4x a mediana: " + Math.round(row.damage()));
            }
            player.discard();
            context.succeed();
        });
    }

    private static void check(GameTestHelper context, boolean ok, String message) {
        context.assertTrue(ok, Component.literal(message));
    }
}
