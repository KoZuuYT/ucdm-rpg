package kmod.com.ucdmrpg.particle;

import kmod.com.ucdmrpg.UcdmRpg;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

/** As partículas próprias do mod. */
public final class ModParticles {
    /** faísca de impacto (estrela dourada que encolhe). */
    public static final SimpleParticleType SPARK = FabricParticleTypes.simple(true);
    /** lasca branca que gira e cai. */
    public static final SimpleParticleType SHARD = FabricParticleTypes.simple(true);
    /** fiapo de energia que sobe. */
    public static final SimpleParticleType WISP = FabricParticleTypes.simple(true);
    /** runa roxa das magias. */
    public static final SimpleParticleType RUNE = FabricParticleTypes.simple(true);

    /** nuvem quadrada de arranque e freada. */
    public static final SimpleParticleType PUFF = FabricParticleTypes.simple(true);
    /** quadradinho de dados dos cyberhumans. */
    public static final SimpleParticleType BIT = FabricParticleTypes.simple(true);
    /** pegada de energia dos demi-humans. */
    public static final SimpleParticleType PAW = FabricParticleTypes.simple(true);

    /** gota d'água das ondinas. */
    public static final SimpleParticleType DROP = FabricParticleTypes.simple(true);
    /** lasca de osso dos revenants. */
    public static final SimpleParticleType BONE = FabricParticleTypes.simple(true);

    private ModParticles() {
    }

    public static void register() {
        register("spark", SPARK);
        register("shard", SHARD);
        register("wisp", WISP);
        register("rune", RUNE);
        register("puff", PUFF);
        register("bit", BIT);
        register("paw", PAW);
        register("drop", DROP);
        register("bone", BONE);
    }

    private static void register(String name, SimpleParticleType type) {
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, UcdmRpg.id(name), type);
    }
}
