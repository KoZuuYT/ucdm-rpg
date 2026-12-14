package kmod.com.ucdmrpg.client.vfx;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import kmod.com.ucdmrpg.UcdmRpg;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;

import java.util.Locale;

/**
 * Um tipo de desenho para cada forma do shader de efeitos (transparente, sem escrever profundidade). O 26.3 usa
 * profundidade invertida: o teste que deixa passar o que está na frente é "maior ou igual".
 */
public final class VfxTypes {
    public enum Shape {
        ARC, RING, ORB, BURST, FLAME, SHIELD, BOLT, STREAK, SOLID, HEX,
        BEAM, WAVE, BUBBLE, HAND, SIGIL, CLAW;

        private RenderType type;

        public RenderType type() {
            if (this.type == null) {
                this.type = create(name());
            }
            return this.type;
        }
    }

    private VfxTypes() {
    }

    private static RenderType create(String shape) {
        String name = "vfx_" + shape.toLowerCase(Locale.ROOT);
        RenderPipeline pipeline = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
                .withLocation(UcdmRpg.id("pipeline/" + name))
                .withVertexShader(UcdmRpg.id("core/vfx"))
                .withFragmentShader(UcdmRpg.id("core/vfx"))
                .withShaderDefine("SHAPE_" + shape)
                .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
                .withPrimitiveTopology(PrimitiveTopology.QUADS)
                .withCull(false)
                .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
                .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
                .build();
        return RenderType.create(UcdmRpg.MOD_ID + "_" + name,
                RenderSetup.builder(pipeline).sortOnUpload().createRenderSetup());
    }
}
