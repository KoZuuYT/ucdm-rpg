package kmod.com.ucdmrpg.client.mixin;

import kmod.com.ucdmrpg.client.menu.MenuTransition;
import kmod.com.ucdmrpg.client.menu.UcdmTitleScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sempre que o jogo for abrir o menu principal vanilla, abre o menu do UCDM no lugar. */
@Mixin(Gui.class)
public class GuiMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void ucdmrpg$trocaDeTela(Screen screen, CallbackInfo ci) {
        Gui gui = (Gui) (Object) this;
        boolean vanillaTitle = screen != null && screen.getClass() == TitleScreen.class;
        // setScreen(null) sem mundo carregado também vira o menu principal
        boolean noWorld = screen == null && this.minecraft.level == null;
        if ((vanillaTitle || noWorld) && !this.minecraft.isDemo()) {
            gui.setScreen(new UcdmTitleScreen());
            ci.cancel();
        } else if (MenuTransition.intercept(gui.screen(), screen)) {
            ci.cancel();
        }
    }
}
