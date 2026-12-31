package com.aeroengines.exhaust;

import com.aeroengines.sim.ExhaustPiece;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The last piece of a line. FACING is where the gas goes. */
public class ExhaustEndBlock extends ExhaustBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    private static final double HALF = 4;
    private static final VoxelShape[] SHAPES = new VoxelShape[6];

    static {
        double a = 8 - HALF, b = 8 + HALF, end = 11;
        SHAPES[0] = Block.box(a, 16 - end, a, b, 16, b);
        SHAPES[1] = Block.box(a, 0, a, b, end, b);
        SHAPES[2] = Block.box(a, a, 16 - end, b, b, 16);
        SHAPES[3] = Block.box(a, a, 0, b, b, end);
        SHAPES[4] = Block.box(16 - end, a, a, 16, b, b);
        SHAPES[5] = Block.box(0, a, a, end, b, b);
    }

    public ExhaustEndBlock(ExhaustPiece piece, Properties properties) {
        super(piece, properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.UP));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(p -> new ExhaustEndBlock(piece(), p));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    /** How far from the middle of its block a piece ends on this side: these two are shorter than a block. */
    static double reach(BlockState state, Direction side) {
        return !(state.getBlock() instanceof ExhaustEndBlock) || state.getValue(FACING) != side ? 0.5 : state.getBlock() instanceof Flap ? 0.06 : 0.18;
    }

    @Override
    public boolean opens(BlockState state, Direction side) {
        return side.getAxis() == state.getValue(FACING).getAxis();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction to = joint(context);
        return defaultBlockState().setValue(FACING, to != null ? to.getOpposite() : context.getClickedFace());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(FACING).get3DDataValue()];
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    /** A lid that the gas pushes open, and that keeps the rain out. */
    public static class Flap extends ExhaustEndBlock implements Woken {
        public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

        public Flap(Properties properties) {
            super(ExhaustPiece.RAIN_FLAP, properties);
            registerDefaultState(defaultBlockState().setValue(OPEN, false));
        }

        @Override
        protected MapCodec<? extends Block> codec() {
            return simpleCodec(Flap::new);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder.add(OPEN));
        }

        @Override
        protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            boolean open = !ExhaustLine.engines(level, pos).isEmpty();
            if (open != state.getValue(OPEN)) {
                level.setBlock(pos, state.setValue(OPEN, open), Block.UPDATE_CLIENTS);
            }
            if (open) {
                level.scheduleTick(pos, this, Woken.INTERVAL);
            }
        }
    }
}
