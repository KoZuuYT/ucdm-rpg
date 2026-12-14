package kmod.com.ucdmrpg.client.ui;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2f;

/** Um polígono qualquer (inclusive côncavo) desenhado de uma vez só, em triângulos. */
record Mesh(Matrix3x2f pose, float[] triangles, int color, int bottom, float minY, float maxY,
            ScreenRectangle bounds) implements GuiElementRenderState {
    static Mesh of(Matrix3x2f pose, float[] xy, int color, int bottomColor) {
        float minX = Float.MAX_VALUE;
        float minY = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        for (int i = 0; i < xy.length; i += 2) {
            minX = Math.min(minX, xy[i]);
            maxX = Math.max(maxX, xy[i]);
            minY = Math.min(minY, xy[i + 1]);
            maxY = Math.max(maxY, xy[i + 1]);
        }
        ScreenRectangle bounds = new ScreenRectangle(Mth.floor(minX), Mth.floor(minY),
                Mth.ceil(maxX - minX) + 1, Mth.ceil(maxY - minY) + 1).transformAxisAligned(pose);
        return new Mesh(pose, triangulate(xy), color, bottomColor, minY, maxY, bounds);
    }

    /** corta "orelhas" até sobrar um triângulo. */
    private static float[] triangulate(float[] xy) {
        int n = xy.length / 2;
        int[] next = new int[n];
        int[] prev = new int[n];
        float area = 0;
        for (int i = 0; i < n; i++) {
            next[i] = (i + 1) % n;
            prev[i] = (i + n - 1) % n;
            area += xy[i * 2] * xy[next[i] * 2 + 1] - xy[next[i] * 2] * xy[i * 2 + 1];
        }
        // o jogo desenha só um dos lados: os triângulos saem sempre no sentido de área negativa
        if (area > 0) {
            int[] swap = next;
            next = prev;
            prev = swap;
        }
        float[] out = new float[Math.max(0, n - 2) * 6];
        int k = 0;
        int left = n;
        int current = 0;
        int failed = 0;
        while (left >= 3 && k < out.length) {
            int a = prev[current];
            int c = next[current];
            if (failed > left || isEar(xy, next, a, current, c)) {
                for (int v : new int[]{a, current, c}) {
                    out[k++] = xy[v * 2];
                    out[k++] = xy[v * 2 + 1];
                }
                next[a] = c;
                prev[c] = a;
                left--;
                failed = 0;
                current = c;
            } else {
                current = c;
                failed++;
            }
        }
        return out;
    }

    private static float cross(float[] xy, int a, int b, float px, float py) {
        return (xy[b * 2] - xy[a * 2]) * (py - xy[a * 2 + 1]) - (xy[b * 2 + 1] - xy[a * 2 + 1]) * (px - xy[a * 2]);
    }

    private static boolean isEar(float[] xy, int[] next, int a, int b, int c) {
        if (cross(xy, a, b, xy[c * 2], xy[c * 2 + 1]) >= 0) {
            return false;
        }
        for (int v = next[c]; v != a; v = next[v]) {
            float x = xy[v * 2];
            float y = xy[v * 2 + 1];
            if (cross(xy, a, b, x, y) < 0 && cross(xy, b, c, x, y) < 0 && cross(xy, c, a, x, y) < 0) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void buildVertices(VertexConsumer consumer) {
        for (int i = 0; i + 5 < this.triangles.length; i += 6) {
            vertex(consumer, i);
            vertex(consumer, i + 2);
            vertex(consumer, i + 4);
            vertex(consumer, i + 4);
        }
    }

    private void vertex(VertexConsumer consumer, int i) {
        float y = this.triangles[i + 1];
        int shade = this.color == this.bottom ? this.color
                : ARGB.linearLerp(Mth.clamp((y - this.minY) / Math.max(0.001f, this.maxY - this.minY), 0, 1), this.color,
                this.bottom);
        consumer.addVertexWith2DPose(this.pose, this.triangles[i], y).setColor(shade);
    }

    @Override
    public RenderPipeline pipeline() {
        return RenderPipelines.GUI;
    }

    @Override
    public TextureSetup textureSetup() {
        return TextureSetup.noTexture();
    }

    @Override
    public ScreenRectangle scissorArea() {
        return null;
    }
}
