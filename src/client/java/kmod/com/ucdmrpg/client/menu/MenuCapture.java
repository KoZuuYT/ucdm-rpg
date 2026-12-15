package kmod.com.ucdmrpg.client.menu;

import com.mojang.blaze3d.platform.InputConstants;
import kmod.com.ucdmrpg.UcdmRpg;
import kmod.com.ucdmrpg.character.Characters;
import kmod.com.ucdmrpg.combat.CombatPackets;
import kmod.com.ucdmrpg.combat.Fx;
import kmod.com.ucdmrpg.client.character.CharacterCreationScreen;
import kmod.com.ucdmrpg.client.progress.TrainingScreen;
import kmod.com.ucdmrpg.progress.Progression;
import kmod.com.ucdmrpg.menu.MenuArt;
import kmod.com.ucdmrpg.menu.MenuLayout;
import kmod.com.ucdmrpg.rank.Rank;
import kmod.com.ucdmrpg.rank.RankStore;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelResource;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Só para desenvolvimento: com a variável WW_MENU_CAPTURE=1 o jogo percorre o menu sozinho, tira prints
 * (run/screenshots/menu_*.png) e fecha. Sem a variável nada disto é ligado.
 */
public final class MenuCapture {
    /** espera a condição, depois mais {@code delay} segundos, e age. */
    private record Step(Predicate<Minecraft> ready, float delay, Consumer<Minecraft> action) {
    }

    private static final List<Step> STEPS = new ArrayList<>();
    private static long since;
    private static int next;

    private MenuCapture() {
    }

    public static void initIfRequested() {
        if (!"1".equals(System.getenv("WW_MENU_CAPTURE"))) {
            return;
        }
        if ("1".equals(System.getenv("WW_CYBER"))) {
            cyber();
        } else if ("1".equals(System.getenv("WW_WORLDS"))) {
            worlds();
        } else if ("1".equals(System.getenv("WW_FIGHT"))) {
            fight();
        } else if ("1".equals(System.getenv("WW_HUD"))) {
            hudAndDodge();
        } else if ("1".equals(System.getenv("WW_SKILLS"))) {
            skillsOnly();
        } else if ("1".equals(System.getenv("WW_CUTSCENE"))) {
            cutscenes();
        } else {
            script();
        }
        ClientTickEvents.END_CLIENT_TICK.register(MenuCapture::tick);
    }

    private static boolean onTitle(Minecraft mc) {
        return mc.gui.screen() instanceof UcdmTitleScreen && mc.gui.overlay() == null;
    }

    private static boolean onWorlds(Minecraft mc) {
        return mc.gui.screen() instanceof CreateWorldScreen && mc.gui.overlay() == null;
    }

    /** um clique de mouse de verdade na tela atual (coordenadas em pixels da janela). */
    private static void click(Minecraft mc, double x, double y) {
        int scale = mc.getWindow().getGuiScale();
        var event = new MouseButtonEvent(x / scale, y / scale,
                new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
        UcdmRpg.LOGGER.info("clique em {},{} aceito: {}", (int) x, (int) y, mc.gui.screen().mouseClicked(event, false));
    }

    /** põe o cursor em um ponto da janela (só para os prints: balões dependem do mouse parado em cima). */
    private static void mouse(Minecraft mc, double x, double y) {
        try {
            for (String[] field : new String[][]{{"xpos", "x"}, {"ypos", "y"}}) {
                var f = net.minecraft.client.MouseHandler.class.getDeclaredField(field[0]);
                f.setAccessible(true);
                f.setDouble(mc.mouseHandler, field[1].equals("x") ? x : y);
            }
        } catch (ReflectiveOperationException e) {
            UcdmRpg.LOGGER.warn("não deu para mover o cursor", e);
        }
    }

    private static void mouseDesign(Minecraft mc, float x, float y) {
        var l = MenuLayout.of(mc.getWindow().getWidth(), mc.getWindow().getHeight());
        mouse(mc, l.x(x), l.y(y));
    }

    /** clica na aba de número {@code index} da criação de mundo (Jogo, Mundo, Mais). */
    private static void tab(Minecraft mc, int index) {
        for (var child : mc.gui.screen().children()) {
            if (child instanceof net.minecraft.client.gui.components.tabs.TabNavigationBar bar) {
                var button = (net.minecraft.client.gui.components.AbstractWidget) bar.children().get(index);
                int scale = mc.getWindow().getGuiScale();
                click(mc, (button.getX() + button.getWidth() / 2.0) * scale,
                        (button.getY() + button.getHeight() / 2.0) * scale);
                return;
            }
        }
    }

    private static void single(Minecraft mc) {
        var l = ((UcdmTitleScreen) mc.gui.screen()).layout();
        click(mc, l.x(MenuArt.SINGLE.cx()), l.y(MenuArt.SINGLE.cy()));
    }

    private static void key(Minecraft mc, int key) {
        mc.gui.screen().keyPressed(new KeyEvent(key, 0, 0));
    }

    /** clica em um ponto dado nas medidas do desenho (3840x2160). */
    private static void clickDesign(Minecraft mc, float x, float y) {
        var l = MenuLayout.of(mc.getWindow().getWidth(), mc.getWindow().getHeight());
        click(mc, l.x(x), l.y(y));
    }

    private static void action(int kind, int arg) {
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new CombatPackets.Action(kind, arg));
    }

    /** WW_CUTSCENE=1: cria um mundo, confirma o personagem e passa pelas sete chegadas. */
    private static void cutscenes() {
        step(MenuCapture::onTitle, 7.5f, MenuCapture::single);
        step(MenuCapture::onWorlds, 1, mc -> key(mc, InputConstants.KEY_RETURN));
        step(mc -> mc.gui.screen() instanceof CharacterCreationScreen, 1, mc -> {
            for (int i = 0; i < 4; i++) {
                key(mc, InputConstants.KEY_RIGHT);
            }
            key(mc, InputConstants.KEY_RETURN);
        });
        step(mc -> mc.gui.screen() == null && kmod.com.ucdmrpg.client.cutscene.Cutscene.active(), 1.2f, mc -> {
        });
        String[][] races = {{"human", ""}, {"cyberhuman", ""}, {"demihuman", "fox"}, {"beast", "winged"},
                {"ondina", ""}, {"revenant", ""}, {"wardenborn", ""}};
        for (String[] race : races) {
            step(mc -> !kmod.com.ucdmrpg.client.cutscene.Cutscene.active(), 0.6f, mc -> {
                var server = mc.getSingleplayerServer();
                var id = mc.getUser().getProfileId();
                server.execute(() -> server.getPlayerList().getPlayer(id).setAttached(Characters.SHEET,
                        new kmod.com.ucdmrpg.character.CharacterSheet(race[0], "fighter", "hero", "village", race[1])));
            });
            step(mc -> true, 0.4f, mc -> kmod.com.ucdmrpg.client.cutscene.Cutscene.start());
            shot(1.0f, "k_" + race[0] + "_a");
            shot(1.7f, "k_" + race[0] + "_b");
            shot(1.7f, "k_" + race[0] + "_c");
        }
        step(mc -> !kmod.com.ucdmrpg.client.cutscene.Cutscene.active(), 1.5f, Minecraft::stop);
    }

    /** WW_HUD=1: mundo novo numa plataforma; HUD, barra de habilidades aberta e as esquivas de frente. */
    private static void hudAndDodge() {
        step(MenuCapture::onTitle, 7.5f, MenuCapture::single);
        step(MenuCapture::onWorlds, 1, mc -> key(mc, InputConstants.KEY_RETURN));
        step(mc -> mc.gui.screen() instanceof CharacterCreationScreen, 1, mc -> {
            for (int i = 0; i < 4; i++) {
                key(mc, InputConstants.KEY_RIGHT);
            }
            key(mc, InputConstants.KEY_RETURN);
        });
        step(mc -> mc.level != null && mc.gui.screen() == null && mc.getSingleplayerServer() != null
                && !kmod.com.ucdmrpg.client.cutscene.Cutscene.active(), 12, mc -> server(mc, online -> {
            var level = online.level();
            for (int dx = -10; dx <= 10; dx++) {
                for (int dz = -10; dz <= 10; dz++) {
                    level.setBlockAndUpdate(new net.minecraft.core.BlockPos(dx, 200, dz),
                            net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState());
                }
            }
            online.teleportTo(level, 0.5, 201, 0.5, java.util.Set.of(), 0, 10, true);
            online.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
            online.getInventory().setItem(1, new ItemStack(Items.BREAD, 12));
            Progression.gain(online, 3000);
            Progression.unlock(online, 0);
        }));
        shot(3f, "g1_hud");
        step(mc -> true, 0.3f, mc -> net.minecraft.client.KeyMapping.click(
                net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
                        .getBoundKeyOf(kmod.com.ucdmrpg.client.Keys.SKILL_BAR)));
        shot(0.6f, "g2_barra");
        for (int way = 2; way <= 3; way++) {
            int direction = way;
            step(mc -> true, 1.2f, mc -> {
                mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
                mc.player.setXRot(6);
                server(mc, online -> online.teleportTo(online.level(), 0.5, 201, 0.5, java.util.Set.of(), 0, 6, true));
            });
            step(mc -> true, 0.8f, mc -> action(CombatPackets.DODGE, direction));
            shot(0.2f, way == 2 ? "g3_esquiva_esquerda" : "g4_esquiva_direita");
        }
        step(mc -> true, 1, Minecraft::stop);
    }

    /** grava um herói de teste em todos os mundos salvos (equipamento variado, para ver o boneco). */
    private static void writeHeroes(Minecraft mc) {
        String json = "{\"" + mc.getUser().getProfileId() + "\":{\"name\":\"" + mc.getUser().getName()
                + "\",\"race\":\"beast\",\"class\":\"fighter\",\"archetype\":\"hero\",\"origin\":\"village\","
                + "\"variant\":\"horned\",\"level\":14,\"power\":1240,\"release\":50,\"attributes\":{\"strength\":18,"
                + "\"resistance\":12,\"vitality\":15,\"agility\":9,\"energy\":7,\"control\":6},\"skills\":[\"horn_charge\","
                + "\"beast_roar\",\"earth_splitter\",\"\",\"\",\"\"],\"gear\":{\"head\":{\"id\":\"minecraft:diamond_helmet\"},"
                + "\"chest\":{\"id\":\"minecraft:netherite_chestplate\"},\"legs\":{\"id\":\"minecraft:iron_leggings\"},"
                + "\"feet\":{\"id\":\"minecraft:leather_boots\",\"color\":12423214},\"main\":{\"id\":\"minecraft:diamond_sword\","
                + "\"glint\":true},\"off\":{\"id\":\"minecraft:shield\"}}}}";
        try (var dirs = java.nio.file.Files.list(mc.getLevelSource().getBaseDir())) {
            for (var dir : (Iterable<java.nio.file.Path>) dirs::iterator) {
                if (java.nio.file.Files.isDirectory(dir)) {
                    java.nio.file.Files.createDirectories(dir.resolve("ucdmrpg"));
                    java.nio.file.Files.writeString(dir.resolve("ucdmrpg").resolve("heroes.json"), json);
                }
            }
        } catch (java.io.IOException e) {
            UcdmRpg.LOGGER.warn("herói de teste", e);
        }
    }

    /** WW_WORLDS=1: a tela de mundos com o herói de teste, o changelog e a volta. */
    private static void worlds() {
        step(mc -> true, 0.1f, MenuCapture::writeHeroes);
        step(MenuCapture::onTitle, 7.5f, mc -> {
        });
        shot(0.3f, "w0_menu");
        step(mc -> true, 0.3f, mc -> {
            var l = ((UcdmTitleScreen) mc.gui.screen()).layout();
            click(mc, l.x(1920), l.size(100));
        });
        shot(0.07f, "w4_transicao");
        shot(0.06f, "w5_transicao");
        shot(1.6f, "w3_changelog");
        step(mc -> true, 0.2f, mc -> key(mc, InputConstants.KEY_ESCAPE));
        step(MenuCapture::onTitle, 1.2f, MenuCapture::single);
        shot(MenuCapture::onWorlds, 1.2f, "w1_mundos");
        shot(1.6f, "w2_mundos_giro");
        step(mc -> true, 1, Minecraft::stop);
    }

    /** WW_FIGHT=1: boneco de treino, trava de mira, peças de luta do HUD e as telas de duelo. */
    private static void fight() {
        step(MenuCapture::onTitle, 7.5f, MenuCapture::single);
        step(MenuCapture::onWorlds, 1, mc -> key(mc, InputConstants.KEY_RETURN));
        step(mc -> mc.gui.screen() instanceof CharacterCreationScreen, 1, mc -> {
            for (int i = 0; i < 4; i++) {
                key(mc, InputConstants.KEY_RIGHT);
            }
            key(mc, InputConstants.KEY_RETURN);
        });
        step(mc -> mc.level != null && mc.gui.screen() == null && mc.getSingleplayerServer() != null
                && !kmod.com.ucdmrpg.client.cutscene.Cutscene.active(), 12, mc -> server(mc, online -> {
            var level = online.level();
            for (int dx = -12; dx <= 12; dx++) {
                for (int dz = -12; dz <= 12; dz++) {
                    level.setBlockAndUpdate(new net.minecraft.core.BlockPos(dx, 200, dz),
                            net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState());
                }
            }
            online.teleportTo(level, 0.5, 201, 0.5, java.util.Set.of(), 0, 8, true);
            online.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
            Progression.gain(online, 3000);
            Progression.unlock(online, 0);
            kmod.com.ucdmrpg.combat.Combat.spawnDummy(online);
        }));
        shot(2f, "f1_boneco");
        step(mc -> true, 0.2f, mc -> kmod.com.ucdmrpg.client.combat.LockOn.toggle(mc));
        step(mc -> true, 0.4f, mc -> {
            var id = mc.player.getId();
            kmod.com.ucdmrpg.client.hud.CombatHud.status(new CombatPackets.Status(id, 0.42f, 0));
            kmod.com.ucdmrpg.client.hud.CombatHud.hits(new CombatPackets.Hits(id, 5, 38));
            kmod.com.ucdmrpg.client.hud.CombatHud.callout(CombatPackets.PERFECT_DODGE);
            kmod.com.ucdmrpg.client.hud.CombatHud.casting(new CombatPackets.Casting(id,
                    kmod.com.ucdmrpg.skill.Skill.WAR_CRY.ordinal(), 40));
            var up = mc.player.position().add(mc.player.getLookAngle().scale(3)).add(0, 1.6, 0);
            kmod.com.ucdmrpg.client.vfx.Impact.number(up.add(-0.7, 0, 0), 7, 0xFFFFFF);
            kmod.com.ucdmrpg.client.vfx.Impact.number(up.add(0.5, 0.3, 0), 24, 0xFFD66A);
        });
        shot(0.25f, "f2_hud");
        step(mc -> true, 0.9f, mc -> kmod.com.ucdmrpg.client.hud.CombatHud.callout(CombatPackets.BREAK));
        shot(0.25f, "f3_quebrada");
        step(mc -> true, 0.3f, mc -> {
            mc.gui.setScreen(new kmod.com.ucdmrpg.client.duel.DuelScreen(null));
        });
        shot(1.4f, "f4_duelo");
        step(mc -> true, 0.2f, mc -> {
            kmod.com.ucdmrpg.client.duel.DuelClient.invited("Ayla", kmod.com.ucdmrpg.combat.Duels.Rules.FAIR);
            mc.gui.setScreen(new kmod.com.ucdmrpg.client.duel.DuelInviteScreen());
        });
        shot(1.2f, "f5_convite");
        step(mc -> true, 0.2f, mc -> {
            mc.gui.setScreen(null);
            kmod.com.ucdmrpg.client.duel.DuelClient.state(new kmod.com.ucdmrpg.combat.Duels.State(
                    kmod.com.ucdmrpg.combat.Duels.COUNT, "Ayla", 1, 0, kmod.com.ucdmrpg.combat.Duels.Rules.FAIR, 40, -1));
        });
        shot(0.5f, "f6_contagem");
        step(mc -> true, 0.2f, mc -> kmod.com.ucdmrpg.client.duel.DuelClient.state(
                new kmod.com.ucdmrpg.combat.Duels.State(kmod.com.ucdmrpg.combat.Duels.ROUND_END, "Ayla", 2, 0,
                        kmod.com.ucdmrpg.combat.Duels.Rules.FAIR, 0, 1)));
        shot(0.6f, "f7_rodada");
        step(mc -> true, 0.3f, mc -> {
            kmod.com.ucdmrpg.client.duel.DuelClient.clear();
            kmod.com.ucdmrpg.client.combat.LockOn.clear();
            server(mc, online -> {
                for (var dummy : online.level().getEntitiesOfClass(kmod.com.ucdmrpg.combat.TrainingDummy.class,
                        online.getBoundingBox().inflate(12))) {
                    dummy.setMode(kmod.com.ucdmrpg.combat.TrainingDummy.Mode.ATTACK);
                }
            });
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
        });
        shot(2.6f, "f8_boneco_ataca");
        step(mc -> true, 1, Minecraft::stop);
    }

    /** WW_CYBER=1: um ciber-humano vai ao Doc, compra, opera, usa o implante e surta. */
    private static void cyber() {
        step(MenuCapture::onTitle, 7.5f, MenuCapture::single);
        step(MenuCapture::onWorlds, 1, mc -> key(mc, InputConstants.KEY_RETURN));
        step(mc -> mc.gui.screen() instanceof CharacterCreationScreen, 1, mc -> {
            for (int i = 0; i < 4; i++) {
                key(mc, InputConstants.KEY_RIGHT);
            }
            key(mc, InputConstants.KEY_RETURN);
        });
        step(mc -> mc.level != null && mc.gui.screen() == null && mc.getSingleplayerServer() != null
                && !kmod.com.ucdmrpg.client.cutscene.Cutscene.active(), 12, mc -> server(mc, online -> {
            var level = online.level();
            for (int dx = -14; dx <= 14; dx++) {
                for (int dz = -14; dz <= 14; dz++) {
                    level.setBlockAndUpdate(new net.minecraft.core.BlockPos(dx, 200, dz),
                            net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState());
                }
            }
            online.setAttached(Characters.SHEET, new kmod.com.ucdmrpg.character.CharacterSheet("cyberhuman",
                    "fighter", "hero", "village", ""));
            online.teleportTo(level, 0.5, 201, 0.5, java.util.Set.of(), 0, 6, true);
            online.getInventory().setItem(8, new ItemStack(Items.EMERALD, 64));
            kmod.com.ucdmrpg.cyber.Cyberware.spawnDoc(level, new net.minecraft.core.BlockPos(0, 201, 3));
        }));
        shot(2f, "y1_doc");
        step(mc -> true, 0.3f, mc -> {
            for (var entity : mc.level.entitiesForRendering()) {
                if (entity instanceof kmod.com.ucdmrpg.cyber.Ripperdoc) {
                    mc.gui.setScreen(new kmod.com.ucdmrpg.client.cyber.ClinicScreen(entity.getId(), null));
                }
            }
        });
        shot(1f, "y2_clinica");
        // compra e opera o primeiro implante
        step(mc -> true, 0.2f, mc -> clickDesign(mc, 890, 1440));
        step(mc -> true, 0.8f, mc -> clickDesign(mc, 890, 1440));
        shot(1.6f, "y3_cirurgia");
        shot(3f, "y4_online");
        step(mc -> true, 2.5f, mc -> mc.gui.setScreen(null));
        step(mc -> true, 0.3f, mc -> {
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
            action(CombatPackets.SKILL, 0);
        });
        shot(0.3f, "y5_implante");
        for (float load : new float[]{60, 85, 130}) {
            step(mc -> true, 0.5f, mc -> {
                mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
                server(mc, online -> {
                    var cyber = kmod.com.ucdmrpg.cyber.Cyberware.of(online);
                    online.setAttached(kmod.com.ucdmrpg.cyber.Cyberware.CYBER,
                            new kmod.com.ucdmrpg.cyber.Cyber(cyber.implants(), 0, false));
                    kmod.com.ucdmrpg.cyber.Cyberware.strain(online, load);
                });
            });
            for (int i = 0; i < 4; i++) {
                shot(load > 100 ? 2.2f : 1.3f, "z" + (int) load + "_" + i);
            }
        }
        step(mc -> true, 1, Minecraft::stop);
    }

    private static void script() {
        step(MenuCapture::onTitle, 7.5f, mc -> {
        });
        shot(0.3f, "1_menu");
        step(mc -> true, 0.3f, MenuCapture::single);
        shot(MenuCapture::onWorlds, 1.5f, "2_mundos_vazio");
        step(mc -> true, 0.3f, mc -> tab(mc, 1));
        shot(0.6f, "2b_aba_mundo");
        step(mc -> true, 0.3f, mc -> tab(mc, 2));
        shot(0.6f, "2c_aba_mais");
        step(mc -> true, 0.3f, mc -> tab(mc, 0));
        // Enter cria o mundo com as opções padrão
        step(mc -> true, 0.3f, mc -> mc.gui.screen().keyPressed(new KeyEvent(InputConstants.KEY_RETURN, 0, 0)));
        shot(0.4f, "3_carregando");
        // criação de personagem: um print de cada passo, escolhendo com as setas
        shot(mc -> mc.gui.screen() instanceof CharacterCreationScreen, 1.5f, "p1_raca");
        // passa por todas as raças com as setas, para conferir os retratos
        for (String race : new String[]{"cyberhuman", "demihuman", "beast", "ondina", "revenant", "wardenborn"}) {
            step(mc -> true, 0.1f, mc -> key(mc, InputConstants.KEY_DOWN));
            shot(1f, "p2_" + race);
        }
        // clique de mouse em Demi-Human, depois na sub-espécie Raposa e no botão Próximo
        step(mc -> true, 0.2f, mc -> clickDesign(mc, 650, 955));
        step(mc -> true, 0.6f, mc -> clickDesign(mc, 2260, 1660));
        shot(1f, "p2_demihuman_raposa");
        step(mc -> true, 0.1f, mc -> UcdmRpg.LOGGER.info("fps na criacao de personagem: {}", mc.getFps()));
        step(mc -> true, 0.2f, mc -> clickDesign(mc, 2350, 1875));
        step(mc -> true, 0.3f, mc -> mc.getWindow().setWindowed(1280, 720));
        step(mc -> true, 0.3f, Minecraft::resizeGui);
        shot(1.2f, "p3_classe");
        step(mc -> true, 0.2f, mc -> key(mc, InputConstants.KEY_DOWN));
        step(mc -> true, 0.2f, mc -> key(mc, InputConstants.KEY_DOWN));
        step(mc -> true, 0.2f, mc -> key(mc, InputConstants.KEY_RIGHT));
        shot(1.2f, "p4_arquetipo");
        step(mc -> true, 0.2f, mc -> key(mc, InputConstants.KEY_RIGHT));
        step(mc -> true, 0.2f, mc -> key(mc, InputConstants.KEY_RIGHT));
        shot(1.5f, "p5_ficha");
        step(mc -> true, 0.2f, mc -> key(mc, InputConstants.KEY_RETURN));
        shot(0.5f, "p6_confirmando");
        step(mc -> mc.level != null && mc.gui.screen() == null && mc.getSingleplayerServer() != null, 4, mc -> {
            var server = mc.getSingleplayerServer();
            var player = mc.getUser().getProfileId();
            server.execute(() -> {
                var online = server.getPlayerList().getPlayer(player);
                UcdmRpg.LOGGER.info("personagem salvo: {}", online == null ? null : online.getAttached(Characters.SHEET));
                RankStore.write(server.getWorldPath(LevelResource.ROOT), player, Rank.DIAMOND);
            });
        });
        step(mc -> true, 0.5f, mc -> {
            var server = mc.getSingleplayerServer();
            var player = mc.getUser().getProfileId();
            server.execute(() -> {
                var online = server.getPlayerList().getPlayer(player);
                Progression.gain(online, 400);
            });
        });
        step(mc -> true, 0.8f, mc -> mc.gui.setScreen(new TrainingScreen()));
        step(mc -> true, 0.8f, mc -> clickDesign(mc, 2800, 1795));
        step(mc -> true, 0.3f, mc -> clickDesign(mc, 3380, 565));
        step(mc -> true, 0.3f, mc -> clickDesign(mc, 3380, 565));
        shot(0.9f, "t1_treino");
        step(mc -> true, 0.2f, mc -> mouseDesign(mc, 800, 1010));
        shot(0.8f, "t2_balao_raca");
        step(mc -> true, 0.2f, mc -> mouseDesign(mc, 800, 1460));
        shot(0.8f, "t3_balao_origem");
        step(mc -> true, 0.2f, mc -> mouse(mc, 0, 0));
        step(mc -> true, 0.3f, mc -> mc.gui.setScreen(new kmod.com.ucdmrpg.client.progress.SkillTreeScreen(null)));
        shot(1.2f, "a1_arvore_vazia");
        step(mc -> true, 0.2f, mc -> server(mc, online -> Progression.gain(online, 6000)));
        step(mc -> true, 0.6f, mc -> server(mc, online -> {
            Progression.buy(online, kmod.com.ucdmrpg.character.Attribute.STRENGTH, 40);
            Progression.unlock(online, 0);
            Progression.unlock(online, 1);
            Progression.unlock(online, 3);
        }));
        shot(0.25f, "a2_arvore_compra");
        step(mc -> true, 1.2f, mc -> mouseDesign(mc, 2030, 1030));
        shot(0.8f, "a3_arvore_balao");
        step(mc -> true, 0.2f, mc -> mouseDesign(mc, 2920, 1180));
        shot(0.8f, "a4_arvore_balao_3");
        step(mc -> true, 0.2f, mc -> mouse(mc, 0, 0));
        step(mc -> true, 0.3f, mc -> mc.gui.setScreen(null));
        step(mc -> true, 0.3f, mc -> {
            var server = mc.getSingleplayerServer();
            var player = mc.getUser().getProfileId();
            server.execute(() -> {
                var online = server.getPlayerList().getPlayer(player);
                online.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
                online.getInventory().setItem(1, new ItemStack(Items.BOW));
                online.getInventory().setItem(2, new ItemStack(Items.BREAD, 12));
                online.hurtServer(online.level(), online.damageSources().magic(), 5);
                Progression.gain(online, 25);
            });
        });
        shot(0.5f, "h1_hud");
        shot(4f, "h2_hud");
        step(mc -> true, 0.3f, mc -> mc.gui.setScreen(new kmod.com.ucdmrpg.client.hud.HudEditorScreen()));
        shot(0.8f, "e1_editor");
        step(mc -> true, 0.2f, mc -> {
            var spot = kmod.com.ucdmrpg.client.hud.RpgHud.spot(kmod.com.ucdmrpg.client.hud.Piece.CARD);
            click(mc, spot.x(), spot.y());
            var screen = mc.gui.screen();
            int scale = mc.getWindow().getGuiScale();
            screen.mouseReleased(new MouseButtonEvent(spot.x() / scale, spot.y() / scale,
                    new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)));
            for (int i = 0; i < 4; i++) {
                screen.mouseScrolled(spot.x() / scale, spot.y() / scale, 0, 1);
            }
            var config = kmod.com.ucdmrpg.client.hud.HudConfig.current()
                    .of(kmod.com.ucdmrpg.client.hud.Piece.POWER);
            config.rotation = -15;
            config.y += 30;
        });
        shot(0.8f, "e2_editor_mexido");
        step(mc -> true, 0.2f, mc -> {
            kmod.com.ucdmrpg.client.hud.HudConfig.resetAll();
            mc.gui.setScreen(null);
        });
        step(mc -> true, 0.3f, mc -> {
            var server = mc.getSingleplayerServer();
            var id = mc.getUser().getProfileId();
            server.execute(() -> {
                var online = server.getPlayerList().getPlayer(id);
                var level = online.level();
                online.teleportTo(online.getX(), level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types
                        .MOTION_BLOCKING, online.getBlockX(), online.getBlockZ()) + 0.1, online.getZ());
                for (int i = -1; i <= 1; i++) {
                    var target = net.minecraft.world.entity.EntityTypes.HUSK.create(level,
                            net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                    var look = online.getLookAngle().multiply(1, 0, 1).normalize();
                    target.setPos(online.getX() + look.x * 2.5 - look.z * i, online.getY(),
                            online.getZ() + look.z * 2.5 + look.x * i);
                    target.setNoAi(true);
                    level.addFreshEntity(target);
                }
            });
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
        });
        step(mc -> true, 1.2f, mc -> action(CombatPackets.LIGHT, 0));
        shot(0.2f, "c1_golpe1");
        step(mc -> true, 0.3f, mc -> action(CombatPackets.LIGHT, 0));
        step(mc -> true, 0.55f, mc -> action(CombatPackets.LIGHT, 0));
        shot(0.35f, "c2_golpe3");
        step(mc -> true, 0.8f, mc -> action(CombatPackets.CHARGE, 0));
        shot(0.9f, "c5_carregando");
        step(mc -> true, 0.1f, mc -> action(CombatPackets.HEAVY, 0));
        shot(0.45f, "c6_forte");
        step(mc -> true, 1f, mc -> action(CombatPackets.DODGE, 2));
        shot(0.2f, "c7_esquiva");
        // palco no alto, para o terreno não esconder os efeitos
        step(mc -> true, 0.2f, mc -> {
            var server = mc.getSingleplayerServer();
            var id = mc.getUser().getProfileId();
            server.execute(() -> {
                var online = server.getPlayerList().getPlayer(id);
                var level = online.level();
                var base = net.minecraft.core.BlockPos.containing(online.getX(), 200, online.getZ());
                for (int dx = -12; dx <= 12; dx++) {
                    for (int dz = -12; dz <= 12; dz++) {
                        level.setBlockAndUpdate(base.offset(dx, 0, dz),
                                net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState());
                    }
                }
                online.teleportTo(base.getX() + 0.5, 201, base.getZ() + 0.5);
            });
        });
        step(mc -> true, 1.5f, mc -> {
            var p = mc.player;
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            p.setXRot(10);
            var look = p.getLookAngle().multiply(1, 0, 1).normalize();
            var front = p.position().add(look.scale(5));
            var side = look.cross(new net.minecraft.world.phys.Vec3(0, 1, 0));
            kmod.com.ucdmrpg.client.vfx.Vfx.local(Fx.SHOCKWAVE, 0, front, net.minecraft.world.phys.Vec3.ZERO,
                    0xE8D8B8, 3, 40);
            kmod.com.ucdmrpg.client.vfx.Vfx.local(Fx.ELECTRIC, 0, front.add(side.scale(-3)).add(0, 2.6, 0),
                    side.scale(6), 0x35D0C0, 1, 40);
            kmod.com.ucdmrpg.client.vfx.Vfx.local(Fx.SLASH, kmod.com.ucdmrpg.combat.Move.SWORD1.ordinal(),
                    p.position().add(0, 0.7, 0).add(look.scale(2.5)), look, 0xFFD66A, 3.8f, 40);
            kmod.com.ucdmrpg.client.vfx.Vfx.local(Fx.HEAVY_HIT, 0, front.add(0, 1.4, 0),
                    net.minecraft.world.phys.Vec3.ZERO, 0xFFD66A, 1.4f, 40);
        });
        shot(0.4f, "v1_efeitos");
        step(mc -> true, 0.3f, mc -> {
            var p = mc.player;
            kmod.com.ucdmrpg.client.vfx.Vfx.local(Fx.BREATH, p.getId(), p.position(), p.getLookAngle(), 0xB05CFF, 1, 40);
            kmod.com.ucdmrpg.client.vfx.Vfx.local(Fx.AURA, p.getId(), p.position(), net.minecraft.world.phys.Vec3.ZERO,
                    0xEE2D2A, 1, 40);
        });
        shot(0.5f, "v2_sopro_aura");
        step(mc -> true, 2.5f, mc -> action(CombatPackets.BLOCK_ON, 0));
        shot(0.6f, "c8_defesa");
        step(mc -> true, 0.2f, mc -> {
            action(CombatPackets.BLOCK_OFF, 0);
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        });
        step(mc -> true, 0.8f, mc -> action(CombatPackets.LIGHT, 0));
        shot(0.2f, "c9_primeira");
        // liberação de poder, uma raça por vez, vista de frente
        for (String[] race : new String[][]{{"human", ""}, {"cyberhuman", ""}, {"demihuman", "fox"}, {"beast", "horned"},
                {"ondina", ""}, {"revenant", ""}, {"wardenborn", ""}}) {
            step(mc -> true, 0.9f, mc -> {
                mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
                mc.player.setXRot(8);
                var server = mc.getSingleplayerServer();
                var id = mc.getUser().getProfileId();
                server.execute(() -> {
                    var online = server.getPlayerList().getPlayer(id);
                    online.setAttached(Characters.SHEET, new kmod.com.ucdmrpg.character.CharacterSheet(race[0],
                            "fighter", "hero", "village", race[1]));
                    online.setAttached(Progression.PROGRESS, Progression.progress(online).withRelease(50));
                });
            });
            step(mc -> true, 0.3f, mc -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
                    .send(new kmod.com.ucdmrpg.progress.ProgressPackets.Charge(1)));
            shot(1.4f, "r_" + race[0]);
            step(mc -> true, 0.1f, mc -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
                    .send(new kmod.com.ucdmrpg.progress.ProgressPackets.Charge(0)));
        }
        step(mc -> true, 1.2f, mc -> {
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
            mc.player.setXRot(14);
            action(CombatPackets.DODGE, 2);
        });
        shot(0.25f, "d1_esquiva_lado");
        step(mc -> true, 1.2f, mc -> action(CombatPackets.DODGE, 0));
        shot(0.25f, "d2_esquiva_frente");
        step(mc -> true, 0.3f, mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));

        step(mc -> true, 1, mc -> {
            mc.disconnectWithSavingScreen();
            mc.gui.setScreen(new UcdmTitleScreen());
        });
        step(MenuCapture::onTitle, 1.5f, MenuCapture::single);
        shot(MenuCapture::onWorlds, 2.5f, "4_mundos");
        step(mc -> true, 0.3f, mc -> mc.reloadResourcePacks());
        shot(0.9f, "5_recarregando");
        step(MenuCapture::onWorlds, 2, mc -> mc.getWindow().setWindowed(1280, 720));
        step(mc -> true, 0.3f, Minecraft::resizeGui);
        shot(2, "6_mundos_pequeno");
        // botão "Jogar" da lista, clicado com o mouse (janela 1280x720, escala 2)
        step(mc -> true, 0.3f, mc -> click(mc, 824, 621));
        step(mc -> mc.level != null && mc.gui.screen() == null, 2, mc -> UcdmRpg.LOGGER.info("entrou no mundo pelo botao"));
        step(mc -> true, 0.5f, Minecraft::stop);
    }

    private static void server(Minecraft mc, Consumer<net.minecraft.server.level.ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        var id = mc.getUser().getProfileId();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(id)));
    }

    /**
     * WW_SKILLS=1: cria um mundo e, numa plataforma no alto, cada raça usa a segunda e a terceira habilidade contra
     * três zumbis.
     */
    private static void skillsOnly() {
        step(MenuCapture::onTitle, 7.5f, MenuCapture::single);
        step(MenuCapture::onWorlds, 1, mc -> key(mc, InputConstants.KEY_RETURN));
        step(mc -> mc.gui.screen() instanceof CharacterCreationScreen, 1, mc -> {
            for (int i = 0; i < 4; i++) {
                key(mc, InputConstants.KEY_RIGHT);
            }
            key(mc, InputConstants.KEY_RETURN);
        });
        step(mc -> mc.level != null && mc.gui.screen() == null && mc.getSingleplayerServer() != null
                && !kmod.com.ucdmrpg.client.cutscene.Cutscene.active(), 12, mc -> server(mc, online -> {
            var level = online.level();
            for (int dx = -14; dx <= 14; dx++) {
                for (int dz = -14; dz <= 20; dz++) {
                    level.setBlockAndUpdate(new net.minecraft.core.BlockPos(dx, 200, dz),
                            net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState());
                }
            }
            online.teleportTo(level, 0.5, 201, 0.5, java.util.Set.of(), 0, 16, true);
        }));
        for (String race : new String[]{"human", "cyberhuman", "demihuman", "beast", "ondina", "revenant",
                "wardenborn"}) {
            for (int slot = 1; slot <= 2; slot++) {
                int key = slot;
                step(mc -> true, 0.3f, mc -> {
                    mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
                    mc.player.setXRot(16);
                    server(mc, online -> {
                        var level = online.level();
                        String variant = race.equals("demihuman") ? "cat" : race.equals("beast") ? "horned" : "";
                        online.setAttached(Characters.SHEET, new kmod.com.ucdmrpg.character.CharacterSheet(race,
                                "fighter", "hero", "village", variant));
                        online.teleportTo(level, 0.5, 201, 0.5, java.util.Set.of(), 0, 16, true);
                        for (var old : level.getEntitiesOfClass(net.minecraft.world.entity.monster.zombie.Husk.class,
                                online.getBoundingBox().inflate(40))) {
                            old.discard();
                        }
                        for (int i = -1; i <= 1; i++) {
                            var target = net.minecraft.world.entity.EntityTypes.HUSK.create(level,
                                    net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                            target.setPos(0.5 + i * 2.2, 201, 6.5);
                            target.setNoAi(true);
                            level.addFreshEntity(target);
                        }
                        online.setAttached(Progression.COOLDOWNS, kmod.com.ucdmrpg.skill.Cooldowns.NONE);
                        var progress = Progression.progress(online);
                        online.setAttached(Progression.PROGRESS, new kmod.com.ucdmrpg.progress.Progress(
                                progress.spent(), progress.tp(), 50, 511));
                        Progression.refundStamina(online, 500);
                        Progression.spendEnergy(online, -5000);
                    });
                });
                step(mc -> true, 1.6f, mc -> {
                    mc.player.setYRot(0);
                    mc.player.setXRot(16);
                    action(CombatPackets.SKILL, key);
                });
                // o instante mais vistoso de cada uma
                float when = switch (race + slot) {
                    case "cyberhuman2" -> 1.45f;
                    case "cyberhuman1", "wardenborn1" -> 0.75f;
                    case "beast2" -> 1.0f;
                    case "ondina2", "revenant1", "revenant2" -> 0.8f;
                    default -> 0.4f;
                };
                shot(when, "s_" + race + "_" + slot);
                step(mc -> true, 2.2f, mc -> {
                });
            }
        }
        // os raios vistos de lado (de trás o próprio personagem os esconde)
        for (Fx kind : new Fx[]{Fx.BEAM, Fx.RINGS}) {
            step(mc -> true, 0.5f, mc -> {
                var p = mc.player;
                var look = p.getLookAngle().multiply(1, 0, 1).normalize();
                var side = look.cross(new net.minecraft.world.phys.Vec3(0, 1, 0));
                var from = p.position().add(look.scale(5)).add(side.scale(-6)).add(0, 1.4, 0);
                kmod.com.ucdmrpg.client.vfx.Vfx.local(kind, 0, from, side.scale(12),
                        kind == Fx.BEAM ? 0x54F0E0 : 0x2FE0D0, kind == Fx.BEAM ? 0.55f : 1.3f, 16);
            });
            shot(0.3f, "s_lado_" + kind.name().toLowerCase(java.util.Locale.ROOT));
        }
        step(mc -> true, 1, Minecraft::stop);
    }

    private static void step(Predicate<Minecraft> ready, float delay, Consumer<Minecraft> action) {
        STEPS.add(new Step(ready, delay, action));
    }

    private static void shot(float delay, String name) {
        shot(mc -> true, delay, name);
    }

    private static void shot(Predicate<Minecraft> ready, float delay, String name) {
        step(ready, delay, mc -> Screenshot.grab(mc.gameDirectory, "menu_" + name + ".png",
                mc.gameRenderer.mainRenderTarget(), 1, message -> UcdmRpg.LOGGER.info("print {}", name)));
    }

    private static void tick(Minecraft mc) {
        if (next >= STEPS.size()) {
            return;
        }
        Step step = STEPS.get(next);
        if (since == 0) {
            if (step.ready().test(mc)) {
                since = Util.getMillis();
            }
        } else if ((Util.getMillis() - since) / 1000f >= step.delay()) {
            since = 0;
            next++;
            step.action().accept(mc);
        }
    }
}
