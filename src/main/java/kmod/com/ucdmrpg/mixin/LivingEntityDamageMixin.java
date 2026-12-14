package kmod.com.ucdmrpg.mixin;

import kmod.com.ucdmrpg.progress.Damage;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** O dano depois de armadura e encantamentos ainda passa pelas regras do personagem. */
@Mixin(LivingEntity.class)
public class LivingEntityDamageMixin {
    @Inject(method = "getDamageAfterMagicAbsorb", at = @At("RETURN"), cancellable = true)
    private void ucdmrpg$character(DamageSource source, float amount, CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(Damage.modify((LivingEntity) (Object) this, source, cir.getReturnValueF()));
    }
}
