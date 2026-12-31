package com.aeroengines.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.util.Mth;

/** Smoke, dust, steam, frost: a small cloud in any colour, that spreads and thins out. */
final class Haze extends TextureSheetParticle {
    /**
     * @param small    size at first, and at the end [m]
     * @param ticks    how long it lasts, at least
     * @param rises    up (above 0) or down each tick
     * @param friction what is left of its speed after a tick
     * @param comes    share of its time that it takes to be seen fully
     */
    record Kind(float small, float big, int ticks, float rises, float friction, float comes) {
        /** Hot: oil smoke, soot, steam. */
        static final Kind SMOKE = new Kind(0.12f, 0.75f, 34, 0.0040f, 0.94f, 0.05f);
        /** Heavy: dust off the ground, spray, vapour of liquid oxygen. */
        static final Kind DUST = new Kind(0.18f, 0.95f, 30, -0.0022f, 0.90f, 0.10f);
        /** Ice behind an aircraft high up: it comes a little behind the engine, stays where it is, and widens slowly. */
        static final Kind TRAIL = new Kind(0.35f, 2.6f, 260, 0, 0.80f, 0.04f);
    }

    /** How bright smoke is once there is little of it. */
    private static final float THIN = 0.5f;
    private final Kind kind;
    private final float small, big, thick, red, green, blue;

    private Haze(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites, Kind kind, ColorParticleOption colour) {
        super(level, x, y, z);
        this.kind = kind;
        xd = vx;
        yd = vy;
        zd = vz;
        lifetime = kind.ticks + random.nextInt(kind.ticks / 2);
        small = kind.small * (0.8f + 0.4f * random.nextFloat());
        big = kind.big * (0.8f + 0.5f * random.nextFloat());
        thick = colour.getAlpha();
        quadSize = small;
        friction = kind.friction;
        hasPhysics = kind != Kind.TRAIL;
        speedUpWhenYMotionIsBlocked = true;
        // no two billows are alike; in black smoke that shows as a little grey
        float shade = 0.88f + 0.12f * random.nextFloat(), grey = 0.09f * random.nextFloat() * (1 - colour.getRed());
        red = colour.getRed() * shade + grey;
        green = colour.getGreen() * shade + grey;
        blue = colour.getBlue() * shade + grey;
        setColor(red, green, blue);
        setAlpha(0);
        roll = oRoll = random.nextFloat() * Mth.TWO_PI;
        pickSprite(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        yd += kind.rises;
        float done = Math.min(1, age / (float) lifetime);
        quadSize = Mth.lerp(Mth.sqrt(done), small, big);
        if (kind == Kind.SMOKE && red < THIN) {
            // black smoke turns grey as it mixes with air
            float mixed = 0.55f * done;
            setColor(Mth.lerp(mixed, red, THIN), Mth.lerp(mixed, green, THIN), Mth.lerp(mixed, blue, THIN));
        }
        setAlpha(thick * Math.min(1, done / kind.comes) * Math.min(1, 1.5f * (1 - done)));
    }

    @Override
    public ParticleRenderType getRenderType() {
        return SoftParticles.SHEET;
    }

    record Provider(SpriteSet sprites, Kind kind) implements ParticleProvider<ColorParticleOption> {
        @Override
        public Particle createParticle(ColorParticleOption colour, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
            return new Haze(level, x, y, z, vx, vy, vz, sprites, kind, colour);
        }
    }
}
