package com.aeroengines.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** A block entity with an engine in it. */
public interface EngineHost {
    EngineCore core();

    /** Sends the engine's state to the clients that see it. */
    void sync();

    /** Turned from outside: speed another machine gives the output shaft [rpm]. */
    default double drivenRpm() {
        return 0;
    }

    /** Share of the available torque taken by the load, 0..1. */
    default double load() {
        return 0;
    }

    default boolean overloaded() {
        return false;
    }

    /** Which way the engine points: its shaft, its intake or the rocket's nose. Thrust pushes this way. */
    default Direction facing() {
        return ((net.minecraft.world.level.block.entity.BlockEntity) this).getBlockState().getValue(BlockStateProperties.FACING);
    }
}
