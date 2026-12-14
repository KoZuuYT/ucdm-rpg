package kmod.com.ucdmrpg.client.character;

import kmod.com.ucdmrpg.character.CharacterPackets;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Abre a criação de personagem quando o servidor pede, assim que não houver outra tela na frente. */
public final class CharacterClient {
    private static boolean needed;

    private CharacterClient() {
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(CharacterPackets.Open.TYPE, (payload, context) -> needed = true);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> needed = false);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // espera o carregamento terminar; se outra tela tomar o lugar, volta quando ela fechar
            if (needed && client.level != null && client.player != null && client.gui.screen() == null
                    && client.gui.overlay() == null) {
                client.gui.setScreen(new CharacterCreationScreen(() -> needed = false));
            }
        });
    }
}
