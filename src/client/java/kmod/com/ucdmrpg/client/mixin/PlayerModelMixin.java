package kmod.com.ucdmrpg.client.mixin;

import kmod.com.ucdmrpg.client.anim.PlayerAnims;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Aplica o quadro da animação depois da pose normal do jogo. */
@Mixin(PlayerModel.class)
public class PlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void ucdmrpg$pose(AvatarRenderState state, CallbackInfo ci) {
        PlayerAnims.Frame frame = ((FabricRenderState) state).getData(PlayerAnims.FRAME);
        if (frame != null) {
            PlayerAnims.apply((PlayerModel) (Object) this, frame);
        }
    }
}
