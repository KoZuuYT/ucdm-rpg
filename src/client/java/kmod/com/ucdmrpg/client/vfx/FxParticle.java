package kmod.com.ucdmrpg.client.vfx;

import kmod.com.ucdmrpg.particle.ModParticles;
import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteSet;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** As partículas do mod: brilham sozinhas, trocam de quadro ao longo da vida e encolhem no fim. */
public class FxParticle extends SingleQuadParticle {
    private final FabricSpriteSet sprites;
    private final float size;
    private final float spin;

    private FxParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz,
                       FabricSpriteSet sprites, int life, float size, float drag, float weight, float spin) {
        super(level, x, y, z, sprites.first());
        this.sprites = sprites;
        this.xd = dx;
        this.yd = dy;
        this.zd = dz;
        this.lifetime = life + this.random.nextInt(life / 2 + 1);
        this.size = size * (0.75f + this.random.nextFloat() * 0.5f);
        this.quadSize = this.size;
        this.friction = drag;
        this.gravity = weight;
        this.spin = spin * (this.random.nextFloat() - 0.5f);
        this.hasPhysics = false;
    }

    @Override
    public void tick() {
        super.tick();
        float p = this.age / (float) this.lifetime;
        setSprite(this.sprites.get(Math.min(this.age, this.lifetime), this.lifetime));
        this.quadSize = this.size * (p < 0.6f ? 1 : Math.max(0.1f, 1 - (p - 0.6f) / 0.4f));
        this.oRoll = this.roll;
        this.roll += this.spin;
    }

    @Override
    protected int getLightCoords(float partialTick) {
        return 0xF000F0;
    }

    @Override
    protected Layer getLayer() {
        return Layer.TRANSLUCENT;
    }

    private static void provider(SimpleParticleType type, int life, float size, float drag, float weight, float spin) {
        ParticleProviderRegistry.getInstance().register(type, sprites -> (ParticleProvider<SimpleParticleType>)
                (options, level, x, y, z, dx, dy, dz, random) -> (Particle) new FxParticle(level, x, y, z, dx, dy, dz,
                        sprites, life, size, drag, weight, spin));
    }

    public static void register() {
        provider(ModParticles.SPARK, 8, 0.14f, 0.82f, 0.1f, 0);
        provider(ModParticles.SHARD, 12, 0.11f, 0.9f, 0.7f, 1.2f);
        provider(ModParticles.WISP, 14, 0.1f, 0.92f, -0.04f, 0.2f);
        provider(ModParticles.RUNE, 20, 0.13f, 0.86f, -0.02f, 0.15f);
        provider(ModParticles.PUFF, 8, 0.19f, 0.86f, -0.01f, 0);
        provider(ModParticles.BIT, 14, 0.09f, 0.92f, -0.01f, 0);
        provider(ModParticles.PAW, 14, 0.14f, 0.9f, -0.02f, 0);
        provider(ModParticles.DROP, 14, 0.1f, 0.93f, 0.55f, 0);
        provider(ModParticles.BONE, 16, 0.12f, 0.9f, 0.6f, 1.4f);
    }
}
