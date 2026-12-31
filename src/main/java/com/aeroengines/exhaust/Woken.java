package com.aeroengines.exhaust;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;

/** A piece that does something while an engine runs. The engine wakes it, and it looks after itself from then on. */
interface Woken {
    int INTERVAL = 20;

    static void wake(ServerLevel level, ExhaustLine line) {
        for (BlockPos pos : line.pieces) {
            Block block = level.getBlockState(pos).getBlock();
            if (block instanceof Woken && !level.getBlockTicks().hasScheduledTick(pos, block)) {
                level.scheduleTick(pos, block, 2);
            }
        }
    }
}
