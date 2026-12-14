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

    private static void roll(Move move, float pitch, float tilt) {
        Anim a = anim(move);
        float d = move.duration;
        a.root(0, LINEAR, 0, 0, 0).root(2, IN, pitch * 0.12f, 0, tilt * 0.4f).root(d - 3, LINEAR, pitch, 0, tilt)
                .root(d, OUT, pitch, 0, 0);
        a.move(0, LINEAR, 0, 0, 0).move(d / 2, OUT, 0, pitch == 0 ? -3 : -7, 0).move(d, IN, 0, 0, 0);
        a.rarm(0, LINEAR, -40, 0, 10).rarm(3, OUT, pitch == 0 ? -30 : -100, -20, pitch == 0 ? 60 : 10)
                .rarm(d, SMOOTH, -40, 0, 10);
        a.larm(0, LINEAR, -40, 0, -10).larm(3, OUT, pitch == 0 ? -30 : -100, 20, pitch == 0 ? -60 : -10)
                .larm(d, SMOOTH, -40, 0, -10);
        a.rleg(0, LINEAR, 0, 0, 0).rleg(3, OUT, -70, 0, 4).rleg(d, SMOOTH, 0, 0, 0);
        a.lleg(0, LINEAR, 0, 0, 0).lleg(3, OUT, pitch == 0 ? 20 : -60, 0, -4).lleg(d, SMOOTH, 0, 0, 0);
        a.head(0, LINEAR, 0, 0, 0).head(3, OUT, pitch == 0 ? 0 : 35, 0, 0).head(d, SMOOTH, 0, 0, 0);
    }

    static {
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

        roll(Move.DODGE_FORWARD, 360, 0);
        roll(Move.DODGE_BACK, -360, 0);
        roll(Move.DODGE_LEFT, 0, -34);
        roll(Move.DODGE_RIGHT, 0, 34);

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
        anim(Move.DASH).rarm(0, LINEAR, -20, 0, 8).rarm(3, OUT, 62, 0, 26).rarm(12, SMOOTH, -20, 0, 8)
                .larm(0, LINEAR, -20, 0, -8).larm(3, OUT, 62, 0, -26).larm(12, SMOOTH, -20, 0, -8)
                .root(0, LINEAR, 0, 0, 0).root(3, OUT, 46, 0, 0).root(9, LINEAR, 46, 0, 0).root(12, SMOOTH, 0, 0, 0)
                .head(0, LINEAR, 0, 0, 0).head(3, OUT, -30, 0, 0).head(12, SMOOTH, 0, 0, 0)
                .rleg(0, LINEAR, 0, 0, 0).rleg(3, OUT, 40, 0, 0).rleg(12, SMOOTH, 0, 0, 0)
                .lleg(0, LINEAR, 0, 0, 0).lleg(3, OUT, -40, 0, 0).lleg(12, SMOOTH, 0, 0, 0);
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
    }
}
