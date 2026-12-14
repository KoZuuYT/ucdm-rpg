package kmod.com.ucdmrpg.client.mixin;

import kmod.com.ucdmrpg.client.vfx.Vfx;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** O tremor dos golpes fortes. Respeita a opção do jogo "Efeitos de tela". */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private float xRot;
    @Shadow
    private float yRot;

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void ucdmrpg$shake(float partialTick, CallbackInfo ci) {
        float shake = Vfx.shake() * Minecraft.getInstance().options.screenEffectScale().get().floatValue();
        if (shake > 0) {
            double t = (System.nanoTime() / 1_000_000L) % 100_000 / 1000.0;
            setRotation(this.yRot + (float) (Math.sin(t * 71) * shake * 1.6),
                    this.xRot + (float) (Math.sin(t * 93 + 1) * shake * 1.3));
        }
    }
}
