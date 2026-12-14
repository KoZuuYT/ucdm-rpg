package kmod.com.ucdmrpg.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import kmod.com.ucdmrpg.client.anim.PlayerAnims;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Anota no estado de desenho do jogador o movimento que ele está fazendo, e gira o corpo inteiro quando preciso. */
@Mixin(AvatarRenderer.class)
public class AvatarRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
            at = @At("TAIL"))
    private void ucdmrpg$extract(Avatar avatar, AvatarRenderState state, float partialTick, CallbackInfo ci) {
        ((FabricRenderState) state).setData(PlayerAnims.FRAME, PlayerAnims.frame(avatar.getId(), partialTick));
    }

    @Inject(method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V",
            at = @At("TAIL"))
    private void ucdmrpg$root(AvatarRenderState state, PoseStack pose, float bodyRot, float scale, CallbackInfo ci) {
        PlayerAnims.Frame frame = ((FabricRenderState) state).getData(PlayerAnims.FRAME);
        if (frame != null) {
            PlayerAnims.applyRoot(pose, frame);
        }
    }
}
