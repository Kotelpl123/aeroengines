package com.aeroengines.block;

import com.aeroengines.Config;
import com.aeroengines.ModRegistry;
import com.aeroengines.sim.EngineSim;
import com.aeroengines.sim.EngineSpec;
import com.simibubi.create.content.contraptions.bearing.WindmillBearingBlockEntity.RotationDirection;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.CenteredSideValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3d;

import java.util.List;

/**
 * Feeds a Create kinetic network. The shaft speed follows the engine speed, in steps, because a network is rebuilt
 * each time its speed changes (and Create breaks blocks whose speed changes too often).
 */
public class ShaftEngineBlockEntity extends GeneratingKineticBlockEntity implements EngineHost, BlockEntitySubLevelActor {
    private static final int RPM_STEP = 4;
    private static final int UPDATE_INTERVAL = 10;
    private static final int REACTION_INTERVAL = 4;

    private final EngineCore core;
    private final Twist.Rotor rotor = new Twist.Rotor();
    private ScrollOptionBehaviour<RotationDirection> direction;
    /** Speed given to the network now, without its sign [rpm]. */
    private float outputRpm;
    /** Stress capacity given to the network now, per rpm. */
    private float outputCapacity;
    private int sinceUpdate = UPDATE_INTERVAL;
    /** What the propellers do to the craft. */
    private final Vector3d reaction = new Vector3d();
    private int sinceReaction;
    /** An electric motor that the network turns, charging its battery. */
    private boolean generating;

    public ShaftEngineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        core = new EngineCore(this, this, ((EngineBlock) state.getBlock()).spec());
    }

    @Override
    public EngineCore core() {
        return core;
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        direction = new ScrollOptionBehaviour<>(RotationDirection.class,
            Component.translatable("create.contraptions.windmill.rotation_direction"), this,
            // only above and below, so that looking at the side of the engine shows the goggles' readings
            new CenteredSideValueBoxTransform((state, side) -> side.getAxis()
                == (state.getValue(ShaftEngineBlock.FACING).getAxis() == Direction.Axis.Y ? Direction.Axis.Z : Direction.Axis.Y)));
        // an Aeronautics propeller on the nose blows along the axis it turns about; turning this way it pulls the craft forward
        direction.value = RotationDirection.COUNTER_CLOCKWISE.ordinal();
        direction.withCallback(i -> {
            if (level != null && !level.isClientSide) {
                updateGeneratedRotation();
            }
        });
        behaviours.add(direction);
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide) {
            core.client().tick();
            return;
        }
        core.serverTick();
        updateOutput();
        if (++sinceReaction >= REACTION_INTERVAL) {
            sinceReaction = 0;
            Twist.reaction(this, reaction);
        }
        if (core.spec.family == EngineSpec.Family.ELECTRIC) {
            updateGenerator();
        }
    }

    /** Called by Sable in every physics step while the engine is part of a craft. */
    @Override
    public void sable$physicsTick(ServerSubLevel craft, RigidBodyHandle body, double timeStep) {
        Twist.apply(craft, reaction, timeStep);
        rotor.apply(craft, body, core, facing(), turns(), timeStep);
    }

    private void updateGenerator() {
        boolean turned = core.sim.phase == EngineSim.Phase.OFF && core.conditions.throttle == 0 && outputRpm == 0 && getTheoreticalSpeed() != 0;
        // it starts when there is clearly room for current and stops when there is none, or it would flicker on and off
        boolean wanted = turned && (core.wantsEnergy(generating ? 0.999 : 0.95) || core.canPassOn((ServerLevel) level, generating ? 1 : 2000));
        if (wanted != generating) {
            generating = wanted;
            if (hasNetwork()) {
                getOrCreateNetwork().updateStressFor(this, calculateStressApplied());
            }
            sendData();
        }
        core.generate((ServerLevel) level, generating ? core.sim.spec.powerKw * Math.abs(getSpeed()) / core.spec.shaftRpm : 0);
    }

    /** As a generator it is as hard to turn as it is strong as a motor. */
    @Override
    public float calculateStressApplied() {
        if (!generating) {
            return super.calculateStressApplied();
        }
        lastStressApplied = (float) (core.sim.spec.powerKw * Config.SU_PER_KW.get() / core.spec.shaftRpm);
        return lastStressApplied;
    }

    private void updateOutput() {
        sinceUpdate++;
        double rpm = core.sim.shaftRpm();
        float wanted = quantize(rpm);
        // stay on the step it is on until the engine is clearly past the next one
        if (wanted != outputRpm && wanted != 0 && outputRpm != 0 && Math.abs(rpm - outputRpm) < RPM_STEP * 0.75
            && wanted != Math.round(core.spec.shaftRpm)) {
            wanted = outputRpm;
        }
        float capacity = (float) (core.sim.torque * core.sim.spec.powerKw * Config.SU_PER_KW.get() / core.spec.shaftRpm);
        boolean speedChanged = wanted != outputRpm;
        boolean capacityChanged = wanted != 0 && Math.abs(capacity - outputCapacity) > 0.02f * outputCapacity;
        boolean startOrStop = speedChanged && (wanted == 0 || outputRpm == 0);
        // a craft that was just assembled has its engines running but its network gone
        boolean lostNetwork = outputRpm != 0 && getTheoreticalSpeed() == 0;
        if (startOrStop || lostNetwork || (speedChanged || capacityChanged) && sinceUpdate >= UPDATE_INTERVAL) {
            outputRpm = wanted;
            outputCapacity = capacity;
            sinceUpdate = 0;
            updateGeneratedRotation();
        }
    }

    private static float quantize(double rpm) {
        return Math.min(256, Math.round(rpm / RPM_STEP) * RPM_STEP);
    }

    @Override
    public float getGeneratedSpeed() {
        return convertToDirection(outputRpm * turns(), facing());
    }

    /** Which way it turns: 1 clockwise, seen from behind. */
    private int turns() {
        return direction == null || direction.getValue() == RotationDirection.COUNTER_CLOCKWISE.ordinal() ? -1 : 1;
    }

    @Override
    public float calculateAddedStressCapacity() {
        lastCapacityProvided = outputCapacity;
        return outputCapacity;
    }

    @Override
    public double drivenRpm() {
        return outputRpm == 0 ? getTheoreticalSpeed() : 0;
    }

    @Override
    public double load() {
        return outputRpm == 0 || capacity <= 0 ? 0 : Math.min(1, stress / capacity);
    }

    @Override
    public boolean overloaded() {
        return outputRpm != 0 && isOverStressed();
    }

    @Override
    public void sync() {
        sendData();
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putFloat("OutputRpm", outputRpm);
        tag.putFloat("OutputCapacity", outputCapacity);
        core.write(tag, registries, clientPacket);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        outputRpm = tag.getFloat("OutputRpm");
        outputCapacity = tag.getFloat("OutputCapacity");
        core.read(tag, registries, clientPacket);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        core.collectComponents(components);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        core.setBuild(input.get(ModRegistry.BUILD.get()));
        core.applyWear(input.get(ModRegistry.WEAR.get()));
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        EngineReadout.add(core, tooltip, isPlayerSneaking);
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        return true;
    }
}
