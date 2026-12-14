package kmod.com.ucdmrpg.client;

import kmod.com.ucdmrpg.client.menu.MenuCapture;
import net.fabricmc.api.ClientModInitializer;

/** Ponto de entrada só do cliente: telas, HUD, teclas e render ficam aqui. */
public class UcdmRpgClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        MenuCapture.initIfRequested();
    }
}
