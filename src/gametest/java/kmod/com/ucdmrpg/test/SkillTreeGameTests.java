package kmod.com.ucdmrpg.test;

import com.mojang.serialization.JsonOps;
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
import kmod.com.ucdmrpg.skill.Skill;
import kmod.com.ucdmrpg.skill.SkillTree;
import kmod.com.ucdmrpg.skill.Skills;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Husk;

import java.util.Collections;

/** A árvore de habilidades: requisitos, preços, compra no servidor e cada habilidade sendo usada de verdade. */
public class SkillTreeGameTests {
    @GameTest
    public void arvore(GameTestHelper context) {
        Progress poor = Progress.EMPTY.withTp(10);
        check(context, SkillTree.check(poor, 0) == SkillTree.Check.POINTS, "comprou sem pontos");
        Progress rich = Progress.EMPTY.withTp(100000);
        check(context, SkillTree.check(rich, 0) == SkillTree.Check.OK, "primeira habilidade indisponível");
        check(context, SkillTree.check(rich, SkillTree.node(1, SkillTree.UNLOCK)) == SkillTree.Check.PARENT,
                "pulou a ordem");
        Progress first = rich.withNode(0, SkillTree.cost(0));
        check(context, SkillTree.check(first, 0) == SkillTree.Check.OWNED, "não marcou a compra");
        check(context, SkillTree.check(first, SkillTree.node(1, SkillTree.UNLOCK)) == SkillTree.Check.LEVEL,
                "ignorou o nível");
        check(context, first.tp() == 100000 - SkillTree.cost(0), "preço errado");
        check(context, first.withRelease(80).tree() == first.tree() && first.withTp(5).tree() == first.tree()
                && first.plus(Attribute.STRENGTH, 1, 8).tree() == first.tree(), "a árvore se perdeu numa mudança");
        Progress loaded = Progress.CODEC.parse(JsonOps.INSTANCE,
                Progress.CODEC.encodeStart(JsonOps.INSTANCE, first).getOrThrow()).getOrThrow();
        check(context, loaded.equals(first), "a árvore não é salva");
        Progress reset = first.withoutTree(SkillTree.spent(first.tree()));
        check(context, reset.tree() == 0 && reset.tp() == 100000, "não devolveu os pontos");
        context.succeed();
    }

    @GameTest(maxTicks = 1200)
    public void habilidades(GameTestHelper context) {
        ServerPlayer player = context.makeMockServerPlayerInLevel();
        var at = context.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 2, 1.5));
        player.teleportTo(at.x, at.y, at.z);
        var races = Category.RACE.options();
        var points = new java.util.ArrayList<>(Collections.nCopies(Attribute.values().length, 0));
        points.set(Attribute.ENERGY.ordinal(), 300);
        int step = 130;
        for (int i = 0; i < races.size(); i++) {
            Category.Option race = races.get(i);
            String variant = race.variants().isEmpty() ? "" : race.variants().getFirst().id();
            context.runAfterDelay(1 + (long) i * step, () -> {
                player.setAttached(Characters.SHEET,
                        new CharacterSheet(race.id(), "fighter", "hero", "village", variant));
                player.setAttached(Progression.PROGRESS, new Progress(points, 0, 5, 0));
                player.setAttached(Progression.VITALS, new Vitals(3000, 500));
                player.setAttached(Progression.COOLDOWNS, Cooldowns.NONE);
                Husk husk = context.spawnWithNoFreeWill(EntityTypes.HUSK, 1, 2, 3);
                husk.setPos(player.getX(), player.getY(), player.getZ() + 2);
                husk.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(140);
                husk.setHealth(140);
                player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, husk.getEyePosition());

                if (race.id().equals("cyberhuman")) {
                    // os três implantes; a tolerância alta evita a psicose no meio do teste
                    player.setAttached(Cyberware.CYBER, Cyber.EMPTY.with(Implant.OVERLOAD).with(Implant.RAIL_CANNON)
                            .with(Implant.ORBITAL_UPLINK));
                    for (int slot = 0; slot < SkillTree.SKILLS; slot++) {
                        Skills.use(player, slot);
                        check(context, Progression.cooldowns(player).ready().get(slot) > 0, "implante não usado");
                        Skills.finishCast(player);
                    }
                    return;
                }
                Skills.use(player, 0);
                check(context, Progression.cooldowns(player).ready().get(0) == 0, "usou habilidade bloqueada");
                player.setAttached(Progression.PROGRESS, new Progress(points, 0, 5, 511));
                for (int slot = 0; slot < SkillTree.SKILLS; slot++) {
                    Skills.use(player, slot);
                    check(context, Progression.cooldowns(player).ready().get(slot) > 0,
                            "não usou: " + Skill.of(player.getAttached(Characters.SHEET), slot));
                    player.setAttached(Progression.VITALS, new Vitals(3000, 500));
                    Skills.finishCast(player);
                }
            });
            context.runAfterDelay((long) (i + 1) * step - 5, () -> {
                for (var husk : context.getLevel().getEntitiesOfClass(Husk.class,
                        player.getBoundingBox().inflate(40))) {
                    husk.discard();
                }
            });
        }
        context.runAfterDelay((long) races.size() * step, () -> {
            player.discard();
            context.succeed();
        });
    }

    private static void check(GameTestHelper context, boolean ok, String message) {
        context.assertTrue(ok, Component.literal(message));
    }
}
