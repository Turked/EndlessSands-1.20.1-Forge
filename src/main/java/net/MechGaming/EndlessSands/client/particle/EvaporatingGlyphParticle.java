package net.MechGaming.EndlessSands.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

public final class EvaporatingGlyphParticle extends TextureSheetParticle {
    private EvaporatingGlyphParticle(ClientLevel level, double x, double y, double z,
                                     double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z);
        this.xd = dx;
        this.yd = dy + 0.045D;
        this.zd = dz;
        this.lifetime = 20 + this.random.nextInt(9);
        this.friction = 0.91F;
        this.hasPhysics = false;
        this.quadSize = 0.07F + this.random.nextFloat() * 0.04F;
        this.setColor(0.78F, 0.65F, 1.0F);
        this.pickSprite(sprites);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    public void tick() {
        super.tick();
        this.setAlpha(Math.min(1.0F, 2.0F * (1.0F - (float) this.age / this.lifetime)));
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                       double dx, double dy, double dz) {
            return new EvaporatingGlyphParticle(level, x, y, z, dx, dy, dz, this.sprites);
        }
    }
}
