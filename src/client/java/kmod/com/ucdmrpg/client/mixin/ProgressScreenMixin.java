package kmod.com.ucdmrpg.client.mixin;

import kmod.com.ucdmrpg.client.menu.LoadingProgress;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Telas de progresso genéricas (salvando, convertendo...). */
@Mixin(ProgressScreen.class)
public class ProgressScreenMixin implements LoadingProgress {
    @Shadow
    private Component header;

    @Shadow
    private Component stage;

    @Shadow
    private int progress;

    @Override
    public String ucdmrpg$title() {
        Component text = this.stage != null ? this.stage : this.header;
        return text == null ? "" : text.getString();
    }

    @Override
    public float ucdmrpg$progress() {
        return this.progress > 0 ? this.progress / 100f : -1;
    }
}
