package kmod.com.ucdmrpg.client.cutscene;

import kmod.com.ucdmrpg.client.anim.Anim;
import kmod.com.ucdmrpg.client.anim.Anims;
import kmod.com.ucdmrpg.combat.Move;

import static kmod.com.ucdmrpg.client.anim.Anim.Ease.BACK;
import static kmod.com.ucdmrpg.client.anim.Anim.Ease.IN;
import static kmod.com.ucdmrpg.client.anim.Anim.Ease.LINEAR;
import static kmod.com.ucdmrpg.client.anim.Anim.Ease.OUT;
import static kmod.com.ucdmrpg.client.anim.Anim.Ease.SMOOTH;
import static kmod.com.ucdmrpg.client.anim.Anim.Ease.SNAP;

/**
 * A chegada de cada raça (110 ticks). Princípios usados: antecipação antes de cada ação grande, braços e cabeça
 * atrasando em relação ao tronco (ação sobreposta), passar do ponto e assentar, e pausas para a pose ler.
 */
public final class IntroAnims {
    private IntroAnims() {
    }

    private static Anim anim(Move move) {
        Anim anim = new Anim(move.duration).loop();
        Anims.put(move, anim);
        return anim;
    }

    /** os dois braços, espelhados. */
    private static Anim arms(Anim a, float t, Anim.Ease e, float x, float y, float z) {
        return a.rarm(t, e, x, y, z).larm(t, e, x, -y, -z);
    }

    private static Anim legs(Anim a, float t, Anim.Ease e, float x, float z) {
        return a.rleg(t, e, x, 0, z).lleg(t, e, x, 0, -z);
    }

    public static void register() {
        human();
        cyberhuman();
        demihuman();
        beast();
        ondina();
        revenant();
        wardenborn();
    }

    /** acorda deitado, senta, levanta, olha em volta, olha a mão e cerra o punho. */
    private static void human() {
        Anim a = anim(Move.INTRO_HUMAN);
        a.root(0, LINEAR, -90, 0, 0).root(20, LINEAR, -90, 0, 0).root(26, OUT, -96, 0, 0).root(36, SMOOTH, -38, 0, 0)
                .root(46, SMOOTH, 24, 0, 0).root(56, BACK, 0, 0, 0);
        a.move(0, LINEAR, 0, -12.5f, 0).move(26, LINEAR, 0, -12.5f, 0).move(36, SMOOTH, 0, -10, 0)
                .move(46, SMOOTH, 0, -5, 0).move(56, BACK, 0, 0, 0);
        a.head(0, LINEAR, 0, 0, 0).head(14, SMOOTH, 0, 28, 0).head(24, SMOOTH, 16, 0, 0).head(36, OUT, 30, 0, 0)
                .head(56, SMOOTH, 0, 0, 0).head(64, SMOOTH, -4, -42, 0).head(73, SMOOTH, -6, 40, 0)
                .head(80, SMOOTH, 24, 14, 0).head(92, SMOOTH, 20, 8, 0).head(100, SMOOTH, -6, 0, 0);
        a.rarm(0, LINEAR, -4, 0, 24).rarm(30, SMOOTH, 30, 0, 22).rarm(46, SMOOTH, -58, -10, 10)
                .rarm(58, BACK, 2, 0, 6).rarm(76, IN, 8, 0, 8).rarm(84, OUT, -78, -30, 0).rarm(90, SMOOTH, -74, -30, 0)
                .rarm(95, SNAP, -40, -20, 24).rarm(110, SMOOTH, -8, 0, 10);
        a.larm(0, LINEAR, -4, 0, -24).larm(30, SMOOTH, 36, 0, -20).larm(46, SMOOTH, -40, 8, -14)
                .larm(60, BACK, 2, 0, -6).larm(95, SNAP, 6, 0, -22).larm(110, SMOOTH, 2, 0, -8);
        a.body(0, LINEAR, 0, 0, 0).body(64, SMOOTH, 0, -14, 0).body(73, SMOOTH, 0, 14, 0).body(84, SMOOTH, 0, -6, 0)
                .body(110, SMOOTH, 0, 0, 0);
        a.rleg(0, LINEAR, 0, 0, 5).rleg(30, SMOOTH, -20, 0, 6).rleg(40, SMOOTH, -80, 0, 8).rleg(48, SMOOTH, -50, 0, 8)
                .rleg(56, BACK, 0, 0, 4).rleg(110, LINEAR, 0, 0, 4);
        a.lleg(0, LINEAR, 0, 0, -5).lleg(34, SMOOTH, -55, 0, -6).lleg(46, SMOOTH, 10, 0, -8)
                .lleg(56, BACK, 0, 0, -4).lleg(110, LINEAR, 0, 0, -4);
    }

    /** ajoelhado desligado; liga aos trancos, confere o braço e se ergue com uma sobrecarga. */
    private static void cyberhuman() {
        Anim a = anim(Move.INTRO_CYBERHUMAN);
        a.root(0, LINEAR, 20, 0, 0).root(30, LINEAR, 22, 0, 0).root(36, SNAP, 14, 0, 0).root(62, SMOOTH, 14, 0, 0)
                .root(74, SMOOTH, 0, 0, 0).root(86, OUT, 10, 0, 0).root(90, SNAP, -12, 0, 0).root(110, SMOOTH, 0, 0, 0);
        a.move(0, LINEAR, 0, -9, 0).move(62, LINEAR, 0, -9, 0).move(74, SMOOTH, 0, 0, 0).move(86, OUT, 0, -3, 0)
                .move(90, SNAP, 0, 2, 0).move(100, BACK, 0, 0, 0);
        a.head(0, LINEAR, 50, 0, 0).head(24, LINEAR, 50, 0, 0).head(26, SNAP, 34, -10, 0).head(30, LINEAR, 34, -10, 0)
                .head(32, SNAP, 8, 14, 0).head(38, SNAP, 0, 0, 0).head(46, SMOOTH, 18, -34, 0)
                .head(56, SMOOTH, 22, -22, 0).head(66, SMOOTH, 0, 0, 0).head(86, OUT, 24, 0, 0)
                .head(90, SNAP, -26, 0, 0).head(110, SMOOTH, -4, 0, 0);
        a.rarm(0, LINEAR, 6, 0, 10).rarm(38, LINEAR, 6, 0, 10).rarm(44, BACK, -76, -34, 0)
                .rarm(50, SNAP, -84, -22, 0).rarm(58, SNAP, -70, -40, 0).rarm(70, SMOOTH, 0, 0, 8)
                .rarm(86, OUT, -30, -40, 0).rarm(90, SNAP, 14, 0, 58).rarm(104, BACK, 6, 0, 40)
                .rarm(110, SMOOTH, 0, 0, 10);
        a.larm(0, LINEAR, 6, 0, -10).larm(44, SMOOTH, -30, 20, -8).larm(70, SMOOTH, 0, 0, -8)
                .larm(86, OUT, -30, 40, 0).larm(90, SNAP, 14, 0, -58).larm(104, BACK, 6, 0, -40)
                .larm(110, SMOOTH, 0, 0, -10);
        a.body(0, LINEAR, 0, 0, 0).body(110, LINEAR, 0, 0, 0);
        a.rleg(0, LINEAR, -82, 0, 6).rleg(62, LINEAR, -82, 0, 6).rleg(74, SMOOTH, 0, 0, 3).rleg(110, LINEAR, 0, 0, 5);
        a.lleg(0, LINEAR, 24, 0, -4).lleg(62, LINEAR, 24, 0, -4).lleg(74, SMOOTH, 0, 0, -3)
                .lleg(110, LINEAR, 0, 0, -5);
    }

    /** agachado como bicho, fareja, toma impulso, dá um salto mortal e pousa acenando. */
    private static void demihuman() {
        Anim a = anim(Move.INTRO_DEMIHUMAN);
        a.root(0, LINEAR, 30, 0, 0).root(36, LINEAR, 30, 0, 0).root(44, OUT, 40, 0, 0).root(50, IN, 10, 0, 0)
                .root(64, SMOOTH, -330, 0, 0).root(68, OUT, -360, 0, 0).root(74, OUT, -340, 0, 0)
                .root(84, BACK, -360, 0, 0).root(110, LINEAR, -360, 0, 0);
        a.move(0, LINEAR, 0, -7, 0).move(36, LINEAR, 0, -7, 0).move(46, OUT, 0, -9, 0).move(57, OUT, 0, 15, 0)
                .move(68, IN, 0, -1, 0).move(72, OUT, 0, -6, 0).move(84, BACK, 0, 0, 0);
        a.head(0, LINEAR, -24, 0, 0).head(10, SMOOTH, -30, -30, 12).head(13, SNAP, -34, -30, -10)
                .head(20, SMOOTH, -30, 34, -12).head(23, SNAP, -36, 34, 10).head(30, SMOOTH, -20, 0, 0)
                .head(33, SNAP, -34, 0, 0).head(44, SMOOTH, -40, 0, 0).head(60, SMOOTH, 30, 0, 0)
                .head(72, OUT, 16, 0, 0).head(86, SMOOTH, -8, 0, 16).head(98, SMOOTH, -4, 0, -14)
                .head(110, SMOOTH, 0, 0, 10);
        arms(a, 0, LINEAR, -66, 0, 8);
        arms(a, 40, LINEAR, -66, 0, 8);
        arms(a, 48, OUT, 44, 0, 20);
        arms(a, 56, SNAP, -170, 0, 16);
        arms(a, 63, SMOOTH, -50, -20, 0);
        arms(a, 72, OUT, -20, 0, 50);
        a.rarm(84, BACK, -150, 0, 40).rarm(91, SMOOTH, -160, 0, 12).rarm(98, SMOOTH, -150, 0, 44)
                .rarm(105, SMOOTH, -160, 0, 12).rarm(110, SMOOTH, -150, 0, 40);
        a.larm(86, BACK, 10, 0, -26).larm(110, SMOOTH, 6, 0, -22);
        a.rleg(0, LINEAR, -78, 0, 12).rleg(40, LINEAR, -78, 0, 12).rleg(50, OUT, -40, 0, 8).rleg(57, SNAP, -96, 0, 6)
                .rleg(66, SMOOTH, -20, 0, 6).rleg(72, OUT, -52, 0, 10).rleg(84, BACK, 0, 0, 4)
                .rleg(110, LINEAR, 0, 0, 4);
        a.lleg(0, LINEAR, -40, 0, -12).lleg(40, LINEAR, -40, 0, -12).lleg(50, OUT, -20, 0, -8)
                .lleg(57, SNAP, -84, 0, -6).lleg(66, SMOOTH, 10, 0, -6).lleg(72, OUT, -48, 0, -10)
                .lleg(84, BACK, -8, 0, -4).lleg(110, LINEAR, -8, 0, -4);
        a.body(0, LINEAR, 0, 0, 0).body(110, LINEAR, 0, 0, 0);
    }

    /** curvado e arfando; se ergue devagar, puxa o ar e ruge com os braços abertos; bate o pé. */
    private static void beast() {
        Anim a = anim(Move.INTRO_BEAST);
        a.root(0, LINEAR, 36, 0, 0).root(12, SMOOTH, 30, 0, 0).root(22, SMOOTH, 38, 0, 0).root(34, SMOOTH, 30, 0, 0)
                .root(46, OUT, 40, 0, 0).root(54, SNAP, -22, 0, 0).root(82, LINEAR, -20, 0, 0)
                .root(90, OUT, 14, 0, 0).root(94, SNAP, 24, 0, 0).root(110, SMOOTH, 4, 0, 0);
        a.move(0, LINEAR, 0, -5, 0).move(34, LINEAR, 0, -5, 0).move(46, OUT, 0, -7, 0).move(54, SNAP, 0, 1.5f, 0)
                .move(86, OUT, 0, 1, 0).move(94, SNAP, 0, -5, 3).move(110, BACK, 0, 0, 0);
        a.head(0, LINEAR, 40, 0, 0).head(14, SMOOTH, 24, 16, 0).head(28, SMOOTH, 30, -18, 0).head(46, OUT, 36, 0, 0)
                .head(54, SNAP, -52, 0, 0).head(58, LINEAR, -48, 8, 4).head(62, LINEAR, -52, -8, -4)
                .head(66, LINEAR, -48, 8, 4).head(70, LINEAR, -52, -8, -4).head(76, LINEAR, -48, 6, 2)
                .head(86, SMOOTH, -4, 0, 0).head(96, SNAP, 16, 0, 0).head(110, SMOOTH, -8, 0, 0);
        arms(a, 0, LINEAR, -18, 0, 12);
        arms(a, 30, SMOOTH, -24, 0, 18);
        arms(a, 46, OUT, -70, -46, 0);
        arms(a, 54, SNAP, -22, 0, 96);
        arms(a, 58, LINEAR, -28, 6, 92);
        arms(a, 64, LINEAR, -18, -6, 100);
        arms(a, 72, LINEAR, -26, 4, 94);
        arms(a, 86, SMOOTH, -96, -24, 34);
        arms(a, 94, SNAP, 6, 0, 30);
        arms(a, 110, SMOOTH, -4, 0, 16);
        a.body(0, LINEAR, 0, 0, 0).body(110, LINEAR, 0, 0, 0);
        a.rleg(0, LINEAR, -30, 0, 12).rleg(46, SMOOTH, -34, 0, 14).rleg(54, SNAP, 8, 0, 14).rleg(86, OUT, -70, 0, 8)
                .rleg(94, SNAP, 0, 0, 14).rleg(110, LINEAR, 0, 0, 10);
        a.lleg(0, LINEAR, 14, 0, -12).lleg(54, SNAP, -14, 0, -14).lleg(94, SNAP, 4, 0, -14)
                .lleg(110, LINEAR, 0, 0, -10);
    }

    /** encolhido flutuando numa bolha; gira, se abre como num mergulho e pousa de leve. */
    private static void ondina() {
        Anim a = anim(Move.INTRO_ONDINA);
        a.root(0, LINEAR, 40, 0, -8).root(20, SMOOTH, 30, 40, 8).root(40, SMOOTH, 34, 100, -8)
                .root(52, IN, 10, 160, 0).root(68, OUT, -16, 360, 0).root(84, SMOOTH, 0, 360, 0)
                .root(110, LINEAR, 0, 360, 0);
        a.move(0, LINEAR, 0, 16, 0).move(20, SMOOTH, 0, 19, 0).move(40, SMOOTH, 0, 16, 0).move(58, IN, 0, 20, 0)
                .move(68, OUT, 0, 24, 0).move(86, SMOOTH, 0, -1, 0).move(92, OUT, 0, -3, 0).move(100, BACK, 0, 0, 0);
        a.head(0, LINEAR, 40, 0, 0).head(40, SMOOTH, 36, 0, 0).head(58, OUT, 30, 0, 0).head(68, SNAP, -36, 0, 0)
                .head(86, SMOOTH, 8, 0, 0).head(100, SMOOTH, -4, 24, 8).head(110, SMOOTH, -4, 20, 8);
        arms(a, 0, LINEAR, -86, -34, 0);
        arms(a, 40, LINEAR, -80, -40, 0);
        arms(a, 56, OUT, -60, -50, 0);
        arms(a, 68, SNAP, -40, 0, 118);
        arms(a, 80, SMOOTH, -20, 0, 130);
        arms(a, 90, SMOOTH, -30, 0, 58);
        arms(a, 102, SMOOTH, -8, 0, 30);
        arms(a, 110, SMOOTH, -10, 0, 24);
        a.body(0, LINEAR, 0, 0, 0).body(110, LINEAR, 0, 0, 0);
        a.rleg(0, LINEAR, -84, 0, 4).rleg(30, SMOOTH, -70, 0, 4).rleg(56, OUT, -90, 0, 4).rleg(68, SNAP, 18, 0, 3)
                .rleg(86, SMOOTH, -14, 0, 3).rleg(100, BACK, 0, 0, 3).rleg(110, LINEAR, 0, 0, 3);
        a.lleg(0, LINEAR, -62, 0, -4).lleg(30, SMOOTH, -86, 0, -4).lleg(56, OUT, -90, 0, -4)
                .lleg(68, SNAP, -8, 0, -3).lleg(86, SMOOTH, 6, 0, -3).lleg(100, BACK, 0, 0, -3)
                .lleg(110, LINEAR, 0, 0, -3);
    }

    /** sai da terra aos trancos, estala o pescoço e os ombros e fica de pé, torto. */
    private static void revenant() {
        Anim a = anim(Move.INTRO_REVENANT);
        a.move(0, LINEAR, 0, -30, 0).move(16, LINEAR, 0, -30, 0).move(24, SNAP, 0, -21, 0).move(34, LINEAR, 0, -20, 0)
                .move(40, SNAP, 0, -13, 0).move(52, LINEAR, 0, -12, 0).move(60, SNAP, 0, -5, 0)
                .move(72, OUT, 0, 0, 0);
        a.root(0, LINEAR, 0, 0, 0).root(24, SNAP, 8, 0, 6).root(40, SNAP, 14, 0, -6).root(60, SNAP, 24, 0, 4)
                .root(74, SMOOTH, 16, 0, 0).root(90, SMOOTH, -6, 0, -4).root(110, SMOOTH, 4, 0, 3);
        a.head(0, LINEAR, 30, 0, 0).head(34, LINEAR, 30, 0, 0).head(50, SMOOTH, 36, 0, 20).head(66, LINEAR, 30, 0, 24)
                .head(78, SMOOTH, 20, 0, 26).head(80, SNAP, 0, 0, -30).head(85, LINEAR, 0, 0, -30)
                .head(88, SNAP, -6, 0, 8).head(100, SMOOTH, -14, 0, 0).head(110, SMOOTH, -10, 0, 6);
        a.rarm(0, LINEAR, -178, 0, 10).rarm(16, LINEAR, -178, 0, 10).rarm(24, SNAP, -160, 0, 34)
                .rarm(40, SNAP, -100, -10, 40).rarm(60, SNAP, -50, 0, 30).rarm(76, SMOOTH, -34, 0, 12)
                .rarm(92, SNAP, -10, 0, 30).rarm(96, SNAP, -30, 0, 8).rarm(110, SMOOTH, -24, 0, 6);
        a.larm(0, LINEAR, -150, 0, -10).larm(28, LINEAR, -150, 0, -10).larm(36, SNAP, -176, 0, -24)
                .larm(52, SNAP, -80, 14, -30).larm(66, SNAP, -20, 0, -22).larm(84, SNAP, 8, 0, -12)
                .larm(110, SMOOTH, 4, 0, -10);
        a.body(0, LINEAR, 0, 0, 0).body(78, LINEAR, 0, 0, 0).body(90, SNAP, 0, -14, 0).body(96, SNAP, 0, 8, 0)
                .body(110, SMOOTH, 0, 0, 0);
        a.rleg(0, LINEAR, 0, 0, 4).rleg(60, LINEAR, -20, 0, 6).rleg(72, OUT, 6, 0, 8).rleg(110, LINEAR, 4, 0, 6);
        a.lleg(0, LINEAR, 0, 0, -4).lleg(60, LINEAR, 30, 0, -6).lleg(72, OUT, -10, 0, -8)
                .lleg(110, LINEAR, -6, 0, -6);
    }

    /** de joelho com a mão no chão escutando; levanta a cabeça, se ergue devagar e solta o pulso. */
    private static void wardenborn() {
        Anim a = anim(Move.INTRO_WARDENBORN);
        a.root(0, LINEAR, 30, 0, 0).root(44, LINEAR, 30, 0, 0).root(70, SMOOTH, 6, 0, 0).root(80, OUT, 22, 0, 0)
                .root(86, SNAP, -20, 0, 0).root(100, SMOOTH, -6, 0, 0).root(110, SMOOTH, 0, 0, 0);
        a.move(0, LINEAR, 0, -9, 0).move(46, LINEAR, 0, -9, 0).move(70, SMOOTH, 0, 0, 0).move(80, OUT, 0, -3, 0)
                .move(86, SNAP, 0, 1.5f, 0).move(100, BACK, 0, 0, 0);
        a.head(0, LINEAR, 28, 0, 0).head(20, SMOOTH, 20, 34, 18).head(32, SMOOTH, 20, -34, -18)
                .head(46, SMOOTH, -30, 0, 0).head(70, SMOOTH, -6, 0, 0).head(80, OUT, 30, 0, 0)
                .head(86, SNAP, -40, 0, 0).head(100, SMOOTH, -10, 0, 0).head(110, SMOOTH, 0, 0, 0);
        a.rarm(0, LINEAR, -54, -6, 4).rarm(46, LINEAR, -54, -6, 4).rarm(70, SMOOTH, -10, 0, 12)
                .rarm(80, OUT, -80, -46, 0).rarm(86, SNAP, -14, 0, 80).rarm(100, SMOOTH, -10, 0, 34)
                .rarm(110, SMOOTH, -6, 0, 14);
        a.larm(0, LINEAR, 24, 0, -24).larm(46, LINEAR, 24, 0, -24).larm(70, SMOOTH, 0, 0, -12)
                .larm(80, OUT, -80, 46, 0).larm(86, SNAP, -14, 0, -80).larm(100, SMOOTH, -10, 0, -34)
                .larm(110, SMOOTH, -6, 0, -14);
        a.body(0, LINEAR, 0, 0, 0).body(110, LINEAR, 0, 0, 0);
        a.rleg(0, LINEAR, -84, 0, 8).rleg(46, LINEAR, -84, 0, 8).rleg(70, SMOOTH, 0, 0, 6).rleg(86, SNAP, -10, 0, 12)
                .rleg(110, LINEAR, 0, 0, 6);
        a.lleg(0, LINEAR, 22, 0, -6).lleg(46, LINEAR, 22, 0, -6).lleg(70, SMOOTH, 0, 0, -6)
                .lleg(86, SNAP, 10, 0, -12).lleg(110, LINEAR, 0, 0, -6);
    }
}
