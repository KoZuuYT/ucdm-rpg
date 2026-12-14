package kmod.com.ucdmrpg.client.mixin;

import kmod.com.ucdmrpg.client.menu.LoadingProgress;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.multiplayer.LevelLoadTracker;
import net.minecraft.client.resources.language.I18n;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Carregando o mundo. */
@Mixin(LevelLoadingScreen.class)
public class LevelLoadingScreenMixin implements LoadingProgress {
    @Shadow
    private LevelLoadTracker loadTracker;

    @Shadow
    private float smoothedProgress;

    @Override
    public String ucdmrpg$title() {
        return I18n.get("menu.ucdmrpg.loading_world");
    }

    @Override
    public float ucdmrpg$progress() {
        return this.loadTracker.hasProgress() ? this.smoothedProgress : -1;
    }
}
