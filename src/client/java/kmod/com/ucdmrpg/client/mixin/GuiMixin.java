package kmod.com.ucdmrpg.client.mixin;

import kmod.com.ucdmrpg.client.menu.UcdmTitleScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Sempre que o jogo for abrir o menu principal vanilla, abre o menu do UCDM no lugar. */
@Mixin(Gui.class)
public class GuiMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen ucdmrpg$menuPrincipal(Screen screen) {
        boolean vanillaTitle = screen != null && screen.getClass() == TitleScreen.class;
        // setScreen(null) sem mundo carregado também vira o menu principal
        boolean noWorld = screen == null && this.minecraft.level == null;
        if ((vanillaTitle || noWorld) && !this.minecraft.isDemo()) {
            return new UcdmTitleScreen();
        }
        return screen;
    }
}
