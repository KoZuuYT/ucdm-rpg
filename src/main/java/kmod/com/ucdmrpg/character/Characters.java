package kmod.com.ucdmrpg.character;

import kmod.com.ucdmrpg.UcdmRpg;
import kmod.com.ucdmrpg.cyber.Cyberware;
import kmod.com.ucdmrpg.progress.Progress;
import kmod.com.ucdmrpg.progress.Progression;
import kmod.com.ucdmrpg.skill.SkillTree;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Lado do servidor: guarda o personagem, pede a criação a quem não tem e confere o que o cliente mandou. */
public final class Characters {
    /** quanto tempo o jogador fica protegido enquanto cria o personagem. */
    private static final int PROTECTION_TICKS = 20 * 60 * 5;

    public static final AttachmentType<CharacterSheet> SHEET = AttachmentRegistry.create(UcdmRpg.id("character"),
            builder -> builder.persistent(CharacterSheet.CODEC).copyOnDeath()
                    .syncWith(CharacterSheet.STREAM_CODEC,
                            net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate.all()));

    private static final int ARRIVAL_TICKS = 20 * 10;
    private static final Map<UUID, Long> ARRIVING = new HashMap<>();

    private Characters() {
    }

    /** tem um personagem que ainda vale (um salvo com raça que saiu do mod precisa ser refeito). */
    public static boolean has(AttachmentTarget player) {
        CharacterSheet sheet = player.getAttached(SHEET);
        return sheet != null && sheet.isValid();
    }

    /** Aceita a escolha só se ela for válida e o jogador ainda não tiver personagem. */
    public static boolean choose(AttachmentTarget player, CharacterSheet sheet) {
        if (has(player) || !sheet.isValid()) {
            return false;
        }
        player.setAttached(SHEET, sheet);
        if (player instanceof ServerPlayer server) {
            // protege durante a cena de chegada
            ARRIVING.put(server.getUUID(), server.level().getGameTime() + ARRIVAL_TICKS);
        }
        return true;
    }

    private static void askIfNeeded(ServerPlayer player) {
        if (!has(player) && ServerPlayNetworking.canSend(player, CharacterPackets.Open.TYPE)) {
            ServerPlayNetworking.send(player, new CharacterPackets.Open());
        }
    }

    public static void register() {
        PayloadTypeRegistry.clientboundPlay().register(CharacterPackets.Open.TYPE, CharacterPackets.Open.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(CharacterPackets.Choose.TYPE, CharacterPackets.Choose.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(CharacterPackets.Choose.TYPE,
                (payload, context) -> choose(context.player(), payload.sheet()));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> askIfNeeded(handler.getPlayer()));

        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            Long until = ARRIVING.get(entity.getUUID());
            return until == null || entity.level().getGameTime() > until
                    || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !(entity instanceof ServerPlayer player)
                        || has(player)
                        || player.tickCount > PROTECTION_TICKS
                        || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                        || !ServerPlayNetworking.canSend(player, CharacterPackets.Open.TYPE));

        // /ucdm personagem refazer: apaga o próprio personagem e abre a criação de novo
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> dispatcher.register(
                Commands.literal("ucdm")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("personagem").then(Commands.literal("refazer").executes(context -> {
                            ServerPlayer player = context.getSource().getPlayerOrException();
                            player.removeAttached(SHEET);
                            player.removeAttached(Cyberware.CYBER);
                            // a árvore é da raça: os pontos gastos nela voltam
                            Progress progress = Progression.progress(player);
                            player.setAttached(Progression.PROGRESS,
                                    progress.withoutTree(SkillTree.spent(progress.tree())));
                            askIfNeeded(player);
                            context.getSource().sendSuccess(
                                    () -> Component.translatable("command.ucdmrpg.character_reset"), false);
                            return 1;
                        })))));
    }
}
