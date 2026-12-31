package com.aeroengines.block;

import com.aeroengines.AeroEngines;
import com.aeroengines.Config;
import com.aeroengines.EngineBuild;
import com.aeroengines.EngineWear;
import com.aeroengines.ModFluids;
import com.aeroengines.ModRegistry;
import com.aeroengines.client.ClientEngine;
import com.aeroengines.exhaust.ExhaustLine;
import com.aeroengines.exhaust.Fumes;
import com.aeroengines.mount.EngineMount;
import com.aeroengines.sim.Conditions;
import com.aeroengines.sim.EngineSim;
import com.aeroengines.sim.EngineSpec;
import com.aeroengines.sim.SoundNames;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * Everything the two kinds of engine block entity share: tanks, the starter battery, the simulation and what it needs
 * to know about the world. Runs on the server; the client gets a copy of the state to show.
 */
public final class EngineCore {
    /** Energy for a full charge of the starter battery [FE]. */
    public static final int STARTER_ENERGY = 50_000;
    private static final double DT = 1 / 20.0;
    private static final int SYNC_INTERVAL = 10, REVVING_INTERVAL = 4;
    /** The biggest engines fill two hundred blocks, so the signal there is not looked for in every tick. */
    private static final int BODY_INTERVAL = 4;

    /** As in the catalogue; {@code sim.spec} is what this very engine can do. */
    public final EngineSpec spec;
    public final EngineSim sim;
    /** How it was built, if on an assembly table. */
    @Nullable
    private EngineBuild build;
    public final Conditions conditions = new Conditions();
    public final FluidTank fuel;
    /** Oxidizer of a rocket or coolant of a liquid-cooled engine; null for the others. */
    public final FluidTank second;
    /** Null for engines without tanks. */
    public final IFluidHandler fluids;
    /** The starter battery, or the current an electric engine runs on; null for engines that have neither. */
    public final IEnergyStorage energy;
    /** What holds it in its place. */
    public final EngineMount mount;
    /** The pipes and mufflers it breathes out through. Both sides follow them on their own. */
    public ExhaustLine line = ExhaustLine.NONE;
    private final Fumes fumes = new Fumes();
    /** Current an electric engine keeps for itself [FE]. */
    private double stored;
    /** Power its motor gives back now, turned by something else [kW]. */
    public double generatedKw;

    private final BlockEntity be;
    private final EngineHost host;
    /** Fractions of a millibucket burnt but not yet taken from the tanks. */
    private double fuelDebt, secondDebt;
    private int age;
    /** Redstone at the blocks its body fills besides its own. */
    private int bodySignal;
    private int sinceSync;
    private EngineSim.Phase sentPhase = EngineSim.Phase.OFF;
    private EngineSim.Trouble sentTrouble = EngineSim.Trouble.NONE;
    private int sentThrottle;
    private boolean sentFire;
    private double sentSpeed;
    private int comparator;
    /** How many times its compressor stalled: the client sees by it when that happens. */
    public int bangs;
    private boolean dirty;

    /** Client only: it shakes, and is drawn on its own instead of with the blocks round it. Read by the threads that lay out the world. */
    public volatile boolean loose;
    /** Client only: smoothed values, sounds and particles. */
    private ClientEngine client;

    public EngineCore(BlockEntity be, EngineHost host, EngineSpec spec) {
        this.be = be;
        this.host = host;
        this.spec = spec;
        this.sim = new EngineSim(spec);
        this.mount = new EngineMount(this, be, host);
        this.fuel = new Tank(spec.fuelTankMb, switch (spec.fuel) {
            case AVGAS -> ModFluids.PISTON_FUEL;
            case KEROSENE -> spec.usesOxidizer() ? ModFluids.ROCKET_FUEL : ModFluids.TURBINE_FUEL;
            case HYDROGEN, NONE -> ModFluids.HYDROGEN;
        });
        this.second = spec.secondTankMb == 0 ? null
            : new Tank(spec.secondTankMb, spec.usesOxidizer() ? ModFluids.OXIDIZER : ModFluids.COOLANT);
        this.fluids = second == null ? spec.fuelTankMb == 0 ? null : fuel : spec.fuelTankMb == 0 ? second : new TwoTanks();
        this.energy = spec.family.usesCurrent() ? new Buffer() : spec.family.usesStarter() ? new StarterCharger() : null;
    }

    private final class Tank extends FluidTank {
        Tank(int capacity, net.minecraft.tags.TagKey<net.minecraft.world.level.material.Fluid> accepted) {
            super(capacity, stack -> stack.is(accepted));
        }

        @Override
        protected void onContentsChanged() {
            dirty = true;
            be.setChanged();
        }
    }

    // ------------------------------------------------------------------ server

    public void serverTick() {
        ServerLevel level = (ServerLevel) be.getLevel();
        BlockPos pos = be.getBlockPos();
        Direction facing = host.facing();
        Vec3 centre = Vec3.atCenterOf(pos);

        conditions.throttle = signal(level, pos, facing);
        if (age++ % 5 == 0) {
            lookAround(level, pos, facing, centre);
        }
        if (fluids != null && (sim.isLit() || age % 10 == 0)) {
            drawFromTanksBeside(level, pos);
        }
        conditions.hasFuel = fuel.getFluidAmount() > 0;
        // a trickle is not enough to start on
        conditions.hasEnergy = stored > (sim.isLit() ? 0 : 0.02 * sim.spec.bufferFe);
        conditions.hasOxidizer = !spec.usesOxidizer() || second.getFluidAmount() > 0;
        conditions.coolant = spec.usesCoolant() ? second.getFluidAmount() / (double) second.getCapacity() : 1;
        conditions.drivenRpm = host.drivenRpm();
        conditions.load = host.load();
        conditions.overloaded = host.overloaded();
        conditions.overheating = Config.OVERHEATING.get();
        conditions.freeStarter = !Config.STARTER.get();
        conditions.usesOil = Config.OIL.get();
        conditions.oilScale = Config.FUEL_SCALE.get();
        conditions.icing = Config.ICING.get();
        conditions.surges = Config.SURGES.get();
        conditions.fires = Config.FIRES.get();

        sim.tick(DT, conditions);
        burn();
        for (EngineSim.Event event : sim.events()) {
            onEvent(level, centre, event);
        }
        if (sim.phase == EngineSim.Phase.RUNNING && !spec.family.drivesShaft() && Config.DANGEROUS.get() && age % 2 == 0) {
            Exhaust.affectCreatures(level, this, centre, facing);
        }
        if (sim.fire > 0 && age % 10 == 0) {
            Fire.burn(level, this, pos, centre);
        }

        int signal = comparatorSignal();
        if (signal != comparator) {
            comparator = signal;
            level.updateNeighbourForOutputSignal(pos, be.getBlockState().getBlock());
        }
        if (sim.phase != EngineSim.Phase.OFF || sim.speed > 0) {
            be.setChanged();
        }
        sync();
        if (spec.hasExhaustPipes()) {
            if (age % 10 == 0 && sim.isLit()) {
                line.wake(level);
            }
            if (age % Fumes.INTERVAL == 0) {
                fumes.tick(level, this, pos);
            }
        }
        mount.serverTick(level); // last: the engine may be gone after this
    }

    /**
     * The power lever: the strongest redstone signal at any block the engine fills, not only at its own. A lever beside the
     * far end of a V12 touches the engine as well as one beside its shaft.
     */
    private int signal(ServerLevel level, BlockPos pos, Direction facing) {
        if (age % BODY_INTERVAL == 0) {
            bodySignal = 0;
            for (BlockPos offset : EngineGeometry.body(spec, facing)) {
                BlockPos at = pos.offset(offset);
                if (level.isLoaded(at)) {
                    bodySignal = Math.max(bodySignal, level.getBestNeighborSignal(at));
                }
            }
        }
        return Math.max(bodySignal, level.getBestNeighborSignal(pos));
    }

    private void lookAround(ServerLevel level, BlockPos pos, Direction facing, Vec3 centre) {
        Vec3 world = Surroundings.toWorld(level, centre);
        Vec3 forward = Vec3.atLowerCornerOf(facing.getNormal());
        conditions.pressure = Surroundings.pressure(level, world);
        conditions.airTemp = Surroundings.airTemperature(level, world, conditions.pressure);
        conditions.airspeed = Surroundings.velocityInAir(level, centre)
            .dot(Surroundings.directionToWorld(level, centre, forward));

        Vec3 mouth = Surroundings.toWorld(level, centre.add(forward.scale(0.6)));
        conditions.submerged = level.getFluidState(BlockPos.containing(mouth)).is(FluidTags.WATER)
            || level.getFluidState(BlockPos.containing(world)).is(FluidTags.WATER);

        conditions.intakeBlocked = false;
        for (int i = 1; i <= EngineGeometry.of(spec).blocksAhead(); i++) {
            conditions.intakeBlocked |= isSolid(level, pos.relative(facing, i));
        }
        followPipes();
        conditions.exhaustBlocked = false;
        for (int i = 1; !line.isConnected() && i <= EngineGeometry.of(spec).blocksBehind(); i++) {
            conditions.exhaustBlocked |= isSolid(level, pos.relative(facing.getOpposite(), i));
        }
        boolean open = false;
        for (Direction side : Direction.values()) {
            open |= side.getAxis() != facing.getAxis() && !isSolid(level, pos.relative(side));
        }
        conditions.coolingOpenness = open ? 1 : 0.55;

        Vec3 wind = Surroundings.velocityInAir(level, centre);
        conditions.sideWind = wind.subtract(Surroundings.directionToWorld(level, centre, forward).scale(conditions.airspeed)).length();
        conditions.upsideDown = Surroundings.directionToWorld(level, centre, new Vec3(0, 1, 0)).y < -0.3;
        conditions.rain = Surroundings.isRainingOn(level, world);
        conditions.humidity = Surroundings.humidity(level, world, conditions.rain);
        conditions.dust = Config.DUST.get() ? Surroundings.dust(level, world, conditions.rain) : 0;
    }

    public BlockPos pos() {
        return be.getBlockPos();
    }

    /** How bad the air is round it, 0..1. */
    public double fumes() {
        return fumes.level();
    }

    /** Finds out where the exhaust gas goes, on either side. */
    public void followPipes() {
        if (spec.hasExhaustPipes()) {
            line = ExhaustLine.of(be.getLevel(), be.getBlockPos(), spec, host.facing());
            conditions.pipesPlugged = line.isPlugged();
            conditions.exhaustLoss = line.isPlugged() ? 0 : line.loss(be.getLevel(), spec);
        }
    }

    private static boolean isSolid(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !state.isAir() && state.isCollisionShapeFullBlock(level, pos);
    }

    /** One millibucket is a litre: a bucket is a cubic metre. */
    public static double millibucketsPerTick(double kgPerSecond, double density) {
        return kgPerSecond / density * Config.FUEL_SCALE.get() / 20;
    }

    /**
     * An engine bolted to a tank drinks straight from it. A big rocket empties hundreds of buckets in a minute, more than
     * any pipe carries.
     */
    private void drawFromTanksBeside(ServerLevel level, BlockPos pos) {
        if (!hasRoom(fuel) && (second == null || !hasRoom(second))) {
            return;
        }
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            BlockEntity other = level.getBlockEntity(next);
            if (other == null || other instanceof EngineHost) {
                continue;
            }
            IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, next, side.getOpposite());
            if (tank != null) {
                pull(tank, fuel);
                if (second != null) {
                    pull(tank, second);
                }
            }
        }
    }

    private static boolean hasRoom(FluidTank tank) {
        return tank.getSpace() > tank.getCapacity() / 50;
    }

    private static void pull(IFluidHandler from, FluidTank to) {
        for (int i = 0; i < from.getTanks() && to.getSpace() > 0; i++) {
            FluidStack there = from.getFluidInTank(i);
            if (there.isEmpty() || !to.isFluidValid(there)) {
                continue;
            }
            int fits = to.fill(there.copyWithAmount(Math.min(there.getAmount(), to.getSpace())), IFluidHandler.FluidAction.SIMULATE);
            if (fits > 0) {
                to.fill(from.drain(there.copyWithAmount(fits), IFluidHandler.FluidAction.EXECUTE), IFluidHandler.FluidAction.EXECUTE);
            }
        }
    }

    private void burn() {
        if (sim.electricKw > 0) {
            stored = Math.max(0, stored - sim.electricKw * Config.FE_PER_KW.get());
        }
        fuelDebt += millibucketsPerTick(sim.fuelKgS, spec.fuel.density);
        fuelDebt = pay(fuel, fuelDebt);
        if (second != null) {
            secondDebt += spec.usesOxidizer() ? millibucketsPerTick(sim.oxidizerKgS, EngineSpec.LOX_DENSITY) : sim.coolantLoss / 20;
            secondDebt = pay(second, secondDebt);
        }
    }

    private static double pay(FluidTank tank, double debt) {
        int whole = (int) debt;
        if (whole > 0) {
            tank.drain(whole, IFluidHandler.FluidAction.EXECUTE);
        }
        return debt - whole;
    }

    private void onEvent(ServerLevel level, Vec3 centre, EngineSim.Event event) {
        Vec3 at = Surroundings.toWorld(level, centre);
        boolean rocket = spec.usesOxidizer() || spec.family == EngineSpec.Family.SOLID;
        // it fires up and dies down through its exhaust, muffler and all
        float loud = (rocket ? 3f : spec.isBig() ? 1.4f : 0.9f) * (float) line.loudness(spec);
        // every piston engine has a sound of its own for that
        float fading = spec.family == EngineSpec.Family.PISTON ? 1 : spec.isBig() ? 0.85f : 1.1f;
        switch (event) {
            case CRANK -> play(level, at, SoundNames.starter(spec), 0.8f, 1);
            case LIGHT -> play(level, at, SoundNames.ignition(spec), loud, rocket && !spec.isBig() ? 1.2f : 1);
            case AFTERBURNER -> play(level, at, "afterburner", 3f, spec == EngineSpec.FIGHTER ? 0.8f : 1);
            case SHUTDOWN -> play(level, at, SoundNames.stop(spec, true), loud, fading);
            case FLAMEOUT, STALL -> play(level, at, SoundNames.stop(spec, false), loud, fading);
            case FAILURE -> fail(level, at);
            case SURGE -> {
                play(level, at, "surge_" + (1 + level.random.nextInt(SoundNames.SURGES)), spec.isBig() ? 4f : 2.5f, 0.92f + 0.16f * level.random.nextFloat());
                bangs++;
                changed();
            }
            case INGESTION -> play(level, at, "ingestion", 1.6f, spec.isBig() ? 0.85f : 1.1f);
            case FIRE -> play(level, at, "engine_fire", 1.6f, 1);
            case FIRE_OUT -> {
                level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.8f, 0.8f);
                level.sendParticles(ModRegistry.cloud(ModRegistry.HAZE, 0.5, 0x9A9CA0), at.x, at.y + 0.3, at.z, 14, 0.4, 0.3, 0.4, 0.02);
            }
        }
    }

    private void fail(ServerLevel level, Vec3 at) {
        play(level, at, "failure", 3f, 1);
        level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 4, 0.4, 0.4, 0.4, 0);
        level.sendParticles(ModRegistry.cloud(ModRegistry.HAZE, 0.75, 0x1B1B1E), at.x, at.y, at.z, 40, 0.5, 0.5, 0.5, 0.05);
        double power = Config.FAILURE_EXPLOSION.get();
        if (power > 0) {
            level.explode(null, at.x, at.y, at.z, (float) power, Level.ExplosionInteraction.BLOCK);
        }
    }

    private static void play(ServerLevel level, Vec3 at, @Nullable String sound, float volume, float pitch) {
        if (sound != null) {
            level.playSound(null, at.x, at.y, at.z, ModRegistry.sound(sound), SoundSource.BLOCKS, volume, pitch);
        }
    }

    private void sync() {
        sinceSync++;
        boolean urgent = sim.phase != sentPhase || sim.fire > 0 != sentFire || sim.trouble != sentTrouble || conditions.throttle != sentThrottle && sim.isLit()
            // the sound follows the speed, so it must not come in big steps
            || Math.abs(sim.speed - sentSpeed) > 0.02 && sinceSync >= REVVING_INTERVAL;
        boolean alive = dirty || sim.isLit() || sim.speed > 0 || generatedKw > 0 || sim.phase == EngineSim.Phase.CRANKING
            || sim.fire > 0 || Math.abs(sim.temperature - conditions.airTemp) > 2;
        if (urgent || alive && sinceSync >= SYNC_INTERVAL) {
            sentPhase = sim.phase;
            sentFire = sim.fire > 0;
            sentTrouble = sim.trouble;
            sentThrottle = conditions.throttle;
            sentSpeed = sim.speed;
            sinceSync = 0;
            dirty = false;
            host.sync();
        }
    }

    /** Temperature gauge, 15 at the red line; or how much is left in an engine that is loaded by hand. */
    public int comparatorSignal() {
        if (sim.phase == EngineSim.Phase.FAILED) {
            return 0;
        }
        if (spec.family.usesCharge()) {
            return Mth.ceil(sim.charge * 15);
        }
        double t = (sim.temperature - 15) / (sim.spec.limitMax - 15);
        return Mth.clamp((int) Math.floor(t * 15), 0, 15);
    }

    /** Thrust pushing the craft now, scaled for the game [Sable force units: tonnes times m/s²]. */
    public double scaledThrust() {
        return sim.thrustKn * Config.THRUST_SCALE.get() * (spec.family == EngineSpec.Family.ION ? Config.ION_SCALE.get() : 1);
    }

    // ------------------------------------------------------------------ what players do to it

    /** @return false when there is nothing to repair. */
    public boolean repair(double amount) {
        if (sim.condition >= 0.995 && sim.phase != EngineSim.Phase.FAILED) {
            return false;
        }
        sim.condition = Math.min(1, sim.condition + amount);
        if (sim.phase == EngineSim.Phase.FAILED) {
            sim.phase = EngineSim.Phase.OFF;
            sim.trouble = EngineSim.Trouble.NONE;
        }
        changed();
        return true;
    }

    /** @return false when the starter is full already. */
    public boolean chargeStarter(double amount) {
        if (sim.starter >= 0.995) {
            return false;
        }
        sim.starter = Math.min(1, sim.starter + amount);
        changed();
        return true;
    }

    /** Puts in a new propellant grain or bottle of xenon. @return false while there is still something of the old one. */
    public boolean reload() {
        if (sim.isLit() || sim.charge > 0.5) {
            return false;
        }
        sim.reload();
        changed();
        return true;
    }

    /** Pours in fresh oil. @return how much of it went in [l] */
    public double pourOil(double litres) {
        double in = sim.oil.pour(litres / spec.oilLitres) * spec.oilLitres;
        changed();
        return in;
    }

    /** @return how much of the oil came out [l] */
    public double drainOil(double litres) {
        double out = sim.oil.drain(litres / spec.oilLitres) * spec.oilLitres;
        changed();
        return out;
    }

    /** Opens or shuts the flap that lets warm air into the carburettor. */
    public void setCarbHeat(boolean on) {
        conditions.carbHeat = on && spec.carburettor;
        changed();
    }

    /** Turns the fuel cock. */
    public void cutFuel(boolean cut) {
        conditions.fuelCut = cut && spec.fuelTankMb > 0;
        changed();
    }

    public boolean extinguish(double much) {
        boolean burnt = sim.extinguish(much);
        if (burnt) {
            changed();
        }
        return burnt;
    }

    // ------------------------------------------------------------------ current

    public int storedEnergy() {
        return (int) stored;
    }

    public boolean wantsEnergy(double upTo) {
        return stored < upTo * sim.spec.bufferFe;
    }

    /** Whether a battery or a cable beside it takes this much [FE]. */
    public boolean canPassOn(ServerLevel level, int amount) {
        for (Direction side : Direction.values()) {
            IEnergyStorage other = storageBeside(level, side);
            if (other != null && other.receiveEnergy(amount, true) >= amount) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private IEnergyStorage storageBeside(ServerLevel level, Direction side) {
        BlockPos next = be.getBlockPos().relative(side);
        if (level.getBlockEntity(next) instanceof EngineHost) {
            return null;
        }
        IEnergyStorage other = level.getCapability(Capabilities.EnergyStorage.BLOCK, next, side.getOpposite());
        return other != null && other.canReceive() ? other : null;
    }

    public boolean isGenerating() {
        return generatedKw > 0;
    }

    /** The motor is turned by something else and works as a generator [kW on its shaft]; what it can't keep goes next door. */
    public void generate(ServerLevel level, double kw) {
        generatedKw = kw;
        if (kw <= 0) {
            return;
        }
        stored = Math.min(sim.spec.bufferFe, stored + kw * EngineSpec.MOTOR_EFFICIENCY * Config.FE_PER_KW.get());
        dirty = true;
        be.setChanged();
        for (Direction side : Direction.values()) {
            IEnergyStorage other = stored < 1 ? null : storageBeside(level, side);
            if (other != null) {
                stored -= other.receiveEnergy((int) stored, false);
            }
        }
    }

    /** What an electric engine runs on. Current can be taken out again only while it is switched off. */
    private final class Buffer implements IEnergyStorage {
        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            int taken = Mth.clamp(toReceive, 0, sim.spec.bufferFe - storedEnergy());
            if (!simulate && taken > 0) {
                stored = Math.min(sim.spec.bufferFe, stored + taken);
                dirty = true;
                be.setChanged();
            }
            return taken;
        }

        @Override
        public int extractEnergy(int toExtract, boolean simulate) {
            int given = canExtract() ? Mth.clamp(toExtract, 0, storedEnergy()) : 0;
            if (!simulate && given > 0) {
                stored -= given;
                dirty = true;
                be.setChanged();
            }
            return given;
        }

        @Override
        public int getEnergyStored() {
            return storedEnergy();
        }

        @Override
        public int getMaxEnergyStored() {
            return sim.spec.bufferFe;
        }

        @Override
        public boolean canExtract() {
            return spec.family == EngineSpec.Family.ELECTRIC && sim.phase == EngineSim.Phase.OFF && conditions.throttle == 0;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }

    private void changed() {
        dirty = true;
        sinceSync = SYNC_INTERVAL;
        be.setChanged();
    }

    /** Lets accumulators and generators of other mods charge the starter battery. */
    private final class StarterCharger implements IEnergyStorage {
        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            int room = STARTER_ENERGY - getEnergyStored();
            int taken = Mth.clamp(toReceive, 0, Math.min(room, 1000));
            if (!simulate && taken > 0) {
                sim.starter = Math.min(1, sim.starter + taken / (double) STARTER_ENERGY);
                dirty = true;
                be.setChanged();
            }
            return taken;
        }

        @Override
        public int extractEnergy(int toExtract, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return (int) Math.ceil(sim.starter * STARTER_ENERGY - 1e-6);
        }

        @Override
        public int getMaxEnergyStored() {
            return STARTER_ENERGY;
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }

    /** Fuel and oxidizer (or coolant) behind one connection: each pipe fills the tank its fluid belongs in. */
    private final class TwoTanks implements IFluidHandler {
        @Override
        public int getTanks() {
            return 2;
        }

        private FluidTank tank(int i) {
            return i == 0 ? fuel : second;
        }

        @Override
        public FluidStack getFluidInTank(int i) {
            return tank(i).getFluid();
        }

        @Override
        public int getTankCapacity(int i) {
            return tank(i).getCapacity();
        }

        @Override
        public boolean isFluidValid(int i, FluidStack stack) {
            return tank(i).isFluidValid(stack);
        }

        @Override
        public int fill(FluidStack stack, FluidAction action) {
            int filled = fuel.fill(stack, action);
            return filled > 0 ? filled : second.fill(stack, action);
        }

        @Override
        public FluidStack drain(FluidStack stack, FluidAction action) {
            FluidStack drained = fuel.drain(stack, action);
            return drained.isEmpty() ? second.drain(stack, action) : drained;
        }

        @Override
        public FluidStack drain(int amount, FluidAction action) {
            FluidStack drained = fuel.drain(amount, action);
            return drained.isEmpty() ? second.drain(amount, action) : drained;
        }
    }

    // ------------------------------------------------------------------ saving

    public void write(CompoundTag parent, HolderLookup.Provider registries, boolean clientPacket) {
        CompoundTag tag = new CompoundTag();
        if (build != null) {
            EngineBuild.CODEC.encodeStart(NbtOps.INSTANCE, build).ifSuccess(t -> tag.put("Build", t));
        }
        mount.write(tag);
        tag.putByte("Phase", (byte) sim.phase.ordinal());
        tag.putByte("Trouble", (byte) sim.trouble.ordinal());
        tag.putDouble("Speed", sim.speed);
        tag.putDouble("Temperature", sim.temperature);
        tag.putDouble("Condition", sim.condition);
        tag.putDouble("Starter", sim.starter);
        tag.putDouble("Boost", sim.boost);
        tag.putDouble("Charge", sim.charge);
        tag.putDouble("Energy", stored);
        if (spec.usesOil()) {
            tag.putDouble("Oil", sim.oil.level);
            tag.putDouble("OilAge", sim.oil.age);
            tag.putDouble("OilTemperature", sim.oil.temperature);
            tag.putDouble("OilPressure", sim.oil.pressure);
            tag.putDouble("OilFilm", sim.oil.film);
        }
        tag.putDouble("Ice", sim.running.ice);
        tag.putDouble("Fouling", sim.running.fouling);
        tag.putDouble("Fire", sim.fire);
        tag.putDouble("Seconds", sim.seconds);
        tag.putBoolean("CarbHeat", conditions.carbHeat);
        tag.putBoolean("FuelCut", conditions.fuelCut);
        tag.put("Fuel", fuel.writeToNBT(registries, new CompoundTag()));
        if (second != null) {
            tag.put("Second", second.writeToNBT(registries, new CompoundTag()));
        }
        if (clientPacket) {
            tag.putFloat("Power", (float) sim.powerKw);
            tag.putFloat("Electric", (float) sim.electricKw);
            tag.putFloat("Generated", (float) generatedKw);
            tag.putFloat("Thrust", (float) sim.thrustKn);
            tag.putFloat("FuelFlow", (float) millibucketsPerTick(sim.fuelKgS, spec.fuel.density));
            tag.putFloat("OxidizerFlow", (float) millibucketsPerTick(sim.oxidizerKgS, EngineSpec.LOX_DENSITY));
            tag.putFloat("Pressure", (float) conditions.pressure);
            tag.putFloat("Cooling", (float) conditions.coolingOpenness);
            tag.putInt("Bangs", bangs);
            tag.putFloat("Fuel/s", (float) sim.fuelKgS);
            tag.putFloat("Rough", (float) sim.running.roughness);
            tag.putFloat("CoolsBy", (float) sim.coolsBy);
            tag.putFloat("Humidity", (float) conditions.humidity);
            tag.putFloat("Dust", (float) conditions.dust);
            tag.putFloat("AirTemp", (float) conditions.airTemp);
            tag.putBoolean("UpsideDown", conditions.upsideDown);
            tag.putByte("Throttle", (byte) conditions.throttle);
        }
        parent.put(AeroEngines.MODID, tag);
    }

    /** Values only the client needs, for the goggles and the effects. */
    public float shownFuelFlow, shownOxidizerFlow;

    public void read(CompoundTag parent, HolderLookup.Provider registries, boolean clientPacket) {
        if (!parent.contains(AeroEngines.MODID)) {
            return;
        }
        CompoundTag tag = parent.getCompound(AeroEngines.MODID);
        setBuild(tag.contains("Build") ? EngineBuild.CODEC.parse(NbtOps.INSTANCE, tag.get("Build")).result().orElse(null) : null);
        mount.read(tag);
        sim.phase = pick(EngineSim.Phase.values(), tag.getByte("Phase"));
        sim.trouble = pick(EngineSim.Trouble.values(), tag.getByte("Trouble"));
        sim.speed = tag.getDouble("Speed");
        sim.temperature = tag.getDouble("Temperature");
        sim.condition = Mth.clamp(tag.getDouble("Condition"), 0, 1);
        sim.starter = Mth.clamp(tag.getDouble("Starter"), 0, 1);
        sim.boost = tag.getDouble("Boost");
        sim.charge = Mth.clamp(tag.getDouble("Charge"), 0, 1);
        stored = Mth.clamp(tag.getDouble("Energy"), 0, sim.spec.bufferFe);
        if (tag.contains("Oil")) { // older engines are full of it
            sim.oil.level = Mth.clamp(tag.getDouble("Oil"), 0, 1);
            sim.oil.age = Mth.clamp(tag.getDouble("OilAge"), 0, 1);
            sim.oil.temperature = tag.getDouble("OilTemperature");
            sim.oil.pressure = tag.getDouble("OilPressure");
            sim.oil.film = Mth.clamp(tag.getDouble("OilFilm"), 0, 1);
        }
        sim.running.ice = Mth.clamp(tag.getDouble("Ice"), 0, 1);
        sim.running.fouling = Mth.clamp(tag.getDouble("Fouling"), 0, 1);
        sim.fire = Mth.clamp(tag.getDouble("Fire"), 0, 1);
        sim.seconds = tag.getDouble("Seconds");
        conditions.carbHeat = tag.getBoolean("CarbHeat");
        conditions.fuelCut = tag.getBoolean("FuelCut");
        fuel.readFromNBT(registries, tag.getCompound("Fuel"));
        if (second != null) {
            second.readFromNBT(registries, tag.getCompound("Second"));
        }
        if (clientPacket) {
            sim.powerKw = tag.getFloat("Power");
            sim.electricKw = tag.getFloat("Electric");
            generatedKw = tag.getFloat("Generated");
            sim.thrustKn = tag.getFloat("Thrust");
            shownFuelFlow = tag.getFloat("FuelFlow");
            shownOxidizerFlow = tag.getFloat("OxidizerFlow");
            conditions.pressure = tag.getFloat("Pressure");
            conditions.coolingOpenness = tag.getFloat("Cooling");
            bangs = tag.getInt("Bangs");
            sim.fuelKgS = tag.getFloat("Fuel/s");
            sim.running.roughness = tag.getFloat("Rough");
            sim.coolsBy = tag.getFloat("CoolsBy");
            conditions.humidity = tag.getFloat("Humidity");
            conditions.dust = tag.getFloat("Dust");
            conditions.airTemp = tag.getFloat("AirTemp");
            conditions.upsideDown = tag.getBoolean("UpsideDown");
            conditions.throttle = tag.getByte("Throttle");
        }
    }

    /** For an engine that has come off: what is saved of it, at rest and without bolts. */
    public CompoundTag saveLoose(HolderLookup.Provider registries) {
        CompoundTag all = new CompoundTag();
        write(all, registries, false);
        CompoundTag tag = all.getCompound(AeroEngines.MODID);
        tag.putByte("Bolts", (byte) 0);
        tag.putByte("BoltedTo", (byte) -1);
        tag.putDouble("Speed", 0);
        tag.putDouble("Fire", 0);
        tag.putDouble("OilPressure", 0);
        if (sim.phase != EngineSim.Phase.FAILED) {
            tag.putByte("Phase", (byte) EngineSim.Phase.OFF.ordinal());
        }
        return all;
    }

    private static <T> T pick(T[] values, int index) {
        return values[Mth.clamp(index, 0, values.length - 1)];
    }

    @Nullable
    public EngineBuild build() {
        return build;
    }

    public void setBuild(@Nullable EngineBuild now) {
        if (!Objects.equals(build, now)) {
            build = now;
            sim.spec = EngineBuild.tune(spec, now);
        }
    }

    /** The engine as an item, with its wear and the way it was built. */
    public ItemStack asItem() {
        ItemStack stack = new ItemStack(be.getBlockState().getBlock());
        stack.applyComponents(be.collectComponents());
        return stack;
    }

    /** Puts wear, and how it was built, on the dropped item. */
    public void collectComponents(DataComponentMap.Builder builder) {
        EngineWear wear = EngineWear.of(sim);
        if (!wear.isNew()) {
            builder.set(ModRegistry.WEAR.get(), wear);
        }
        if (build != null) {
            builder.set(ModRegistry.BUILD.get(), build);
        }
    }

    public void applyWear(EngineWear wear) {
        if (wear != null) {
            wear.applyTo(sim);
        }
    }

    // ------------------------------------------------------------------ client

    public ClientEngine client() {
        if (client == null) {
            client = new ClientEngine(be, host, this);
        }
        return client;
    }
}
