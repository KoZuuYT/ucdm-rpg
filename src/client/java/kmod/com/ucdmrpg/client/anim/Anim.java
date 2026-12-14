package kmod.com.ucdmrpg.client.anim;

import java.util.ArrayList;
import java.util.List;

/**
 * Uma animação por quadros-chave do modelo do jogador. Ângulos em graus, na convenção do Minecraft (braço com x
 * negativo sobe para a frente). Cada canal (cabeça, braços...) tem os seus próprios quadros, para uma parte poder
 * atrasar em relação à outra (ação sobreposta).
 */
public final class Anim {
    public static final int HEAD = 0;
    public static final int BODY = 1;
    public static final int RIGHT_ARM = 2;
    public static final int LEFT_ARM = 3;
    public static final int RIGHT_LEG = 4;
    public static final int LEFT_LEG = 5;
    /** o corpo inteiro: x inclina para a frente, y gira, z inclina de lado. */
    public static final int ROOT = 6;
    /** o corpo inteiro: deslocamento em pixels (x lado, y altura, z frente). */
    public static final int MOVE = 7;
    public static final int CHANNELS = 8;

    /** como se chega a um quadro. */
    public enum Ease {
        /** constante. */
        LINEAR,
        /** começa devagar (acelerando para o golpe). */
        IN,
        /** chega devagar (assentando). */
        OUT,
        /** devagar nas duas pontas. */
        SMOOTH,
        /** passa do ponto e volta (impacto, exagero). */
        BACK,
        /** explosão: quase tudo no começo. */
        SNAP;

        float apply(float t) {
            return switch (this) {
                case LINEAR -> t;
                case IN -> t * t * t;
                case OUT -> 1 - (1 - t) * (1 - t) * (1 - t);
                case SMOOTH -> t * t * (3 - 2 * t);
                case BACK -> {
                    float s = t - 1;
                    yield 1 + 2.70158f * s * s * s + 1.70158f * s * s;
                }
                case SNAP -> t >= 1 ? 1 : 1 - (float) Math.pow(2, -10 * t);
            };
        }
    }

    private record Key(float time, Ease ease, float x, float y, float z) {
    }

    @SuppressWarnings("unchecked")
    private final List<Key>[] channels = new List[CHANNELS];
    public final float duration;
    public boolean loop;

    public Anim(float duration) {
        this.duration = duration;
    }

    public Anim loop() {
        this.loop = true;
        return this;
    }

    public Anim key(int channel, float time, Ease ease, float x, float y, float z) {
        if (this.channels[channel] == null) {
            this.channels[channel] = new ArrayList<>();
        }
        this.channels[channel].add(new Key(time, ease, x, y, z));
        return this;
    }

    public Anim head(float t, Ease e, float x, float y, float z) {
        return key(HEAD, t, e, x, y, z);
    }

    public Anim body(float t, Ease e, float x, float y, float z) {
        return key(BODY, t, e, x, y, z);
    }

    public Anim rarm(float t, Ease e, float x, float y, float z) {
        return key(RIGHT_ARM, t, e, x, y, z);
    }

    public Anim larm(float t, Ease e, float x, float y, float z) {
        return key(LEFT_ARM, t, e, x, y, z);
    }

    public Anim rleg(float t, Ease e, float x, float y, float z) {
        return key(RIGHT_LEG, t, e, x, y, z);
    }

    public Anim lleg(float t, Ease e, float x, float y, float z) {
        return key(LEFT_LEG, t, e, x, y, z);
    }

    public Anim root(float t, Ease e, float x, float y, float z) {
        return key(ROOT, t, e, x, y, z);
    }

    public Anim move(float t, Ease e, float x, float y, float z) {
        return key(MOVE, t, e, x, y, z);
    }

    public boolean has(int channel) {
        return this.channels[channel] != null;
    }

    /** escreve em {@code out} o valor do canal no tempo dado. */
    public void sample(int channel, float time, float[] out) {
        List<Key> keys = this.channels[channel];
        Key before = keys.get(0);
        Key after = null;
        for (Key key : keys) {
            if (key.time <= time) {
                before = key;
            } else {
                after = key;
                break;
            }
        }
        if (after == null || time <= before.time) {
            out[0] = before.x;
            out[1] = before.y;
            out[2] = before.z;
            return;
        }
        float t = after.ease.apply((time - before.time) / (after.time - before.time));
        out[0] = before.x + (after.x - before.x) * t;
        out[1] = before.y + (after.y - before.y) * t;
        out[2] = before.z + (after.z - before.z) * t;
    }
}
