package kmod.com.ucdmrpg.test;

import kmod.com.ucdmrpg.character.Attribute;
import kmod.com.ucdmrpg.character.Category;
import kmod.com.ucdmrpg.character.CharacterSheet;
import kmod.com.ucdmrpg.character.Characters;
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

/** As habilidades de classe e de arquétipo (teclas 4, 5 e 6): quais são, quando liberam e se funcionam de verdade. */
public class ClassSkillGameTests {
    @GameTest
    public void mapa(GameTestHelper context) {
        for (Category.Option clazz : Category.CLASS.options()) {
            for (Category.Option archetype : Category.ARCHETYPE.options()) {
                CharacterSheet sheet = new CharacterSheet("human", clazz.id(), archetype.id(), "village", "");
                Skill a = Skill.of(sheet, 3);
                Skill b = Skill.of(sheet, 4);
                Skill c = Skill.of(sheet, 5);
                check(context, a != null && b != null && c != null, "faltou habilidade para " + clazz.id());
                check(context, a != b && a.isClassSkill() && b.isClassSkill() && c.isClassSkill(),
                        "habilidades de classe repetidas ou de raça");
            }
        }
        check(context, Skill.unlockLevel(3) < Skill.unlockLevel(4) && Skill.unlockLevel(4) < Skill.unlockLevel(5),
                "os níveis de liberação deveriam subir");
        context.succeed();
    }

    @GameTest(maxTicks = 1200)
    public void usar(GameTestHelper context) {
        ServerPlayer player = context.makeMockServerPlayerInLevel();
        var at = context.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 2, 1.5));
        player.teleportTo(at.x, at.y, at.z);
        var classes = Category.CLASS.options();
        var archetypes = Category.ARCHETYPE.options();
        var points = new java.util.ArrayList<>(Collections.nCopies(Attribute.values().length, 0));
        points.set(Attribute.ENERGY.ordinal(), 300);
        int step = 130;
        // primeiro um personagem novo: nada das teclas 4 a 6 libera no nível 1
        context.runAfterDelay(1, () -> {
            player.setAttached(Characters.SHEET, new CharacterSheet("human", "fighter", "hero", "village", ""));
            player.setAttached(Progression.PROGRESS, Progress.EMPTY);
            player.setAttached(Progression.VITALS, new Vitals(3000, 500));
            player.setAttached(Progression.COOLDOWNS, Cooldowns.NONE);
            Skills.use(player, 3);
            check(context, Progression.cooldowns(player).ready().get(3) == 0, "usou habilidade de classe no nível 1");
        });
        for (int i = 0; i < classes.size(); i++) {
            Category.Option clazz = classes.get(i);
            Category.Option archetype = archetypes.get(i % archetypes.size());
            context.runAfterDelay(10 + (long) i * step, () -> {
                // o Passo Longo move o jogador: cada rodada recomeça do mesmo lugar
                player.teleportTo(at.x, at.y, at.z);
                player.setAttached(Characters.SHEET,
                        new CharacterSheet("human", clazz.id(), archetype.id(), "village", ""));
                player.setAttached(Progression.PROGRESS, new Progress(points, 0, 5, 0));
                player.setAttached(Progression.VITALS, new Vitals(3000, 500));
                player.setAttached(Progression.COOLDOWNS, Cooldowns.NONE);
                check(context, Progression.stats(player).level() >= Skill.unlockLevel(5), "nível do teste baixo demais");
                Husk husk = context.spawnWithNoFreeWill(EntityTypes.HUSK, 1, 2, 3);
                husk.setPos(player.getX(), player.getY(), player.getZ() + 2);
                husk.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(140);
                husk.setHealth(140);
                player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, husk.getEyePosition());
                for (int slot = 3; slot < 6; slot++) {
                    Skills.use(player, slot);
                    check(context, Progression.cooldowns(player).ready().get(slot) > 0,
                            "não usou: " + Skill.of(player.getAttached(Characters.SHEET), slot));
                    player.setAttached(Progression.VITALS, new Vitals(3000, 500));
                    Skills.finishCast(player);
                }
            });
            context.runAfterDelay(10 + (long) (i + 1) * step - 5, () -> {
                for (var husk : context.getLevel().getEntitiesOfClass(Husk.class,
                        player.getBoundingBox().inflate(40))) {
                    husk.discard();
                }
            });
        }
        context.runAfterDelay(10 + (long) classes.size() * step, () -> {
            player.discard();
            context.succeed();
        });
    }

    private static void check(GameTestHelper context, boolean ok, String message) {
        context.assertTrue(ok, Component.literal(message));
    }
}
