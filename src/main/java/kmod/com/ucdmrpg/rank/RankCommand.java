package kmod.com.ucdmrpg.rank;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * {@code /ucdm ranque <nome>}: muda o próprio ranque (precisa de comandos liberados). Provisório, até a progressão
 * do personagem existir.
 */
public final class RankCommand {
    private RankCommand() {
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> {
            var rankNode = Commands.literal("ranque");
            for (Rank rank : Rank.values()) {
                rankNode.then(Commands.literal(rank.id()).executes(context -> set(context.getSource(), rank)));
            }
            dispatcher.register(Commands.literal("ucdm")
                    .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                    .then(rankNode));
        });
    }

    private static int set(CommandSourceStack source, Rank rank)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!RankStore.write(source.getServer().getWorldPath(LevelResource.ROOT), player.getUUID(), rank)) {
            source.sendFailure(Component.translatable("command.ucdmrpg.rank_failed"));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("command.ucdmrpg.rank_set",
                Component.translatable(rank.translationKey())), false);
        return 1;
    }
}
