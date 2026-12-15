package kmod.com.ucdmrpg.client.vfx;

import kmod.com.ucdmrpg.client.anim.PlayerAnims;
import kmod.com.ucdmrpg.client.hud.HudStyle;
import kmod.com.ucdmrpg.client.ui.UiKit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * O peso dos golpes: segura o corpo por um instante (hit-stop), dá um soco na câmera e um clarão de tela nos acertos
 * fortes e solta os números de dano. Tudo respeita a opção "Efeitos de tela".
 */
public final class Impact {
    private static final class Number {
        Vec3 pos;
        String text;
        int color;
        boolean big;
        int age;
        float drift;
    }

    private static final List<Number> NUMBERS = new ArrayList<>();
    private static final Random RANDOM = new Random();
    private static float punch;
    private static float flash;
    private static float flashRed;
    private static float kickYaw;
    private static float kickPitch;

    private Impact() {
    }

    private static float scale() {
        return Minecraft.getInstance().options.screenEffectScale().get().floatValue();
    }

    // ------------------------------------------------------------------ acertos

    /** um golpe acertou {@code target}: segura os dois por 1 a 3 ticks e empurra a câmera de quem bateu. */
    public static void hit(int target, Vec3 at, Vec3 push, boolean heavy) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        float stop = heavy ? 3 : 1;
        boolean mine = mc.player.position().distanceToSqr(at) < 36 && target != mc.player.getId();
        PlayerAnims.hold(target, stop);
        if (mine) {
            PlayerAnims.hold(mc.player.getId(), stop);
            punch = Math.max(punch, heavy ? 1 : 0.45f);
            Vec3 look = mc.player.getLookAngle();
            // o empurrão vai na direção do golpe: lateral vira giro, o resto vira cabeceio
            double side = push.lengthSqr() < 1e-4 ? RANDOM.nextGaussian() * 0.3
                    : push.normalize().cross(look).y;
            kickYaw += (float) (side * (heavy ? 1.6 : 0.7));
            kickPitch += heavy ? 0.9f : 0.35f;
        } else if (target == mc.player.getId()) {
            punch = Math.max(punch, heavy ? 0.7f : 0.3f);
            flashRed = Math.max(flashRed, heavy ? 0.5f : 0.22f);
        }
        if (heavy && (mine || target == mc.player.getId())) {
            flash = Math.max(flash, 0.5f);
        }
    }

    /** parry e quebra de guarda: o clarão é maior. */
    public static void parry(int target, Vec3 at) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.position().distanceToSqr(at) > 100) {
            return;
        }
        PlayerAnims.hold(target, 3);
        PlayerAnims.hold(mc.player.getId(), 3);
        punch = Math.max(punch, 0.8f);
        flash = Math.max(flash, 0.8f);
    }

    public static void number(Vec3 pos, float damage, int color) {
        if (NUMBERS.size() > 24) {
            NUMBERS.remove(0);
        }
        Number n = new Number();
        n.pos = pos;
        n.text = damage >= 3 ? Integer.toString(Math.round(damage)) : String.format(java.util.Locale.ROOT, "%.1f", damage);
        n.color = color;
        n.big = color == 0xFFD66A;
        n.drift = (float) RANDOM.nextGaussian() * 5;
        NUMBERS.add(n);
    }

    public static void clear() {
        NUMBERS.clear();
    }

    public static void tick() {
        punch *= 0.7f;
        flash *= 0.62f;
        flashRed *= 0.7f;
        kickYaw *= 0.55f;
        kickPitch *= 0.55f;
        if (punch < 0.01f) {
            punch = 0;
        }
        NUMBERS.removeIf(n -> ++n.age >= 24);
    }

    /** a lente "aperta" por um instante: dá o peso do soco. */
    public static float fov() {
        return 1 - 0.045f * punch * scale();
    }

    public static float kickYaw() {
        return kickYaw * scale();
    }

    /** sobe a mira um pouco no impacto; a volta é a própria queda do valor. */
    public static float kickPitch() {
        return -kickPitch * scale();
    }

    // ------------------------------------------------------------------ desenho

    /** projeta um ponto do mundo na tela (em pixels da tela do jogo), ou null se está atrás de quem olha. */
    private static float[] project(Vec3 world, float partial, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        var camera = mc.gameRenderer.mainCamera();
        Vec3 fwd = Vec3.directionFromRotation(mc.player.getViewXRot(partial), mc.player.getViewYRot(partial));
        Vec3 right = fwd.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 up = right.cross(fwd);
        Vec3 d = world.subtract(camera.position());
        double depth = d.dot(fwd);
        if (depth < 0.3) {
            return null;
        }
        double half = Math.tan(Math.toRadians(camera.getFov()) / 2);
        double nx = d.dot(right) / depth / (half * width / height);
        double ny = d.dot(up) / depth / half;
        return new float[]{(float) (nx * 0.5 + 0.5) * width, (float) (0.5 - ny * 0.5) * height, (float) depth};
    }

    public static void draw(GuiGraphicsExtractor g, float unit) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        float effects = scale();
        int w = g.guiWidth();
        int h = g.guiHeight();
        if (flash > 0.02f && effects > 0) {
            g.fill(0, 0, w, h, (int) (Mth.clamp(flash * 0.4f * effects, 0, 0.5f) * 255) << 24 | 0xFFFFFF);
        }
        if (flashRed > 0.02f && effects > 0) {
            int a = (int) (Mth.clamp(flashRed * effects, 0, 0.5f) * 255) << 24 | 0xD01820;
            int edge = Math.max(4, h / 10);
            g.fill(0, 0, w, edge, a);
            g.fill(0, h - edge, w, h, a);
            g.fill(0, edge, edge, h - edge, a);
            g.fill(w - edge, edge, w, h - edge, a);
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float k = 1f / mc.getWindow().getGuiScale();
        for (Number n : NUMBERS) {
            float life = (n.age + partial) / 24f;
            float[] at = project(n.pos, partial, w, h);
            if (at == null) {
                continue;
            }
            // chega estufando (bate no tamanho), sobe e desliza para o lado; some no fim
            float pop = UiKit.easeOutBack(Math.min(1, life * 5));
            float rise = UiKit.easeOut(life) * 26;
            float fade = life > 0.7f ? 1 - (life - 0.7f) / 0.3f : 1;
            if (fade <= 0.05f) {
                continue;
            }
            g.pose().pushMatrix();
            g.pose().scale(k, k);
            g.pose().translate(at[0] / k + n.drift * life * unit * 0.4f, at[1] / k - rise * unit * 0.4f);
            g.pose().scale(unit, unit);
            float size = (n.big ? 1.9f : 1.3f) * pop * Math.min(1.4f, 5 / Math.max(2.5f, at[2]) + 0.4f);
            HudStyle.text(g, unit, n.text, 0, -4, n.color, Math.max(0.5f, size * Math.min(1, fade * 1.5f)), 0.5f);
            g.pose().popMatrix();
        }
    }
}
