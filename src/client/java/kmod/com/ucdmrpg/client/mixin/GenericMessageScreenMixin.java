package kmod.com.ucdmrpg.client.mixin;

import kmod.com.ucdmrpg.client.menu.LoadingProgress;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;

/** Avisos de espera ("preparando a criação do mundo", "salvando o mundo"...). */
@Mixin(GenericMessageScreen.class)
public abstract class GenericMessageScreenMixin extends Screen implements LoadingProgress {
    private GenericMessageScreenMixin(Component title) {
        super(title);
    }

    @Override
    public String ucdmrpg$title() {
        return this.title.getString();
    }

    @Override
    public float ucdmrpg$progress() {
        return -1;
    }
}
