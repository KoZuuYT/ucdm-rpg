package kmod.com.ucdmrpg.client.mixin;

import kmod.com.ucdmrpg.client.cyber.CyberClient;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** A visão falhando da ciberpsicose: pede o efeito de tela junto dos do jogo. */
@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Shadow
    @Final
    private List<Identifier> requestedPostEffects;

    @Inject(method = "update", at = @At("TAIL"))
    private void ucdmrpg$glitch(CallbackInfo ci) {
        Identifier effect = CyberClient.postEffect();
        if (effect != null) {
            this.requestedPostEffects.add(effect);
        }
    }
}
