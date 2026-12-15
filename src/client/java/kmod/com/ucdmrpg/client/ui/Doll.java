package kmod.com.ucdmrpg.client.ui;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import kmod.com.ucdmrpg.UcdmRpg;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Um boneco 3D que gira dentro de uma tela de menu, sem precisar de mundo nem de entidade: o corpo é montado com
 * caixas do modelo do jogador (skin, camada externa, armadura e as camadas de traços da raça), projetadas em
 * perspectiva ortogonal e desenhadas de trás para frente. Como a projeção é ortogonal, cada face é um paralelogramo
 * e o mapeamento da textura sai exato.
 */
public final class Doll {
    private Doll() {
    }

    /** uma peça de armadura já resolvida: textura, cor de tinta e se tem camada de brilho. */
    public record Armor(Identifier texture, Identifier overlay, int tint) {
    }

    /** o que desenhar. {@code look} é o nome das camadas de traços da raça (como em {@link Portrait#look}). */
    public record Outfit(Identifier skin, boolean slim, String look, Armor head, Armor chest, Armor legs, Armor feet) {
    }

    private static final int WHITE = 0xFFFFFFFF;

    /** uma face pronta para sair na tela. */
    private record Face(float depth, Identifier texture, float[] xy, float[] uv, int color) {
    }

    /** onde o boneco foi desenhado (para posicionar itens de mão). */
    public record Anchors(float handX, float handY, float offHandX, float offHandY) {
    }

    /**
     * Desenha o boneco com os pés em (cx, baseY) e {@code height} pixels de altura.
     *
     * @param yaw   giro em radianos (0 = de frente)
     * @param swing balanço dos braços e das pernas, de -1 a 1
     */
    public static Anchors draw(GuiGraphicsExtractor g, Outfit outfit, float cx, float baseY, float height, float yaw,
                               float swing) {
        float scale = height / 32f;
        List<Face> faces = new ArrayList<>();
        float pitch = 0.13f;
        float cy = Mth.cos(yaw);
        float sy = Mth.sin(yaw);
        float cp = Mth.cos(pitch);
        float sp = Mth.sin(pitch);
        Frame frame = new Frame(cx, baseY, scale, cy, sy, cp, sp);

        int armWidth = outfit.slim ? 3 : 4;
        // pernas, braços, tronco, cabeça; cada parte com a camada externa da skin e a armadura por cima
        part(faces, frame, outfit, outfit.skin, 64, 64, 0, 16, 4, 12, 4, -2, 12, 0, 0, swing * 0.5f, 0, WHITE, false);
        part(faces, frame, outfit, outfit.skin, 64, 64, 16, 48, 4, 12, 4, 2, 12, 0, 0, -swing * 0.5f, 0, WHITE, false);
        part(faces, frame, outfit, outfit.skin, 64, 64, 40, 16, armWidth, 12, 4, -4 - armWidth / 2f, 24, 0, 0,
                -swing * 0.5f, 0, WHITE, false);
        part(faces, frame, outfit, outfit.skin, 64, 64, 32, 48, armWidth, 12, 4, 4 + armWidth / 2f, 24, 0, 0,
                swing * 0.5f, 0, WHITE, false);
        part(faces, frame, outfit, outfit.skin, 64, 64, 16, 16, 8, 12, 4, 0, 24, 0, 0, 0, 0, WHITE, false);
        part(faces, frame, outfit, outfit.skin, 64, 64, 0, 0, 8, 8, 8, 0, 32, 0, 0, 0, 0, WHITE, false);
        // camada externa da skin
        part(faces, frame, outfit, outfit.skin, 64, 64, 0, 32, 4, 12, 4, -2, 12, 0, 0.5f, swing * 0.5f, 0, WHITE, true);
        part(faces, frame, outfit, outfit.skin, 64, 64, 0, 48, 4, 12, 4, 2, 12, 0, 0.5f, -swing * 0.5f, 0, WHITE, true);
        part(faces, frame, outfit, outfit.skin, 64, 64, 40, 32, armWidth, 12, 4, -4 - armWidth / 2f, 24, 0, 0.5f,
                -swing * 0.5f, 0, WHITE, true);
        part(faces, frame, outfit, outfit.skin, 64, 64, 48, 48, armWidth, 12, 4, 4 + armWidth / 2f, 24, 0, 0.5f,
                swing * 0.5f, 0, WHITE, true);
        part(faces, frame, outfit, outfit.skin, 64, 64, 16, 32, 8, 12, 4, 0, 24, 0, 0.5f, 0, 0, WHITE, true);
        part(faces, frame, outfit, outfit.skin, 64, 64, 32, 0, 8, 8, 8, 0, 32, 0, 0.5f, 0, 0, WHITE, true);
        // armadura
        if (outfit.legs != null) {
            armorLayer(faces, frame, outfit, outfit.legs, 0.6f, true, armWidth, swing);
        }
        if (outfit.feet != null) {
            armorLayer(faces, frame, outfit, outfit.feet, 0.7f, false, armWidth, swing);
        }
        if (outfit.chest != null) {
            armorLayer(faces, frame, outfit, outfit.chest, 1f, false, armWidth, swing);
        }
        if (outfit.head != null) {
            armorLayer(faces, frame, outfit, outfit.head, 1f, false, armWidth, swing);
        }
        // traços da raça: o desenho de trás vai atrás da cabeça e o da frente em frente ao rosto
        if (outfit.look != null) {
            flat(faces, frame, Identifier.fromNamespaceAndPath(UcdmRpg.MOD_ID,
                    "textures/gui/character/" + outfit.look + "_back.png"), -4.9f, true);
            flat(faces, frame, Identifier.fromNamespaceAndPath(UcdmRpg.MOD_ID,
                    "textures/gui/character/" + outfit.look + "_front.png"), 4.9f, false);
        }

        faces.sort(Comparator.comparingDouble(Face::depth));
        var state = ((kmod.com.ucdmrpg.client.mixin.GuiGraphicsAccessor) g).ucdmrpg$renderState();
        for (Face face : faces) {
            Textured quad = Textured.of(new Matrix3x2f(g.pose()), face);
            if (quad != null) {
                state.addGuiElement(quad);
            }
        }
        // as mãos, para pôr itens
        float[] hand = frame.project(-4 - armWidth / 2f, 12, 1.5f, -swing * 0.5f);
        float[] off = frame.project(4 + armWidth / 2f, 12, 1.5f, swing * 0.5f);
        return new Anchors(hand[0], hand[1], off[0], off[1]);
    }

    /** a projeção do boneco: giro, inclinação para ver o topo, escala e posição na tela. */
    private record Frame(float cx, float baseY, float scale, float cy, float sy, float cp, float sp) {
        /** (x, y, z) do modelo, com o giro do corpo, para a tela; devolve {x, y, profundidade}. */
        float[] project(float x, float y, float z, float swing) {
            // balanço em volta do ombro (o pivô é o ponto de cima da peça, y já em y de baixo)
            float rx = x * cy + z * sy;
            float rz = -x * sy + z * cy;
            float ry = y;
            float py = ry * cp - rz * sp;
            float pz = ry * sp + rz * cp;
            return new float[]{cx + rx * scale, baseY - py * scale, pz};
        }
    }

    private static final float[][] SIDES = {
            // normal, e os cantos (a partir do canto de cima à esquerda visto de fora), em unidades de meia-caixa
            {0, 0, 1, /**/ -1, 1, 1, 1, 1, 1, 1, -1, 1, -1, -1, 1},   // frente
            {0, 0, -1, /**/ 1, 1, -1, -1, 1, -1, -1, -1, -1, 1, -1, -1}, // trás
            {-1, 0, 0, /**/ -1, 1, -1, -1, 1, 1, -1, -1, 1, -1, -1, -1}, // direita do boneco (esquerda da tela)
            {1, 0, 0, /**/ 1, 1, 1, 1, 1, -1, 1, -1, -1, 1, -1, 1},   // esquerda do boneco
            {0, 1, 0, /**/ -1, 1, -1, 1, 1, -1, 1, 1, 1, -1, 1, 1},   // topo
    };

    /** a região de textura de cada lado: u, v de início e largura, altura (em pixels). */
    private static float[][] regions(int u, int v, int w, int h, int d) {
        return new float[][]{
                {u + d, v + d, w, h},          // frente
                {u + d + w + d, v + d, w, h},  // trás
                {u, v + d, d, h},              // direita
                {u + d + w, v + d, d, h},      // esquerda
                {u + d, v, w, d},              // topo
        };
    }

    /**
     * Uma caixa do corpo. (px, py, pz) é o pivô (ombro ou quadril: o topo da peça, y de baixo para cima); a peça gira
     * em volta dele no eixo x por {@code swing} radianos, e {@code grow} engorda a caixa.
     */
    private static void part(List<Face> out, Frame f, Outfit outfit, Identifier texture, int tw, int th, int u, int v,
                             int w, int h, int d, float px, float topY, float pz, float grow, float swing, int unused,
                             int color, boolean overlay) {
        box(out, f, texture, tw, th, u, v, w, h, d, px, topY, pz, grow, swing, color);
    }

    private static void box(List<Face> out, Frame f, Identifier texture, int tw, int th, int u, int v, int w, int h,
                            int d, float px, float topY, float pz, float grow, float swing, int color) {
        float hw = w / 2f + grow;
        float hh = h / 2f + grow;
        float hd = d / 2f + grow;
        // centro da caixa em relação ao pivô: a caixa pende para baixo do pivô quando é braço ou perna
        float mid = -h / 2f;
        float cs = Mth.cos(swing);
        float ss = Mth.sin(swing);
        float[][] regions = regions(u, v, w, h, d);
        for (int side = 0; side < SIDES.length; side++) {
            float[] s = SIDES[side];
            float[] xy = new float[8];
            float depth = 0;
            for (int c = 0; c < 4; c++) {
                float x = px + s[3 + c * 3] * hw;
                float y = mid + s[4 + c * 3] * hh;
                float z = pz + s[5 + c * 3] * hd;
                // balanço no ombro/quadril
                float by = y * cs - z * ss;
                float bz = y * ss + z * cs;
                float[] p = f.project(x, topY + by, bz, 0);
                xy[c * 2] = p[0];
                xy[c * 2 + 1] = p[1];
                depth += p[2] / 4;
            }
            // visível só se a normal aponta para a câmera
            float nx = s[0];
            float ny = s[1] * cs - s[2] * ss;
            float nz0 = s[1] * ss + s[2] * cs;
            float rz = -nx * f.sy + nz0 * f.cy;
            float facing = ny * f.sp + rz * f.cp;
            if (facing <= 0.02f) {
                continue;
            }
            float[] r = regions[side];
            float u0 = r[0] / tw;
            float v0 = r[1] / th;
            float u1 = (r[0] + r[2]) / tw;
            float v1 = (r[1] + r[3]) / th;
            float[] uv = {u0, v0, u1, v0, u1, v1, u0, v1};
            float light = 0.6f + 0.4f * Mth.clamp(facing, 0, 1);
            out.add(new Face(depth, texture, xy, uv, shade(color, light)));
        }
    }

    private static int shade(int argb, float k) {
        int r = Math.round((argb >> 16 & 255) * k);
        int g = Math.round((argb >> 8 & 255) * k);
        int b = Math.round((argb & 255) * k);
        return (argb & 0xFF000000) | r << 16 | g << 8 | b;
    }

    private static void armorLayer(List<Face> out, Frame f, Outfit outfit, Doll.Armor armor, float grow, boolean legsPart,
                                   int armWidth, float swing) {
        for (int pass = 0; pass < 2; pass++) {
            Identifier texture = pass == 0 ? armor.texture : armor.overlay;
            if (texture == null) {
                continue;
            }
            int tint = pass == 0 ? armor.tint | 0xFF000000 : WHITE;
            if (armor == outfit.head) {
                box(out, f, texture, 64, 32, 0, 0, 8, 8, 8, 0, 32, 0, 1f, 0, tint);
            } else if (armor == outfit.chest) {
                box(out, f, texture, 64, 32, 16, 16, 8, 12, 4, 0, 24, 0, 1f, 0, tint);
                box(out, f, texture, 64, 32, 40, 16, armWidth, 12, 4, -4 - armWidth / 2f, 24, 0, 1f, -swing * 0.5f, tint);
                box(out, f, texture, 64, 32, 40, 16, armWidth, 12, 4, 4 + armWidth / 2f, 24, 0, 1f, swing * 0.5f, tint);
            } else if (armor == outfit.legs) {
                box(out, f, texture, 64, 32, 16, 16, 8, 12, 4, 0, 24, 0, grow, 0, tint);
                box(out, f, texture, 64, 32, 0, 16, 4, 12, 4, -2, 12, 0, grow, swing * 0.5f, tint);
                box(out, f, texture, 64, 32, 0, 16, 4, 12, 4, 2, 12, 0, grow, -swing * 0.5f, tint);
            } else {
                box(out, f, texture, 64, 32, 0, 16, 4, 12, 4, -2, 12, 0, 1f, swing * 0.5f, tint);
                box(out, f, texture, 64, 32, 0, 16, 4, 12, 4, 2, 12, 0, 1f, -swing * 0.5f, tint);
            }
        }
    }

    /** uma camada 32x32 de traços da raça, num plano na frente ou atrás da cabeça. */
    private static void flat(List<Face> out, Frame f, Identifier texture, float z, boolean back) {
        // a imagem tem 16 unidades de lado; o rosto (8 de largura) começa em (8, 11) pixels
        float left = -8f;
        float right = 8f;
        float top = 32 + 5.5f;
        float bottom = top - 16;
        float[] c = {left, top, right, top, right, bottom, left, bottom};
        float[] xy = new float[8];
        float depth = 0;
        for (int i = 0; i < 4; i++) {
            float x = back ? -c[i * 2] : c[i * 2];
            float[] p = f.project(x, c[i * 2 + 1] - 0f, z, 0);
            xy[i * 2] = p[0];
            xy[i * 2 + 1] = p[1];
            depth += p[2] / 4;
        }
        float[] uv = {0, 0, 1, 0, 1, 1, 0, 1};
        out.add(new Face(depth, texture, xy, uv, WHITE));
    }

    /** um quadrilátero com textura, desenhado de uma vez. */
    private record Textured(Matrix3x2f pose, GpuTextureView view, GpuSampler sampler, float[] xy, float[] uv, int color,
                            ScreenRectangle bounds) implements GuiElementRenderState {
        static Textured of(Matrix3x2f pose, Face face) {
            AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(face.texture);
            if (texture == null || texture.getTextureView() == null) {
                return null;
            }
            float[] xy = face.xy.clone();
            float[] uv = face.uv.clone();
            // o jogo só desenha um lado: garante o sentido dos vértices
            float cross = (xy[2] - xy[0]) * (xy[5] - xy[1]) - (xy[3] - xy[1]) * (xy[4] - xy[0]);
            if (cross > 0) {
                swap(xy, uv, 1, 3);
            }
            float minX = Float.MAX_VALUE;
            float minY = Float.MAX_VALUE;
            float maxX = -Float.MAX_VALUE;
            float maxY = -Float.MAX_VALUE;
            for (int i = 0; i < 8; i += 2) {
                minX = Math.min(minX, xy[i]);
                maxX = Math.max(maxX, xy[i]);
                minY = Math.min(minY, xy[i + 1]);
                maxY = Math.max(maxY, xy[i + 1]);
            }
            ScreenRectangle bounds = new ScreenRectangle(Mth.floor(minX), Mth.floor(minY),
                    Mth.ceil(maxX - minX) + 1, Mth.ceil(maxY - minY) + 1).transformAxisAligned(pose);
            return new Textured(pose, texture.getTextureView(), texture.getSampler(), xy, uv, face.color, bounds);
        }

        private static void swap(float[] xy, float[] uv, int a, int b) {
            for (int k = 0; k < 2; k++) {
                float t = xy[a * 2 + k];
                xy[a * 2 + k] = xy[b * 2 + k];
                xy[b * 2 + k] = t;
                t = uv[a * 2 + k];
                uv[a * 2 + k] = uv[b * 2 + k];
                uv[b * 2 + k] = t;
            }
        }

        @Override
        public void buildVertices(VertexConsumer consumer) {
            for (int i = 0; i < 4; i++) {
                consumer.addVertexWith2DPose(this.pose, this.xy[i * 2], this.xy[i * 2 + 1])
                        .setUv(this.uv[i * 2], this.uv[i * 2 + 1]).setColor(this.color);
            }
        }

        @Override
        public RenderPipeline pipeline() {
            return RenderPipelines.GUI_TEXTURED;
        }

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.singleTexture(this.view, this.sampler);
        }

        @Override
        public ScreenRectangle scissorArea() {
            return null;
        }
    }
}
