package kmod.com.ucdmrpg.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import kmod.com.ucdmrpg.client.anim.PlayerAnims;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Na primeira pessoa, a mão e a arma fazem o mesmo movimento do golpe. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public class FirstPersonAnimMixin {
    @Inject(method = "submitArmWithItem", at = @At("HEAD"))
    private void ucdmrpg$before(PlayerRenderState player, FirstPersonHandsAndItemsRenderState state, float a, float b,
                                InteractionHand hand, float c, ItemStack stack, float d, PoseStack pose,
                                SubmitNodeCollector collector, int light, CallbackInfo ci) {
        pose.pushPose();
        var local = Minecraft.getInstance().player;
        if (local != null && hand == InteractionHand.MAIN_HAND) {
            PlayerAnims.Frame frame = PlayerAnims.frame(local.getId(),
                    Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true));
            if (frame != null) {
                PlayerAnims.applyHand(pose, frame);
            }
        }
    }

    @Inject(method = "submitArmWithItem", at = @At("RETURN"))
    private void ucdmrpg$after(PlayerRenderState player, FirstPersonHandsAndItemsRenderState state, float a, float b,
                               InteractionHand hand, float c, ItemStack stack, float d, PoseStack pose,
                               SubmitNodeCollector collector, int light, CallbackInfo ci) {
        pose.popPose();
    }
}
