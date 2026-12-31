package com.aeroengines.client;

import com.aeroengines.ClientConfig;
import com.aeroengines.ModRegistry;
import com.aeroengines.block.EngineBlock;
import com.aeroengines.block.EngineCore;
import com.aeroengines.block.EngineGeometry;
import com.aeroengines.block.EngineHost;
import com.aeroengines.block.Exhaust;
import com.aeroengines.block.Surroundings;
import com.aeroengines.exhaust.ExhaustLine;
import com.aeroengines.sim.EngineSim;
import com.aeroengines.sim.EngineSpec;
import com.aeroengines.sim.EngineVoice;
import com.aeroengines.sim.HeaderShape;
import com.aeroengines.sim.Hearing;
import com.aeroengines.sim.SoundNames;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** What the client adds to the state it gets twice a second: smooth gauges, turning parts, sounds and smoke. */
public final class ClientEngine {
    /** Smoothed copies of the simulation's values. */
    public float speed, previousSpeed;
    public float boost, previousBoost;
    /** Fraction of full thrust, for the flames. */
    public float thrust, previousThrust;
    /** Angle of the fan [degrees]. */
    public float rotor, previousRotor;

    /** What pipes and mufflers leave of the noise, and of the high tones in it. */
    private float loudness = 1, muffled;
    private int age;

    private final BlockEntity be;
    private final EngineHost host;
    private final EngineCore core;
    private final EngineSound[] sounds;
    private EngineSim.Phase lastPhase = EngineSim.Phase.OFF;

    public ClientEngine(BlockEntity be, EngineHost host, EngineCore core) {
        this.be = be;
        this.host = host;
        this.core = core;
        this.sounds = EngineSound.create(be, this, core.spec);
        this.air = new EngineAir(core, this);
    }

    /** How loud it is, compared with one from the catalogue. */
    float noise() {
        return (float) core.sim.spec.noise * loudness;
    }

    /** What its sounds go by. */
    final EngineVoice.State voice = new EngineVoice.State();

    final Hearing hearing = new Hearing();
    /** How far the ear is [m], how many blocks of wall are between, and whether it is before (1) or behind (-1) the engine. */
    double distance, walls, ahead;
    /** Share of the noise that is gone for a moment, because a cylinder misses or the compressor has stalled. */
    float missing;
    /** How hard it shakes, 0..1. */
    float shaking;
    private float previousShaking;
    /** Where it is in its shaking [rad]. */
    private double shakeTime, previousShakeTime;
    private int calm = 100;
    /** Temperature of the pipes and what is behind the flames [°C]. */
    private double pipeHeat = 15;
    private final EngineAir air;
    private int bangs = -1;

    /** Shakes so that one sees it: then it is drawn on its own. */
    private void shake() {
        previousShakeTime = shakeTime;
        // piston engines shake once in two turns, slowly enough to be seen when they idle
        shakeTime += 0.9 + 1.9 * speed;
        double near = Math.max(1, EngineGeometry.of(core.spec).halfWidth() * 1.5);
        boolean seen = ClientConfig.SHAKE.get() && distance < (core.loose ? 22 : 17) * near && shaking > (core.loose ? 0.10f : 0.16f);
        calm = seen ? 0 : calm + 1;
        if (seen != core.loose && (seen || calm > 40)) {
            core.loose = seen;
            be.getLevel().sendBlockUpdated(be.getBlockPos(), be.getBlockState(), be.getBlockState(), 8);
        }
    }

    /** Whether the renderer has to draw the whole engine; a little longer than needed, until the world has it again. */
    boolean isLoose() {
        return core.loose || calm < 50 && calm > 40;
    }

    float shaking(float partialTick) {
        return core.loose || EngineGeometry.of(core.spec).drawnWhole() ? Mth.lerp(partialTick, previousShaking, shaking) : 0;
    }

    double shakeTime(float partialTick) {
        return Mth.lerp(partialTick, previousShakeTime, shakeTime);
    }

    double pipeHeat() {
        return pipeHeat;
    }

    /** Where the ear is, seen from the engine. */
    private void locate() {
        Level level = be.getLevel();
        Vec3 ear = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vec3 centre = Vec3.atCenterOf(be.getBlockPos()), at = Surroundings.toWorld(level, centre), to = ear.subtract(at);
        moved = before == null ? Vec3.ZERO : at.subtract(before);
        before = at;
        distance = to.length();
        boolean real = ClientConfig.HEARING.get();
        hearing.moved(real ? distance : 0);
        Vec3 forward = Surroundings.directionToWorld(level, centre, Vec3.atLowerCornerOf(host.facing().getNormal()));
        double now = distance < 1 ? 0 : to.dot(forward) / distance;
        ahead += 0.3 * (now - ahead);
        if (!real) {
            this.ahead = walls = wall = 0;
            return;
        }
        if (age % 5 == 0 && voice.running) {
            // the walls of the craft it is built into, and what stands in the world
            Vec3 inCraft = Surroundings.fromWorld(level, centre, ear);
            wall = walls(level, centre, inCraft) + (at.distanceToSqr(centre) > 1 ? walls(level, at, ear) : 0);
            if (Minecraft.getInstance().gameRenderer.getMainCamera().getFluidInCamera() == FogType.WATER) {
                wall += 2.5;
            }
        }
        walls += 0.2 * (wall - walls);
    }

    private double wall;
    /** Where it was a tick ago, and how far it has come since, in the world. */
    private Vec3 before;
    Vec3 moved = Vec3.ZERO;

    /** Solid blocks on the way, four at most. */
    static double walls(Level level, Vec3 from, Vec3 to) {
        Vec3 way = to.subtract(from);
        double length = Math.min(way.length(), 160), found = 0;
        Vec3 step = way.normalize();
        BlockPos before = null;
        for (double d = 0.9; d < length - 0.3 && found < 4; d += 0.6) {
            BlockPos pos = BlockPos.containing(from.add(step.scale(d)));
            if (pos.equals(before)) {
                continue;
            }
            before = pos;
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && !(state.getBlock() instanceof EngineBlock) && state.isCollisionShapeFullBlock(level, pos)) {
                found += state.is(BlockTags.WOOL) ? 1.8 : state.canOcclude() ? 1 : 0.6;
            }
        }
        return Math.min(4, found);
    }

    /** It misses, shakes, bangs. */
    private void stumble(EngineSim sim, EngineSpec spec) {
        Level level = be.getLevel();
        RandomSource random = level.random;
        double rough = sim.isLit() ? sim.running.roughness : 0;
        missing *= 0.45f;
        if (rough > 0.02 && spec.family == EngineSpec.Family.PISTON && random.nextFloat() < 0.45 * rough) {
            missing = 0.35f + 0.55f * random.nextFloat();
            if (random.nextFloat() < 0.35f) {
                sound("misfire_" + (1 + random.nextInt(SoundNames.MISFIRES)), 0.25f + 0.4f * random.nextFloat(), (spec.isBig() ? 0.8f : 1) + 0.2f * random.nextFloat());
            }
        }
        if (bangs >= 0 && core.bangs > bangs) {
            missing = 0.85f;
            surged(level, random, EngineGeometry.of(spec.base));
        }
        bangs = core.bangs;

        double shakes = switch (spec.family) {
            // every firing is felt while they are few, and all of them when some are missing
            case PISTON -> speed <= 0 ? 0 : 0.30 * Math.max(0, 1 - 1.3 * speed) + 0.10 + 0.9 * rough + (sim.phase == EngineSim.Phase.CRANKING ? 0.5 : 0);
            case ELECTRIC, ION -> 0;
            case TURBOSHAFT, JET -> 0.05 * speed + 0.10 * boost + (sim.condition < 0.4 ? (0.4 - sim.condition) * 1.5 * speed : 0) + 0.8 * missing;
            case PULSEJET -> 0.8 * thrust;
            case ROCKET, SOLID, RAMJET -> 0.35 * thrust;
        };
        previousShaking = shaking;
        shaking = approach(shaking, (float) Math.min(1.3, sim.isLit() || sim.phase == EngineSim.Phase.CRANKING ? shakes : 0), 0.4f);
    }

    private void sound(String name, float volume, float pitch) {
        Vec3 at = Surroundings.toWorld(be.getLevel(), Vec3.atCenterOf(be.getBlockPos()));
        be.getLevel().playLocalSound(at.x, at.y, at.z, ModRegistry.sound(name), SoundSource.BLOCKS,
            volume * noise() * (1 - 0.7f * muffled) * (float) Hearing.through(walls), pitch * (float) hearing.doppler(), false);
    }

    /** Flames out of both ends. */
    private void surged(Level level, RandomSource random, EngineGeometry size) {
        for (int i = 0; i < 14; i++) {
            double wide = size.halfWidth() * 0.6;
            emit(i % 3 == 0 ? SOOT : ParticleTypes.FLAME, 0.5 + spread(random, wide), 0.5 + spread(random, wide), size.rear() + 0.1,
                spread(random, 0.05), spread(random, 0.05), 0.25 + 0.35 * random.nextDouble());
            if (i < 8 && core.spec.family == EngineSpec.Family.JET) {
                emit(ParticleTypes.FLAME, 0.5 + spread(random, wide), 0.5 + spread(random, wide), size.front() - 0.1, spread(random, 0.05), spread(random, 0.05), -0.15 - 0.2 * random.nextDouble());
            }
        }
    }

    private void listen(EngineSim sim, EngineSpec spec) {
        locate();
        stumble(sim, spec);
        voice.running = sim.isLit();
        voice.speed = speed;
        voice.boost = boost;
        voice.thrust = thrust;
        voice.muffled = muffled;
        // the further the lever is ahead of the engine, the harder it pulls
        double ahead = sim.phase == EngineSim.Phase.RUNNING ? EngineSim.speedAt(spec, core.conditions.throttle) - speed : 0;
        voice.load += 0.3 * (Mth.clamp(ahead / 0.22, -1, 1) - voice.load);
        for (EngineSound sound : sounds) {
            sound.startIfNeeded();
        }
        if (spec.family == EngineSpec.Family.PISTON && spec.fuel == EngineSpec.Fuel.AVGAS && voice.running && voice.load < -0.35) {
            Level level = be.getLevel();
            RandomSource random = level.random;
            if (random.nextFloat() < -0.16 * voice.load) {
                // fuel that did not burn in the cylinders goes off in the hot pipes
                sound("backfire_" + (1 + random.nextInt(SoundNames.BACKFIRES)), 0.35f + 0.45f * random.nextFloat(), (spec.isBig() ? 0.75f : 0.95f) + 0.25f * random.nextFloat());
            }
        }
    }

    public void tick() {
        EngineSim sim = core.sim;
        previousSpeed = speed;
        previousBoost = boost;
        previousThrust = thrust;
        previousRotor = rotor;
        speed = approach(speed, (float) sim.speed, 0.12f);
        boost = approach(boost, (float) sim.boost, 0.2f);
        EngineSpec spec = core.sim.spec;
        boolean pushes = !spec.family.drivesShaft();
        thrust = approach(thrust, pushes && sim.isLit() ? (float) Math.min(1.2, sim.thrustKn / spec.thrustKn) : 0, 0.15f);
        // the eye can't follow a real fan anyway; this speed doesn't flicker
        rotor = (rotor + speed * 47) % 360;
        if (rotor < previousRotor) {
            previousRotor -= 360;
        }
        if (age++ % 10 == 0) {
            core.followPipes();
        }
        loudness = approach(loudness, (float) core.line.loudness(core.spec), 0.2f);
        muffled = approach(muffled, (float) core.line.muffled(), 0.2f);
        listen(sim, spec);
        shake();
        double hot = sim.isLit() ? sim.exhaustTemperature() : core.conditions.airTemp;
        pipeHeat += (hot - pipeHeat) * (hot > pipeHeat ? 1 / 160.0 : 1 / 300.0);
        smoke(sim, spec);
        air.tick(be.getLevel());
        lastPhase = sim.phase;
    }

    private static float approach(float from, float to, float rate) {
        return Math.abs(to - from) < 0.001f ? to : from + (to - from) * rate;
    }

    // ------------------------------------------------------------------ particles

    private static final ParticleOptions SOOT = EngineAir.smoke(0.55, 0x222226), STEAM = EngineAir.smoke(0.45, 0xF2F4F6), OIL = EngineAir.smoke(0.38, 0xC9CED6);

    /** What comes out of a healthy engine: a puff when it catches, then hardly more than hot air, but for the diesel and the rotary with its castor oil. */
    private static ParticleOptions exhaust(EngineSpec spec, boolean justLit) {
        if (spec.base == EngineSpec.DIESEL) {
            return justLit ? SOOT : EngineAir.smoke(0.26, 0x3A3A3E);
        }
        if (spec.family == EngineSpec.Family.PISTON) {
            return justLit || spec.base == EngineSpec.ROTARY ? OIL : EngineAir.smoke(0.11, 0x84888E);
        }
        return justLit ? EngineAir.smoke(0.34, 0xB4B8BC) : EngineAir.smoke(0.13, 0x5C5C60);
    }

    private void smoke(EngineSim sim, EngineSpec spec) {
        Level level = be.getLevel();
        RandomSource random = level.random;
        boolean broken = sim.phase == EngineSim.Phase.FAILED;
        if (broken || sim.condition < 0.5 && sim.isLit()) {
            if (random.nextFloat() < (broken ? 0.35f : 0.15f)) {
                rise(SOOT, 0.5 + spread(random, 0.3), 0.6, 0.5 + spread(random, 0.3), 0.05);
            }
            if (broken && random.nextFloat() < 0.1f) {
                emit(ParticleTypes.FLAME, 0.5 + spread(random, 0.3), 0.7, 0.5 + spread(random, 0.3), 0, 0.02, 0);
            }
        }
        if (sim.isLit() && sim.temperature > spec.limitMax && random.nextFloat() < 0.4f) {
            // boiling coolant or scorched oil: a warning one can see without goggles
            rise(spec.usesCoolant() ? STEAM : OIL, 0.5 + spread(random, 0.3), 0.85, 0.3 + 0.5 * random.nextDouble(), 0.08);
        }
        if (!sim.isLit() && lastPhase == sim.phase) {
            return;
        }
        EngineGeometry size = EngineGeometry.of(spec.base);
        boolean justLit = sim.isLit() && lastPhase == EngineSim.Phase.CRANKING;
        if (core.line.isConnected()) {
            pipeSmoke(level, random, spec, justLit);
            return;
        }
        switch (spec.family) {
            case PISTON -> {
                // a puff of oil smoke when it catches, then only a haze at the stacks; the diesel smokes more, and the rotary
                // throws all its castor oil out after one pass through the engine
                boolean oily = spec.base == EngineSpec.ROTARY, sooty = spec.base == EngineSpec.DIESEL;
                int count = justLit ? spec.isBig() ? 24 : 14 : random.nextFloat() < (oily ? 0.5f : sooty ? 0.15f : 0.06f) + 0.18f * speed ? 1 : 0;
                for (int i = 0; i < count; i++) {
                    double side = random.nextBoolean() ? 1 : -1;
                    emit(exhaust(spec, justLit),
                        0.5 + side * size.halfWidth() * 0.8, 0.5 + size.rise() - size.halfHeight() * 0.4, size.rear() * (0.3 + 0.5 * random.nextDouble()),
                        side * 0.03, 0.0, 0.06);
                }
            }
            case TURBOSHAFT, JET -> {
                if (spec.base == EngineSpec.TURBOPROP) {
                    // this one breathes out through a stack on each side, near the front
                    int count = justLit ? 8 : random.nextFloat() < 0.05f + 0.15f * speed ? 1 : 0;
                    for (int i = 0; i < count; i++) {
                        double side = random.nextBoolean() ? 1 : -1;
                        emit(exhaust(spec, justLit), 0.5 + side * 0.335, 0.5, 0.82 + HeaderShape.ROOM, side * 0.02, 0, 0.12);
                    }
                } else if (justLit) {
                    for (int i = 0; i < 6; i++) {
                        emit(exhaust(spec, true), 0.5, 0.5, size.rear(), spread(random, 0.03), 0, 0.12);
                    }
                } else if (random.nextFloat() < 0.05f + 0.15f * Math.max(thrust, spec.family.drivesShaft() ? speed : 0)) {
                    emit(exhaust(spec, false), 0.5 + spread(random, size.halfWidth() * 0.6), 0.5 + spread(random, size.halfWidth() * 0.6),
                        size.rear(), 0, 0, 0.3 + 0.6 * thrust);
                }
            }
            case ROCKET, SOLID -> rocketSmoke(level, random, size, spec);
            case PULSEJET -> {
                if (justLit || random.nextFloat() < 0.35f * thrust) {
                    emit(exhaust(spec, justLit), 0.5 + spread(random, 0.12), 0.5 + spread(random, 0.12), size.rear(), 0, 0, 0.5);
                }
            }
            case RAMJET -> {
                if (random.nextFloat() < 0.3f * thrust) {
                    emit(exhaust(spec, false), 0.5 + spread(random, 0.3), 0.5 + spread(random, 0.3), size.rear() + 1, 0, 0, 0.9);
                }
            }
            case ELECTRIC, ION -> {
                // nothing burns in there
            }
        }
    }

    /** Out of the ends of the pipes, wherever they lead. */
    private void pipeSmoke(Level level, RandomSource random, EngineSpec spec, boolean justLit) {
        boolean oily = spec.base == EngineSpec.ROTARY, sooty = spec.base == EngineSpec.DIESEL, piston = spec.family == EngineSpec.Family.PISTON;
        double usual = piston ? (oily ? 0.5 : sooty ? 0.15 : 0.06) + 0.18 * speed : 0.05 + 0.15 * speed;
        // seen where the light catches it: a little more than from the engine's own stubs, which are many
        for (ExhaustLine.Outlet outlet : core.line.outlets) {
            double much = outlet.share() * outlet.smoke();
            int count = justLit ? (int) Math.round((spec.isBig() ? 24 : 14) * much) : random.nextDouble() < 1.6 * usual * much + (outlet.underWater() ? 0.5 * speed : 0) ? 1 : 0;
            Vec3 away = Vec3.atLowerCornerOf(outlet.side().getNormal());
            for (int i = 0; i < count; i++) {
                ParticleOptions kind = outlet.underWater() ? ParticleTypes.BUBBLE : exhaust(spec, justLit);
                puff(level, kind, outlet.mouth().add(spread(random, 0.08), spread(random, 0.08), spread(random, 0.08)), away.scale(justLit ? 0.05 : 0.06 + 0.12 * speed));
            }
            if (outlet.flames() && piston && !sooty && speed > 0.75 && random.nextDouble() < 0.22 * outlet.share() * speed) {
                puff(level, ParticleTypes.SMALL_FLAME, outlet.mouth(), away.scale(0.03));
            }
        }
    }

    /** One puff from one of its pipes. */
    void outOfPipes(RandomSource random, ParticleOptions kind) {
        for (ExhaustLine.Outlet outlet : core.line.outlets) {
            if (!outlet.underWater() && random.nextDouble() < outlet.share() * outlet.smoke()) {
                puff(be.getLevel(), kind, outlet.mouth(), Vec3.atLowerCornerOf(outlet.side().getNormal()).scale(0.06 + 0.10 * speed));
            }
        }
    }

    private static void puff(Level level, ParticleOptions kind, Vec3 at, Vec3 velocity) {
        Vec3 world = Surroundings.toWorld(level, at), v = Surroundings.directionToWorld(level, at, velocity);
        level.addAlwaysVisibleParticle(kind, true, world.x, world.y, world.z, v.x, v.y, v.z);
    }

    /** Smoke where the flame ends, or where it hits the ground, over which it then spreads. */
    private void rocketSmoke(Level level, RandomSource random, EngineGeometry size, EngineSpec spec) {
        if (thrust < 0.05f) {
            return;
        }
        boolean solid = spec.family == EngineSpec.Family.SOLID, steam = spec.fuel == EngineSpec.Fuel.HYDROGEN;
        boolean large = spec.base.massKg > 400;
        double reach = Exhaust.length(spec.base, 1, 0) * 0.54 * thrust, free = reach;
        Vec3 from = toWorld(0.5, 0.5, size.rear() + 0.1), to = toWorld(0.5, 0.5, size.rear() + reach);
        BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, CollisionContext.empty()));
        boolean blocked = hit.getType() != HitResult.Type.MISS;
        if (blocked) {
            free = Math.max(0, from.distanceTo(hit.getLocation()) - 0.3);
        }
        // hydrogen burns to steam, which is only seen as a cloud where it is stopped; a solid motor leaves a thick white trail
        int count = Math.round(thrust * (spec.base == EngineSpec.HEAVY_ROCKET ? 11 : large ? 5 : solid ? 4 : 2) * (steam && !blocked ? 0.2f : 1));
        double wide = size.halfWidth() * (solid ? 0.8 : 1.4);
        double sideways = blocked ? (large ? 0.9 : 0.35) + 0.25 * size.halfWidth() : large ? 0.10 : 0.05;
        for (int i = 0; i < count; i++) {
            double z = size.rear() + (blocked ? free : free * ((solid ? 0.3 : 0.65) + (solid ? 0.7 : 0.35) * random.nextDouble()));
            emit(large ? ModRegistry.EXHAUST_SMOKE.get() : ModRegistry.EXHAUST_SMOKE_SMALL.get(),
                0.5 + spread(random, wide), 0.5 + spread(random, wide), z,
                spread(random, sideways), spread(random, sideways), blocked ? 0 : 0.45 + 0.35 * random.nextDouble());
        }
    }

    private static double spread(RandomSource random, double range) {
        return (random.nextDouble() * 2 - 1) * range;
    }

    Vec3 toWorld(double x, double y, double z) {
        return Surroundings.toWorld(be.getLevel(), Vec3.atLowerCornerOf(be.getBlockPos()).add(EngineGeometry.rotate(x, y, z, host.facing())));
    }

    /** From a place in the north-facing model straight up into the world's sky, or down. */
    void rise(ParticleOptions particle, double x, double y, double z, double up) {
        Vec3 at = toWorld(x, y, z);
        be.getLevel().addAlwaysVisibleParticle(particle, true, at.x, at.y, at.z, 0, up, 0);
    }

    /** Position and speed are given in the north-facing model; the particle flies in the world. */
    void emit(ParticleOptions particle, double x, double y, double z, double vx, double vy, double vz) {
        Level level = be.getLevel();
        Vec3 centre = Vec3.atCenterOf(be.getBlockPos());
        Vec3 at = toWorld(x, y, z);
        Vec3 velocity = EngineGeometry.rotate(0.5 + vx, 0.5 + vy, 0.5 + vz, host.facing()).subtract(0.5, 0.5, 0.5);
        velocity = Surroundings.directionToWorld(level, centre, velocity);
        level.addAlwaysVisibleParticle(particle, true, at.x, at.y, at.z, velocity.x, velocity.y, velocity.z);
    }

    // ------------------------------------------------------------------ for the renderers

    public float speed(float partialTick) {
        return Mth.lerp(partialTick, previousSpeed, speed);
    }

    public float boost(float partialTick) {
        return Mth.lerp(partialTick, previousBoost, boost);
    }

    public float thrust(float partialTick) {
        return Mth.lerp(partialTick, previousThrust, thrust);
    }

    public float rotor(float partialTick) {
        return Mth.lerp(partialTick, previousRotor, rotor);
    }
}
