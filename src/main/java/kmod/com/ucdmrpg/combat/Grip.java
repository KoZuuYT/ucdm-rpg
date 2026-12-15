package kmod.com.ucdmrpg.combat;

import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** O jeito de lutar que a arma na mão dá. */
public enum Grip {
    FIST(Move.FIST_HEAVY, Move.FIST1, Move.FIST2, Move.FIST1, Move.FIST2, Move.FIST3),
    SWORD(Move.SWORD_HEAVY, Move.SWORD1, Move.SWORD2, Move.SWORD3),
    AXE(Move.AXE_HEAVY, Move.AXE1, Move.AXE2, Move.AXE3),
    BLUNT(Move.BLUNT_HEAVY, Move.BLUNT1, Move.BLUNT2, Move.BLUNT3),
    POLE(Move.POLE_HEAVY, Move.POLE1, Move.POLE2, Move.POLE3),
    /** arco e besta: o clique esquerdo chuta. */
    RANGED(Move.KICK, Move.KICK);

    private final Move[] combo;
    public final Move heavy;

    Grip(Move heavy, Move... combo) {
        this.combo = combo;
        this.heavy = heavy;
    }

    public Move combo(int step) {
        return this.combo[Math.floorMod(step, this.combo.length)];
    }

    /** quantos golpes leves tem a sequência da arma. */
    public int length() {
        return this.combo.length;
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
        if (stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem) {
            return RANGED;
        }
        return FIST;
    }
}
