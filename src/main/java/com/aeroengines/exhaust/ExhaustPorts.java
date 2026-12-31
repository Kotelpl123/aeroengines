package com.aeroengines.exhaust;

import com.aeroengines.block.EngineBlock;
import com.aeroengines.block.EngineGeometry;
import com.aeroengines.sim.EngineSpec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Where exhaust pipes can be joined to an engine: on its four sides, and behind it. */
public final class ExhaustPorts {
    /** Farthest behind its own block that an engine may have one. */
    private static final int REACH = 3;
    /** Room that the elbow of a pipe takes round the middle of its block. */
    private static final double ELBOW = 0.15;
    private static final Map<EngineSpec, List<Port>> ALL = new HashMap<>();

    static {
        for (EngineSpec spec : EngineSpec.ALL) {
            ALL.put(spec, spec.hasExhaustPipes() ? List.of(new Port(Direction.EAST, 1), new Port(Direction.WEST, 1), new Port(Direction.UP, 1),
                new Port(Direction.DOWN, 1), new Port(Direction.SOUTH, behind(spec))) : List.of());
        }
    }

    /**
     * @param side     which side of an engine that points north; south is behind it
     * @param distance how many blocks from the engine's own the pipe is
     */
    public record Port(Direction side, int distance) {
        public Direction side(Direction facing) {
            return turn(side, facing);
        }

        public BlockPos block(BlockPos engine, Direction facing) {
            return engine.relative(side(facing), distance);
        }
    }

    private ExhaustPorts() {
    }

    /** The first block behind that has room for a pipe between its middle and the end of the engine. */
    private static int behind(EngineSpec spec) {
        return Math.max(1, (int) Math.ceil(EngineGeometry.of(spec).rear() - 0.5 + ELBOW));
    }

    /** None for engines that blow out through a nozzle, or that burn nothing. */
    public static List<Port> of(EngineSpec spec) {
        return ALL.get(spec);
    }

    /** Turns a side of the north-facing engine with it. */
    public static Direction turn(Direction side, Direction facing) {
        Vec3 way = EngineGeometry.rotate(0.5 + side.getStepX(), 0.5 + side.getStepY(), 0.5 + side.getStepZ(), facing).subtract(0.5, 0.5, 0.5);
        return Direction.getNearest(way.x, way.y, way.z);
    }

    /** The engine that a pipe here is joined to on this side, if there is one. */
    @Nullable
    public static BlockPos find(BlockGetter level, BlockPos pos, Direction towards) {
        for (int i = 1; i <= REACH; i++) {
            BlockPos at = pos.relative(towards, i);
            BlockState state = level.getBlockState(at);
            if (state.getBlock() instanceof EngineBlock block) {
                Direction facing = state.getValue(BlockStateProperties.FACING);
                for (Port port : of(block.spec())) {
                    if (port.distance() == i && port.side(facing) == towards.getOpposite()) {
                        return at;
                    }
                }
                return null;
            }
            if (state.getBlock() instanceof ExhaustPart || state.isCollisionShapeFullBlock(level, at)) {
                return null;
            }
        }
        return null;
    }

    /** Tells a pipe behind a long engine, which is not right beside its block, that the engine has come or gone. */
    public static void refresh(Level level, BlockPos engine, EngineSpec spec, Direction facing) {
        if (level.isClientSide) {
            return;
        }
        for (Port port : of(spec)) {
            if (port.distance() > 1) {
                ExhaustTubeBlock.refresh(level, port.block(engine, facing));
            }
        }
    }
}
