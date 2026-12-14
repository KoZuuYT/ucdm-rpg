package kmod.com.ucdmrpg.client.vfx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import kmod.com.ucdmrpg.client.cutscene.Cutscene;
import kmod.com.ucdmrpg.client.vfx.VfxTypes.Shape;
import kmod.com.ucdmrpg.combat.CombatPackets;
import kmod.com.ucdmrpg.combat.Fx;
import kmod.com.ucdmrpg.combat.Move;
import kmod.com.ucdmrpg.particle.ModParticles;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Guarda os efeitos vivos, desenha no mundo com o shader e solta as partículas que acompanham cada um. */
public final class Vfx {
    private static final class Effect {
        Fx kind;
        int id;
        Vec3 pos;
        Vec3 motion;
        int color;
        float size;
        int life;
        int age;
        long seed;
        /** por onde quem avançou passou (para os vultos). */
        final List<Vec3> trail = new ArrayList<>();
        final List<Float> facing = new ArrayList<>();
    }

    private static final List<Effect> EFFECTS = new ArrayList<>();
    private static final Random RANDOM = new Random();
    private static float shake;

    private Vfx() {
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(CombatPackets.Effect.TYPE,
                (payload, context) -> add(payload));
        ClientTickEvents.END_CLIENT_TICK.register(Vfx::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(Vfx::render);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            EFFECTS.clear();
            ReleaseVfx.clear();
        });
    }

    /** quanto a câmera deve tremer agora (0 a 1). */
    public static float shake() {
        return shake;
    }

    private static void add(CombatPackets.Effect packet) {
        Fx kind = Fx.values()[Mth.clamp(packet.kind(), 0, Fx.values().length - 1)];
        if (kind == Fx.BOLT_END) {
            EFFECTS.removeIf(e -> e.kind == Fx.BOLT && e.id == packet.id());
        }
        if (kind == Fx.BARRIER) {
            EFFECTS.removeIf(e -> e.kind == Fx.BARRIER && e.id == packet.id());
            if (packet.size() <= 0) {
                burst(packet.pos().add(0, 1, 0), ModParticles.SHARD, 30, 0.35);
                return;
            }
        }
        if (kind == Fx.RELEASE) {
            ReleaseVfx.pulse(packet.id(), packet.size());
            return;
        }
        Effect effect = new Effect();
        effect.kind = kind;
        effect.id = packet.id();
        effect.pos = packet.pos();
        effect.motion = packet.motion();
        effect.color = packet.color();
        effect.size = packet.size();
        effect.life = Math.max(1, packet.ticks());
        effect.seed = RANDOM.nextLong();
        EFFECTS.add(effect);
        spawned(effect);
        if (EFFECTS.size() > 200) {
            EFFECTS.remove(0);
        }
    }

    /** um efeito criado só no cliente (cutscenes). */
    public static void local(Fx kind, int id, Vec3 pos, Vec3 motion, int color, float size, int ticks) {
        add(new CombatPackets.Effect(kind.ordinal(), id, pos, motion, color, size, ticks));
    }

    private static void burst(Vec3 pos, ParticleOptions particle, int count, double speed) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        for (int i = 0; i < count; i++) {
            Vec3 way = new Vec3(RANDOM.nextGaussian(), RANDOM.nextGaussian(), RANDOM.nextGaussian()).normalize()
                    .scale(speed * (0.4 + RANDOM.nextDouble()));
            level.addParticle(particle, pos.x, pos.y, pos.z, way.x, way.y, way.z);
        }
    }

    /** partículas e tremor na hora em que o efeito nasce. */
    private static void spawned(Effect e) {
        Minecraft mc = Minecraft.getInstance();
        boolean near = mc.player != null && mc.player.position().distanceToSqr(e.pos) < 64;
        switch (e.kind) {
            case HIT -> {
                burst(e.pos, ModParticles.SPARK, 5, 0.22);
                if (near) {
                    shake = Math.max(shake, 0.12f);
                }
            }
            case HEAVY_HIT -> {
                burst(e.pos, ModParticles.SPARK, 14, 0.4);
                burst(e.pos, ModParticles.SHARD, 8, 0.3);
                if (near) {
                    shake = Math.max(shake, 0.5f);
                }
            }
            case PARRY -> {
                burst(e.pos, ModParticles.SHARD, 14, 0.35);
                if (near) {
                    shake = Math.max(shake, 0.35f);
                }
            }
            case SHOCKWAVE -> {
                // na cena a câmera passa rente ao chão: a fumaça taparia a lente
                if (!Cutscene.active()) {
                    burst(e.pos.add(0, 0.2, 0), ParticleTypes.POOF, 10, 0.18);
                }
                if (near) {
                    shake = Math.max(shake, 0.6f);
                }
            }
            case NOVA -> {
                burst(e.pos, ModParticles.RUNE, 40, 0.5);
                if (near) {
                    shake = Math.max(shake, 0.5f);
                }
            }
            case BOLT_END -> {
                burst(e.pos, ModParticles.SPARK, 16, 0.35);
                if (near) {
                    shake = Math.max(shake, 0.3f);
                }
            }
            case HEAL -> burst(e.pos.add(0, 1, 0), ModParticles.WISP, 20, 0.08);
            case DASH, DODGE -> {
                // arranque: nuvem quadrada e migalhas do chão
                if (e.motion.lengthSqr() > 0.01) {
                    burst(e.pos.add(0, 0.25, 0), ModParticles.PUFF, 9, 0.14);
                    ground(e.pos, e.motion.normalize().scale(-0.25), 14);
                }
            }
            case CHARGE -> burst(e.pos.add(0, 1, 0), ModParticles.RUNE, 10, 0.12);
            case ROAR, BEAM, RINGS -> {
                if (mc.player != null && mc.player.position().distanceToSqr(e.pos) < 144) {
                    shake = Math.max(shake, 0.4f);
                }
            }
            case PILLAR -> {
                burst(e.pos.add(0, 0.6, 0), ModParticles.SPARK, (int) (8 + e.size * 6), 0.3);
                if (near) {
                    shake = Math.max(shake, 0.45f);
                }
            }
            case FISSURE -> {
                ground(e.pos, Vec3.ZERO, 40);
                if (mc.player != null && mc.player.position().distanceToSqr(e.pos) < 144) {
                    shake = Math.max(shake, 0.9f);
                }
            }
            case CLAWS -> burst(e.pos, ModParticles.SPARK, 8, 0.25);
            case SOUL -> burst(e.pos, ModParticles.WISP, 5, 0.08);
            default -> {
            }
        }
    }

    /** migalhas do bloco sob o ponto, jogadas na direção pedida. */
    private static void ground(Vec3 pos, Vec3 push, int count) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        var state = level.getBlockState(net.minecraft.core.BlockPos.containing(pos.x, pos.y - 0.2, pos.z));
        if (state.isAir()) {
            return;
        }
        var particle = new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, state);
        for (int i = 0; i < count; i++) {
            level.addParticle(particle, pos.x + RANDOM.nextGaussian() * 0.25, pos.y + 0.1,
                    pos.z + RANDOM.nextGaussian() * 0.25, push.x * 8, 1.5, push.z * 8);
        }
    }

    /** enquanto dura o avanço: poeira nos pés e um vulto a cada dois ticks. */
    private static void follow(net.minecraft.client.multiplayer.ClientLevel level, Effect e) {
        Entity entity = level.getEntity(e.id);
        if (entity == null || e.motion.lengthSqr() < 0.01 || e.age > 8) {
            return;
        }
        Vec3 feet = entity.position();
        level.addParticle(ModParticles.PUFF, feet.x + RANDOM.nextGaussian() * 0.15, feet.y + 0.15,
                feet.z + RANDOM.nextGaussian() * 0.15, 0, 0.015, 0);
        if (e.age % 2 == 1) {
            e.trail.add(feet);
            e.facing.add(entity.getVisualRotationYInDegrees());
            ground(feet, e.motion.normalize().scale(-0.12), 3);
        }
        if (e.age == 8) {
            // freada
            burst(feet.add(0, 0.2, 0), ModParticles.PUFF, 6, 0.08);
            ground(feet, e.motion.normalize().scale(0.2), 8);
        }
    }

    private static void tick(Minecraft mc) {
        shake *= 0.75f;
        if (shake < 0.01f) {
            shake = 0;
        }
        if (mc.level == null || mc.isPaused()) {
            return;
        }
        ReleaseVfx.tick(mc.level);
        EFFECTS.removeIf(e -> ++e.age >= e.life);
        for (Effect e : EFFECTS) {
            if (e.kind == Fx.WAVE) {
                e.pos = e.pos.add(e.motion);
            }
            if (e.kind == Fx.DASH || e.kind == Fx.DODGE) {
                follow(mc.level, e);
            }
            if (e.kind == Fx.BOLT) {
                e.pos = e.pos.add(e.motion);
                mc.level.addParticle(ModParticles.WISP, e.pos.x, e.pos.y, e.pos.z, 0, 0, 0);
            } else if (e.kind == Fx.AURA || e.kind == Fx.CHARGE) {
                Entity entity = mc.level.getEntity(e.id);
                if (entity != null) {
                    mc.level.addParticle(ModParticles.WISP, entity.getRandomX(0.8), entity.getY() + 0.1,
                            entity.getRandomZ(0.8), 0, 0.12, 0);
                }
            }
        }
    }

    // ------------------------------------------------------------------ desenho

    private static void render(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        Vec3 camera = mc.gameRenderer.mainCamera().position();
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        PoseStack pose = context.poseStack();
        ReleaseVfx.render(context, pose, camera, partial);
        for (Effect e : EFFECTS) {
            float p = Mth.clamp((e.age + partial) / e.life, 0, 1);
            Vec3 pos = e.pos;
            // efeitos presos a alguém andam junto
            if (e.kind == Fx.AURA || e.kind == Fx.CHARGE || e.kind == Fx.BARRIER || e.kind == Fx.BUBBLE
                    || e.kind == Fx.SOULS) {
                Entity entity = mc.level.getEntity(e.id);
                if (entity != null) {
                    pos = entity.getPosition(partial);
                }
            } else if (e.kind == Fx.BOLT || e.kind == Fx.WAVE) {
                pos = e.pos.add(e.motion.scale(partial));
            }
            draw(context, pose, camera, e, pos.subtract(camera), p);
        }
    }

    private static void draw(LevelRenderContext context, PoseStack pose, Vec3 camera, Effect e, Vec3 at, float p) {
        // o lado de cada quadrado, virado para a câmera
        Vec3 toCamera = at.scale(-1).normalize();
        Vec3 right = new Vec3(0, 1, 0).cross(toCamera).normalize();
        Vec3 up = toCamera.cross(right).normalize();
        Vec3 x = new Vec3(1, 0, 0);
        Vec3 z = new Vec3(0, 0, 1);
        switch (e.kind) {
            case SLASH -> {
                Move move = Move.byId(e.id);
                Vec3 look = e.motion.normalize();
                Vec3 side = look.cross(new Vec3(0, 1, 0)).normalize();
                Vec3 over = side.cross(look).normalize();
                // inclina o plano do corte conforme o golpe
                double roll = switch (move) {
                    case SWORD1, AXE1, BLUNT1 -> 0.35;
                    case SWORD2, AXE2, BLUNT2 -> Math.PI - 0.3;
                    case SWORD3, AXE3, BLUNT3, BLUNT_HEAVY -> Math.PI / 2;
                    case FIST2 -> Math.PI;
                    case FIST3 -> -Math.PI / 2;
                    default -> 0.1;
                };
                Vec3 a = side.scale(Math.cos(roll)).add(over.scale(Math.sin(roll)));
                double radius = e.size * (move.name().startsWith("FIST") ? 0.32 : 0.62);
                quad(context, pose, Shape.ARC, at.subtract(look.scale(radius * 0.25)), a.scale(radius),
                        look.scale(radius), e.color, 1, p);
            }
            case HIT -> quad(context, pose, Shape.BURST, at, right.scale(0.7 * e.size), up.scale(0.7 * e.size),
                    e.color, 1, p);
            case HEAVY_HIT -> {
                quad(context, pose, Shape.BURST, at, right.scale(1.1 * e.size), up.scale(1.1 * e.size), e.color, 1, p);
                quad(context, pose, Shape.RING, at, right.scale(1.3 * e.size), up.scale(1.3 * e.size), e.color, 0.8f,
                        p);
            }
            case PARRY -> {
                quad(context, pose, Shape.BURST, at, right.scale(e.size), up.scale(e.size), e.color, 1, p);
                quad(context, pose, Shape.RING, at, right.scale(1.6 * e.size), up.scale(1.6 * e.size), 0xFFFFFF, 0.8f,
                        p);
            }
            case SHOCKWAVE -> quad(context, pose, Shape.RING, at.add(0, 0.08, 0), x.scale(e.size), z.scale(e.size),
                    e.color, 1, p);
            case NOVA -> {
                quad(context, pose, Shape.RING, at, x.scale(e.size), z.scale(e.size), e.color, 1, p);
                quad(context, pose, Shape.RING, at, right.scale(e.size), up.scale(e.size), e.color, 0.7f, p);
                quad(context, pose, Shape.BURST, at, right.scale(e.size * 0.5), up.scale(e.size * 0.5), e.color, 1, p);
            }
            case SONIC -> {
                for (int i = 0; i < 3; i++) {
                    float q = Mth.clamp(p * 1.5f - i * 0.25f, 0, 1);
                    if (q > 0 && q < 1) {
                        double r = e.size;
                        quad(context, pose, Shape.RING, at.add(0, -0.6 + i * 0.5, 0), x.scale(r), z.scale(r), e.color,
                                0.9f, q);
                    }
                }
            }
            case BOLT -> {
                double s = 0.38 * e.size;
                quad(context, pose, Shape.ORB, at, right.scale(s), up.scale(s), e.color, 1, (e.age % 20) / 20f);
                // rastro
                Vec3 back = e.motion.scale(-1.4);
                Vec3 wide = e.motion.cross(toCamera).normalize().scale(s * 0.6);
                strip(context, pose, Shape.BOLT, at.add(back), at, wide, e.color, 0.8f, 0.25f);
            }
            case BOLT_END -> {
                double s = 0.8 * e.size;
                quad(context, pose, Shape.BURST, at, right.scale(s), up.scale(s), e.color, 1, p);
                quad(context, pose, Shape.RING, at, right.scale(s * 1.4), up.scale(s * 1.4), e.color, 0.9f, p);
            }
            case AURA, CHARGE -> {
                double width = 0.85 * e.size;
                Vec3 centre = at.add(0, 1.15, 0);
                quad(context, pose, Shape.FLAME, centre.add(toCamera.scale(-0.3)), right.scale(width),
                        new Vec3(0, 1.45 * e.size, 0), e.color, 0.85f, p);
                quad(context, pose, Shape.FLAME, centre.add(toCamera.scale(0.35)), right.scale(-width * 0.7),
                        new Vec3(0, 1.1 * e.size, 0), e.color, 0.4f, p);
                quad(context, pose, Shape.RING, at.add(0, 0.06, 0), x.scale(1.3 * e.size), z.scale(1.3 * e.size),
                        e.color, 0.7f, (p * 4) % 1);
            }
            case BARRIER -> {
                double spin = (e.age + p) * 0.06;
                for (int i = 0; i < 6; i++) {
                    double angle = spin + i * Math.PI / 3;
                    Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
                    Vec3 side = new Vec3(-out.z, 0, out.x);
                    quad(context, pose, Shape.SHIELD, at.add(0, 1, 0).add(out.scale(0.95 * e.size)),
                            side.scale(0.52 * e.size), new Vec3(0, 1.05, 0), e.color, 0.8f, p);
                }
            }
            case BREATH -> {
                Entity entity = Minecraft.getInstance().level.getEntity(e.id);
                if (entity == null) {
                    return;
                }
                float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
                Vec3 look = entity.getViewVector(partial);
                Vec3 mouth = entity.getEyePosition(partial).add(0, -0.2, 0).add(look.scale(0.4)).subtract(camera);
                Vec3 wide = look.cross(new Vec3(0, 1, 0)).normalize();
                Vec3 tall = wide.cross(look).normalize();
                float phase = ((e.age + p) % 8) / 8f;
                for (Vec3 axis : new Vec3[]{wide, tall}) {
                    cone(context, pose, Shape.BOLT, mouth, mouth.add(look.scale(5)), axis.scale(0.15),
                            axis.scale(1.3), e.color, 0.9f, phase * 0.5f);
                    cone(context, pose, Shape.BOLT, mouth, mouth.add(look.scale(4)), axis.scale(0.1),
                            axis.scale(0.8), 0xFF9CF0, 0.7f, (phase + 0.5f) % 1 * 0.5f);
                }
            }
            case ELECTRIC, DRAIN -> {
                Vec3 end = at.add(e.motion);
                Vec3 wide = e.motion.cross(toCamera).normalize().scale(e.kind == Fx.DRAIN ? 0.22 : 0.4);
                strip(context, pose, Shape.BOLT, at, end, wide, e.color, 1, p);
                if (e.kind == Fx.ELECTRIC) {
                    strip(context, pose, Shape.BOLT, at, end, wide.scale(-0.7), 0xFFFFFF, 0.6f, (p + 0.33f) % 1);
                }
            }
            case DASH, DODGE -> {
                // riscos de velocidade em blocos e vultos quadrados atrás de quem avança
                Vec3 way = e.motion.lengthSqr() < 0.01 ? Vec3.ZERO : e.motion.normalize();
                if (way == Vec3.ZERO) {
                    quad(context, pose, Shape.HEX, at.add(0, 1, 0), right.scale(e.size), up.scale(e.size), e.color,
                            0.9f, p);
                    return;
                }
                Random random = new Random(e.seed);
                Vec3 wide = way.cross(toCamera).normalize();
                for (int i = 0; i < 6; i++) {
                    Vec3 start = at.add((random.nextDouble() - 0.5) * 1.1, 0.25 + random.nextDouble() * 1.5,
                            (random.nextDouble() - 0.5) * 1.1);
                    Vec3 end = start.add(way.scale(0.7 + random.nextDouble() * 1.3));
                    strip(context, pose, Shape.STREAK, start, end, wide.scale(0.04), i % 2 == 0 ? 0xFFFFFF : e.color,
                            0.9f, p);
                }
                for (int i = 0; i < e.trail.size(); i++) {
                    float fade = 1 - Mth.clamp((e.age - i * 2) / 9f, 0, 1);
                    if (fade > 0.05f) {
                        ghost(context, pose, e.trail.get(i).subtract(camera), e.facing.get(i), e.color, 0.55f * fade);
                    }
                }
            }
            case ROAR -> {
                // arcos de som que crescem e se afastam da boca
                Vec3 way = e.motion.normalize();
                Vec3 side = way.cross(new Vec3(0, 1, 0)).normalize();
                for (int i = 0; i < 5; i++) {
                    float q = Mth.clamp(p * 1.8f - i * 0.2f, 0, 1);
                    if (q > 0 && q < 1) {
                        double far = 0.8 + q * e.size;
                        double wide = 0.5 + q * e.size * 0.55;
                        quad(context, pose, Shape.RING, at.add(way.scale(far)).add(0, -0.2, 0), side.scale(wide),
                                new Vec3(0, wide * 0.7, 0), i % 2 == 0 ? e.color : 0xFFE0D0, 1 - q, 0.55f);
                    }
                }
            }
            case BEAM -> {
                Vec3 end = at.add(e.motion);
                Vec3 wide = e.motion.cross(toCamera).normalize().scale(e.size);
                strip(context, pose, Shape.BEAM, at, end, wide, e.color, 1, p);
                Vec3 flatWide = e.motion.cross(new Vec3(0, 1, 0)).normalize().scale(e.size * 0.7);
                strip(context, pose, Shape.BEAM, at, end, flatWide, e.color, 0.6f, p);
                quad(context, pose, Shape.BURST, at, right.scale(e.size * 2), up.scale(e.size * 2), e.color, 1, p);
                Vec3 along = e.motion.normalize();
                Vec3 side = along.cross(new Vec3(0, 1, 0)).normalize();
                Vec3 over = side.cross(along).normalize();
                for (int i = 1; i <= 4; i++) {
                    double r = e.size * (1 + p * 2.5);
                    quad(context, pose, Shape.HEX, at.add(e.motion.scale(i / 5.0)), side.scale(r), over.scale(r),
                            e.color, 0.8f * (1 - p), p);
                }
            }
            case RINGS -> {
                Vec3 along = e.motion.normalize();
                Vec3 side = along.cross(new Vec3(0, 1, 0)).normalize();
                Vec3 over = side.cross(along).normalize();
                int count = (int) Math.max(4, e.motion.length() * 0.8);
                for (int i = 0; i < count; i++) {
                    float q = Mth.clamp(p * 2.2f - i / (float) count, 0, 1);
                    if (q > 0 && q < 1) {
                        double r = e.size * (0.6 + q * 0.6);
                        quad(context, pose, Shape.RING, at.add(e.motion.scale((i + 0.5) / count)), side.scale(r),
                                over.scale(r), i % 2 == 0 ? e.color : 0xB8FFF4, 1 - q * q, 0.8f);
                    }
                }
                strip(context, pose, Shape.BEAM, at, at.add(e.motion), e.motion.cross(toCamera).normalize()
                        .scale(e.size * 0.22), e.color, 0.8f, p);
            }
            case PILLAR -> {
                Vec3 flatRight = new Vec3(right.x, 0, right.z).normalize();
                Vec3 top = at.add(0, 22, 0);
                strip(context, pose, Shape.BEAM, top, at, flatRight.scale(e.size), e.color, 0.95f, p);
                strip(context, pose, Shape.BEAM, top, at, flatRight.scale(e.size * 0.4), 0xFFFFFF, 0.9f, p);
                quad(context, pose, Shape.RING, at.add(0, 0.07, 0), x.scale(e.size * 2), z.scale(e.size * 2), e.color,
                        1, p);
            }
            case SIGIL -> {
                double grow = Math.min(1, 0.4 + e.age / 6.0);
                quad(context, pose, Shape.SIGIL, at.add(0, 0.09, 0), x.scale(e.size * grow), z.scale(e.size * grow),
                        e.color, 0.95f, p);
            }
            case CLAWS -> {
                Vec3 side = e.motion.cross(new Vec3(0, 1, 0)).normalize();
                Vec3 over = side.cross(e.motion).normalize();
                for (int i = -1; i <= 1; i += 2) {
                    Vec3 a = side.scale(Math.cos(0.7 * i)).add(over.scale(Math.sin(0.7 * i)));
                    Vec3 b = side.scale(-Math.sin(0.7 * i)).add(over.scale(Math.cos(0.7 * i)));
                    quad(context, pose, Shape.CLAW, at, a.scale(e.size * 0.8), b.scale(e.size),
                            i < 0 ? e.color : 0xFFF0E0, 1, p);
                }
            }
            case WAVE -> {
                Vec3 way = e.motion.normalize();
                Vec3 side = way.cross(new Vec3(0, 1, 0)).normalize().scale(e.size);
                quad(context, pose, Shape.WAVE, at.add(0, 1.2, 0), side, new Vec3(0, 1.3, 0), e.color, 0.95f, p);
                quad(context, pose, Shape.WAVE, at.add(way.scale(-0.8)).add(0, 0.95, 0), side.scale(-1.1),
                        new Vec3(0, 1.05, 0), 0x7FD0FF, 0.75f, p);
                quad(context, pose, Shape.WAVE, at.add(way.scale(0.6)).add(0, 0.55, 0), side.scale(0.85),
                        new Vec3(0, 0.65, 0), 0xBFEAFF, 0.7f, p);
            }
            case BUBBLE -> {
                Vec3 centre = at.add(0, e.size * 0.7, 0);
                double r = e.size * Math.min(1, 0.3 + e.age / 8.0);
                quad(context, pose, Shape.BUBBLE, centre, right.scale(r), up.scale(r), e.color, 0.9f,
                        (e.age % 40) / 40f);
            }
            case HANDS -> {
                Random random = new Random(e.seed);
                Vec3 flatRight = new Vec3(right.x, 0, right.z).normalize();
                for (int i = 0; i < 16; i++) {
                    double angle = random.nextDouble() * Math.PI * 2;
                    double reach = Math.sqrt(random.nextDouble()) * e.size;
                    double tall = 0.35 + random.nextDouble() * 0.4;
                    Vec3 base = at.add(Math.cos(angle) * reach, 0, Math.sin(angle) * reach);
                    int wait = random.nextInt(8);
                    float side = random.nextBoolean() ? 0.3f : -0.3f;
                    float q = Mth.clamp((p * e.life - wait) / Math.max(1f, e.life - 8), 0, 1);
                    if (q > 0) {
                        quad(context, pose, Shape.HAND, base.add(0, tall, 0), flatRight.scale(side),
                                new Vec3(0, tall, 0), e.color, 0.95f, q);
                    }
                }
            }
            case SOULS -> {
                double age = p * e.life;
                float fade = Mth.clamp((e.life - e.age) / 10f, 0, 1);
                for (int i = 0; i < 5; i++) {
                    double angle = age * 0.21 + i * Math.PI * 2 / 5;
                    Vec3 orbit = at.add(Math.cos(angle) * 1.15, 1.35 + Math.sin(age * 0.15 + i) * 0.35,
                            Math.sin(angle) * 1.15);
                    quad(context, pose, Shape.ORB, orbit, right.scale(0.24), up.scale(0.24), e.color, fade,
                            (e.age % 20) / 20f);
                    Vec3 tail = at.add(Math.cos(angle - 0.55) * 1.15, orbit.y - at.y, Math.sin(angle - 0.55) * 1.15);
                    strip(context, pose, Shape.BOLT, tail, orbit, up.scale(0.14), e.color, 0.6f * fade, 0.3f);
                }
            }
            case SOUL -> {
                Vec3 head = at.add(e.motion.scale(Math.min(1, p * 1.4)));
                Vec3 tail = at.add(e.motion.scale(Mth.clamp(p * 1.4 - 0.5, 0, 1)));
                quad(context, pose, Shape.ORB, head, right.scale(0.34), up.scale(0.34), e.color, 1, p);
                strip(context, pose, Shape.BOLT, tail, head, e.motion.cross(toCamera).normalize().scale(0.2), e.color,
                        0.9f, p * 0.6f);
            }
            case FISSURE -> {
                Random random = new Random(e.seed);
                float spread = Math.min(1, p * 2.5f);
                for (int i = 0; i < 9; i++) {
                    double angle = i * Math.PI * 2 / 9 + random.nextDouble() * 0.4;
                    Vec3 from = at.add(0, 0.08, 0);
                    for (int step = 1; step <= 3; step++) {
                        double turn = angle + (random.nextDouble() - 0.5) * 0.7;
                        Vec3 to = from.add(Math.cos(turn) * e.size / 3 * spread, 0,
                                Math.sin(turn) * e.size / 3 * spread);
                        Vec3 wide = to.subtract(from).cross(new Vec3(0, 1, 0)).normalize().scale(0.42 - step * 0.09);
                        strip(context, pose, Shape.BOLT, from, to, wide, i % 2 == 0 ? e.color : 0xFFB45A, 1,
                                p * 0.75f);
                        from = to;
                    }
                }
            }
            case HEAL -> {
                Vec3 centre = at.add(0, 1.1, 0);
                quad(context, pose, Shape.FLAME, centre, right.scale(0.9), new Vec3(0, 1.4, 0), e.color, 0.9f, p);
                quad(context, pose, Shape.RING, at.add(0, 0.06, 0), x.scale(1.6), z.scale(1.6), e.color, 0.9f, p);
            }
        }
    }

    /** um vulto de "blocos" com as medidas do jogador. */
    private static void ghost(LevelRenderContext context, PoseStack pose, Vec3 feet, float yaw, int color, float alpha) {
        double a = Math.toRadians(yaw);
        Vec3 side = new Vec3(Math.cos(a), 0, Math.sin(a));
        Vec3 front = new Vec3(-Math.sin(a), 0, Math.cos(a));
        // largura, profundidade, base, altura, deslocamento para o lado (em blocos)
        double[][] parts = {{0.47, 0.47, 1.4, 0.47, 0}, {0.47, 0.23, 0.7, 0.7, 0}, {0.23, 0.23, 0.7, 0.7, 0.36},
                {0.23, 0.23, 0.7, 0.7, -0.36}, {0.23, 0.23, 0, 0.7, 0.12}, {0.23, 0.23, 0, 0.7, -0.12}};
        for (double[] part : parts) {
            Vec3 centre = feet.add(side.scale(part[4])).add(0, part[2] + part[3] / 2, 0);
            Vec3 half = new Vec3(0, part[3] / 2, 0);
            Vec3 x = side.scale(part[0] / 2);
            Vec3 z = front.scale(part[1] / 2);
            quad(context, pose, Shape.SOLID, centre.add(z), x, half, color, alpha, 0);
            quad(context, pose, Shape.SOLID, centre.subtract(z), x, half, color, alpha, 0);
            quad(context, pose, Shape.SOLID, centre.add(x), z, half, color, alpha * 0.8f, 0);
            quad(context, pose, Shape.SOLID, centre.subtract(x), z, half, color, alpha * 0.8f, 0);
        }
    }

    /** um quadrado no mundo: centro (relativo à câmera) e os dois meios-lados. */
    static void quad(LevelRenderContext context, PoseStack pose, Shape shape, Vec3 c, Vec3 a, Vec3 b, int rgb,
                             float alpha, float progress) {
        emit(context, pose, shape, c.subtract(a).add(b), c.add(a).add(b), c.add(a).subtract(b),
                c.subtract(a).subtract(b), rgb, alpha, progress);
    }

    /** uma fita de {@code from} a {@code to}. */
    static void strip(LevelRenderContext context, PoseStack pose, Shape shape, Vec3 from, Vec3 to, Vec3 wide,
                              int rgb, float alpha, float progress) {
        cone(context, pose, shape, from, to, wide, wide, rgb, alpha, progress);
    }

    private static void cone(LevelRenderContext context, PoseStack pose, Shape shape, Vec3 from, Vec3 to, Vec3 near,
                             Vec3 far, int rgb, float alpha, float progress) {
        emit(context, pose, shape, from.add(near), to.add(far), to.subtract(far), from.subtract(near), rgb, alpha,
                progress);
    }

    private static void emit(LevelRenderContext context, PoseStack pose, Shape shape, Vec3 topLeft, Vec3 topRight,
                             Vec3 bottomRight, Vec3 bottomLeft, int rgb, float alpha, float progress) {
        float k = 2 * Math.round(Mth.clamp(progress, 0, 1) * 100);
        int color = (int) (Mth.clamp(alpha, 0, 1) * 255) << 24 | rgb & 0xFFFFFF;
        context.submitNodeCollector().submitCustomGeometry(pose, shape.type(), (matrix, buffer) -> {
            vertex(buffer, matrix, topLeft, k, 0, color);
            vertex(buffer, matrix, topRight, k + 1, 0, color);
            vertex(buffer, matrix, bottomRight, k + 1, 1, color);
            vertex(buffer, matrix, bottomLeft, k, 1, color);
        });
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, Vec3 at, float u, float v, int color) {
        buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setUv(u, v).setColor(color);
    }
}
