package kmod.com.ucdmrpg.client.anim;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import kmod.com.ucdmrpg.UcdmRpg;
import kmod.com.ucdmrpg.combat.Move;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Map;

/** Quem está fazendo qual movimento, e como aplicar isso no modelo. */
public final class PlayerAnims {
    private static final class Playing {
        final Move move;
        double start;
        final float speed;
        /** pausa do acerto: entre esses dois instantes a animação fica parada. */
        double pauseFrom;
        double pauseTo;

        Playing(Move move, double start, float speed) {
            this.move = move;
            this.start = start;
            this.speed = speed;
            this.pauseFrom = start;
            this.pauseTo = start;
        }

        /** tempo de animação, sem contar o que ficou parado. */
        double elapsed(double now) {
            double stopped = Math.max(0, Math.min(now, this.pauseTo) - this.pauseFrom);
            return now - this.start - stopped;
        }
    }

    /** o movimento e o tempo (em ticks) de um jogador no momento do desenho. */
    public record Frame(Move move, float time, float weight) {
    }

    public static final RenderStateDataKey<Frame> FRAME = RenderStateDataKey.create(() -> UcdmRpg.MOD_ID + ":anim");

    private static final Map<Integer, Playing> PLAYING = new HashMap<>();
    private static final float[] VALUE = new float[3];

    private PlayerAnims() {
    }

    private static double now(float partialTick) {
        var level = Minecraft.getInstance().level;
        return level == null ? 0 : level.getGameTime() + partialTick;
    }

    public static void play(int entity, Move move) {
        play(entity, move, 1);
    }

    public static void play(int entity, Move move, float speed) {
        if (move == Move.STOP || Anims.of(move) == null) {
            PLAYING.remove(entity);
        } else {
            PLAYING.put(entity, new Playing(move, now(0), speed));
        }
    }

    /** o acerto "segura" o corpo por alguns ticks (hit-stop): a animação para e depois continua de onde estava. */
    public static void hold(int entity, float ticks) {
        Playing playing = PLAYING.get(entity);
        if (playing == null) {
            return;
        }
        double now = now(0);
        if (now >= playing.pauseTo) {
            playing.start += playing.pauseTo - playing.pauseFrom;
            playing.pauseFrom = now;
            playing.pauseTo = now + ticks;
        } else {
            playing.pauseTo = Math.max(playing.pauseTo, now + ticks);
        }
    }

    /** esta animação começou há pouco? (o servidor confirmando o que o cliente já mostrou). */
    public static boolean recent(int entity, Move move) {
        Playing playing = PLAYING.get(entity);
        return playing != null && playing.move == move && now(0) - playing.start < 12;
    }

    public static void clear() {
        PLAYING.clear();
    }

    public static Frame frame(int entity, float partialTick) {
        Playing playing = PLAYING.get(entity);
        if (playing == null) {
            return null;
        }
        Anim anim = Anims.of(playing.move);
        float time = (float) playing.elapsed(now(partialTick)) * playing.speed;
        if (time < 0) {
            time = 0;
        }
        if (!anim.loop && time >= anim.duration) {
            PLAYING.remove(entity);
            return null;
        }
        // entra e sai misturando com a pose do jogo
        float weight = Math.min(1, (time + 0.5f) / 2);
        if (!anim.loop) {
            weight = Math.min(weight, (anim.duration - time) / 2.5f);
        }
        return new Frame(playing.move, time, Mth.clamp(weight, 0, 1));
    }

    private static boolean sample(Frame frame, int channel) {
        Anim anim = Anims.of(frame.move);
        if (anim == null || !anim.has(channel)) {
            return false;
        }
        anim.sample(channel, frame.time, VALUE);
        return true;
    }

    private static void rotate(ModelPart part, float weight, boolean add) {
        float x = VALUE[0] * Mth.DEG_TO_RAD;
        float y = VALUE[1] * Mth.DEG_TO_RAD;
        float z = VALUE[2] * Mth.DEG_TO_RAD;
        if (add) {
            part.xRot += x * weight;
            part.yRot += y * weight;
            part.zRot += z * weight;
        } else {
            part.xRot = Mth.lerp(weight, part.xRot, x);
            part.yRot = Mth.lerp(weight, part.yRot, y);
            part.zRot = Mth.lerp(weight, part.zRot, z);
        }
    }

    public static void apply(HumanoidModel<?> model, Frame frame) {
        float w = frame.weight;
        if (sample(frame, Anim.BODY)) {
            rotate(model.body, w, false);
            // os ombros acompanham o giro do tronco
            float twist = model.body.yRot;
            model.rightArm.x = -Mth.cos(twist) * 5;
            model.rightArm.z = Mth.sin(twist) * 5;
            model.leftArm.x = Mth.cos(twist) * 5;
            model.leftArm.z = -Mth.sin(twist) * 5;
        }
        if (sample(frame, Anim.HEAD)) {
            rotate(model.head, w, true);
        }
        float tremble = frame.move == Move.CHARGE || frame.move == Move.FOCUS || frame.move.name().startsWith("POWER_")
                ? Mth.sin(frame.time * 5.3f) * 0.035f * w : 0;
        if (sample(frame, Anim.RIGHT_ARM)) {
            rotate(model.rightArm, w, false);
            model.rightArm.zRot += tremble;
        }
        if (sample(frame, Anim.LEFT_ARM)) {
            rotate(model.leftArm, w, false);
            model.leftArm.zRot -= tremble;
        }
        if (sample(frame, Anim.RIGHT_LEG)) {
            rotate(model.rightLeg, w, false);
        }
        if (sample(frame, Anim.LEFT_LEG)) {
            rotate(model.leftLeg, w, false);
        }
    }

    /** gira e desloca o corpo inteiro (rolamentos, inclinações, pulos). Chamado depois da rotação normal do jogo. */
    public static void applyRoot(PoseStack pose, Frame frame) {
        // neste ponto o modelo olha para -Z: inclinar para a frente é girar X no sentido negativo
        if (sample(frame, Anim.MOVE)) {
            pose.translate(VALUE[0] / 16f * frame.weight, VALUE[1] / 16f * frame.weight, -VALUE[2] / 16f * frame.weight);
        }
        if (sample(frame, Anim.ROOT)) {
            float x = VALUE[0];
            float y = VALUE[1];
            float z = VALUE[2];
            // voltas completas não podem ser encurtadas pela mistura
            float wx = Math.abs(x) > 90 ? 1 : frame.weight;
            float wy = Math.abs(y) > 90 ? 1 : frame.weight;
            pose.translate(0, 0.9f, 0);
            pose.rotateDegrees(Axis.YP, y * wy);
            pose.rotateDegrees(Axis.XP, -x * wx);
            pose.rotateDegrees(Axis.ZP, z * frame.weight);
            pose.translate(0, -0.9f, 0);
        }
    }

    /** na primeira pessoa: leva a mão e a arma junto do movimento do braço direito. */
    public static void applyHand(PoseStack pose, Frame frame) {
        if (!sample(frame, Anim.RIGHT_ARM)) {
            return;
        }
        float w = frame.weight;
        float lift = -(VALUE[0] + 60) * w;
        float side = VALUE[1] * w;
        float push = frame.move == Move.BLOCK || frame.move == Move.PARRY ? 0 : Math.max(0, -VALUE[0] - 70) * w;
        pose.translate(-side / 110f, lift / 420f, -push / 130f);
        pose.rotateDegrees(Axis.YP, side * 0.55f);
        pose.rotateDegrees(Axis.ZP, side * 0.35f);
        pose.rotateDegrees(Axis.XP, Mth.clamp(lift * 0.35f, -55, 45));
    }
}
