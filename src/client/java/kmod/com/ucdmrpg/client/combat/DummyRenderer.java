package kmod.com.ucdmrpg.client.combat;

import com.mojang.blaze3d.vertex.PoseStack;
import kmod.com.ucdmrpg.UcdmRpg;
import kmod.com.ucdmrpg.client.anim.PlayerAnims;
import kmod.com.ucdmrpg.combat.TrainingDummy;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;

/** O boneco de treino usa o corpo do jogador, para fazer as mesmas poses de luta (pele provisória). */
public class DummyRenderer extends HumanoidMobRenderer<TrainingDummy, HumanoidRenderState,
        HumanoidModel<HumanoidRenderState>> {
    private static final Identifier SKIN = UcdmRpg.id("textures/entity/training_dummy.png");

    private static final class Model extends HumanoidModel<HumanoidRenderState> {
        private Model(ModelPart root) {
            super(root);
        }

        @Override
        public void setupAnim(HumanoidRenderState state) {
            super.setupAnim(state);
            PlayerAnims.Frame frame = ((FabricRenderState) state).getData(PlayerAnims.FRAME);
            if (frame != null) {
                PlayerAnims.apply(this, frame);
            }
        }
    }

    public DummyRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(ModelLayers.PLAYER)), 0.5f);
    }

    @Override
    public HumanoidRenderState createRenderState() {
        return new HumanoidRenderState();
    }

    @Override
    public void extractRenderState(TrainingDummy dummy, HumanoidRenderState state, float partialTick) {
        super.extractRenderState(dummy, state, partialTick);
        ((FabricRenderState) state).setData(PlayerAnims.FRAME, PlayerAnims.frame(dummy.getId(), partialTick));
    }

    @Override
    protected void setupRotations(HumanoidRenderState state, PoseStack pose, float bodyRot, float scale) {
        super.setupRotations(state, pose, bodyRot, scale);
        PlayerAnims.Frame frame = ((FabricRenderState) state).getData(PlayerAnims.FRAME);
        if (frame != null) {
            PlayerAnims.applyRoot(pose, frame);
        }
    }

    @Override
    public Identifier getTextureLocation(HumanoidRenderState state) {
        return SKIN;
    }
}
