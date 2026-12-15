package kmod.com.ucdmrpg.client.mixin;

import kmod.com.ucdmrpg.client.combat.CombatClient;
import kmod.com.ucdmrpg.client.combat.SkillBar;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Os cliques de luta, os números da barra de habilidades e o contorno da ecolocalização. */
@Mixin(Minecraft.class)
public class MinecraftCombatMixin {
    @Inject(method = "handleKeybinds", at = @At("HEAD"))
    private void ucdmrpg$skills(CallbackInfo ci) {
        SkillBar.numbers((Minecraft) (Object) this);
    }

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void ucdmrpg$attack(CallbackInfoReturnable<Boolean> cir) {
        if (CombatClient.attack()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void ucdmrpg$mine(boolean down, CallbackInfo ci) {
        if (CombatClient.holdingAttack()) {
            ci.cancel();
        }
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void ucdmrpg$use(CallbackInfo ci) {
        if (CombatClient.use()) {
            ci.cancel();
        }
    }

    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void ucdmrpg$reveal(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (CombatClient.glowing(entity)) {
            cir.setReturnValue(true);
        }
    }
}
