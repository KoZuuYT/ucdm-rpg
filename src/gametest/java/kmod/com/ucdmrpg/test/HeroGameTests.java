package kmod.com.ucdmrpg.test;

import kmod.com.ucdmrpg.character.CharacterSheet;
import kmod.com.ucdmrpg.character.Characters;
import kmod.com.ucdmrpg.rank.HeroStore;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.nio.file.Files;
import java.nio.file.Path;

/** O herói que a tela de mundos mostra: o que é gravado, lido de volta e o que acontece sem registro. */
public class HeroGameTests {
    @GameTest
    public void heroi(GameTestHelper context) throws Exception {
        ServerPlayer player = context.makeMockServerPlayerInLevel();
        player.setAttached(Characters.SHEET, new CharacterSheet("beast", "fighter", "hero", "village", "horned"));
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        var hero = HeroStore.snapshot(player);
        check(context, hero.get("race").getAsString().equals("beast"), "raça não foi gravada");
        check(context, hero.get("variant").getAsString().equals("horned"), "sub-espécie não foi gravada");
        check(context, hero.getAsJsonObject("attributes").size() == 6, "faltam atributos");
        check(context, hero.getAsJsonArray("skills").size() == 6, "faltam espaços de habilidade");
        check(context, hero.getAsJsonObject("gear").getAsJsonObject("head").get("id").getAsString()
                .equals("minecraft:diamond_helmet"), "capacete não foi gravado");
        check(context, hero.getAsJsonObject("gear").has("main") && !hero.getAsJsonObject("gear").has("feet"),
                "equipamento errado");

        // sem herói gravado, a tela recebe null e mostra o aviso
        Path dir = Files.createTempDirectory("ucdm-hero");
        check(context, HeroStore.read(dir, player.getUUID()) == null, "inventou um herói");
        Files.createDirectories(dir.resolve("ucdmrpg"));
        Files.writeString(dir.resolve("ucdmrpg").resolve("heroes.json"),
                "{\"" + player.getUUID() + "\":" + hero + "}");
        var back = HeroStore.read(dir, player.getUUID());
        check(context, back != null && back.get("race").getAsString().equals("beast"), "não leu o herói gravado");
        // outra conta (offline, outro launcher) enxerga o último herói do mundo
        check(context, HeroStore.read(dir, java.util.UUID.randomUUID()) != null, "conta diferente ficou sem herói");
        context.succeed();
    }

    private static void check(GameTestHelper context, boolean ok, String message) {
        if (!ok) {
            context.fail(net.minecraft.network.chat.Component.literal(message));
        }
    }
}
