package kmod.com.ucdmrpg.test;

import kmod.com.ucdmrpg.UcdmRpg;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;

/** Teste mínimo: o mod e o GeckoLib carregaram no servidor. */
public class SetupGameTests {
    @GameTest
    public void modCarregado(GameTestHelper context) {
        context.assertTrue(FabricLoader.getInstance().isModLoaded(UcdmRpg.MOD_ID), Component.literal("mod não carregou"));
        context.assertTrue(FabricLoader.getInstance().isModLoaded("geckolib"), Component.literal("GeckoLib não carregou"));
        context.succeed();
    }
}
