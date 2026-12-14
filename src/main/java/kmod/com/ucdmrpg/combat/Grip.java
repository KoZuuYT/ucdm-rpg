package kmod.com.ucdmrpg.combat;

import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** O jeito de lutar que a arma na mão dá. */
public enum Grip {
    FIST(Move.FIST1, Move.FIST2, Move.FIST3, Move.FIST_HEAVY),
    SWORD(Move.SWORD1, Move.SWORD2, Move.SWORD3, Move.SWORD_HEAVY),
    AXE(Move.AXE1, Move.AXE2, Move.AXE3, Move.AXE_HEAVY),
    BLUNT(Move.BLUNT1, Move.BLUNT2, Move.BLUNT3, Move.BLUNT_HEAVY),
    POLE(Move.POLE1, Move.POLE2, Move.POLE3, Move.POLE_HEAVY);

    private final Move[] combo;
    public final Move heavy;

    Grip(Move first, Move second, Move third, Move heavy) {
        this.combo = new Move[]{first, second, third};
        this.heavy = heavy;
    }

    public Move combo(int step) {
        return this.combo[Math.floorMod(step, this.combo.length)];
    }

    public static Grip of(ItemStack stack) {
        if (stack.is(ItemTags.SWORDS)) {
            return SWORD;
        }
        if (stack.is(ItemTags.AXES)) {
            return AXE;
        }
        if (stack.is(Items.MACE)) {
            return BLUNT;
        }
        if (stack.is(ItemTags.SPEARS) || stack.is(Items.TRIDENT)) {
            return POLE;
        }
        return FIST;
    }
}
