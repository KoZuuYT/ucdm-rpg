package kmod.com.ucdmrpg.client.anim;

import kmod.com.ucdmrpg.combat.Move;

import java.util.EnumMap;
import java.util.Map;

import static kmod.com.ucdmrpg.client.anim.Anim.Ease.BACK;
import static kmod.com.ucdmrpg.client.anim.Anim.Ease.IN;
import static kmod.com.ucdmrpg.client.anim.Anim.Ease.LINEAR;
import static kmod.com.ucdmrpg.client.anim.Anim.Ease.OUT;
import static kmod.com.ucdmrpg.client.anim.Anim.Ease.SMOOTH;
import static kmod.com.ucdmrpg.client.anim.Anim.Ease.SNAP;

/**
 * Os movimentos de luta. Cada golpe segue: antecipação (recua para o lado contrário), impacto rápido no tick do
 * acerto, sobra do movimento (passa do ponto) e volta suave.
 */
public final class Anims {
    private static final Map<Move, Anim> ALL = new EnumMap<>(Move.class);

    private Anims() {
    }

    public static Anim of(Move move) {
        return ALL.get(move);
    }

    public static void put(Move move, Anim anim) {
        ALL.put(move, anim);
    }

    private static Anim anim(Move move) {
        Anim anim = new Anim(move.duration);
        ALL.put(move, anim);
        return anim;
    }

    /** postura de luta: onde braços e pernas começam e terminam. */
    private static Anim guard(Anim a, float t, Anim.Ease e) {
        return a.rarm(t, e, -55, -12, 8).larm(t, e, -62, 22, -8).body(t, e, 0, 8, 0);
    }

    private static void punch(Move move, int hit, boolean left) {
        float s = left ? -1 : 1;
        int arm = left ? Anim.LEFT_ARM : Anim.RIGHT_ARM;
        int other = left ? Anim.RIGHT_ARM : Anim.LEFT_ARM;
        Anim a = anim(move);
        a.key(arm, 0, LINEAR, -55, -12 * s, 8 * s).key(arm, hit - 2, OUT, -35, 14 * s, 18 * s)
                .key(arm, hit, SNAP, -94, -10 * s, 0).key(arm, hit + 2, BACK, -88, -6 * s, 0)
                .key(arm, move.duration, SMOOTH, -55, -12 * s, 8 * s);
        a.key(other, 0, LINEAR, -62, 20 * s, -8 * s).key(other, hit, OUT, -40, 30 * s, -18 * s)
                .key(other, move.duration, SMOOTH, -62, 20 * s, -8 * s);
        a.body(0, LINEAR, 0, 8 * s, 0).body(hit - 2, OUT, 0, 26 * s, 0).body(hit, SNAP, 0, -30 * s, 0)
                .body(hit + 3, BACK, 0, -24 * s, 0).body(move.duration, SMOOTH, 0, 8 * s, 0);
        a.root(0, LINEAR, 0, 0, 0).root(hit, SNAP, 9, 0, 0).root(move.duration, SMOOTH, 0, 0, 0);
    }

    /** corte na horizontal; {@code side} +1 da direita para a esquerda, -1 de volta. */
    private static void slash(Move move, int hit, float side, float lift) {
        Anim a = anim(move);
        a.rarm(0, LINEAR, -60, 20 * side, 10).rarm(hit - 2, OUT, -92 - lift, 72 * side, 18)
                .rarm(hit, SNAP, -86, -42 * side, 4).rarm(hit + 3, OUT, -68 + lift, -68 * side, 0)
                .rarm(move.duration, SMOOTH, -55, -12, 8);
        a.larm(0, LINEAR, -40, 20, -10).larm(hit - 2, OUT, -60, 40 * side, -20).larm(hit, SNAP, -20, 10, -30)
                .larm(move.duration, SMOOTH, -62, 22, -8);
        a.body(0, LINEAR, 0, 8, 0).body(hit - 2, OUT, 0, 40 * side, 0).body(hit, SNAP, 0, -32 * side, 0)
                .body(hit + 3, OUT, 0, -40 * side, 0).body(move.duration, SMOOTH, 0, 8, 0);
        a.root(0, LINEAR, 0, 0, 0).root(hit, SNAP, 8, -10 * side, 0).root(move.duration, SMOOTH, 0, 0, 0);
    }

    /** descida de cima para baixo com as duas mãos. */
    private static void overhead(Move move, int hit, float depth) {
        Anim a = anim(move);
        a.rarm(0, LINEAR, -60, -10, 8).rarm(hit - 3, OUT, -188, -16, 12).rarm(hit - 1, LINEAR, -196, -16, 12)
                .rarm(hit, SNAP, -52, -18, 0).rarm(hit + 4, BACK, -40, -14, 0)
                .rarm(move.duration, SMOOTH, -55, -12, 8);
        a.larm(0, LINEAR, -62, 22, -8).larm(hit - 3, OUT, -182, 26, -12).larm(hit - 1, LINEAR, -190, 26, -12)
                .larm(hit, SNAP, -56, 30, 0).larm(hit + 4, BACK, -44, 26, 0).larm(move.duration, SMOOTH, -62, 22, -8);
        a.body(0, LINEAR, 0, 0, 0).body(move.duration, SMOOTH, 0, 0, 0);
        a.root(0, LINEAR, 0, 0, 0).root(hit - 3, OUT, -14, 0, 0).root(hit, SNAP, 24 * depth, 0, 0)
                .root(hit + 4, OUT, 26 * depth, 0, 0).root(move.duration, SMOOTH, 0, 0, 0);
        a.move(0, LINEAR, 0, 0, 0).move(hit - 3, OUT, 0, 1.5f, 0).move(hit, SNAP, 0, -2.5f * depth, 2)
                .move(move.duration, SMOOTH, 0, 0, 0);
        a.head(0, LINEAR, 0, 0, 0).head(hit - 3, OUT, -12, 0, 0).head(hit, SNAP, 14, 0, 0)
                .head(move.duration, SMOOTH, 0, 0, 0);
    }

    private static void thrust(Move move, int hit, float height, float reach) {
        Anim a = anim(move);
        a.rarm(0, LINEAR, -60, 10, 8).rarm(hit - 2, OUT, -20 - height, 30, 20).rarm(hit, SNAP, -90 - height, -4, 0)
                .rarm(hit + 3, BACK, -86 - height, -2, 0).rarm(move.duration, SMOOTH, -55, -12, 8);
        a.larm(0, LINEAR, -70, 40, -10).larm(hit - 2, OUT, -40 - height, 45, -10)
                .larm(hit, SNAP, -84 - height, 30, 0).larm(move.duration, SMOOTH, -62, 22, -8);
        a.body(0, LINEAR, 0, 10, 0).body(hit - 2, OUT, 0, 40, 0).body(hit, SNAP, 0, -22, 0)
                .body(move.duration, SMOOTH, 0, 10, 0);
        a.root(0, LINEAR, 0, 0, 0).root(hit - 2, OUT, -6, 0, 0).root(hit, SNAP, 16 * reach, 0, 0)
                .root(move.duration, SMOOTH, 0, 0, 0);
        a.move(0, LINEAR, 0, 0, 0).move(hit - 2, OUT, 0, 0, -1).move(hit, SNAP, 0, -1, 4 * reach)
                .move(move.duration, SMOOTH, 0, 0, 0);
        a.rleg(0, LINEAR, 0, 0, 0).rleg(hit, SNAP, 28 * reach, 0, 2).rleg(move.duration, SMOOTH, 0, 0, 0);
        a.lleg(0, LINEAR, 0, 0, 0).lleg(hit, SNAP, -30 * reach, 0, -2).lleg(move.duration, SMOOTH, 0, 0, 0);
    }

    /** giro completo com os braços abertos. */
    private static void spin(Move move, int hit) {
        Anim a = anim(move);
        a.rarm(0, LINEAR, -60, 0, 8).rarm(hit - 4, OUT, -80, 60, 40).rarm(hit - 1, SNAP, -88, 0, 92)
                .rarm(hit + 5, LINEAR, -88, -10, 80).rarm(move.duration, SMOOTH, -55, -12, 8);
        a.larm(0, LINEAR, -62, 22, -8).larm(hit - 4, OUT, -70, 40, -20).larm(hit - 1, SNAP, -80, 0, -92)
                .larm(move.duration, SMOOTH, -62, 22, -8);
        a.body(0, LINEAR, 0, 0, 0).body(hit - 4, OUT, 0, 30, 0).body(hit, SNAP, 0, -10, 0)
                .body(move.duration, SMOOTH, 0, 0, 0);
        a.root(0, LINEAR, 0, 0, 0).root(hit - 4, OUT, 4, 45, 0).root(hit, IN, 10, -150, 0)
                .root(hit + 6, OUT, 4, -360, 0).root(move.duration, LINEAR, 0, -360, 0);
        a.move(0, LINEAR, 0, 0, 0).move(hit - 4, OUT, 0, -2, 0).move(hit, SNAP, 0, 0.5f, 0)
                .move(move.duration, SMOOTH, 0, 0, 0);
    }

    /**
     * Esquiva no jeito do Minecraft: nada de cambalhota, um salto curto e duro, inclinando o corpo todo para o lado
     * do movimento, com braços e pernas retos.
     */
    private static void lunge(Move move, float pitch, float tilt, float hop, float arms, float legs) {
        Anim a = anim(move);
        float d = move.duration;
        a.root(0, LINEAR, 0, 0, 0).root(2, SNAP, pitch, 0, tilt).root(d - 4, LINEAR, pitch, 0, tilt)
                .root(d - 1, BACK, -pitch * 0.15f, 0, -tilt * 0.15f).root(d, SMOOTH, 0, 0, 0);
        a.move(0, LINEAR, 0, -2, 0).move(3, SNAP, 0, hop, 0).move(d - 4, IN, 0, hop * 0.3f, 0)
                .move(d - 2, OUT, 0, -2.5f, 0).move(d, SMOOTH, 0, 0, 0);
        a.rarm(0, LINEAR, -20, 0, 8).rarm(2, SNAP, arms, 0, 6 + Math.abs(tilt)).rarm(d - 3, LINEAR, arms, 0, 6
                + Math.abs(tilt)).rarm(d, SMOOTH, -20, 0, 8);
        a.larm(0, LINEAR, -20, 0, -8).larm(2, SNAP, arms, 0, -6 - Math.abs(tilt)).larm(d - 3, LINEAR, arms, 0, -6
                - Math.abs(tilt)).larm(d, SMOOTH, -20, 0, -8);
        a.rleg(0, LINEAR, 0, 0, 0).rleg(2, SNAP, legs, 0, 3).rleg(d - 3, LINEAR, legs, 0, 3).rleg(d, SMOOTH, 0, 0, 0);
        a.lleg(0, LINEAR, 0, 0, 0).lleg(2, SNAP, -legs, 0, -3).lleg(d - 3, LINEAR, -legs, 0, -3)
                .lleg(d, SMOOTH, 0, 0, 0);
        a.head(0, LINEAR, 0, 0, 0).head(2, SNAP, -pitch * 0.6f, 0, -tilt * 0.6f).head(d - 2, SMOOTH, 0, 0, 0);
    }

    /** pose parada de quem libera poder: entra em 8 ticks e fica "respirando". */
    private static Anim stance(Move move) {
        return anim(move).loop();
    }

    /** um canal que vai até a pose e depois oscila entre ela e {@code pose + swing}. */
    private static void hold(Anim a, int channel, float x, float y, float z, float swing) {
        a.key(channel, 0, LINEAR, 0, 0, 0).key(channel, 7, BACK, x, y, z);
        for (int t = 17, i = 0; t <= 200; t += 10, i++) {
            float s = i % 2 == 0 ? swing : 0;
            a.key(channel, t, SMOOTH, x + s, y, z + s * Math.signum(z) * 0.5f);
        }
    }

    /**
     * Passo lateral ({@code side} +1 para a esquerda, -1 para a direita): agacha no sentido contrário, estica a perna
     * da frente para o lado do movimento inclinando o corpo junto, e pousa com as pernas abertas. z positivo inclina
     * o corpo para a esquerda e abre um membro direito para fora.
     */
    private static void sidestep(Move move, float side) {
        boolean left = side > 0;
        int leadLeg = left ? Anim.LEFT_LEG : Anim.RIGHT_LEG;
        int backLeg = left ? Anim.RIGHT_LEG : Anim.LEFT_LEG;
        int leadArm = left ? Anim.LEFT_ARM : Anim.RIGHT_ARM;
        int backArm = left ? Anim.RIGHT_ARM : Anim.LEFT_ARM;
        // para fora: membro esquerdo é z negativo, direito é z positivo
        float out = left ? -1 : 1;
        Anim a = anim(move);
        a.root(0, LINEAR, 0, 0, 0).root(1, OUT, 8, 0, -6 * side).root(3, SNAP, 6, 0, 22 * side)
                .root(7, LINEAR, 5, 0, 17 * side).root(9, BACK, 10, 0, -5 * side).root(11, SMOOTH, 0, 0, 0);
        a.move(0, LINEAR, 0, 0, 0).move(1, OUT, 0, -2.5f, 0).move(4, SNAP, 0, 2.5f, 0).move(7, IN, 0, 0.5f, 0)
                .move(9, OUT, 0, -3, 0).move(11, SMOOTH, 0, 0, 0);
        a.key(leadLeg, 0, LINEAR, 0, 0, 0).key(leadLeg, 3, SNAP, -12, 0, 38 * out)
                .key(leadLeg, 7, LINEAR, -8, 0, 30 * out).key(leadLeg, 9, OUT, -22, 0, 12 * out)
                .key(leadLeg, 11, SMOOTH, 0, 0, 0);
        a.key(backLeg, 0, LINEAR, 0, 0, 0).key(backLeg, 1, OUT, -18, 0, 6 * -out)
                .key(backLeg, 3, SNAP, 16, 0, 20 * -out).key(backLeg, 7, LINEAR, 10, 0, 10 * -out)
                .key(backLeg, 9, OUT, 24, 0, 12 * -out).key(backLeg, 11, SMOOTH, 0, 0, 0);
        a.key(leadArm, 0, LINEAR, -20, 0, 8 * out).key(leadArm, 3, SNAP, -16, 0, 78 * out)
                .key(leadArm, 7, LINEAR, -14, 0, 62 * out).key(leadArm, 11, SMOOTH, -20, 0, 8 * out);
        a.key(backArm, 0, LINEAR, -20, 0, 8 * -out).key(backArm, 3, SNAP, -68, -34 * -out, -14 * -out)
                .key(backArm, 7, LINEAR, -56, -26 * -out, -8 * -out).key(backArm, 11, SMOOTH, -20, 0, 8 * -out);
        a.body(0, LINEAR, 0, 0, 0).body(3, SNAP, 0, -16 * side, 0).body(7, LINEAR, 0, -12 * side, 0)
                .body(11, SMOOTH, 0, 0, 0);
        a.head(0, LINEAR, 0, 0, 0).head(3, SNAP, -4, 14 * side, -12 * side).head(7, LINEAR, -4, 10 * side, -9 * side)
                .head(11, SMOOTH, 0, 0, 0);
    }

    private static void stances() {
        // humano: a clássica, punhos ao lado do corpo e pernas afastadas
        Anim a = stance(Move.POWER_HUMAN);
        hold(a, Anim.RIGHT_ARM, -30, -10, 34, 5);
        hold(a, Anim.LEFT_ARM, -30, 10, -34, 5);
        hold(a, Anim.RIGHT_LEG, 0, 0, 13, 0);
        hold(a, Anim.LEFT_LEG, 0, 0, -13, 0);
        hold(a, Anim.HEAD, -12, 0, 0, -5);
        a.move(0, LINEAR, 0, 0, 0).move(7, OUT, 0, -1.5f, 0);
        // cyberhuman: antebraço à frente conferindo o sistema, o outro braço travado
        a = stance(Move.POWER_CYBERHUMAN);
        hold(a, Anim.RIGHT_ARM, -86, -48, 0, 0);
        hold(a, Anim.LEFT_ARM, -8, 0, -18, 2);
        hold(a, Anim.HEAD, 14, -8, 0, 0);
        hold(a, Anim.RIGHT_LEG, 0, 0, 6, 0);
        hold(a, Anim.LEFT_LEG, 0, 0, -6, 0);
        // demi-human: agachado, garras à frente, pronto para o bote
        a = stance(Move.POWER_DEMIHUMAN);
        hold(a, Anim.RIGHT_ARM, -66, -18, 22, 7);
        hold(a, Anim.LEFT_ARM, -66, 18, -22, 7);
        hold(a, Anim.HEAD, -24, 0, 0, -4);
        hold(a, Anim.RIGHT_LEG, -26, 8, 10, 0);
        hold(a, Anim.LEFT_LEG, 30, -8, -10, 0);
        a.root(0, LINEAR, 0, 0, 0).root(7, BACK, 20, 0, 0);
        a.move(0, LINEAR, 0, 0, 0).move(7, OUT, 0, -3, 0);
        // beast: braços escancarados e cabeça para trás, rugindo
        a = stance(Move.POWER_BEAST);
        hold(a, Anim.RIGHT_ARM, -24, 0, 84, 10);
        hold(a, Anim.LEFT_ARM, -24, 0, -84, 10);
        hold(a, Anim.HEAD, -36, 0, 0, -8);
        hold(a, Anim.RIGHT_LEG, -10, 0, 16, 0);
        hold(a, Anim.LEFT_LEG, 10, 0, -16, 0);
        a.root(0, LINEAR, 0, 0, 0).root(7, BACK, -13, 0, 0);
        // ondina: flutua, braços abertos como quem nada parado
        a = stance(Move.POWER_ONDINA);
        hold(a, Anim.RIGHT_ARM, -14, 0, 62, 24);
        hold(a, Anim.LEFT_ARM, -14, 0, -62, 24);
        hold(a, Anim.HEAD, -16, 0, 0, 0);
        hold(a, Anim.RIGHT_LEG, 8, 0, 3, 8);
        hold(a, Anim.LEFT_LEG, 16, 0, -3, -8);
        a.move(0, LINEAR, 0, 0, 0).move(7, OUT, 0, 3, 0);
        for (int t = 27, i = 0; t <= 200; t += 20, i++) {
            a.move(t, SMOOTH, 0, i % 2 == 0 ? 5 : 3, 0);
        }
        // revenant: curvado, braços mortos pendurados, cabeça torta
        a = stance(Move.POWER_REVENANT);
        hold(a, Anim.RIGHT_ARM, -34, 4, 10, -9);
        hold(a, Anim.LEFT_ARM, -18, -4, -6, 9);
        hold(a, Anim.HEAD, 22, 10, 18, 5);
        hold(a, Anim.RIGHT_LEG, -6, 0, 5, 0);
        hold(a, Anim.LEFT_LEG, 8, 0, -5, 0);
        a.root(0, LINEAR, 0, 0, 0).root(7, OUT, 17, 0, 6);
        // wardenborn: braços cruzados sobre o peito, cabeça baixa, pulsando
        a = stance(Move.POWER_WARDENBORN);
        hold(a, Anim.RIGHT_ARM, -74, -52, 10, 8);
        hold(a, Anim.LEFT_ARM, -74, 52, -10, 8);
        hold(a, Anim.HEAD, 24, 0, 0, -6);
        hold(a, Anim.RIGHT_LEG, 0, 0, 8, 0);
        hold(a, Anim.LEFT_LEG, 0, 0, -8, 0);
        a.root(0, LINEAR, 0, 0, 0).root(7, OUT, 8, 0, 0);
    }

    private static void sequences() {
        // lançador: agacha e sobe o braço de baixo até o céu
        anim(Move.LAUNCHER).rarm(0, LINEAR, -50, -10, 8).rarm(5, OUT, 34, -8, 22).rarm(7, SNAP, -176, -6, 6)
                .rarm(11, BACK, -164, -6, 6).rarm(16, SMOOTH, -55, -12, 8)
                .larm(0, LINEAR, -62, 22, -8).larm(5, OUT, -78, 34, -10).larm(7, SNAP, 24, 0, -30)
                .larm(16, SMOOTH, -62, 22, -8)
                .body(0, LINEAR, 0, 8, 0).body(5, OUT, 0, 34, 0).body(7, SNAP, 0, -26, 0).body(16, SMOOTH, 0, 8, 0)
                .root(0, LINEAR, 0, 0, 0).root(5, OUT, 20, 0, 0).root(7, SNAP, -16, 0, 0).root(16, SMOOTH, 0, 0, 0)
                .move(0, LINEAR, 0, 0, 0).move(5, OUT, 0, -3.5f, 0).move(8, SNAP, 0, 4, 1).move(16, SMOOTH, 0, 0, 0)
                .head(0, LINEAR, 0, 0, 0).head(8, SNAP, -26, 0, 0).head(16, SMOOTH, 0, 0, 0);
        thrust(Move.LUNGE, 7, 0, 1.35f);
        slash(Move.COUNTER, 4, -1, 14);
        overhead(Move.PLUNGE, 8, 1.4f);
        spin(Move.SWEEP, 8);
        // chute frontal: recolhe o joelho, estica e volta, com o tronco para trás
        anim(Move.KICK).rleg(0, LINEAR, 0, 0, 0).rleg(2, OUT, 30, 0, 4).rleg(4, SNAP, -92, 0, 2)
                .rleg(7, BACK, -84, 0, 2).rleg(11, SMOOTH, 0, 0, 0)
                .lleg(0, LINEAR, 0, 0, 0).lleg(4, SNAP, 8, 0, -4).lleg(11, SMOOTH, 0, 0, 0)
                .rarm(0, LINEAR, -30, 0, 8).rarm(4, SNAP, 18, 0, 26).rarm(11, SMOOTH, -30, 0, 8)
                .larm(0, LINEAR, -40, 0, -8).larm(4, SNAP, -60, 20, -24).larm(11, SMOOTH, -40, 0, -8)
                .root(0, LINEAR, 0, 0, 0).root(2, OUT, 8, 0, 0).root(4, SNAP, -18, 0, 0).root(11, SMOOTH, 0, 0, 0)
                .move(0, LINEAR, 0, 0, 0).move(4, SNAP, 0, 0.5f, 2.5f).move(11, SMOOTH, 0, 0, 0);
    }

    private static void reactions() {
        // levou um golpe: tranco para trás e volta
        anim(Move.FLINCH).head(0, LINEAR, 0, 0, 0).head(2, SNAP, -24, 8, 0).head(10, SMOOTH, 0, 0, 0)
                .body(0, LINEAR, 0, 0, 0).body(2, SNAP, -12, -14, 0).body(10, SMOOTH, 0, 0, 0)
                .rarm(0, LINEAR, -20, 0, 8).rarm(2, SNAP, 34, 0, 38).rarm(10, SMOOTH, -20, 0, 8)
                .larm(0, LINEAR, -20, 0, -8).larm(3, SNAP, 24, 0, -34).larm(10, SMOOTH, -20, 0, -8)
                .root(0, LINEAR, 0, 0, 0).root(2, SNAP, -11, 0, 0).root(10, SMOOTH, 0, 0, 0);
        // guarda quebrada ou parry: cambaleia, braços caídos, cabeça rodando
        anim(Move.STUNNED).head(0, LINEAR, 0, 0, 0).head(4, SNAP, -28, 0, 14).head(12, SMOOTH, 14, 16, -12)
                .head(21, SMOOTH, 6, -16, 12).head(30, SMOOTH, 0, 0, 0)
                .rarm(0, LINEAR, -20, 0, 8).rarm(4, SNAP, 40, 0, 46).rarm(14, SMOOTH, 8, 0, 14)
                .rarm(30, SMOOTH, -10, 0, 8)
                .larm(0, LINEAR, -20, 0, -8).larm(5, SNAP, 30, 0, -50).larm(16, SMOOTH, 6, 0, -12)
                .larm(30, SMOOTH, -10, 0, -8)
                .root(0, LINEAR, 0, 0, 0).root(4, SNAP, -16, 0, 6).root(13, SMOOTH, 8, 0, -8)
                .root(22, SMOOTH, 4, 0, 6).root(30, SMOOTH, 0, 0, 0);
    }

    static {
        reactions();
        sequences();
        punch(Move.FIST1, 4, false);
        punch(Move.FIST2, 4, true);
        // gancho de baixo para cima
        anim(Move.FIST3).rarm(0, LINEAR, -55, -12, 8).rarm(4, OUT, 24, 10, 26).rarm(6, SNAP, -168, -14, 6)
                .rarm(9, BACK, -176, -14, 6).rarm(13, SMOOTH, -55, -12, 8)
                .larm(0, LINEAR, -62, 22, -8).larm(4, OUT, -80, 30, -10).larm(6, SNAP, -10, 20, -36)
                .larm(13, SMOOTH, -62, 22, -8)
                .body(0, LINEAR, 0, 8, 0).body(4, OUT, 0, 34, 0).body(6, SNAP, 0, -28, 0).body(13, SMOOTH, 0, 8, 0)
                .root(0, LINEAR, 0, 0, 0).root(4, OUT, 16, 8, 0).root(6, SNAP, -12, -8, 0).root(13, SMOOTH, 0, 0, 0)
                .move(0, LINEAR, 0, 0, 0).move(4, OUT, 0, -3, 0).move(6, SNAP, 0, 3, 1).move(13, SMOOTH, 0, 0, 0)
                .head(0, LINEAR, 0, 0, 0).head(6, SNAP, -18, 0, 0).head(13, SMOOTH, 0, 0, 0);
        // direto carregado
        anim(Move.FIST_HEAVY).rarm(0, LINEAR, 34, 34, 34).rarm(5, OUT, 52, 44, 40).rarm(7, SNAP, -96, -18, 0)
                .rarm(11, BACK, -92, -22, 0).rarm(17, SMOOTH, -55, -12, 8)
                .larm(0, LINEAR, -70, 20, -8).larm(5, OUT, -92, 10, -6).larm(7, SNAP, 20, 10, -40)
                .larm(17, SMOOTH, -62, 22, -8)
                .body(0, LINEAR, 0, 36, 0).body(5, OUT, 0, 56, 0).body(7, SNAP, 0, -46, 0).body(11, OUT, 0, -50, 0)
                .body(17, SMOOTH, 0, 8, 0)
                .root(0, LINEAR, 4, 10, 0).root(5, OUT, -10, 20, 0).root(7, SNAP, 22, -14, 0)
                .root(17, SMOOTH, 0, 0, 0)
                .move(0, LINEAR, 0, -1, 0).move(5, OUT, 0, -2, -2).move(7, SNAP, 0, -1, 5).move(17, SMOOTH, 0, 0, 0)
                .rleg(0, LINEAR, 18, 0, 3).rleg(7, SNAP, 36, 0, 3).rleg(17, SMOOTH, 0, 0, 0)
                .lleg(0, LINEAR, -14, 0, -3).lleg(7, SNAP, -38, 0, -3).lleg(17, SMOOTH, 0, 0, 0);

        slash(Move.SWORD1, 4, 1, 0);
        slash(Move.SWORD2, 4, -1, 14);
        overhead(Move.SWORD3, 7, 1);
        thrust(Move.SWORD_HEAVY, 8, 0, 1.2f);

        slash(Move.AXE1, 7, 1, 45);
        slash(Move.AXE2, 7, -1, 36);
        overhead(Move.AXE3, 9, 1.25f);
        spin(Move.AXE_HEAVY, 11);

        slash(Move.BLUNT1, 7, 1, 10);
        slash(Move.BLUNT2, 7, -1, 24);
        overhead(Move.BLUNT3, 10, 1.2f);
        // pulo e marretada no chão
        overhead(Move.BLUNT_HEAVY, 12, 1.6f);
        of(Move.BLUNT_HEAVY).rleg(0, LINEAR, 0, 0, 0).rleg(8, OUT, -55, 0, 6).rleg(12, SNAP, 20, 0, 8)
                .rleg(24, SMOOTH, 0, 0, 0).lleg(0, LINEAR, 0, 0, 0).lleg(8, OUT, -30, 0, -6).lleg(12, SNAP, -35, 0, -8)
                .lleg(24, SMOOTH, 0, 0, 0);

        thrust(Move.POLE1, 5, 0, 0.8f);
        thrust(Move.POLE2, 5, -26, 0.8f);
        spin(Move.POLE3, 7);
        thrust(Move.POLE_HEAVY, 9, 4, 1.5f);

        anim(Move.CHARGE).loop().rarm(0, LINEAR, -40, 10, 10).rarm(6, OUT, 38, 34, 26).rarm(200, LINEAR, 46, 38, 30)
                .larm(0, LINEAR, -62, 22, -8).larm(6, OUT, -78, 26, -10)
                .body(0, LINEAR, 0, 8, 0).body(6, OUT, 0, 38, 0)
                .root(0, LINEAR, 0, 0, 0).root(6, OUT, 8, 14, 0)
                .move(0, LINEAR, 0, 0, 0).move(8, OUT, 0, -2.2f, -1)
                .rleg(0, LINEAR, 0, 0, 0).rleg(6, OUT, 20, 0, 8).lleg(0, LINEAR, 0, 0, 0).lleg(6, OUT, -20, 0, -8);
        anim(Move.BLOCK).loop().rarm(0, LINEAR, -55, -12, 8).rarm(3, BACK, -108, -38, 0)
                .larm(0, LINEAR, -62, 22, -8).larm(3, BACK, -102, 40, 0)
                .root(0, LINEAR, 0, 0, 0).root(3, OUT, 8, 0, 0).move(0, LINEAR, 0, 0, 0).move(3, OUT, 0, -1.2f, 0)
                .head(0, LINEAR, 0, 0, 0).head(3, OUT, 10, 0, 0);
        anim(Move.PARRY).rarm(0, LINEAR, -108, -38, 0).rarm(2, SNAP, -150, 24, 44).rarm(10, SMOOTH, -55, -12, 8)
                .larm(0, LINEAR, -102, 40, 0).larm(2, SNAP, -70, 10, -48).larm(10, SMOOTH, -62, 22, -8)
                .root(0, LINEAR, 8, 0, 0).root(2, SNAP, -12, 0, 0).root(10, SMOOTH, 0, 0, 0);

        lunge(Move.DODGE_FORWARD, 34, 0, 1.5f, 58, 34);
        lunge(Move.DODGE_BACK, -22, 0, 4, -72, -26);
        sidestep(Move.DODGE_LEFT, 1);
        sidestep(Move.DODGE_RIGHT, -1);
        stances();

        anim(Move.CAST).rarm(0, LINEAR, -20, 0, 8).rarm(4, OUT, 10, 0, 60).rarm(7, SNAP, -112, -18, 0)
                .rarm(14, SMOOTH, -20, 0, 8).larm(0, LINEAR, -20, 0, -8).larm(4, OUT, 10, 0, -60)
                .larm(7, SNAP, -112, 18, 0).larm(14, SMOOTH, -20, 0, -8)
                .root(0, LINEAR, 0, 0, 0).root(4, OUT, -10, 0, 0).root(7, SNAP, 14, 0, 0).root(14, SMOOTH, 0, 0, 0);
        anim(Move.SLAM).rarm(0, LINEAR, -20, 0, 8).rarm(5, OUT, -190, 0, 26).rarm(8, SNAP, -30, -20, 34)
                .rarm(12, BACK, -24, -20, 40).rarm(18, SMOOTH, -20, 0, 8)
                .larm(0, LINEAR, -20, 0, -8).larm(5, OUT, -190, 0, -26).larm(8, SNAP, -30, 20, -34)
                .larm(12, BACK, -24, 20, -40).larm(18, SMOOTH, -20, 0, -8)
                .root(0, LINEAR, 0, 0, 0).root(5, OUT, -16, 0, 0).root(8, SNAP, 30, 0, 0).root(18, SMOOTH, 0, 0, 0)
                .move(0, LINEAR, 0, 0, 0).move(5, OUT, 0, 3, 0).move(8, SNAP, 0, -5, 0).move(18, SMOOTH, 0, 0, 0)
                .rleg(0, LINEAR, 0, 0, 0).rleg(8, SNAP, -50, 0, 14).rleg(18, SMOOTH, 0, 0, 0)
                .lleg(0, LINEAR, 0, 0, 0).lleg(8, SNAP, 30, 0, -14).lleg(18, SMOOTH, 0, 0, 0);
        Anim dash = anim(Move.DASH).rarm(0, LINEAR, -20, 0, 8).rarm(2, SNAP, 76, 0, 8).rarm(9, LINEAR, 76, 0, 8)
                .rarm(12, SMOOTH, -20, 0, 8).larm(0, LINEAR, -20, 0, -8).larm(2, SNAP, 76, 0, -8)
                .larm(9, LINEAR, 76, 0, -8).larm(12, SMOOTH, -20, 0, -8)
                .root(0, LINEAR, 0, 0, 0).root(2, SNAP, 38, 0, 0).root(9, LINEAR, 38, 0, 0)
                .root(11, BACK, -7, 0, 0).root(12, SMOOTH, 0, 0, 0)
                .head(0, LINEAR, 0, 0, 0).head(2, SNAP, -32, 0, 0).head(12, SMOOTH, 0, 0, 0)
                .rleg(0, LINEAR, 0, 0, 0).lleg(0, LINEAR, 0, 0, 0);
        for (int t = 2, i = 0; t <= 8; t += 3, i++) {
            float swing = i % 2 == 0 ? 52 : -52;
            dash.rleg(t, SNAP, swing, 0, 0).lleg(t, SNAP, -swing, 0, 0);
        }
        dash.rleg(12, SMOOTH, 0, 0, 0).lleg(12, SMOOTH, 0, 0, 0);
        anim(Move.BREATH).rarm(0, LINEAR, -20, 0, 8).rarm(5, OUT, 30, 20, 46).rarm(26, LINEAR, 36, 20, 52)
                .rarm(30, SMOOTH, -20, 0, 8).larm(0, LINEAR, -20, 0, -8).larm(5, OUT, 30, -20, -46)
                .larm(26, LINEAR, 36, -20, -52).larm(30, SMOOTH, -20, 0, -8)
                .root(0, LINEAR, 0, 0, 0).root(3, OUT, -14, 0, 0).root(6, SNAP, 20, 0, 0).root(26, LINEAR, 22, 0, 0)
                .root(30, SMOOTH, 0, 0, 0)
                .head(0, LINEAR, 0, 0, 0).head(3, OUT, -30, 0, 0).head(6, SNAP, -8, 0, 0).head(30, SMOOTH, 0, 0, 0);
        anim(Move.LEAP).rarm(0, LINEAR, -20, 0, 8).rarm(2, OUT, 50, 0, 30).rarm(6, SNAP, -160, 0, 34)
                .rarm(16, SMOOTH, -40, 0, 20).larm(0, LINEAR, -20, 0, -8).larm(2, OUT, 50, 0, -30)
                .larm(6, SNAP, -160, 0, -34).larm(16, SMOOTH, -40, 0, -20)
                .root(0, LINEAR, 0, 0, 0).root(2, OUT, 18, 0, 0).root(6, SNAP, 24, 0, 0).root(16, SMOOTH, 0, 0, 0)
                .move(0, LINEAR, 0, 0, 0).move(2, OUT, 0, -3, 0).move(6, SNAP, 0, 0, 0)
                .rleg(0, LINEAR, 0, 0, 0).rleg(2, OUT, -40, 0, 0).rleg(6, SNAP, 34, 0, 0).rleg(16, SMOOTH, 0, 0, 0)
                .lleg(0, LINEAR, 0, 0, 0).lleg(2, OUT, -40, 0, 0).lleg(6, SNAP, -40, 0, 0).lleg(16, SMOOTH, 0, 0, 0);
        // rajada: socos alternados muito rápidos
        Anim flurry = anim(Move.FLURRY).rarm(0, LINEAR, -55, -12, 8).larm(0, LINEAR, -62, 22, -8)
                .body(0, LINEAR, 0, 8, 0).root(0, LINEAR, 0, 0, 0).root(3, OUT, 16, 0, 0).root(27, LINEAR, 16, 0, 0)
                .root(30, SMOOTH, 0, 0, 0);
        for (int t = 2, i = 0; t <= 26; t += 3, i++) {
            boolean right = i % 2 == 0;
            flurry.rarm(t, SNAP, right ? -96 : -40, right ? -14 : 18, right ? 0 : 20)
                    .larm(t, SNAP, right ? -40 : -96, right ? -18 : 14, right ? -20 : 0)
                    .body(t, SNAP, 0, right ? -26 : 26, 0);
        }
        flurry.rarm(30, SMOOTH, -55, -12, 8).larm(30, SMOOTH, -62, 22, -8).body(30, SMOOTH, 0, 8, 0);
        anim(Move.BLAST).rarm(0, LINEAR, -40, 0, 8).rarm(2, OUT, 16, 30, 30).rarm(4, SNAP, -92, -6, 0)
                .rarm(7, BACK, -104, -4, 0).rarm(12, SMOOTH, -40, 0, 8)
                .larm(0, LINEAR, -40, 0, -8).larm(4, SNAP, -70, 36, 0).larm(12, SMOOTH, -40, 0, -8)
                .body(0, LINEAR, 0, 0, 0).body(2, OUT, 0, 30, 0).body(4, SNAP, 0, -22, 0).body(12, SMOOTH, 0, 0, 0)
                .root(0, LINEAR, 0, 0, 0).root(4, SNAP, 8, 0, 0).root(7, OUT, -6, 0, 0).root(12, SMOOTH, 0, 0, 0);
        // concentrar: braços flexionados dos lados, corpo tremendo de energia
        anim(Move.FOCUS).rarm(0, LINEAR, -20, 0, 8).rarm(6, BACK, -36, -24, 46).rarm(20, LINEAR, -40, -24, 50)
                .rarm(24, SMOOTH, -20, 0, 8).larm(0, LINEAR, -20, 0, -8).larm(6, BACK, -36, 24, -46)
                .larm(20, LINEAR, -40, 24, -50).larm(24, SMOOTH, -20, 0, -8)
                .root(0, LINEAR, 0, 0, 0).root(6, OUT, -8, 0, 0).root(24, SMOOTH, 0, 0, 0)
                .head(0, LINEAR, 0, 0, 0).head(6, OUT, -20, 0, 0).head(24, SMOOTH, 0, 0, 0)
                .rleg(0, LINEAR, 0, 0, 0).rleg(6, OUT, 0, 0, 12).rleg(24, SMOOTH, 0, 0, 0)
                .lleg(0, LINEAR, 0, 0, 0).lleg(6, OUT, 0, 0, -12).lleg(24, SMOOTH, 0, 0, 0)
                .move(0, LINEAR, 0, 0, 0).move(6, OUT, 0, -1.5f, 0).move(24, SMOOTH, 0, 0, 0);
        // rugido: enche o peito e joga o tronco para a frente com os braços abertos
        anim(Move.ROAR).rarm(0, LINEAR, -20, 0, 8).rarm(6, OUT, 26, 0, 40).rarm(9, SNAP, 34, 0, 78)
                .rarm(18, LINEAR, 30, 0, 72).rarm(22, SMOOTH, -20, 0, 8)
                .larm(0, LINEAR, -20, 0, -8).larm(6, OUT, 26, 0, -40).larm(9, SNAP, 34, 0, -78)
                .larm(18, LINEAR, 30, 0, -72).larm(22, SMOOTH, -20, 0, -8)
                .root(0, LINEAR, 0, 0, 0).root(6, OUT, -16, 0, 0).root(9, SNAP, 20, 0, 0).root(18, LINEAR, 16, 0, 0)
                .root(22, SMOOTH, 0, 0, 0)
                .head(0, LINEAR, 0, 0, 0).head(6, OUT, 20, 0, 0).head(9, SNAP, -34, 0, 0).head(18, LINEAR, -28, 0, 0)
                .head(22, SMOOTH, 0, 0, 0);
        // garras: os dois braços abrem e cruzam na frente
        anim(Move.CLAW).rarm(0, LINEAR, -40, 0, 8).rarm(3, OUT, -130, 20, 50).rarm(6, SNAP, -40, -44, -22)
                .rarm(14, SMOOTH, -20, 0, 8)
                .larm(0, LINEAR, -40, 0, -8).larm(3, OUT, -130, -20, -50).larm(6, SNAP, -40, 44, 22)
                .larm(14, SMOOTH, -20, 0, -8)
                .root(0, LINEAR, 0, 0, 0).root(3, OUT, -10, 0, 0).root(6, SNAP, 26, 0, 0).root(14, SMOOTH, 0, 0, 0)
                .rleg(0, LINEAR, 0, 0, 0).rleg(6, SNAP, -34, 0, 6).rleg(14, SMOOTH, 0, 0, 0)
                .lleg(0, LINEAR, 0, 0, 0).lleg(6, SNAP, 26, 0, -6).lleg(14, SMOOTH, 0, 0, 0);
        // mira: braço direito esticado, o esquerdo segura; coice no fim
        anim(Move.AIM).rarm(0, LINEAR, -20, 0, 8).rarm(4, BACK, -90, -8, 0).rarm(10, LINEAR, -92, -8, 0)
                .rarm(12, SNAP, -126, -4, 0).rarm(20, SMOOTH, -20, 0, 8)
                .larm(0, LINEAR, -20, 0, -8).larm(4, BACK, -80, 44, 0).larm(10, LINEAR, -82, 44, 0)
                .larm(12, SNAP, -104, 38, 0).larm(20, SMOOTH, -20, 0, -8)
                .body(0, LINEAR, 0, 0, 0).body(4, OUT, 0, -14, 0).body(12, SNAP, 0, 8, 0).body(20, SMOOTH, 0, 0, 0)
                .root(0, LINEAR, 0, 0, 0).root(10, OUT, 6, 0, 0).root(12, SNAP, -12, 0, 0).root(20, SMOOTH, 0, 0, 0)
                .rleg(0, LINEAR, 0, 0, 0).rleg(4, OUT, -18, 0, 6).rleg(20, SMOOTH, 0, 0, 0)
                .lleg(0, LINEAR, 0, 0, 0).lleg(4, OUT, 18, 0, -6).lleg(20, SMOOTH, 0, 0, 0);
        // braço ao céu
        anim(Move.RAISE).rarm(0, LINEAR, -20, 0, 8).rarm(4, OUT, 24, 0, 24).rarm(9, BACK, -176, 0, 12)
                .rarm(21, LINEAR, -180, 0, 12).rarm(26, SMOOTH, -20, 0, 8)
                .larm(0, LINEAR, -20, 0, -8).larm(9, BACK, 10, 0, -38).larm(21, LINEAR, 14, 0, -40)
                .larm(26, SMOOTH, -20, 0, -8)
                .root(0, LINEAR, 0, 0, 0).root(4, OUT, 10, 0, 0).root(9, SNAP, -10, 0, 0).root(26, SMOOTH, 0, 0, 0)
                .head(0, LINEAR, 0, 0, 0).head(9, OUT, -30, 0, 0).head(26, SMOOTH, 0, 0, 0)
                .move(0, LINEAR, 0, 0, 0).move(4, OUT, 0, -2, 0).move(9, SNAP, 0, 1.5f, 0).move(26, SMOOTH, 0, 0, 0);
        // agarrar: mão no chão e depois puxa para cima
        anim(Move.GRIP).rarm(0, LINEAR, -20, 0, 8).rarm(5, OUT, -46, -10, 0).rarm(12, LINEAR, -40, -10, 0)
                .rarm(15, SNAP, -128, -16, 6).rarm(20, SMOOTH, -20, 0, 8)
                .larm(0, LINEAR, -20, 0, -8).larm(5, OUT, 34, 0, -28).larm(20, SMOOTH, -20, 0, -8)
                .root(0, LINEAR, 0, 0, 0).root(5, OUT, 36, 0, 0).root(12, LINEAR, 38, 0, 0).root(15, SNAP, -8, 0, 0)
                .root(20, SMOOTH, 0, 0, 0)
                .move(0, LINEAR, 0, 0, 0).move(5, OUT, 0, -5, 0).move(12, LINEAR, 0, -5, 0).move(15, SNAP, 0, 0, 0)
                .rleg(0, LINEAR, 0, 0, 0).rleg(5, OUT, -48, 0, 6).rleg(15, SNAP, 0, 0, 0)
                .lleg(0, LINEAR, 0, 0, 0).lleg(5, OUT, 30, 0, -6).lleg(15, SNAP, 0, 0, 0);
    }
}
