package kmod.com.ucdmrpg.client.cyber;

import kmod.com.ucdmrpg.UcdmRpg;
import kmod.com.ucdmrpg.client.menu.MenuDraw;
import kmod.com.ucdmrpg.client.ui.Caps;
import kmod.com.ucdmrpg.cyber.Cyber;
import kmod.com.ucdmrpg.cyber.CyberPackets;
import kmod.com.ucdmrpg.cyber.Cyberware;
import kmod.com.ucdmrpg.cyber.ModCyber;
import kmod.com.ucdmrpg.particle.ModParticles;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * O que só o ciber-humano vê: a tela falhando (efeito de tela e riscos por cima), alucinações que só existem para ele
 * e sons que não estão lá. Tudo escala com a carga neural.
 */
public final class CyberClient {
    /** um bicho que não existe. */
    private static final class Ghost {
        Entity entity;
        int age;
        int life;
    }

    private static final Random RANDOM = new Random();
    private static final List<Ghost> GHOSTS = new ArrayList<>();
    private static int nextId = -10_000;
    /** ticks que a falha atual ainda dura e até a próxima. */
    private static int burst;
    private static int calm = 60;
    private static int nextGhost = 100;
    private static int nextSound = 80;

    private CyberClient() {
    }

    public static int stage() {
        var player = Minecraft.getInstance().player;
        if (player == null || !Cyberware.isCyber(player)) {
            return 0;
        }
        return Cyberware.of(player).stage(Cyberware.capacity(player));
    }

    private static boolean effects(Minecraft mc) {
        return mc.options.screenEffectScale().get() > 0;
    }

    /** o efeito de tela que vale neste quadro, ou null. */
    public static Identifier postEffect() {
        Minecraft mc = Minecraft.getInstance();
        int stage = stage();
        if (stage == 0 || mc.level == null || !effects(mc)) {
            return null;
        }
        int level = stage == 1 ? burst > 0 ? 1 : 0 : stage == 2 ? burst > 0 ? 2 : 1 : burst > 0 ? 3 : 2;
        return level == 0 ? null : UcdmRpg.id("glitch" + level);
    }

    private static void sound(SoundEvent sound, float pitch, float volume) {
        MenuDraw.sound(sound, pitch, volume);
    }

    private static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null || mc.isPaused()) {
            return;
        }
        int stage = stage();
        if (burst > 0) {
            burst--;
        } else if (stage > 0 && --calm <= 0) {
            burst = 3 + RANDOM.nextInt(stage * 4);
            calm = (stage == 1 ? 70 : stage == 2 ? 35 : 14) + RANDOM.nextInt(40);
            sound(SoundEvents.NOTE_BLOCK_BIT.value(), 0.5f + RANDOM.nextFloat() * 1.5f, 0.25f);
            if (stage > 1) {
                sound(SoundEvents.FIRE_EXTINGUISH, 1.9f, 0.12f);
            }
        }
        if (stage >= 2 && --nextSound <= 0) {
            nextSound = (stage == 2 ? 90 : 40) + RANDOM.nextInt(80);
            // barulhos que não estão lá
            SoundEvent[] sounds = {SoundEvents.CREEPER_PRIMED, SoundEvents.ZOMBIE_AMBIENT, SoundEvents.ENDERMAN_STARE,
                    SoundEvents.GENERIC_EXPLODE.value(), SoundEvents.WARDEN_HEARTBEAT, SoundEvents.PLAYER_HURT,
                    SoundEvents.WOODEN_DOOR_OPEN, SoundEvents.GRAVEL_STEP};
            sound(sounds[RANDOM.nextInt(sounds.length)], 0.6f + RANDOM.nextFloat() * 0.6f, 0.45f);
        }
        if (stage >= 2 && --nextGhost <= 0) {
            nextGhost = (stage == 2 ? 100 : 35) + RANDOM.nextInt(60);
            hallucinate(mc, stage);
        }
        for (int i = GHOSTS.size() - 1; i >= 0; i--) {
            Ghost ghost = GHOSTS.get(i);
            Entity entity = ghost.entity;
            Vec3 to = mc.player.position().subtract(entity.position()).multiply(1, 0, 1);
            if (++ghost.age > ghost.life || to.length() < 1.6 || stage < 2 || entity.level() != mc.level) {
                vanish(mc.level, entity);
                GHOSTS.remove(i);
                continue;
            }
            Vec3 step = to.normalize().scale(0.13);
            float yaw = (float) (Mth.atan2(-step.x, step.z) * Mth.RAD_TO_DEG);
            entity.setPos(entity.getX() + step.x, entity.getY(), entity.getZ() + step.z);
            entity.setYRot(yaw);
            entity.setYHeadRot(yaw);
            if (entity instanceof LivingEntity living) {
                living.setYBodyRot(yaw);
            }
            if (ghost.age % 9 == 0) {
                mc.level.addParticle(ModParticles.BIT, entity.getRandomX(0.6), entity.getRandomY(),
                        entity.getRandomZ(0.6), 0, 0.03, 0);
            }
        }
    }

    private static void vanish(ClientLevel level, Entity entity) {
        for (int i = 0; i < 14; i++) {
            level.addParticle(i % 2 == 0 ? ModParticles.BIT : ParticleTypes.PORTAL, entity.getRandomX(0.8),
                    entity.getRandomY(), entity.getRandomZ(0.8), 0, 0.05, 0);
        }
        sound(SoundEvents.ENDERMAN_TELEPORT, 1.7f, 0.25f);
        level.removeEntity(entity.getId(), Entity.RemovalReason.DISCARDED);
    }

    /** faz aparecer, só na tela deste jogador, um bicho vindo na direção dele. */
    private static void hallucinate(Minecraft mc, int stage) {
        if (GHOSTS.size() >= (stage == 3 ? 4 : 2)) {
            return;
        }
        ClientLevel level = mc.level;
        List<EntityType<?>> kinds = new ArrayList<>(List.of(EntityTypes.ZOMBIE, EntityTypes.SKELETON,
                EntityTypes.CREEPER, EntityTypes.ENDERMAN, ModCyber.RIPPERDOC));
        if (stage == 3) {
            kinds.add(EntityTypes.WARDEN);
            kinds.add(EntityTypes.PHANTOM);
        }
        Entity entity = kinds.get(RANDOM.nextInt(kinds.size())).create(level, EntitySpawnReason.EVENT);
        if (entity == null) {
            return;
        }
        double yaw = Math.toRadians(mc.player.getYRot() + (RANDOM.nextDouble() - 0.5) * 110);
        double distance = 5 + RANDOM.nextDouble() * 6;
        double x = mc.player.getX() - Math.sin(yaw) * distance;
        double z = mc.player.getZ() + Math.cos(yaw) * distance;
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, BlockPos.containing(x, 0, z).getX(),
                BlockPos.containing(x, 0, z).getZ());
        double y = Math.abs(ground - mc.player.getY()) < 6 ? ground : mc.player.getY();
        entity.setId(nextId--);
        entity.snapTo(x, y, z, 0, 0);
        level.addEntity(entity);
        Ghost ghost = new Ghost();
        ghost.entity = entity;
        ghost.life = 60 + RANDOM.nextInt(80);
        GHOSTS.add(ghost);
    }

    /** riscos, blocos e avisos por cima da tela enquanto a falha dura. */
    private static void overlay(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        int stage = stage();
        if (stage == 0 || mc.player == null || !effects(mc) || mc.gui.screen() != null) {
            return;
        }
        int w = g.guiWidth();
        int h = g.guiHeight();
        Random random = new Random(mc.level.getGameTime() / 2);
        if (burst > 0) {
            int[] colors = {0xFF2040, 0x20F0FF, 0xFFFFFF, 0x12081A};
            for (int i = 0; i < stage * 5; i++) {
                int y = random.nextInt(h);
                int x = random.nextInt(w) - w / 4;
                int alpha = 40 + random.nextInt(50 + stage * 30);
                g.fill(x, y, x + w / 6 + random.nextInt(w / 2), y + 1 + random.nextInt(stage * 2),
                        alpha << 24 | colors[random.nextInt(colors.length)]);
            }
            for (int i = 0; i < (stage - 1) * 8; i++) {
                int x = random.nextInt(w);
                int y = random.nextInt(h);
                g.fill(x, y, x + 4 + random.nextInt(14), y + 3 + random.nextInt(8),
                        0x90000000 | colors[random.nextInt(colors.length)]);
            }
            if (stage >= 2) {
                String[] lines = new String[7];
                for (int i = 0; i < lines.length; i++) {
                    lines[i] = net.minecraft.client.resources.language.I18n.get("cyber.ucdmrpg.glitch." + i);
                }
                for (int i = 0; i < stage - 1; i++) {
                    g.text(mc.font, Caps.of(lines[random.nextInt(stage == 3 ? lines.length : 2)]),
                            random.nextInt(Math.max(1, w - 80)), random.nextInt(Math.max(1, h - 20)),
                            0xD0000000 | (random.nextBoolean() ? 0xFF2040 : 0x20F0FF), true);
                }
            }
        }
        if (stage == 3) {
            int pulse = (int) (50 + 40 * Math.sin(mc.level.getGameTime() * 0.35));
            g.fill(0, 0, w, h / 14, pulse << 24 | 0x900018);
            g.fill(0, h - h / 14, w, h, pulse << 24 | 0x900018);
        }
    }

    public static void register() {
        EntityRenderers.register(ModCyber.RIPPERDOC, RipperdocRenderer::new);
        EntityRenderers.register(kmod.com.ucdmrpg.combat.Combat.DUMMY, kmod.com.ucdmrpg.client.combat.DummyRenderer::new);
        ClientPlayNetworking.registerGlobalReceiver(CyberPackets.Open.TYPE,
                (payload, context) -> context.client().gui.setScreen(new ClinicScreen(payload.doc(), null)));
        ClientTickEvents.END_CLIENT_TICK.register(CyberClient::tick);
        HudElementRegistry.addLast(UcdmRpg.id("glitch"), (g, delta) -> overlay(g));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            GHOSTS.clear();
            burst = 0;
        });
    }
}
