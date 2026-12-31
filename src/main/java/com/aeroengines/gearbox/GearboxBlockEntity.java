package com.aeroengines.gearbox;

import com.aeroengines.Config;
import com.aeroengines.EngineBuild;
import com.aeroengines.EngineWear;
import com.aeroengines.ModRegistry;
import com.aeroengines.block.Surroundings;
import com.aeroengines.client.GearboxNoise;
import com.aeroengines.sim.Effect;
import com.aeroengines.sim.GearboxSim;
import com.aeroengines.sim.GearboxSpec;
import com.aeroengines.sim.Tuning;
import com.simibubi.create.content.kinetics.KineticNetwork;
import com.simibubi.create.content.kinetics.RotationPropagator;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.speedController.SpeedControllerBlockEntity;
import com.simibubi.create.content.kinetics.transmission.SplitShaftBlockEntity;
import com.simibubi.create.infrastructure.config.AllConfigs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Makes the shafts of a Create network turn as {@link GearboxSim} says. While a clutch slips or a belt moves, the ratio
 * changes several times a second; the shafts behind the box then get their new speed directly, because taking a network
 * apart and putting it together again would stop everything on it for a moment each time.
 */
public class GearboxBlockEntity extends SplitShaftBlockEntity {
    /** Ticks between two changes of the ratio, and between two of those that take the network apart. */
    private static final int STEP = 4, REBUILD = 12;
    private static final int LOOK_AT_AIR = 20, LOOK_AT_LOAD = 20;

    public final GearboxSpec spec;
    public final GearboxSim sim;
    public final GearboxSim.Conditions conditions = new GearboxSim.Conditions();
    @Nullable
    private EngineBuild build;
    /** The ratio that the network has. */
    private double applied;
    private double before;
    private int sinceApplied = REBUILD, sinceLook = LOOK_AT_LOAD, age;
    /** What the box takes for itself, for each rpm. */
    private float impact;
    private float seenStress, seenCapacity;
    /** Redstone on its sides was on a tick ago. */
    private boolean upWasOn, downWasOn, sidesKnown;
    private int signalOut;
    private boolean acclimatised;
    private long sent;
    /** Client only. */
    @Nullable
    private GearboxNoise noise;

    public GearboxBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        spec = ((GearboxBlock) state.getBlock()).spec;
        sim = new GearboxSim(spec);
        sim.oil = spec.oilLitres;
        applied = sim.ratio;
    }

    private GearboxBlock block() {
        return (GearboxBlock) getBlockState().getBlock();
    }

    // ------------------------------------------------------------------ in the network

    /** Speed of the shaft on this side for one turn of the side that the network turns it from. */
    @Override
    public float getRotationSpeedModifier(Direction side) {
        if (!hasSource() || side == getSourceFacing()) {
            return 1;
        }
        float from = block().share(getBlockState(), getSourceFacing(), applied), to = block().share(getBlockState(), side, applied);
        if (from == 0 || to == 0) {
            return 0;
        }
        float share = to / from, most = AllConfigs.server().kinetics.maxRotationSpeed.get(), speed = Math.abs(getTheoreticalSpeed());
        // the network breaks what turns too fast
        return speed * Math.abs(share) > most ? Math.copySign(most / speed, share) : share;
    }

    /** Speed of one of its shafts [rpm], as Create counts it. */
    public float speedOf(Direction side) {
        return hasSource() && block().hasShaftTowards(level, worldPosition, getBlockState(), side) ? getSpeed() * getRotationSpeedModifier(side) : 0;
    }

    private boolean backwards() {
        return hasSource() && getSourceFacing() != GearboxBlock.input(getBlockState());
    }

    private double inputRpm() {
        return speedOf(GearboxBlock.input(getBlockState()));
    }

    @Override
    public float calculateStressApplied() {
        lastStressApplied = impact;
        return impact;
    }

    /** Everything that turns through this box: what has it for a source, what has that, and so on. */
    private List<KineticBlockEntity> behind(KineticNetwork network) {
        Map<BlockPos, List<KineticBlockEntity>> next = new HashMap<>();
        for (KineticBlockEntity member : network.members.keySet()) {
            if (member.hasSource()) {
                next.computeIfAbsent(member.source, k -> new ArrayList<>()).add(member);
            }
        }
        List<KineticBlockEntity> all = new ArrayList<>();
        Deque<BlockPos> open = new ArrayDeque<>(List.of(worldPosition));
        while (!open.isEmpty()) {
            List<KineticBlockEntity> here = next.remove(open.remove());
            if (here != null) {
                here.forEach(member -> open.add(member.getBlockPos()));
                all.addAll(here);
            }
        }
        all.remove(this);
        return all;
    }

    /** What hangs on the output, what else there is, and what the engines can give. */
    private void lookAtLoad() {
        if (!hasNetwork()) {
            conditions.loadKw = conditions.otherKw = conditions.capacityKw = 0;
            return;
        }
        KineticNetwork network = getOrCreateNetwork();
        double load = 0, engines = 0, su = Config.SU_PER_KW.get();
        for (KineticBlockEntity member : behind(network)) {
            load += network.getActualStressOf(member);
            if (network.sources.containsKey(member)) {
                engines += network.getActualCapacityOf(member);
            }
        }
        seenStress = stress;
        seenCapacity = capacity;
        conditions.loadKw = (load - engines) / su;
        conditions.otherKw = Math.max(0, stress - load) / su;
        conditions.capacityKw = Math.max(0, capacity - engines) / su;
        if (!IRotate.StressImpact.isEnabled()) {
            conditions.capacityKw = 1e9;
        }
    }

    // ------------------------------------------------------------------ every tick

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide) {
            if (noise == null) {
                noise = new GearboxNoise(this);
            }
            noise.tick();
            return;
        }
        age++;
        readRedstone();
        if (age % LOOK_AT_AIR == 1) {
            lookAtAir();
        }
        boolean turns = getSpeed() != 0;
        if (++sinceLook >= LOOK_AT_LOAD || sinceLook >= STEP && (stress != seenStress || capacity != seenCapacity)) {
            sinceLook = 0;
            lookAtLoad();
        }
        conditions.inputRpm = inputRpm();
        conditions.ratio = clampedRatio();
        conditions.backwards = backwards();
        conditions.maxRpm = AllConfigs.server().kinetics.maxRotationSpeed.get();
        conditions.wear = Config.OVERHEATING.get() ? 1 : 0;
        conditions.usesOil = Config.OIL.get();
        sim.step(conditions);
        if (turns) {
            sim.hours += conditions.dt / 3600;
        }
        sim.takeEvents().forEach(this::sound);
        followRatio();
        if (age % 10 == 0) {
            updateLoss();
            tellClients();
        }
        if (sim.trouble() == GearboxSim.Trouble.OVERHEATED && turns && level.random.nextInt(4) == 0) {
            smoke(1);
        }
    }

    /** The ratio between the shafts as they turn, which the speed limit can make smaller. */
    private double clampedRatio() {
        double in = Math.abs(getTheoreticalSpeed()), most = AllConfigs.server().kinetics.maxRotationSpeed.get();
        return !backwards() && in * Math.abs(applied) > most ? Math.copySign(most / in, applied) : applied;
    }

    private void lookAtAir() {
        Vec3 world = Surroundings.toWorld(level, Vec3.atCenterOf(worldPosition));
        conditions.airTemperature = Surroundings.airTemperature(level, world, Surroundings.pressure(level, world));
        conditions.airSpeed = Surroundings.velocityInAir(level, Vec3.atCenterOf(worldPosition)).length();
        conditions.inWater = false;
        for (Direction side : Direction.values()) {
            conditions.inWater |= level.getFluidState(worldPosition.relative(side)).is(FluidTags.WATER);
        }
        if (!acclimatised) {
            // it was put down just now, and has the temperature of its surroundings
            acclimatised = true;
            sim.temperature = conditions.airTemperature;
        }
    }

    private void readRedstone() {
        conditions.signal = level.getBestNeighborSignal(worldPosition);
        if (spec.kind != GearboxSpec.Kind.SEQUENTIAL) {
            return;
        }
        Direction facing = GearboxBlock.output(getBlockState()), right = facing.getAxis().isVertical() ? Direction.EAST : facing.getClockWise();
        boolean up = level.hasSignal(worldPosition.relative(right), right), down = level.hasSignal(worldPosition.relative(right.getOpposite()), right.getOpposite());
        if (sidesKnown && up && !upWasOn) {
            shift(1);
        }
        if (sidesKnown && down && !downWasOn) {
            shift(-1);
        }
        upWasOn = up;
        downWasOn = down;
        sidesKnown = true;
    }

    // ------------------------------------------------------------------ shifting

    /** One position up or down. */
    public GearboxSim.Answer shift(int by) {
        return moveTo(sim.lever + by);
    }

    public GearboxSim.Answer moveTo(int lever) {
        GearboxSim.Answer answer = sim.move(lever, conditions.inputRpm);
        sim.takeEvents().forEach(this::sound);
        setChanged();
        sendData();
        return answer;
    }

    /** Other gears are put in; only while it stands still. Returns false if it does not. */
    public boolean changeRatio() {
        if (getSpeed() != 0) {
            return false;
        }
        if (sim.move(sim.lever % spec.gears.length + 1, 0) == GearboxSim.Answer.DONE) {
            applied = before = sim.ratio;
        }
        setChanged();
        sendData();
        return true;
    }

    /** Gives the shafts the ratio that the simulation wants, in steps. */
    private void followRatio() {
        sinceApplied++;
        double to = sim.ratio;
        boolean settled = to == before;
        before = to;
        if (to == applied) {
            return;
        }
        boolean lets = to == 0 || applied == 0 || Math.signum(to) != Math.signum(applied);
        if (!lets && (sinceApplied < STEP || !settled && Math.abs(to / applied - 1) < 0.015)) {
            return;
        }
        if (!hasSource() || getTheoreticalSpeed() == 0) {
            applied = to;
        } else if (lets) {
            if (sinceApplied < STEP && to != 0) {
                return;
            }
            rebuild(to);
        } else if (!rescale(to)) {
            if (sinceApplied < REBUILD) {
                return;
            }
            rebuild(to);
        }
        sinceApplied = 0;
        sinceLook = LOOK_AT_LOAD - 2; // the network counts its stress again in the next tick
        setChanged();
        sendData();
    }

    /** Lets go of everything behind the box and takes hold of it again at another ratio. */
    private void rebuild(double to) {
        applied = 0;
        RotationPropagator.handleRemoved(level, worldPosition, this);
        applied = to;
        if (to != 0) {
            attachKinetics();
        }
    }

    /** Changes the speed of everything behind the box without letting go of it. Returns false if that cannot be done. */
    private boolean rescale(double to) {
        if (!hasNetwork() || spec.kind == GearboxSpec.Kind.ROTOR) { // not all of its shafts change their speed
            return false;
        }
        KineticNetwork network = getOrCreateNetwork();
        List<KineticBlockEntity> all = behind(network);
        double by = backwards() ? applied / to : to / applied;
        float most = AllConfigs.server().kinetics.maxRotationSpeed.get();
        if (Math.abs(getTheoreticalSpeed()) * Math.max(Math.abs(to), Math.abs(applied)) > most) {
            return false;
        }
        for (KineticBlockEntity member : all) {
            // engines have a speed of their own, and these do not turn in step with what turns them
            if (member.isSource() || member instanceof SpeedControllerBlockEntity || member instanceof GearboxBlockEntity
                || Math.abs(member.getTheoreticalSpeed() * by) > most) {
                return false;
            }
        }
        applied = to;
        for (KineticBlockEntity member : all) {
            float was = member.getSpeed();
            member.setSpeed((float) (member.getTheoreticalSpeed() * by));
            member.onSpeedChanged(was);
            member.sendData();
        }
        network.updateNetwork();
        return true;
    }

    private void updateLoss() {
        float now = getTheoreticalSpeed() == 0 ? 0 : (float) (sim.lossKw() * Config.SU_PER_KW.get() / Math.abs(getTheoreticalSpeed()));
        if (Math.abs(now - impact) > 0.05f * impact || now == 0 && impact != 0) {
            impact = now;
            if (hasNetwork()) {
                getOrCreateNetwork().updateStressFor(this, calculateStressApplied());
            }
        }
    }

    // ------------------------------------------------------------------ what is seen and heard

    private void sound(GearboxSim.Event event) {
        switch (event) {
            case CLUNK -> level.playSound(null, worldPosition, ModRegistry.sound(spec.kind == GearboxSpec.Kind.SEQUENTIAL ? "gear_dog" : spec.kind == GearboxSpec.Kind.MANUAL ? "gear_shift" : "gear_valve"),
                SoundSource.BLOCKS, 0.7f, 0.95f + 0.1f * level.random.nextFloat());
            case GRIND -> level.playSound(null, worldPosition, ModRegistry.sound("gear_grind"), SoundSource.BLOCKS, 1, 0.95f + 0.1f * level.random.nextFloat());
            case BREAK -> {
                level.playSound(null, worldPosition, ModRegistry.sound("gear_break"), SoundSource.BLOCKS, 1.6f, 1);
                smoke(14);
            }
        }
    }

    private void smoke(int puffs) {
        Vec3 at = Vec3.atCenterOf(worldPosition).add(0, 0.25, 0);
        ((ServerLevel) level).sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, puffs, 0.2, 0.1, 0.2, 0.01);
    }

    int comparatorSignal() {
        if (!spec.kind.shifts()) {
            return Mth.clamp((int) (sim.temperature / 10), 0, 15);
        }
        return sim.gear < 0 ? 15 : spec.kind == GearboxSpec.Kind.CVT && sim.gear > 0
            ? Mth.clamp(1 + (int) (13 * Math.log(Math.max(1e-3, Math.abs(sim.ratio)) / spec.slowest()) / Math.log(spec.fastest() / spec.slowest())), 1, 14) : sim.gear;
    }

    private void tellClients() {
        int now = comparatorSignal();
        if (now != signalOut) {
            signalOut = now;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
        // everything that goggles, lever and sound show, rounded
        long shown = Objects.hash(sim.lever, sim.gear, Math.round(sim.temperature), Math.round(sim.torque() * 5 / spec.maxTorque * 10), Math.round(sim.lossKw()),
            Math.round(sim.slip() * 50), sim.trouble(), sim.locked, Math.round(sim.condition * 200), Math.round(sim.lining * 200), Math.round(sim.oil * 20), Math.round(sim.oilAge * 50));
        if (shown != sent) {
            sent = shown;
            setChanged();
            sendData();
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        GearboxReadout.add(this, tooltip, isPlayerSneaking);
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        return true;
    }

    // ------------------------------------------------------------------ service

    /** Returns how much went in [l]. */
    double pourOil(double litres) {
        double in = Math.min(litres, spec.oilLitres - sim.oil);
        if (in > 0) {
            sim.oilAge *= sim.oil / (sim.oil + in);
            sim.oil += in;
            changed();
        }
        return Math.max(0, in);
    }

    double drainOil(double most) {
        double out = Math.min(most, sim.oil);
        sim.oil -= out;
        if (sim.oil < 0.01) {
            sim.oil = sim.oilAge = 0;
        }
        changed();
        return out;
    }

    boolean repair(double by) {
        if (sim.condition >= 0.995) {
            return false;
        }
        sim.condition = Math.min(1, sim.condition + by);
        changed();
        return true;
    }

    boolean reline() {
        if (sim.lining >= 0.98) {
            return false;
        }
        sim.lining = 1;
        changed();
        return true;
    }

    private void changed() {
        setChanged();
        sendData();
    }

    @Nullable
    public EngineBuild build() {
        return build;
    }

    public void setBuild(@Nullable EngineBuild now) {
        build = now;
        Tuning tuning = now == null ? null : GearboxBlock.tuning(now);
        double scale = Config.SPEC.isLoaded() ? Config.GEARBOX_TORQUE.get() : 1;
        conditions.strength = scale * (tuning == null ? 1 : tuning.factor(Effect.TORQUE));
        conditions.grip = scale * (tuning == null ? 1 : tuning.factor(Effect.GRIP));
        conditions.life = tuning == null ? 1 : 1 / tuning.factor(Effect.WEAR);
        conditions.cools = tuning == null ? 1 : 1 / tuning.factor(Effect.HEAT);
    }

    // ------------------------------------------------------------------ saving

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Lever", sim.lever);
        tag.putInt("Gear", sim.gear);
        tag.putDouble("Ratio", applied);
        tag.putDouble("Condition", sim.condition);
        tag.putDouble("Lining", sim.lining);
        tag.putDouble("Oil", sim.oil);
        tag.putDouble("OilAge", sim.oilAge);
        tag.putDouble("Temperature", sim.temperature);
        tag.putDouble("Hours", sim.hours);
        tag.putFloat("Impact", impact);
        tag.putBoolean("Settled", acclimatised);
        if (build != null) {
            EngineBuild.CODEC.encodeStart(NbtOps.INSTANCE, build).result().ifPresent(b -> tag.put("Build", b));
        }
        if (clientPacket) {
            tag.putFloat("Torque", (float) sim.torque());
            tag.putFloat("Loss", (float) sim.lossKw());
            tag.putFloat("Slip", (float) sim.slip());
            tag.putByte("Trouble", (byte) sim.trouble().ordinal());
            tag.putBoolean("Locked", sim.locked);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (!tag.contains("Gear")) {
            return;
        }
        sim.restore(tag.getInt("Lever"), tag.getInt("Gear"), tag.getDouble("Ratio"));
        applied = before = sim.ratio;
        sim.condition = Mth.clamp(tag.getDouble("Condition"), 0, 1);
        sim.lining = Mth.clamp(tag.getDouble("Lining"), 0, 1);
        sim.oil = Mth.clamp(tag.getDouble("Oil"), 0, spec.oilLitres);
        sim.oilAge = Mth.clamp(tag.getDouble("OilAge"), 0, 1);
        sim.temperature = tag.getDouble("Temperature");
        sim.hours = tag.getDouble("Hours");
        impact = tag.getFloat("Impact");
        acclimatised = tag.getBoolean("Settled");
        setBuild(tag.contains("Build") ? EngineBuild.CODEC.parse(NbtOps.INSTANCE, tag.get("Build")).result().orElse(null) : null);
        if (clientPacket) {
            GearboxSim.Trouble[] all = GearboxSim.Trouble.values();
            sim.show(tag.getFloat("Torque"), tag.getFloat("Loss"), tag.getFloat("Slip"), all[Math.floorMod(tag.getByte("Trouble"), all.length)]);
            sim.locked = tag.getBoolean("Locked");
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        // in a gearbox, what an engine has as its starter is the lining of the clutch
        EngineWear wear = EngineWear.of(sim.condition, sim.lining, 0).withOil(sim.oil / spec.oilLitres, sim.oilAge).withHours(sim.hours);
        if (!wear.isNew()) {
            components.set(ModRegistry.WEAR.get(), wear);
        }
        if (build != null) {
            components.set(ModRegistry.BUILD.get(), build);
        }
        if (!spec.kind.shifts() && sim.gear > 1) {
            components.set(ModRegistry.GEAR_CHOICE.get(), sim.gear);
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        setBuild(input.get(ModRegistry.BUILD.get()));
        EngineWear wear = input.get(ModRegistry.WEAR.get());
        if (wear != null) {
            sim.condition = wear.condition();
            sim.lining = wear.starter();
            sim.oil = wear.oil() * spec.oilLitres;
            sim.oilAge = wear.oilAge();
            sim.hours = wear.hours();
        }
        Integer gear = input.get(ModRegistry.GEAR_CHOICE.get());
        if (gear != null && !spec.kind.shifts()) {
            sim.condition = Math.max(sim.condition, 1e-6);
            sim.move(Mth.clamp(gear, 1, spec.gears.length), 0);
            sim.condition = wear == null ? 1 : wear.condition();
            applied = sim.ratio;
        }
    }
}
