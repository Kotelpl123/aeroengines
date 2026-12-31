package com.aeroengines.test;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The test server picks a random place in the world, up to 15 million blocks out. Sable's physics are 32-bit: from 2^23
 * blocks on they cannot tell half a block, and craft fall through the ground or topple. Tests that need solid ground under a
 * craft are done nearer to the middle of the world then.
 */
final class Near extends GameTestHelper {
    private static final int SAFE = 4_000_000;
    private final BlockPos base;

    private Near(GameTestInfo info, BlockPos base) {
        super(info);
        this.base = base;
    }

    @Override
    public BlockPos absolutePos(BlockPos pos) {
        return base.offset(pos);
    }

    @Override
    public Vec3 absoluteVec(Vec3 vec) {
        return Vec3.atLowerCornerOf(base).add(vec);
    }

    static void run(GameTestHelper helper, Consumer<GameTestHelper> test) {
        BlockPos here = helper.absolutePos(BlockPos.ZERO);
        if (Math.abs(here.getX()) < SAFE && Math.abs(here.getZ()) < SAFE) {
            test.accept(helper);
            return;
        }
        ServerLevel level = helper.getLevel();
        BlockPos base = new BlockPos(here.getX() % SAFE, here.getY(), here.getZ() % SAFE);
        for (int x = -2; x <= 3; x++) {
            for (int z = -2; z <= 3; z++) {
                level.setChunkForced((base.getX() >> 4) + x, (base.getZ() >> 4) + z, true);
            }
        }
        helper.startSequence()
            .thenWaitUntil(() -> helper.assertTrue(level.isPositionEntityTicking(base) && level.isPositionEntityTicking(base.offset(11, 0, 11)), "the chunks are not there yet"))
            .thenExecute(() -> BlockPos.betweenClosed(base, base.offset(11, 12, 11)).forEach(p -> level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState())))
            .thenIdle(10)
            .thenExecute(() -> test.accept(new Near(info(helper), base)));
    }

    private static GameTestInfo info(GameTestHelper helper) {
        try {
            var field = GameTestHelper.class.getDeclaredField("testInfo");
            field.setAccessible(true);
            return (GameTestInfo) field.get(helper);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
