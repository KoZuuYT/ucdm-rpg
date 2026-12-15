package kmod.com.ucdmrpg.client;

import kmod.com.ucdmrpg.client.character.CharacterClient;
import kmod.com.ucdmrpg.client.combat.CombatClient;
import kmod.com.ucdmrpg.client.cyber.CyberClient;
import kmod.com.ucdmrpg.client.cutscene.Cutscene;
import kmod.com.ucdmrpg.client.hud.RpgHud;
import kmod.com.ucdmrpg.client.vfx.FxParticle;
import kmod.com.ucdmrpg.client.vfx.Vfx;
import kmod.com.ucdmrpg.client.menu.MenuCapture;
import kmod.com.ucdmrpg.client.menu.MenuTransition;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.api.ClientModInitializer;

/** Ponto de entrada só do cliente: telas, HUD, teclas e render ficam aqui. */
public class UcdmRpgClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        MenuCapture.initIfRequested();
        CharacterClient.register();
        Keys.register();
        RpgHud.register();
        CombatClient.register();
        kmod.com.ucdmrpg.client.duel.DuelClient.register();
        CyberClient.register();
        Vfx.register();
        FxParticle.register();
        Cutscene.register();
        ClientTickEvents.END_CLIENT_TICK.register(MenuTransition::tick);
    }
}
