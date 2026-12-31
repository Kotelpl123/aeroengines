package com.aeroengines.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/** A billow of rocket smoke: shot out fast, soon slowed down by the air, swelling and fading. It rolls out over the ground. */
final class ExhaustSmoke extends TextureSheetParticle {
    private static final float OPACITY = 0.6f;
    private final float small, big;

    private ExhaustSmoke(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites, float scale) {
        super(level, x, y, z);
        xd = vx;
        yd = vy;
        zd = vz;
        lifetime = 40 + random.nextInt(35);
        small = scale * (0.35f + 0.2f * random.nextFloat());
        big = scale * (1.3f + 0.7f * random.nextFloat());
        quadSize = small;
        friction = 0.93f;
        gravity = -0.012f;
        hasPhysics = true;
        speedUpWhenYMotionIsBlocked = true;
        float shade = 0.70f + 0.2f * random.nextFloat();
        setColor(shade, shade, shade * 0.98f);
        setAlpha(OPACITY);
        pickSprite(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        float done = Math.min(1, age / (float) lifetime);
        quadSize = Mth.lerp(Mth.sqrt(done), small, big);
        setAlpha(OPACITY * Math.min(1, 1.6f * (1 - done)));
    }

    @Override
    public ParticleRenderType getRenderType() {
        return SoftParticles.SHEET;
    }

    record Provider(SpriteSet sprites, float scale) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
            return new ExhaustSmoke(level, x, y, z, vx, vy, vz, sprites, scale);
        }
    }
}
