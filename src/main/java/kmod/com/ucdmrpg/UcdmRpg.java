package kmod.com.ucdmrpg;

import kmod.com.ucdmrpg.character.Characters;
import kmod.com.ucdmrpg.progress.Progression;
import kmod.com.ucdmrpg.rank.RankCommand;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Ponto de entrada do mod (servidor e cliente). */
public class UcdmRpg implements ModInitializer {
    public static final String MOD_ID = "ucdmrpg";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        RankCommand.register();
        Characters.register();
        Progression.register();
        LOGGER.info("UCDM RPG carregado");
    }

    /** Id no namespace do mod. */
    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
