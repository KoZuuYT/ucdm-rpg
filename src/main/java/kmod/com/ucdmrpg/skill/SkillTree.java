package kmod.com.ucdmrpg.skill;

import kmod.com.ucdmrpg.progress.Progress;
import kmod.com.ucdmrpg.progress.Stats;

/**
 * A árvore de habilidades da raça. Cada uma das três habilidades tem três nós: liberar, força e fluidez. O que o
 * jogador comprou é um número em que cada bit é um nó. Preços em pontos de treino (PROVISÓRIOS).
 */
public final class SkillTree {
    public static final int SKILLS = 3;
    public static final int UNLOCK = 0;
    /** +35% de dano, cura e duração. */
    public static final int POWER = 1;
    /** -25% de recarga e -15% de energia. */
    public static final int SWIFT = 2;
    public static final int NODES = SKILLS * 3;

    public static final float POWER_BONUS = 1.35f;
    public static final float SWIFT_COOLDOWN = 0.75f;
    public static final float SWIFT_COST = 0.85f;

    private static final long[][] COST = {{30, 80, 80}, {150, 200, 200}, {500, 600, 600}};
    private static final int[][] LEVEL = {{1, 3, 3}, {5, 7, 7}, {10, 12, 12}};

    public enum Check {
        OK, OWNED, PARENT, LEVEL, POINTS
    }

    private SkillTree() {
    }

    public static int node(int skill, int kind) {
        return skill * 3 + kind;
    }

    public static boolean has(int tree, int node) {
        return (tree & 1 << node) != 0;
    }

    public static boolean has(int tree, int skill, int kind) {
        return has(tree, node(skill, kind));
    }

    public static long cost(int node) {
        return COST[node / 3][node % 3];
    }

    public static int level(int node) {
        return LEVEL[node / 3][node % 3];
    }

    /** o nó que precisa estar comprado antes, ou -1. */
    public static int parent(int node) {
        int skill = node / 3;
        if (node % 3 != UNLOCK) {
            return node(skill, UNLOCK);
        }
        return skill == 0 ? -1 : node(skill - 1, UNLOCK);
    }

    public static Check check(Progress progress, int node) {
        if (has(progress.tree(), node)) {
            return Check.OWNED;
        }
        if (parent(node) >= 0 && !has(progress.tree(), parent(node))) {
            return Check.PARENT;
        }
        if (new Stats(null, progress).level() < level(node)) {
            return Check.LEVEL;
        }
        return progress.tp() < cost(node) ? Check.POINTS : Check.OK;
    }

    /** quanto já foi gasto na árvore (para devolver ao refazer o personagem). */
    public static long spent(int tree) {
        long total = 0;
        for (int node = 0; node < NODES; node++) {
            if (has(tree, node)) {
                total += cost(node);
            }
        }
        return total;
    }
}
