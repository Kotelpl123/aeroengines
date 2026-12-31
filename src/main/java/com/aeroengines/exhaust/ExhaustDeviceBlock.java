package com.aeroengines.exhaust;

import com.aeroengines.sim.ExhaustPiece;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Something that gas goes straight through from one end to the other: mufflers, the catalytic converter. */
public class ExhaustDeviceBlock extends ExhaustBlock {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;
    private final VoxelShape[] shapes;
    private final double half;

    /** @param half half of its width [pixels] */
    public ExhaustDeviceBlock(ExhaustPiece piece, double half, Properties properties) {
        super(piece, properties);
        this.half = half;
        double a = 8 - half, b = 8 + half;
        shapes = new VoxelShape[]{Block.box(0, a, a, 16, b, b), Block.box(a, 0, a, b, 16, b), Block.box(a, a, 0, b, b, 16)};
        registerDefaultState(defaultBlockState().setValue(AXIS, Direction.Axis.Y));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(p -> new ExhaustDeviceBlock(piece(), half, p));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS);
    }

    @Override
    public boolean opens(BlockState state, Direction side) {
        return side.getAxis() == state.getValue(AXIS);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction to = joint(context);
        return defaultBlockState().setValue(AXIS, (to != null ? to : context.getClickedFace()).getAxis());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes[state.getValue(AXIS).ordinal()];
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return RotatedPillarBlock.rotatePillar(state, rotation);
    }
}
