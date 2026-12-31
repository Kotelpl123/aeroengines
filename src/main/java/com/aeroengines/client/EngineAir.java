package com.aeroengines.client;

import com.aeroengines.ClientConfig;
import com.aeroengines.ModRegistry;
import com.aeroengines.block.EngineCore;
import com.aeroengines.block.EngineGeometry;
import com.aeroengines.block.Exhaust;
import com.aeroengines.block.Surroundings;
import com.aeroengines.sim.EngineSim;
import com.aeroengines.sim.EngineSpec;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.FastColor;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** What an engine does to the air round it that one can see: burnt oil, flames, frost, trails, and what it blows off the ground. */
final class EngineAir {
    /** Exhaust turns to ice at once below this [°C]. */
    private static final double TRAIL = -36;

    private final EngineCore core;
    private final ClientEngine engine;

    EngineAir(EngineCore core, ClientEngine engine) {
        this.core = core;
        this.engine = engine;
    }

    static ParticleOptions smoke(double alpha, int rgb) {
        return ModRegistry.cloud(ModRegistry.HAZE, alpha, rgb);
    }

    private static double spread(RandomSource random, double range) {
        return (random.nextDouble() * 2 - 1) * range;
    }

    private boolean rain;
    private int lookAgain;

    void tick(Level level) {
        EngineSim sim = core.sim;
        RandomSource random = level.random;
        EngineSpec spec = core.spec;
        EngineGeometry size = EngineGeometry.of(spec.base);
        if (sim.fire > 0) {
            fire(random, size, sim.fire);
        }
        if (sim.isLit()) {
            oilSmoke(random, spec, size);
            if (ClientConfig.TRAILS.get()) {
                trail(random, spec, size);
                if (!spec.family.drivesShaft() && spec.family != EngineSpec.Family.ION && engine.thrust > 0.15f) {
                    blast(level, random, spec, size);
                }
            }
        } else {
            frost(random, spec, size);
        }
        if (lookAgain-- <= 0) {
            // only the server keeps this among the conditions
            lookAgain = 20;
            rain = Surroundings.isRainingOn(level, engine.toWorld(0.5, 0.5, 0.5));
        }
        if (rain && engine.pipeHeat() > 130 && random.nextFloat() < 0.5f * size.halfWidth()) {
            // rain boils away on the pipes
            engine.rise(smoke(0.28, 0xF2F4F6), 0.5 + spread(random, size.halfWidth() * 0.8), 0.5 + size.rise() + size.halfHeight() * 0.6, size.rear() * random.nextDouble(), 0.02);
        }
    }

    private void fire(RandomSource random, EngineGeometry size, double fire) {
        double room = Math.min(6, 0.6 + size.volume());
        for (int i = 0; i < 2 + fire * 5 * Math.sqrt(room); i++) {
            double x = 0.5 + spread(random, size.halfWidth() * 0.9), y = 0.5 + size.rise() + size.halfHeight() * (random.nextDouble() * 1.4 - 0.4);
            double z = size.front() + (size.rear() - size.front()) * random.nextDouble();
            engine.rise(random.nextInt(3) == 0 ? ParticleTypes.SMALL_FLAME : ParticleTypes.FLAME, x, y, z, 0.03 + 0.04 * random.nextDouble() * (1 + fire));
            if (random.nextFloat() < 0.35f + 0.4f * fire) {
                engine.rise(smoke(0.38 + 0.30 * fire, 0x17161A), x, y + 0.2, z, 0.07 + 0.05 * random.nextDouble());
            }
        }
        if (random.nextFloat() < 0.10f + 0.2f * fire) {
            // burning oil drips off
            engine.rise(ParticleTypes.FALLING_LAVA, 0.5 + spread(random, size.halfWidth()), 0.4 + size.rise() - size.halfHeight(), size.rear() * random.nextDouble(), 0);
        }
    }

    /** A worn engine burns the oil that comes past its rings: blue smoke, thick when the lever is opened. */
    private void oilSmoke(RandomSource random, EngineSpec spec, EngineGeometry size) {
        EngineSim sim = core.sim;
        if (!spec.usesOil() || sim.oil.level <= 0) {
            return;
        }
        double worn = Math.max(0, 0.72 - sim.condition) / 0.72, much = worn * (0.25 + 0.55 * engine.speed) + (spec.family == EngineSpec.Family.PISTON ? 0.25 * worn * Math.max(0, engine.voice.load) : 0);
        if (random.nextDouble() >= 1.6 * much) {
            return;
        }
        ParticleOptions blue = smoke(0.22 + 0.4 * worn, 0x8FA0BC);
        if (core.line.isConnected()) {
            engine.outOfPipes(random, blue);
        } else if (spec.family == EngineSpec.Family.PISTON) {
            double side = random.nextBoolean() ? 1 : -1;
            engine.emit(blue, 0.5 + side * size.halfWidth() * 0.8, 0.5 + size.rise() - size.halfHeight() * 0.4, size.rear() * (0.3 + 0.5 * random.nextDouble()), side * 0.03, 0, 0.08);
        } else {
            engine.emit(blue, 0.5 + spread(random, size.halfWidth() * 0.4), 0.5 + spread(random, size.halfHeight() * 0.4), size.rear() + 0.1, 0, 0, 0.25 + 0.4 * engine.speed);
        }
    }

    /** The water in the exhaust freezes high up, and stays in the sky as a white line. */
    private void trail(RandomSource random, EngineSpec spec, EngineGeometry size) {
        double cold = TRAIL - core.conditions.airTemp;
        boolean burns = spec.fuelTankMb > 0 && spec.family != EngineSpec.Family.ION && spec.family != EngineSpec.Family.ELECTRIC;
        if (cold <= 0 || !burns || engine.speed < 0.2f && engine.thrust < 0.1f) {
            return;
        }
        double fast = engine.moved.length() * 20;
        if (fast < 4) {
            return;
        }
        int count = (int) Math.min(4, 1 + fast / 30);
        double thick = Math.min(0.62, 0.20 + 0.03 * cold) * (spec.isBig() ? 1 : 0.75);
        ParticleOptions ice = ModRegistry.cloud(ModRegistry.TRAIL, thick, 0xFFFFFF);
        for (int i = 0; i < count; i++) {
            // hot gas first: it starts to be seen a few metres behind the engine
            engine.emit(ice, 0.5 + spread(random, size.halfWidth() * 0.5), 0.5 + spread(random, size.halfHeight() * 0.5), size.rear() + 2.5 + fast / 20 * i / count, 0, 0, 0);
        }
    }

    /** Liquid oxygen boils in the pipes of a rocket that is ready to go: cold vapour runs down its sides. */
    private void frost(RandomSource random, EngineSpec spec, EngineGeometry size) {
        if (!spec.usesOxidizer() || core.second.getFluidAmount() == 0 || core.sim.phase == EngineSim.Phase.FAILED) {
            return;
        }
        double wide = Math.min(1, size.halfWidth());
        if (random.nextFloat() < 0.10f + 0.35f * wide) {
            double angle = random.nextDouble() * Math.PI * 2;
            engine.rise(ModRegistry.cloud(ModRegistry.DUST, 0.30, 0xF4F8FC), 0.5 + Math.cos(angle) * size.halfWidth() * 0.8, 0.5 + Math.sin(angle) * size.halfHeight() * 0.8, size.front() + 0.5 * random.nextDouble(), -0.02);
        }
    }

    /** Where the jet meets the ground it tears up what lies there. */
    private void blast(Level level, RandomSource random, EngineSpec spec, EngineGeometry size) {
        double reach = Math.min(26, 5 + Exhaust.length(spec, engine.thrust, engine.boost) * 1.3);
        // the jet widens: its lower edge touches the ground long before its middle does
        double lean = random.nextDouble() * 0.24;
        Vec3 from = engine.toWorld(0.5, 0.5, size.rear() + 0.1), axis = engine.toWorld(0.5, 0.5, size.rear() + 1.1).subtract(from);
        Vec3 way = axis.add(spread(random, 0.10), -lean, spread(random, 0.10)).normalize();
        BlockHitResult hit = level.clip(new ClipContext(from, from.add(way.scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, CollisionContext.empty()));
        if (hit.getType() == HitResult.Type.MISS) {
            return;
        }
        double near = 1 - from.distanceTo(hit.getLocation()) / reach, power = near * Math.min(1, engine.thrust) * Math.min(1.6, 0.5 + Math.cbrt(core.sim.thrustKn) / 5);
        BlockState ground = level.getBlockState(hit.getBlockPos());
        Vec3 out = hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(0.15));
        // along the ground, and up a bit
        Vec3 normal = Vec3.atLowerCornerOf(hit.getDirection().getNormal()), along = way.subtract(normal.scale(way.dot(normal)));
        boolean water = level.getFluidState(hit.getBlockPos()).is(FluidTags.WATER);
        double loose = water ? 1 : 0.25 + 0.75 * Surroundings.dustOf(ground);
        int count = (int) (power * loose * 7 + random.nextDouble());
        int colour = water ? 0xEAF2F6 : ground.getMapColor(level, hit.getBlockPos()).col;
        ParticleOptions cloud = ModRegistry.cloud(ModRegistry.DUST, water ? 0.40 : 0.18 + 0.42 * loose, water ? colour : pale(colour));
        for (int i = 0; i < count; i++) {
            Vec3 v = along.scale(0.35 + 0.5 * random.nextDouble()).add(spread(random, 0.25), 0.05 + 0.12 * random.nextDouble(), spread(random, 0.25)).scale(0.4 + power);
            level.addAlwaysVisibleParticle(cloud, true, out.x + spread(random, 0.4), out.y, out.z + spread(random, 0.4), v.x, v.y, v.z);
            if (random.nextFloat() < 0.35f * loose) {
                level.addParticle(water ? ParticleTypes.SPLASH : new BlockParticleOption(ParticleTypes.BLOCK, ground), out.x, out.y, out.z, v.x * 6, 0.3 + v.y * 5, v.z * 6);
            }
        }
    }

    /** Dust is paler than the ground it comes from. */
    private static int pale(int rgb) {
        return FastColor.ARGB32.lerp(0.35f, 0xFF000000 | rgb, 0xFFD8D2C6) & 0xFFFFFF;
    }
}
