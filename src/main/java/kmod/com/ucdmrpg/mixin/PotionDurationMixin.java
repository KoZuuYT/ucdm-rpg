package kmod.com.ucdmrpg.mixin;

import kmod.com.ucdmrpg.character.Characters;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Origem "laboratório": as poções boas duram 25% mais (os efeitos do próprio mod não contam). */
@Mixin(LivingEntity.class)
public class PotionDurationMixin {
    @ModifyVariable(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
            at = @At("HEAD"), argsOnly = true)
    private MobEffectInstance ucdmrpg$lab(MobEffectInstance effect, MobEffectInstance original, Entity source) {
        if ((Object) this instanceof ServerPlayer player && !effect.isAmbient() && effect.isVisible()
                && !effect.isInfiniteDuration() && effect.getEffect().value().getCategory() == MobEffectCategory.BENEFICIAL
                && Characters.has(player) && player.getAttached(Characters.SHEET).origin().equals("lab")) {
            return new MobEffectInstance(effect.getEffect(), effect.getDuration() * 5 / 4, effect.getAmplifier(),
                    false, true, effect.showIcon());
        }
        return effect;
    }
}
