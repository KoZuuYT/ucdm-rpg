package kmod.com.ucdmrpg.client.cyber;

import kmod.com.ucdmrpg.UcdmRpg;
import kmod.com.ucdmrpg.cyber.Ripperdoc;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;

/** O Doc usa o modelo do jogador com a pele própria (provisória, desenhada em código). */
public class RipperdocRenderer extends HumanoidMobRenderer<Ripperdoc, HumanoidRenderState,
        HumanoidModel<HumanoidRenderState>> {
    private static final Identifier SKIN = UcdmRpg.id("textures/entity/ripperdoc.png");

    public RipperdocRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5f);
    }

    @Override
    public HumanoidRenderState createRenderState() {
        return new HumanoidRenderState();
    }

    @Override
    public Identifier getTextureLocation(HumanoidRenderState state) {
        return SKIN;
    }
}
