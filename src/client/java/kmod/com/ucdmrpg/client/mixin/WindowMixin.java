package kmod.com.ucdmrpg.client.mixin;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A tela de mundos tem três colunas: diminui a escala da interface só nela, até tudo caber. */
@Mixin(Window.class)
public class WindowMixin {
    @Inject(method = "calculateScale", at = @At("RETURN"), cancellable = true)
    private void ucdmrpg$caber(int setting, boolean unicode, CallbackInfoReturnable<Integer> cir) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.gui == null || !(minecraft.gui.screen() instanceof CreateWorldScreen)) {
            return;
        }
        int width = ((Window) (Object) this).getWidth();
        int scale = cir.getReturnValue();
        while (scale > 2 && width / scale < 720) {
            scale--;
        }
        while (scale > 1 && width / scale < 640) {
            scale--;
        }
        cir.setReturnValue(scale);
    }
}
