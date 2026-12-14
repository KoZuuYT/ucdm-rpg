package kmod.com.ucdmrpg.client.vfx;

import com.mojang.blaze3d.vertex.PoseStack;
import kmod.com.ucdmrpg.character.CharacterSheet;
import kmod.com.ucdmrpg.character.Characters;
import kmod.com.ucdmrpg.client.vfx.VfxTypes.Shape;
import kmod.com.ucdmrpg.combat.Fx;
import kmod.com.ucdmrpg.particle.ModParticles;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * A liberação de poder: enquanto alguém segura a tecla, cada raça tem a sua própria forma, partículas e sons, e
 * tudo cresce junto com a porcentagem. O servidor só avisa quem está liberando e quanto.
 */
public final class ReleaseVfx {
    private static final class Charge {
        int age;
        int silent;
        float power;
        float fade;
    }

    private static final Map<Integer, Charge> ACTIVE = new HashMap<>();
    private static final Random RANDOM = new Random();

    private ReleaseVfx() {
    }

    static void clear() {
        ACTIVE.clear();
    }

    /** quanto (0 a 1) o jogador desta tela está liberando agora: usado pelo HUD. */
    public static float local() {
        var player = Minecraft.getInstance().player;
        Charge charge = player == null ? null : ACTIVE.get(player.getId());
        return charge == null ? 0 : charge.fade * (0.35f + 0.65f * charge.power);
    }

    private static CharacterSheet sheet(Entity entity) {
        return entity.getAttached(Characters.SHEET);
    }

    public static int color(CharacterSheet sheet) {
        return switch (sheet.race()) {
            case "cyberhuman" -> 0x35E0FF;
            case "demihuman" -> switch (sheet.variant()) {
                case "fox" -> 0xFF7A2E;
                case "dog" -> 0xE0A850;
                default -> 0xFF8FB0;
            };
            case "beast" -> switch (sheet.variant()) {
                case "winged" -> 0xE0508A;
                case "draconic" -> 0x9A40E0;
                default -> 0xE83A28;
            };
            case "ondina" -> 0x3F8CFF;
            case "revenant" -> 0x8FD88A;
            case "wardenborn" -> 0x14C4BC;
            default -> 0xFFD66A;
        };
    }

    /** o servidor avisa a cada poucos ticks. */
    static void pulse(int id, float power) {
        ClientLevel level = Minecraft.getInstance().level;
        Entity entity = level == null ? null : level.getEntity(id);
        if (entity == null || sheet(entity) == null) {
            return;
        }
        Charge charge = ACTIVE.get(id);
        if (charge == null) {
            charge = new Charge();
            charge.power = power;
            ACTIVE.put(id, charge);
            ignite(level, entity, sheet(entity));
        }
        charge.silent = 0;
        if (charge.power < 0.505f && power >= 0.505f) {
            // passou de 50%: daqui para cima é sobrecarga
            Vfx.local(Fx.NOVA, id, entity.position().add(0, 1, 0), Vec3.ZERO, 0xFFD66A, 2.2f, 10);
            sound(level, entity, SoundEvents.BEACON_POWER_SELECT, 0.8f, 1.5f);
        }
        if (charge.power < 0.999f && power >= 0.999f) {
            Vfx.local(Fx.NOVA, id, entity.position().add(0, 1, 0), Vec3.ZERO, color(sheet(entity)), 4, 16);
            Vfx.local(Fx.SHOCKWAVE, id, entity.position(), Vec3.ZERO, color(sheet(entity)), 6, 18);
            sound(level, entity, SoundEvents.TOTEM_USE, 0.5f, 1.4f);
            sound(level, entity, SoundEvents.GENERIC_EXPLODE.value(), 0.4f, 1.6f);
        }
        charge.power = power;
    }

    private static void sound(ClientLevel level, Entity entity, SoundEvent event, float volume, float pitch) {
        level.playLocalSound(entity.getX(), entity.getY(), entity.getZ(), event, SoundSource.PLAYERS, volume, pitch,
                false);
    }

    private static void add(ClientLevel level, ParticleOptions particle, Vec3 at, double dx, double dy, double dz) {
        level.addParticle(particle, at.x, at.y, at.z, dx, dy, dz);
    }

    private static Vec3 around(Vec3 centre, double angle, double radius, double up) {
        return centre.add(Math.cos(angle) * radius, up, Math.sin(angle) * radius);
    }

    /** migalhas do bloco em que a pessoa pisa, arrancadas pela força. */
    private static void debris(ClientLevel level, Entity entity, int count, double radius, double lift) {
        var state = level.getBlockState(entity.blockPosition().below());
        if (state.isAir()) {
            return;
        }
        var particle = new BlockParticleOption(ParticleTypes.BLOCK, state);
        for (int i = 0; i < count; i++) {
            Vec3 at = around(entity.position(), RANDOM.nextDouble() * Math.PI * 2, 0.3 + RANDOM.nextDouble() * radius,
                    0.1);
            add(level, particle, at, 0, lift, 0);
        }
    }

    /** o estouro do começo: diz de que raça é antes mesmo de a aura crescer. */
    private static void ignite(ClientLevel level, Entity entity, CharacterSheet sheet) {
        Vec3 at = entity.position();
        int color = color(sheet);
        Vfx.local(Fx.SHOCKWAVE, entity.getId(), at, Vec3.ZERO, color, 3.2f, 14);
        debris(level, entity, 24, 1.4, 0.35);
        switch (sheet.race()) {
            case "cyberhuman" -> {
                sound(level, entity, SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.8f, 1.6f);
                sound(level, entity, SoundEvents.BEACON_ACTIVATE, 0.8f, 1.8f);
            }
            case "demihuman" -> sound(level, entity, switch (sheet.variant()) {
                case "fox" -> SoundEvents.FOX_SCREECH;
                case "dog" -> SoundEvents.WOLF_SHAKE;
                default -> SoundEvents.FOX_SNIFF;
            }, 0.9f, 1.1f);
            case "beast" -> sound(level, entity, SoundEvents.RAVAGER_ROAR, 0.9f,
                    sheet.variant().equals("draconic") ? 0.75f : 1f);
            case "ondina" -> {
                sound(level, entity, SoundEvents.CONDUIT_ACTIVATE, 0.9f, 1.3f);
                sound(level, entity, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 0.7f, 1.1f);
            }
            case "revenant" -> {
                sound(level, entity, SoundEvents.SOUL_ESCAPE.value(), 2f, 0.7f);
                sound(level, entity, SoundEvents.SKELETON_AMBIENT, 0.6f, 0.6f);
            }
            case "wardenborn" -> {
                sound(level, entity, SoundEvents.SCULK_SHRIEKER_SHRIEK, 0.4f, 1.4f);
                sound(level, entity, SoundEvents.WARDEN_HEARTBEAT, 1.2f, 0.8f);
            }
            default -> {
                sound(level, entity, SoundEvents.FIRECHARGE_USE, 0.9f, 0.7f);
                sound(level, entity, SoundEvents.BEACON_ACTIVATE, 0.9f, 1.2f);
            }
        }
    }

    static void tick(ClientLevel level) {
        ACTIVE.entrySet().removeIf(entry -> {
            Entity entity = level.getEntity(entry.getKey());
            Charge charge = entry.getValue();
            if (entity == null || sheet(entity) == null) {
                return true;
            }
            charge.age++;
            boolean on = ++charge.silent <= 6;
            charge.fade = Mth.clamp(charge.fade + (on ? 0.18f : -0.14f), 0, 1);
            if (charge.silent == 7) {
                // solta a tecla: a força se recolhe
                Vfx.local(Fx.BOLT_END, entity.getId(), entity.position().add(0, 1, 0), Vec3.ZERO,
                        color(sheet(entity)), 1.6f, 10);
                sound(level, entity, SoundEvents.BEACON_DEACTIVATE, 0.5f, 1.3f + charge.power * 0.4f);
            }
            if (on) {
                emit(level, entity, sheet(entity), charge);
            }
            return !on && charge.fade <= 0;
        });
    }

    private static void emit(ClientLevel level, Entity entity, CharacterSheet sheet, Charge charge) {
        Vec3 feet = entity.position();
        float power = charge.power;
        int age = charge.age;
        float pitch = 0.6f + power * 1.2f;
        double spin = age * 0.35;
        if (age % 5 == 0) {
            debris(level, entity, 1 + Math.round(power * 4), 1.6, 0.18 + power * 0.2);
        }
        switch (sheet.race()) {
            case "cyberhuman" -> {
                // hélice dupla de "bits" e faíscas elétricas
                for (int i = 0; i < 2; i++) {
                    Vec3 at = around(feet, spin + i * Math.PI, 0.75, (age % 24) / 12.0);
                    add(level, ModParticles.BIT, at, 0, 0.03, 0);
                }
                if (RANDOM.nextFloat() < 0.3f + power * 0.6f) {
                    add(level, ParticleTypes.ELECTRIC_SPARK, around(feet, RANDOM.nextDouble() * 7, 0.6,
                            RANDOM.nextDouble() * 1.8), 0, 0.1, 0);
                }
                if (age % Math.max(3, 12 - Math.round(power * 9)) == 0) {
                    Vec3 from = around(feet, RANDOM.nextDouble() * 7, 1.1, 0.1);
                    Vfx.local(Fx.ELECTRIC, entity.getId(), from, feet.add(0, 0.8 + RANDOM.nextDouble(), 0)
                            .subtract(from), 0x35E0FF, 1, 5);
                }
                if (age % 4 == 0) {
                    float[] steps = {1, 1.26f, 1.5f, 2};
                    sound(level, entity, SoundEvents.NOTE_BLOCK_BIT.value(), 0.35f,
                            Math.min(2, steps[age / 4 % 4] * (0.5f + power * 0.5f)));
                }
            }
            case "demihuman" -> {
                // pegadas de energia girando e subindo; a raposa solta fogo-fátuo
                for (int i = 0; i < 2; i++) {
                    Vec3 at = around(feet, spin * 1.3 + i * Math.PI, 0.9, 0.2 + ((age * 3 + i * 20) % 40) / 22.0);
                    add(level, sheet.variant().equals("fox") ? ParticleTypes.FLAME : ModParticles.PAW, at, 0, 0.02, 0);
                }
                if (sheet.variant().equals("fox") && age % 6 == 0) {
                    add(level, ParticleTypes.SOUL_FIRE_FLAME, around(feet, spin, 0.7, 1.4), 0, 0.06, 0);
                }
                if (age % 24 == 0) {
                    sound(level, entity, switch (sheet.variant()) {
                        case "fox" -> SoundEvents.FOX_AMBIENT;
                        case "dog" -> SoundEvents.WOLF_SHAKE;
                        default -> SoundEvents.FOX_SNIFF;
                    }, 0.6f, pitch);
                }
                if (age % 8 == 0) {
                    sound(level, entity, SoundEvents.FIRE_AMBIENT, 0.8f, pitch);
                }
            }
            case "beast" -> {
                if (RANDOM.nextFloat() < 0.25f + power * 0.5f) {
                    add(level, ParticleTypes.LAVA, around(feet, RANDOM.nextDouble() * 7, 0.8, 0.1), 0, 0, 0);
                }
                for (int i = 0; i < 1 + power * 2; i++) {
                    add(level, ParticleTypes.FLAME, around(feet, RANDOM.nextDouble() * 7, 0.7, 0.1), 0,
                            0.08 + power * 0.1, 0);
                }
                if (age % Math.max(8, 20 - Math.round(power * 12)) == 0) {
                    debris(level, entity, 16, 2.2, 0.45);
                    sound(level, entity, SoundEvents.RAVAGER_STEP, 0.9f, 0.6f + power * 0.3f);
                    Vfx.local(Fx.SHOCKWAVE, entity.getId(), feet, Vec3.ZERO, color(sheet), 2 + power * 2, 9);
                }
            }
            case "ondina" -> {
                for (int i = 0; i < 3; i++) {
                    double angle = spin + i * Math.PI * 2 / 3;
                    double up = ((age + i * 10) % 30) / 14.0;
                    add(level, ParticleTypes.FALLING_WATER, around(feet, angle, 0.9, up + 0.4), 0, 0, 0);
                    add(level, ParticleTypes.BUBBLE_POP, around(feet, -angle, 0.65, up), 0, 0.02, 0);
                }
                if (age % 3 == 0) {
                    add(level, ParticleTypes.SPLASH, around(feet, RANDOM.nextDouble() * 7, 1, 0.1), 0, 0, 0);
                }
                if (age % 10 == 0) {
                    sound(level, entity, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, 1f, pitch);
                }
            }
            case "revenant" -> {
                for (int i = 0; i < 3; i++) {
                    add(level, ParticleTypes.SOUL_FIRE_FLAME, around(feet, spin * 0.5 + i * Math.PI * 2 / 3, 1.1,
                            0.1), 0, 0.01 + power * 0.03, 0);
                }
                if (age % Math.max(2, 7 - Math.round(power * 5)) == 0) {
                    add(level, ParticleTypes.SOUL, around(feet, RANDOM.nextDouble() * 7, 0.8, 0.2), 0, 0.07, 0);
                    add(level, ParticleTypes.SMOKE, around(feet, RANDOM.nextDouble() * 7, 0.6, 0.4), 0, 0.04, 0);
                }
                if (age % 14 == 0) {
                    sound(level, entity, SoundEvents.SOUL_ESCAPE.value(), 1.4f, pitch * 0.7f);
                }
            }
            case "wardenborn" -> {
                if (RANDOM.nextFloat() < 0.3f + power * 0.6f) {
                    add(level, ParticleTypes.SCULK_CHARGE_POP, around(feet, RANDOM.nextDouble() * 7, 0.8,
                            RANDOM.nextDouble() * 1.8), 0, 0.03, 0);
                }
                if (age % 6 == 0) {
                    add(level, ParticleTypes.SCULK_SOUL, around(feet, spin, 0.9, 0.2), 0, 0.06, 0);
                }
                // batimento: dois pulsos seguidos, cada vez mais rápidos
                int beat = Math.max(14, 32 - Math.round(power * 18));
                if (age % beat == 0 || age % beat == 5) {
                    Vfx.local(Fx.SONIC, entity.getId(), feet.add(0, 1, 0), Vec3.ZERO, 0x14C4BC, 2 + power * 3, 12);
                    sound(level, entity, SoundEvents.WARDEN_HEARTBEAT, 0.9f, 0.7f + power * 0.7f);
                }
                if (age % 9 == 0) {
                    sound(level, entity, SoundEvents.SCULK_CLICKING, 0.6f, pitch);
                }
            }
            default -> {
                for (int i = 0; i < 1 + power * 3; i++) {
                    add(level, ModParticles.WISP, around(feet, RANDOM.nextDouble() * 7, 0.6 + RANDOM.nextDouble() * 0.5,
                            0.1), 0, 0.12 + power * 0.15, 0);
                }
                if (age % 7 == 0) {
                    add(level, ModParticles.SPARK, around(feet, RANDOM.nextDouble() * 7, 0.9,
                            RANDOM.nextDouble() * 1.6), 0, 0.05, 0);
                }
                if (age % 6 == 0) {
                    sound(level, entity, SoundEvents.FIRE_AMBIENT, 1f, pitch);
                }
                if (age % 20 == 0) {
                    sound(level, entity, SoundEvents.BEACON_AMBIENT, 0.8f, pitch);
                }
            }
        }
    }

    static void render(LevelRenderContext context, PoseStack pose, Vec3 camera, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        ACTIVE.forEach((id, charge) -> {
            Entity entity = mc.level.getEntity(id);
            if (entity == null || sheet(entity) == null || charge.fade <= 0) {
                return;
            }
            // na primeira pessoa a aura do próprio jogador fica só no chão, para não tapar a visão
            boolean own = entity == mc.player && mc.options.getCameraType().isFirstPerson();
            shapes(context, pose, entity.getPosition(partial).subtract(camera), sheet(entity), charge,
                    charge.age + partial, own);
        });
    }

    private static void shapes(LevelRenderContext context, PoseStack pose, Vec3 at, CharacterSheet sheet, Charge charge,
                               float age, boolean own) {
        Vec3 toCamera = at.scale(-1).normalize();
        Vec3 right = new Vec3(0, 1, 0).cross(toCamera).normalize();
        Vec3 x = new Vec3(1, 0, 0);
        Vec3 z = new Vec3(0, 0, 1);
        int color = color(sheet);
        float power = charge.power;
        float alpha = charge.fade;
        double size = (0.7 + power * 0.7) * (0.8 + 0.2 * alpha);
        float loop = (age % 20) / 20f;
        float flow = 0.2f + (age % 30) / 30f * 0.5f;
        // o círculo no chão todos têm
        Vfx.quad(context, pose, Shape.RING, at.add(0, 0.05, 0), x.scale(1.2 + power), z.scale(1.2 + power), color,
                0.7f * alpha, (age % 14) / 14f);
        switch (sheet.race()) {
            case "cyberhuman" -> {
                // anéis hexagonais varrendo o corpo de baixo para cima
                for (int i = 0; i < 3; i++) {
                    float q = ((age + i * 9) % 27) / 27f;
                    double r = (0.95 + power * 0.35) * (1 - 0.25 * q);
                    Vfx.quad(context, pose, Shape.HEX, at.add(0, 0.1 + q * 2.1, 0), x.scale(r), z.scale(r), color,
                            alpha * (1 - q * 0.6f), loop);
                }
                if (!own) {
                    Vfx.quad(context, pose, Shape.SHIELD, at.add(0, 1.05, 0).add(toCamera.scale(-0.4)),
                            right.scale(0.8 * size), new Vec3(0, 1.3, 0), color, 0.35f * alpha * power, flow);
                }
            }
            case "demihuman" -> {
                if (!own) {
                    flame(context, pose, at, right, toCamera, color, size * 0.85, alpha * 0.8f, flow);
                }
                // três fogos-fátuos em órbita
                for (int i = 0; i < 3; i++) {
                    double angle = age * 0.17 + i * Math.PI * 2 / 3;
                    Vec3 orb = at.add(Math.cos(angle) * 1.15, 1 + Math.sin(angle * 2) * 0.35, Math.sin(angle) * 1.15);
                    double s = 0.14 + power * 0.12;
                    Vec3 side = new Vec3(0, 1, 0).cross(orb.scale(-1).normalize()).normalize();
                    Vfx.quad(context, pose, Shape.ORB, orb, side.scale(s), new Vec3(0, s, 0),
                            sheet.variant().equals("fox") ? 0x5AB0FF : color, alpha, loop);
                }
            }
            case "beast" -> {
                if (!own) {
                    flame(context, pose, at, right, toCamera, color, size * 1.2, alpha, flow);
                    flame(context, pose, at, right, toCamera, 0xFFB02E, size * 0.7, alpha * 0.7f, (flow + 0.3f) % 1);
                }
                Vfx.quad(context, pose, Shape.BURST, at.add(0, 0.07, 0), x.scale(1.4 + power), z.scale(1.4 + power),
                        color, 0.8f * alpha, 0.35f + 0.15f * Mth.sin(age * 0.5f));
            }
            case "ondina" -> {
                // anéis de água subindo em espiral
                for (int i = 0; i < 4; i++) {
                    float q = ((age + i * 8) % 32) / 32f;
                    double r = (0.6 + 0.5 * Mth.sin(q * Mth.PI)) * (1 + power * 0.4);
                    Vec3 tilt = new Vec3(0, Mth.sin(age * 0.2f + i) * 0.18, 0);
                    Vfx.quad(context, pose, Shape.HEX, at.add(0, q * 2.3, 0), x.scale(r).add(tilt), z.scale(r),
                            i % 2 == 0 ? color : 0x9FE4FF, alpha * (1 - q), (age % 12) / 12f);
                }
            }
            case "revenant" -> {
                if (!own) {
                    flame(context, pose, at, right, toCamera, 0x2E6B52, size * 1.1, alpha * 0.9f, flow);
                    flame(context, pose, at, right, toCamera, color, size * 0.65, alpha * 0.8f, (flow + 0.5f) % 1);
                }
            }
            case "wardenborn" -> {
                if (!own) {
                    flame(context, pose, at, right, toCamera, 0x0A3A44, size, alpha, flow);
                    Vec3 chest = at.add(0, 1.15, 0).add(toCamera.scale(0.45));
                    double s = 0.18 + 0.1 * Math.max(0, Mth.sin(age * (0.3f + power * 0.4f))) + power * 0.1;
                    Vfx.quad(context, pose, Shape.ORB, chest, right.scale(s), new Vec3(0, s, 0), color, alpha, loop);
                }
            }
            default -> {
                if (!own) {
                    flame(context, pose, at, right, toCamera, color, size, alpha, flow);
                    flame(context, pose, at, right, toCamera, 0xFFF6D8, size * 0.6, alpha * 0.6f, (flow + 0.4f) % 1);
                }
                for (int i = 0; i < 5; i++) {
                    float q = ((age * 1.4f + i * 8) % 30) / 30f;
                    double angle = i * 2.4;
                    Vec3 base = at.add(Math.cos(angle) * 1.1, q * 2.4, Math.sin(angle) * 1.1);
                    Vfx.strip(context, pose, Shape.STREAK, base, base.add(0, 0.5 + power * 0.4, 0),
                            right.scale(0.035), 0xFFF0B0, alpha * (1 - q), 0.2f);
                }
            }
        }
        // acima de 50% aparecem raios de sobrecarga
        if (power > 0.5f && ((int) age) % 6 < 3 && !own) {
            Random random = new Random((long) ((int) age / 6) * 31 + color);
            for (int i = 0; i < 2; i++) {
                double angle = random.nextDouble() * Math.PI * 2;
                Vec3 from = at.add(Math.cos(angle) * 0.7, random.nextDouble() * 0.6, Math.sin(angle) * 0.7);
                Vec3 to = from.add(random.nextDouble() - 0.5, 0.8 + random.nextDouble(), random.nextDouble() - 0.5);
                Vfx.strip(context, pose, Shape.BOLT, from, to, right.scale(0.18), 0xFFF0A0, alpha, flow);
            }
        }
    }

    private static void flame(LevelRenderContext context, PoseStack pose, Vec3 at, Vec3 right, Vec3 toCamera, int color,
                              double size, float alpha, float progress) {
        Vec3 centre = at.add(0, 0.95 * size + 0.1, 0);
        Vfx.quad(context, pose, Shape.FLAME, centre.add(toCamera.scale(-0.35)), right.scale(0.85 * size),
                new Vec3(0, 1.2 * size, 0), color, 0.85f * alpha, progress);
        Vfx.quad(context, pose, Shape.FLAME, centre.add(toCamera.scale(0.4)), right.scale(-0.6 * size),
                new Vec3(0, 0.95 * size, 0), color, 0.35f * alpha, progress);
    }
}
