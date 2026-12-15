package kmod.com.ucdmrpg.test;

import com.mojang.serialization.JsonOps;
import kmod.com.ucdmrpg.character.CharacterSheet;
import kmod.com.ucdmrpg.character.Characters;
import kmod.com.ucdmrpg.cyber.Cyber;
import kmod.com.ucdmrpg.cyber.CyberPackets;
import kmod.com.ucdmrpg.cyber.Cyberware;
import kmod.com.ucdmrpg.cyber.Implant;
import kmod.com.ucdmrpg.cyber.ModCyber;
import kmod.com.ucdmrpg.progress.Progress;
import kmod.com.ucdmrpg.progress.Progression;
import kmod.com.ucdmrpg.skill.Skill;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** O ciber-humano: sem habilidade por nível, implantes pela clínica, carga neural e ciberpsicose. */
public class CyberGameTests {
    @GameTest
    public void carga(GameTestHelper context) {
        Cyber cyber = Cyber.EMPTY.with(Implant.OVERLOAD);
        check(context, cyber.at(0) == Implant.OVERLOAD && cyber.at(1) == null, "implante na tecla errada");
        check(context, cyber.withLoad(20, 100).stage(100) == 0 && cyber.withLoad(60, 100).stage(100) == 1
                && cyber.withLoad(80, 100).stage(100) == 2 && cyber.withLoad(100, 100).stage(100) == 3, "estágios");
        Cyber crazy = cyber.withLoad(500, 100);
        check(context, crazy.psychotic() && Math.abs(crazy.load() - 120) < 0.01f, "limite da carga");
        check(context, crazy.withLoad(80, 100).psychotic() && !crazy.withLoad(60, 100).psychotic(),
                "a psicose só passa abaixo de 70%");
        Cyber saved = Cyber.CODEC.parse(JsonOps.INSTANCE,
                Cyber.CODEC.encodeStart(JsonOps.INSTANCE, crazy).getOrThrow()).getOrThrow();
        check(context, saved.equals(crazy), "implantes não são salvos");
        context.succeed();
    }

    @GameTest
    public void clinica(GameTestHelper context) {
        ServerPlayer player = context.makeMockServerPlayerInLevel();
        CharacterSheet sheet = new CharacterSheet("cyberhuman", "fighter", "hero", "village", "");
        player.setAttached(Characters.SHEET, sheet);
        player.setAttached(Progression.PROGRESS, Progress.EMPTY.withTp(100000));
        check(context, !Progression.unlock(player, 0), "ciber-humano liberou habilidade por nível");
        check(context, Skill.of(player, sheet, 0) == null, "começou com habilidade");

        check(context, !Cyberware.clinic(player, null, CyberPackets.BUY, Implant.OVERLOAD), "comprou sem esmeralda");
        player.getInventory().add(new ItemStack(Items.EMERALD, 20));
        check(context, !Cyberware.clinic(player, null, CyberPackets.OPERATE, Implant.OVERLOAD), "operou sem a peça");
        check(context, Cyberware.clinic(player, null, CyberPackets.BUY, Implant.OVERLOAD), "não comprou");
        check(context, Cyberware.count(player, Items.EMERALD) == 20 - Implant.OVERLOAD.price, "preço errado");
        check(context, Cyberware.clinic(player, null, CyberPackets.OPERATE, Implant.OVERLOAD), "não operou");
        check(context, Cyberware.count(player, ModCyber.item(Implant.OVERLOAD)) == 0, "a peça não foi usada");
        check(context, Skill.of(player, sheet, 0) == Skill.OVERLOAD, "o implante não deu o poder");

        Cyberware.strain(player, 500);
        check(context, Cyberware.of(player).psychotic(), "não surtou");
        check(context, Cyberware.clinic(player, null, CyberPackets.TREAT, Implant.OVERLOAD), "não tratou");
        check(context, Cyberware.of(player).load() == 0 && !Cyberware.of(player).psychotic(), "tratamento sem efeito");
        player.discard();
        context.succeed();
    }

    private static void check(GameTestHelper context, boolean ok, String message) {
        context.assertTrue(ok, Component.literal(message));
    }
}
