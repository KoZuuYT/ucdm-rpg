package kmod.com.ucdmrpg.test;

import kmod.com.ucdmrpg.combat.Impact;
import kmod.com.ucdmrpg.particle.ModParticles;
import kmod.com.ucdmrpg.skill.Skill;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** Peso dos golpes: cor dos números de dano e o vocabulário de partículas de cada raça. */
public class ImpactGameTests {
    @GameTest
    public void impacto(GameTestHelper context) {
        check(context, Impact.color(2, 20, false) == Impact.NORMAL, "golpe leve deveria ser branco");
        check(context, Impact.color(6, 20, false) == Impact.BIG, "golpe de um quarto da vida deveria ser dourado");
        check(context, Impact.color(1, 20, true) == Impact.HURT, "dano em jogador deveria ser vermelho");
        check(context, Skill.particleFor(Skill.SECOND_WIND.color) == ModParticles.SPARK, "humano = faíscas");
        check(context, Skill.particleFor(Skill.TSUNAMI.color) == ModParticles.DROP, "ondina = gotas");
        check(context, Skill.particleFor(Skill.GRAVE_GRASP.color) == ModParticles.BONE, "revenant = ossos");
        check(context, Skill.particleFor(0x123456) == ModParticles.RUNE, "cor desconhecida usa runas");
        for (Skill skill : Skill.values()) {
            boolean mystic = skill == Skill.ARCANE_BURST || skill == Skill.RUNE_WARD;
            check(context, mystic || skill.particle() != ModParticles.RUNE, skill.key() + " não deveria usar runas");
        }
        context.succeed();
    }

    private static void check(GameTestHelper context, boolean ok, String message) {
        if (!ok) {
            context.fail(net.minecraft.network.chat.Component.literal(message));
        }
    }
}
