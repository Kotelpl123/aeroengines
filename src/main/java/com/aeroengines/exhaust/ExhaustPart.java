package com.aeroengines.exhaust;

import com.aeroengines.sim.ExhaustPiece;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** A block that exhaust gas flows through. */
public interface ExhaustPart {
    ExhaustPiece piece();

    /** Whether gas can come in or go out on this side. Where nothing is joined on, it goes out into the open. */
    boolean opens(BlockState state, Direction side);

    static boolean opensTo(BlockState state, Direction side) {
        return state.getBlock() instanceof ExhaustPart part && part.opens(state, side);
    }
}
