package kmod.com.ucdmrpg.test;

import kmod.com.ucdmrpg.character.Category;
import kmod.com.ucdmrpg.character.CharacterSheet;
import kmod.com.ucdmrpg.combat.Grip;
import kmod.com.ucdmrpg.combat.Move;
import kmod.com.ucdmrpg.skill.Skill;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Armas, golpes e habilidades: cada raça e classe tem a sua, e os tempos fazem sentido. */
public class CombatGameTests {
    @GameTest
    public void combate(GameTestHelper context) {
        check(context, Grip.of(new ItemStack(Items.IRON_SWORD)) == Grip.SWORD, "espada");
        check(context, Grip.of(new ItemStack(Items.IRON_AXE)) == Grip.AXE, "machado");
        check(context, Grip.of(new ItemStack(Items.MACE)) == Grip.BLUNT, "maça");
        check(context, Grip.of(new ItemStack(Items.TRIDENT)) == Grip.POLE, "tridente");
        check(context, Grip.of(ItemStack.EMPTY) == Grip.FIST, "punhos");
        for (Move move : Move.values()) {
            check(context, move.hitTick < move.duration, "acerto depois do fim: " + move);
            check(context, move.hitTick < 0 || move.damage > 0 && move.range > 0, "golpe sem dano: " + move);
        }
        for (Category.Option race : Category.RACE.options()) {
            String variant = race.variants().isEmpty() ? "" : race.variants().getLast().id();
            for (Category.Option clazz : Category.CLASS.options()) {
                CharacterSheet sheet = new CharacterSheet(race.id(), clazz.id(), "hero", "village", variant);
                var all = new java.util.HashSet<Skill>();
                for (int slot = 0; slot < Skill.SLOTS; slot++) {
                    all.add(Skill.of(sheet, slot));
                }
                check(context, all.size() == Skill.SLOTS, "habilidades repetidas: " + race.id());
                check(context, Skill.of(sheet, Skill.BLAST_SLOT) == Skill.KI_BLAST, "sem disparo de energia");
            }
        }
        check(context, Skill.of(new CharacterSheet("beast", "fighter", "hero", "village", "draconic"), 0)
                == Skill.DRAGON_BREATH, "dracônico sem sopro");
        // toda raça tem a sua pose de liberar poder
        for (Category.Option race : Category.RACE.options()) {
            check(context, Move.valueOf("POWER_" + race.id().toUpperCase(java.util.Locale.ROOT)).hitTick < 0,
                    "sem pose de poder: " + race.id());
        }
        context.succeed();
    }

    private static void check(GameTestHelper context, boolean ok, String message) {
        context.assertTrue(ok, Component.literal(message));
    }
}
