package kmod.com.ucdmrpg.client.mixin;

import kmod.com.ucdmrpg.client.cutscene.Cutscene;
import kmod.com.ucdmrpg.client.vfx.Impact;
import kmod.com.ucdmrpg.client.vfx.Vfx;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A câmera da cutscene e o tremor dos golpes fortes (o tremor respeita a opção "Efeitos de tela"). */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private float xRot;
    @Shadow
    private float yRot;

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void ucdmrpg$fov(float partialTick, CallbackInfoReturnable<Float> cir) {
        if (Cutscene.active()) {
            cir.setReturnValue(cir.getReturnValueF() * Cutscene.fov());
        } else {
            cir.setReturnValue(cir.getReturnValueF() * Impact.fov());
        }
    }

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void ucdmrpg$shake(float partialTick, CallbackInfo ci) {
        Cutscene.View view = Cutscene.view(partialTick);
        if (view != null) {
            setPosition(view.position());
            setRotation(view.yaw(), view.pitch());
        }
        setRotation(this.yRot + Impact.kickYaw(), this.xRot + Impact.kickPitch());
        float shake = Vfx.shake() * Minecraft.getInstance().options.screenEffectScale().get().floatValue();
        if (shake > 0) {
            double t = (System.nanoTime() / 1_000_000L) % 100_000 / 1000.0;
            setRotation(this.yRot + (float) (Math.sin(t * 71) * shake * 1.6),
                    this.xRot + (float) (Math.sin(t * 93 + 1) * shake * 1.3));
        }
    }
}
