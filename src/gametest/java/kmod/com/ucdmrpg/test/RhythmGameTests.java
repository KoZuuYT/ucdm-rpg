package kmod.com.ucdmrpg.test;

import kmod.com.ucdmrpg.character.Attribute;
import kmod.com.ucdmrpg.character.CharacterSheet;
import kmod.com.ucdmrpg.character.Characters;
import kmod.com.ucdmrpg.combat.Rhythm;
import kmod.com.ucdmrpg.progress.Progress;
import kmod.com.ucdmrpg.progress.Progression;
import kmod.com.ucdmrpg.progress.Vitals;
import kmod.com.ucdmrpg.skill.Cooldowns;
import kmod.com.ucdmrpg.skill.Skill;
import kmod.com.ucdmrpg.skill.Skills;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Husk;

import java.util.Collections;

/** Ritmo da luta, pontos por tempo certo e o cansaço de bater sempre no mesmo alvo. */
public class RhythmGameTests {
    private static ServerPlayer human(GameTestHelper context) {
        ServerPlayer player = context.makeMockServerPlayerInLevel();
        var points = new java.util.ArrayList<>(Collections.nCopies(Attribute.values().length, 0));
        player.setAttached(Characters.SHEET, new CharacterSheet("human", "fighter", "hero", "village", ""));
        player.setAttached(Progression.PROGRESS, new Progress(points, 0, 5, 1));
        player.setAttached(Progression.VITALS, new Vitals(100, 500));
        player.setAttached(Progression.COOLDOWNS, Cooldowns.NONE);
        return player;
    }

    @GameTest
    public void ritmo(GameTestHelper context) {
        ServerPlayer player = human(context);
        check(context, Rhythm.of(player) == 0 && !Rhythm.ready(player), "ritmo deveria começar vazio");
        Rhythm.add(player, 30);
        check(context, !Rhythm.ready(player), "30 de ritmo ainda não deveria bastar");
        Rhythm.add(player, 40);
        check(context, Rhythm.ready(player), "70 de ritmo deveria bastar");
        float before = Progression.vitals(player).energy();
        Skills.use(player, 0);
        float spent = before - Progression.vitals(player).energy();
        float expected = Skill.SECOND_WIND.energy * Rhythm.COST;
        check(context, Math.abs(spent - expected) < 0.01f, "custo com ritmo: " + spent + " (esperado " + expected + ")");
        check(context, Rhythm.of(player) < 70 - Rhythm.SPEND + 0.01f && Rhythm.of(player) > 0, "o ritmo não foi gasto");
        Skills.finishCast(player);
        context.succeed();
    }

    @GameTest
    public void treino(GameTestHelper context) {
        ServerPlayer player = human(context);
        long before = Progression.progress(player).tp();
        Progression.style(player);
        check(context, Progression.progress(player).tp() > before, "tempo certo não rendeu pontos");
        long after = Progression.progress(player).tp();
        Progression.style(player);
        check(context, Progression.progress(player).tp() == after, "dois seguidos não deveriam render (espera de 2 s)");
        Husk a = context.spawnWithNoFreeWill(EntityTypes.HUSK, 1, 2, 3);
        Husk b = context.spawnWithNoFreeWill(EntityTypes.HUSK, 2, 2, 3);
        double first = Progression.fatigue(player, a);
        double second = Progression.fatigue(player, a);
        double fresh = Progression.fatigue(player, b);
        check(context, first == 1 && second < first, "bater de novo no mesmo alvo deveria render menos");
        check(context, fresh == 1, "trocar de alvo deveria restaurar");
        for (int i = 0; i < 40; i++) {
            Progression.fatigue(player, b);
        }
        check(context, Progression.fatigue(player, b) >= 0.3, "o cansaço tem piso de 30%");
        context.succeed();
    }

    private static void check(GameTestHelper context, boolean ok, String message) {
        context.assertTrue(ok, Component.literal(message));
    }
}
