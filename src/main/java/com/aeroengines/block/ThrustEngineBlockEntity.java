package com.aeroengines.block;

import com.aeroengines.ModRegistry;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.api.physics.force.ForceGroups;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Vec3i;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3d;

import java.util.List;

public class ThrustEngineBlockEntity extends SmartBlockEntity
    implements EngineHost, IHaveGoggleInformation, BlockEntitySubLevelActor {
    private final EngineCore core;
    private final Twist.Rotor rotor = new Twist.Rotor();

    public ThrustEngineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        core = new EngineCore(this, this, ((EngineBlock) state.getBlock()).spec());
    }

    @Override
    public EngineCore core() {
        return core;
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide) {
            core.client().tick();
        } else {
            core.serverTick();
        }
    }

    @Override
    public void sync() {
        sendData();
    }

    /** Called by Sable in every physics step while the engine is part of a craft. */
    @Override
    public void sable$physicsTick(ServerSubLevel craft, RigidBodyHandle body, double timeStep) {
        rotor.apply(craft, body, core, facing(), 1, timeStep);
        double thrust = core.scaledThrust();
        if (thrust <= 0) {
            return;
        }
        Vec3i forward = facing().getNormal();
        BlockPos pos = getBlockPos();
        Vector3d point = new Vector3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        Vector3d impulse = new Vector3d(forward.getX(), forward.getY(), forward.getZ()).mul(thrust * timeStep);
        craft.getOrCreateQueuedForceGroup(ForceGroups.PROPULSION.get()).applyAndRecordPointForce(point, impulse);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        core.write(tag, registries, clientPacket);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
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
        return true;
    }
}
