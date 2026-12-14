package kmod.com.ucdmrpg.client.cutscene;

import kmod.com.ucdmrpg.client.ui.Caps;
import kmod.com.ucdmrpg.character.Category;
import kmod.com.ucdmrpg.character.CharacterSheet;
import kmod.com.ucdmrpg.character.Characters;
import kmod.com.ucdmrpg.client.anim.PlayerAnims;
import kmod.com.ucdmrpg.client.menu.MenuDraw;
import kmod.com.ucdmrpg.client.menu.MenuText;
import kmod.com.ucdmrpg.client.ui.UiKit;
import kmod.com.ucdmrpg.client.vfx.Vfx;
import kmod.com.ucdmrpg.combat.Fx;
import kmod.com.ucdmrpg.combat.Move;
import kmod.com.ucdmrpg.particle.ModParticles;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Random;

/**
 * A chegada ao mundo depois da criação: câmera em terceira pessoa num caminho suave, a animação da raça com efeitos e
 * sons, o nome na faixa, e um fade preto que devolve a primeira pessoa.
 */
public final class Cutscene {
    /** um ponto do caminho da câmera: ângulo em volta do personagem (0 = de frente), distância e alturas. */
    private record Shot(float time, float angle, float distance, float height, float look, float fov) {
    }

    public record View(Vec3 position, float yaw, float pitch) {
    }

    private static final int LENGTH = 110;
    private static final int OUTRO = 14;
    private static final int FADE_IN = 18;

    private static final Random RANDOM = new Random();
    private static int tick = -1;
    private static int after = -1;
    private static String race = "human";
    private static float yaw;
    private static CameraType before;
    private static Shot[] path;
    private static float fov = 1;
    /** quanto a câmera está subindo para desviar de um bloco (muda aos poucos). */
    private static double lift;

    private Cutscene() {
    }

    public static boolean active() {
        return tick >= 0;
    }

    public static void register() {
        IntroAnims.register();
        ClientTickEvents.END_CLIENT_TICK.register(Cutscene::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            if (tick >= 0 && before != null) {
                client.options.setCameraType(before);
            }
            tick = -1;
            after = -1;
        });
        HudElementRegistry.addLast(kmod.com.ucdmrpg.UcdmRpg.id("cutscene"), (g, delta) ->
                draw(g, delta.getGameTimeDeltaPartialTick(true)));
    }

    public static void start() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        CharacterSheet sheet = player.getAttached(Characters.SHEET);
        race = sheet == null ? "human" : sheet.race();
        before = mc.options.getCameraType();
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        yaw = openSide(player);
        face(player);
        path = path(race);
        tick = 0;
        after = -1;
        lift = 0;
        PlayerAnims.play(player.getId(), intro(race));
    }

    private static Move intro(String race) {
        return switch (race) {
            case "cyberhuman" -> Move.INTRO_CYBERHUMAN;
            case "demihuman" -> Move.INTRO_DEMIHUMAN;
            case "beast" -> Move.INTRO_BEAST;
            case "ondina" -> Move.INTRO_ONDINA;
            case "revenant" -> Move.INTRO_REVENANT;
            case "wardenborn" -> Move.INTRO_WARDENBORN;
            default -> Move.INTRO_HUMAN;
        };
    }

    /**
     * O lado com mais espaço livre, para o personagem olhar e a câmera ter por onde andar. Conta a visão na altura do
     * joelho e da cabeça (barrancos) e evita lados com bloco colado na frente ou atrás (o corpo deitado atravessaria).
     */
    private static float openSide(LocalPlayer player) {
        float best = player.getYRot();
        double room = -1000;
        for (int i = 0; i < 16; i++) {
            float candidate = player.getYRot() + i * 22.5f;
            double total = 0;
            for (double height : new double[]{0.4, 1.5}) {
                Vec3 from = player.position().add(0, height, 0);
                for (int side = -60; side <= 60; side += 30) {
                    Vec3 end = from.add(Vec3.directionFromRotation(0, candidate + side).scale(6));
                    total += clip(player, from, end).getLocation().distanceTo(from);
                }
            }
            for (double reach : new double[]{-1.1, 1.1}) {
                Vec3 low = player.position().add(0, 0.2, 0);
                if (clip(player, low, low.add(Vec3.directionFromRotation(0, candidate).scale(reach))).getType()
                        != HitResult.Type.MISS) {
                    total -= 15;
                }
            }
            if (total > room + 0.01) {
                room = total;
                best = candidate;
            }
        }
        return best;
    }

    private static HitResult clip(LocalPlayer player, Vec3 from, Vec3 to) {
        return player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                player));
    }

    /**
     * A câmera não atravessa nem fica atrás de blocos: sobe até enxergar o peito e as pernas; se nem assim, chega
     * mais perto.
     */
    private static Vec3 clear(LocalPlayer player, Vec3 base, Vec3 wanted, Vec3 target) {
        Vec3 chest = base.add(0, 1.3, 0);
        Vec3 legs = base.add(0, 0.6, 0);
        for (int step = 0; step <= 8; step++) {
            Vec3 candidate = wanted.add(0, step * 0.3, 0);
            if (clip(player, chest, candidate).getType() == HitResult.Type.MISS
                    && clip(player, legs, candidate).getType() == HitResult.Type.MISS) {
                lift += (step * 0.3 - lift) * 0.12;
                Vec3 eased = wanted.add(0, lift, 0);
                return clip(player, chest, eased).getType() == HitResult.Type.MISS ? eased : candidate;
            }
        }
        HitResult hit = clip(player, chest, wanted);
        return hit.getType() == HitResult.Type.MISS ? wanted : hit.getLocation().lerp(target, 0.15);
    }

    private static void face(LocalPlayer player) {
        player.setYRot(yaw);
        player.setXRot(0);
        player.yRotO = yaw;
        player.xRotO = 0;
        player.yHeadRot = yaw;
        player.yHeadRotO = yaw;
        player.yBodyRot = yaw;
        player.yBodyRotO = yaw;
    }

    private static Shot shot(float time, float angle, float distance, float height, float look, float fov) {
        return new Shot(time, angle, distance, height, look, fov);
    }

    private static Shot[] path(String race) {
        return switch (race) {
            // começa rente ao chão, de lado, e sobe girando até a frente
            case "cyberhuman" -> new Shot[]{shot(0, 55, 1.7f, 0.9f, 0.8f, 0.8f), shot(30, 30, 1.6f, 1.0f, 0.9f, 0.75f),
                    shot(56, -40, 2.2f, 1.3f, 1.1f, 0.85f), shot(86, -10, 3.0f, 1.2f, 1.1f, 1),
                    shot(96, 0, 4.2f, 0.8f, 1.2f, 1.1f), shot(110, 0, 4.0f, 0.9f, 1.2f, 1.05f)};
            case "demihuman" -> new Shot[]{shot(0, -30, 2.0f, 0.6f, 0.8f, 0.85f), shot(36, 20, 2.3f, 0.7f, 0.8f, 0.9f),
                    shot(50, 70, 4.2f, 1.0f, 1.2f, 1), shot(68, 85, 4.4f, 1.4f, 1.6f, 1.05f),
                    shot(84, 15, 2.8f, 1.3f, 1.2f, 0.95f), shot(110, -12, 2.4f, 1.5f, 1.3f, 0.9f)};
            case "beast" -> new Shot[]{shot(0, 20, 2.6f, 0.5f, 0.9f, 0.9f), shot(44, -15, 1.8f, 0.4f, 1.1f, 0.8f),
                    shot(56, 0, 4.6f, 0.35f, 1.4f, 1.15f), shot(82, 45, 4.4f, 0.6f, 1.3f, 1.05f),
                    shot(96, 25, 3.0f, 1.0f, 1.1f, 0.95f), shot(110, 10, 3.2f, 1.1f, 1.2f, 1)};
            case "ondina" -> new Shot[]{shot(0, -70, 4.0f, 2.4f, 1.9f, 1), shot(30, -20, 3.4f, 1.8f, 1.9f, 0.9f),
                    shot(56, 30, 3.0f, 0.7f, 2.0f, 0.95f), shot(70, 45, 4.6f, 0.5f, 2.0f, 1.15f),
                    shot(92, 10, 3.2f, 1.2f, 1.1f, 0.95f), shot(110, 0, 2.6f, 1.5f, 1.3f, 0.9f)};
            case "revenant" -> new Shot[]{shot(0, 0, 3.4f, 2.6f, 0.0f, 0.9f), shot(24, 25, 2.4f, 0.7f, 0.3f, 0.8f),
                    shot(52, -30, 2.6f, 0.6f, 0.8f, 0.85f), shot(78, -12, 1.6f, 1.6f, 1.5f, 0.75f),
                    shot(90, 0, 1.6f, 1.6f, 1.5f, 0.75f), shot(110, 10, 3.6f, 1.2f, 1.1f, 1.05f)};
            case "wardenborn" -> new Shot[]{shot(0, 90, 3.2f, 0.4f, 0.6f, 0.9f), shot(32, 35, 1.9f, 0.7f, 1.0f, 0.8f),
                    shot(48, 0, 1.4f, 1.1f, 1.15f, 0.7f), shot(72, -30, 2.8f, 1.2f, 1.2f, 0.9f),
                    shot(88, -10, 5.2f, 1.8f, 1.1f, 1.15f), shot(110, 0, 4.4f, 1.6f, 1.2f, 1.05f)};
            default -> new Shot[]{shot(0, 100, 2.2f, 2.8f, 0.3f, 0.85f), shot(26, 60, 2.6f, 1.6f, 0.5f, 0.9f),
                    shot(52, 20, 3.0f, 1.1f, 1.1f, 0.95f), shot(74, -35, 3.2f, 1.4f, 1.3f, 1),
                    shot(90, -20, 1.9f, 1.5f, 1.3f, 0.8f), shot(110, 0, 3.4f, 1.3f, 1.2f, 1)};
        };
    }

    /** curva suave que passa por todos os pontos (Catmull-Rom). */
    private static float spline(float p0, float p1, float p2, float p3, float t) {
        return 0.5f * (2 * p1 + (p2 - p0) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t * t
                + (3 * p1 - p0 - 3 * p2 + p3) * t * t * t);
    }

    private static Shot sample(float time) {
        int i = 0;
        while (i < path.length - 2 && path[i + 1].time <= time) {
            i++;
        }
        Shot a = path[Math.max(0, i - 1)];
        Shot b = path[i];
        Shot c = path[i + 1];
        Shot d = path[Math.min(path.length - 1, i + 2)];
        float t = Mth.clamp((time - b.time) / (c.time - b.time), 0, 1);
        // sai e chega devagar em cada trecho, sem parar de todo
        t = Mth.lerp(0.55f, t, t * t * (3 - 2 * t));
        return new Shot(time, spline(a.angle, b.angle, c.angle, d.angle, t),
                spline(a.distance, b.distance, c.distance, d.distance, t),
                spline(a.height, b.height, c.height, d.height, t), spline(a.look, b.look, c.look, d.look, t),
                spline(a.fov, b.fov, c.fov, d.fov, t));
    }

    /** onde a câmera fica agora, ou null fora da cutscene. */
    public static View view(float partial) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (tick < 0 || player == null) {
            fov = 1;
            return null;
        }
        Shot shot = sample(Math.min(LENGTH, tick + partial));
        fov = shot.fov;
        Vec3 base = player.getPosition(partial);
        Vec3 target = base.add(0, shot.look, 0);
        Vec3 away = Vec3.directionFromRotation(0, yaw + shot.angle);
        Vec3 position = base.add(away.x * shot.distance, Math.max(1.1, shot.height), away.z * shot.distance);
        position = clear(player, base, position, target);
        Vec3 look = target.subtract(position);
        float viewYaw = (float) (Mth.atan2(look.z, look.x) * Mth.RAD_TO_DEG) - 90;
        float pitch = (float) (-(Mth.atan2(look.y, Math.sqrt(look.x * look.x + look.z * look.z)) * Mth.RAD_TO_DEG));
        return new View(position, viewYaw, pitch);
    }

    /** multiplicador do campo de visão (fecha nos closes, abre nos impactos). */
    public static float fov() {
        return tick < 0 ? 1 : fov;
    }

    private static void sound(SoundEvent sound, float volume, float pitch) {
        Minecraft.getInstance().player.playSound(sound, volume, pitch);
    }

    private static void particles(ParticleOptions particle, int count, double spread, double height, double speed) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 base = mc.player.position();
        for (int i = 0; i < count; i++) {
            mc.level.addParticle(particle, base.x + (RANDOM.nextDouble() - 0.5) * spread,
                    base.y + RANDOM.nextDouble() * height, base.z + (RANDOM.nextDouble() - 0.5) * spread,
                    (RANDOM.nextDouble() - 0.5) * speed, RANDOM.nextDouble() * speed,
                    (RANDOM.nextDouble() - 0.5) * speed);
        }
    }

    private static void fx(Fx kind, double height, int color, float size, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 forward = Vec3.directionFromRotation(0, yaw);
        Vfx.local(kind, mc.player.getId(), mc.player.position().add(0, height, 0),
                kind == Fx.DASH ? forward : Vec3.ZERO, color, size, ticks);
    }

    /** os efeitos e sons no momento certo de cada animação. */
    private static void beat(int t) {
        switch (race) {
            case "cyberhuman" -> {
                if (t == 4) {
                    sound(SoundEvents.BEACON_AMBIENT, 1, 0.6f);
                }
                if (t == 26 || t == 32 || t == 58) {
                    sound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.8f, 1.8f);
                    particles(ParticleTypes.ELECTRIC_SPARK, 14, 0.8, 1.4, 0.4);
                }
                if (t == 38) {
                    sound(SoundEvents.BEACON_ACTIVATE, 0.9f, 1.8f);
                }
                if (t == 90) {
                    fx(Fx.NOVA, 1, 0x35D0C0, 3.4f, 16);
                    fx(Fx.SHOCKWAVE, 0.05, 0x35D0C0, 3, 14);
                    particles(ParticleTypes.ELECTRIC_SPARK, 60, 1.2, 1.8, 1.4);
                    sound(SoundEvents.TRIDENT_THUNDER.value(), 0.7f, 1.7f);
                }
            }
            case "demihuman" -> {
                if (t == 12 || t == 22 || t == 32) {
                    sound(SoundEvents.FOX_SNIFF, 1, 1.2f);
                }
                if (t == 50) {
                    fx(Fx.DASH, 0, 0xFF9F6E, 1.2f, 16);
                    particles(ParticleTypes.POOF, 14, 1, 0.2, 0.2);
                    sound(SoundEvents.FOX_AGGRO, 1, 1.3f);
                }
                if (t == 70) {
                    fx(Fx.SHOCKWAVE, 0.05, 0xFF9F6E, 2.2f, 12);
                    particles(ParticleTypes.CLOUD, 16, 1.2, 0.2, 0.15);
                    sound(SoundEvents.GENERIC_SMALL_FALL, 1, 1);
                }
                if (t == 86) {
                    particles(ParticleTypes.HEART, 3, 0.8, 2.2, 0.05);
                    sound(SoundEvents.FOX_AMBIENT, 1, 1.2f);
                }
            }
            case "beast" -> {
                if (t == 10 || t == 24 || t == 38) {
                    sound(SoundEvents.RAVAGER_AMBIENT, 0.6f, 1.2f);
                    particles(ParticleTypes.SMOKE, 6, 0.4, 1.4, 0.03);
                }
                if (t == 54) {
                    fx(Fx.NOVA, 1.3, 0xD9453B, 4.5f, 18);
                    fx(Fx.SHOCKWAVE, 0.05, 0xD9453B, 5, 20);
                    fx(Fx.AURA, 0, 0xD9453B, 1.4f, 34);
                    particles(ParticleTypes.DUST_PLUME, 50, 2.5, 0.4, 0.3);
                    sound(SoundEvents.RAVAGER_ROAR, 1, 0.9f);
                    sound(SoundEvents.ENDER_DRAGON_GROWL, 0.5f, 1.4f);
                }
                if (t == 94) {
                    fx(Fx.SHOCKWAVE, 0.05, 0xE8D8B8, 3.6f, 14);
                    particles(ParticleTypes.DUST_PLUME, 30, 1.6, 0.2, 0.2);
                    sound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1, 0.9f);
                }
            }
            case "ondina" -> {
                if (t == 2) {
                    fx(Fx.BARRIER, 0.9, 0x3F8CFF, 1.1f, 64);
                    sound(SoundEvents.AMBIENT_UNDERWATER_ENTER, 1, 1);
                }
                if (t < 66 && t % 2 == 0) {
                    particles(ParticleTypes.FALLING_WATER, 4, 1.8, 3, 0);
                    particles(ParticleTypes.BUBBLE_POP, 3, 1.6, 2.8, 0.05);
                }
                if (t == 66) {
                    fx(Fx.NOVA, 2.2, 0x3F8CFF, 3.6f, 18);
                    particles(ParticleTypes.SPLASH, 90, 2.2, 2.6, 0.5);
                    sound(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1, 1);
                    sound(SoundEvents.TRIDENT_RIPTIDE_3.value(), 0.8f, 1.1f);
                }
                if (t == 86) {
                    fx(Fx.SHOCKWAVE, 0.05, 0x7FD8FF, 3, 16);
                    particles(ParticleTypes.SPLASH, 50, 2, 0.3, 0.3);
                    sound(SoundEvents.PLAYER_SPLASH, 0.8f, 1.2f);
                }
            }
            case "revenant" -> {
                if (t < 70 && t % 3 == 0) {
                    particles(ParticleTypes.SOUL, 1, 1.4, 0.4, 0.03);
                    particles(ParticleTypes.SMOKE, 2, 1.2, 0.2, 0.02);
                }
                if (t == 17 || t == 33 || t == 53) {
                    fx(Fx.SHOCKWAVE, 0.05, 0x7FA36B, 1.8f, 12);
                    particles(ParticleTypes.DUST_PLUME, 24, 1, 0.2, 0.25);
                    sound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 0.5f, 0.7f);
                    sound(SoundEvents.SOUL_SAND_BREAK, 1, 0.6f);
                }
                if (t == 80 || t == 90) {
                    sound(SoundEvents.SKELETON_HURT, 0.8f, 0.6f);
                }
                if (t == 98) {
                    fx(Fx.AURA, 0, 0x7FA36B, 1.2f, 16);
                    particles(ParticleTypes.SOUL_FIRE_FLAME, 30, 1, 1.6, 0.08);
                    sound(SoundEvents.SOUL_ESCAPE.value(), 2, 0.7f);
                }
            }
            case "wardenborn" -> {
                if (t == 8 || t == 24 || t == 40) {
                    fx(Fx.SHOCKWAVE, 0.05, 0x12A6A6, 3 + t / 12f, 18);
                    sound(SoundEvents.WARDEN_HEARTBEAT, 1.4f, 1);
                }
                if (t == 46) {
                    particles(ParticleTypes.SCULK_SOUL, 8, 0.6, 1.2, 0.03);
                    sound(SoundEvents.WARDEN_TENDRIL_CLICKS, 1, 1);
                }
                if (t == 76) {
                    sound(SoundEvents.WARDEN_SONIC_CHARGE, 1, 1.5f);
                }
                if (t == 86) {
                    fx(Fx.SONIC, 1.2, 0x2FE0D0, 7, 26);
                    fx(Fx.NOVA, 1.2, 0x12A6A6, 4, 18);
                    particles(ParticleTypes.SCULK_CHARGE_POP, 60, 2.4, 2, 0.2);
                    sound(SoundEvents.WARDEN_SONIC_BOOM, 0.9f, 1);
                }
            }
            default -> {
                if (t == 2) {
                    sound(SoundEvents.AMBIENT_CAVE.value(), 0.5f, 1.4f);
                }
                if (t < 40 && t % 4 == 0) {
                    particles(ModParticles.WISP, 2, 2, 1, 0.02);
                }
                if (t == 36 || t == 46) {
                    particles(ParticleTypes.DUST_PLUME, 8, 1, 0.2, 0.08);
                    sound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1, 0.9f);
                }
                if (t == 95) {
                    fx(Fx.AURA, 0, 0xE8B48C, 1.1f, 18);
                    fx(Fx.SHOCKWAVE, 0.05, 0xE8B48C, 2.4f, 14);
                    sound(SoundEvents.BEACON_POWER_SELECT, 0.9f, 1.3f);
                }
            }
        }
        if (t == 62) {
            sound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.6f, 1);
        }
    }

    private static void tick(Minecraft mc) {
        if (after >= 0 && ++after > FADE_IN) {
            after = -1;
        }
        if (tick < 0 || mc.player == null || mc.isPaused()) {
            return;
        }
        boolean skip = false;
        while (mc.options.keyJump.consumeClick()) {
            skip = true;
        }
        // nada se mexe durante a cena
        KeyMapping.releaseAll();
        face(mc.player);
        if (skip && tick > 12 && tick < LENGTH - OUTRO) {
            tick = LENGTH - OUTRO;
        }
        beat(tick);
        if (++tick >= LENGTH) {
            tick = -1;
            after = 0;
            PlayerAnims.play(mc.player.getId(), Move.STOP);
            mc.options.setCameraType(before == CameraType.THIRD_PERSON_BACK ? CameraType.FIRST_PERSON : before);
        }
    }

    private static void draw(GuiGraphicsExtractor g, float partial) {
        int w = g.guiWidth();
        int h = g.guiHeight();
        if (after >= 0) {
            float alpha = 1 - (after + partial) / FADE_IN;
            g.fill(0, 0, w, h, MenuDraw.argb(Mth.clamp(alpha, 0, 1), UiKit.INK));
            return;
        }
        if (tick < 0) {
            return;
        }
        float time = tick + partial;
        float u = h / 2160f * 1.0f;
        // faixas de cinema
        int bar = Math.round(h * 0.11f * UiKit.easeOut(time / 14f));
        g.fill(0, 0, w, bar, 0xFF000000 | UiKit.INK);
        g.fill(0, h - bar, w, h, 0xFF000000 | UiKit.INK);
        g.fill(0, bar, w, bar + 1, 0xFF000000 | UiKit.PAPER);
        g.fill(0, h - bar - 1, w, h - bar, 0xFF000000 | UiKit.PAPER);

        if (time > 62) {
            title(g, w, h, time - 62, u);
        }
        g.nextStratum();
        if (time > 20 && time < LENGTH - OUTRO) {
            var font = Minecraft.getInstance().font;
            String skip = I18n.get("cutscene.ucdmrpg.skip",
                    Minecraft.getInstance().options.keyJump.getTranslatedKeyMessage().getString());
            g.text(font, Caps.of(skip), w - Caps.width(skip) - 8, h - 12, MenuDraw.argb(0.55f, UiKit.MUTED), true);
        }
        float black = time < 12 ? 1 - time / 12f : Mth.clamp((time - (LENGTH - OUTRO)) / (OUTRO - 2f), 0, 1);
        if (black > 0) {
            g.fill(0, 0, w, h, MenuDraw.argb(black, UiKit.INK));
        }
    }

    /** a faixa com o nome da raça, que entra batendo, com a frase embaixo. */
    private static void title(GuiGraphicsExtractor g, int w, int h, float age, float u) {
        Category.Option option = Category.RACE.byId(race);
        String name = I18n.get(Category.RACE.nameKey(option));
        String tag = I18n.get(Category.RACE.nameKey(option) + ".tag");
        float px = Math.max(2, Math.round(h / 150f));
        float width = MenuText.width(name, px) + px * 14;
        float in = UiKit.easeOutBack(age / 8f);
        float y = h * 0.68f;
        float x = 24 - (1 - in) * (width + 60);
        UiKit.ribbon(g, x, y, width, px * 15, Math.max(0.2f, u));
        UiKit.title(g, name, x + width / 2, y + px * 7.5f, px, 1, UiKit.PAPER);
        float late = UiKit.easeOut((age - 5) / 10f);
        if (late > 0) {
            var font = Minecraft.getInstance().font;
            int tx = Math.round(x + px * 4 - (1 - late) * 60);
            int ty = Math.round(y + px * 17);
            g.fill(tx - 4, ty - 2, tx + Caps.width(tag) + 6, ty + 10, MenuDraw.argb(0.85f * late, UiKit.INK));
            g.fill(tx - 4, ty - 2, tx - 2, ty + 10, MenuDraw.argb(late, option.color()));
            g.text(font, Caps.of(tag), tx + 2, ty, MenuDraw.argb(late, UiKit.GOLD), true);
        }
    }
}
