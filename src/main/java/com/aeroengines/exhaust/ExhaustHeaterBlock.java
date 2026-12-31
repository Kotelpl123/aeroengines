package com.aeroengines.exhaust;

import com.aeroengines.sim.ExhaustPiece;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.api.boiler.BoilerHeater;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Takes heat out of the gas and gives it to a boiler of Create that stands on it. An engine throws away about as much heat
 * through its exhaust as it gives to its shaft.
 */
public class ExhaustHeaterBlock extends ExhaustBlock implements Woken {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    /** 0 cold, 1 as warm as a campfire, 2 like a blaze burner, 3 like a superheated one. */
    public static final IntegerProperty HEAT = IntegerProperty.create("heat", 0, 3);
    /** What one blaze burner gives a boiler [kW], at 40 stress units for a kilowatt. */
    private static final double BURNER_KW = 400;
    private static final VoxelShape SHAPE = box(1, 1, 1, 15, 16, 15);

    public ExhaustHeaterBlock(Properties properties) {
        super(ExhaustPiece.EXHAUST_HEATER, properties);
        registerDefaultState(defaultBlockState().setValue(AXIS, Direction.Axis.X).setValue(HEAT, 0));
    }

    public static void registerHeat(Block block) {
        BoilerHeater.REGISTRY.register(block, (level, pos, state) -> state.getValue(HEAT) - 1);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(ExhaustHeaterBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, HEAT);
    }

    @Override
    public boolean opens(BlockState state, Direction side) {
        return side.getAxis() == state.getValue(AXIS);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction to = joint(context);
        return defaultBlockState().setValue(AXIS, to != null && to.getAxis().isHorizontal() ? to.getAxis() : context.getHorizontalDirection().getAxis());
    }

    /** @param kw heat in the exhaust gas of all the engines behind it */
    public static int heat(double kw) {
        return kw >= 2 * BURNER_KW ? 3 : kw >= BURNER_KW ? 2 : kw >= 0.02 * BURNER_KW ? 1 : 0;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int heat = heat(ExhaustLine.engines(level, pos).stream().mapToDouble(e -> e.sim.exhaustKw()).sum());
        if (heat != state.getValue(HEAT)) {
            level.setBlock(pos, state.setValue(HEAT, heat), Block.UPDATE_CLIENTS);
            tellBoiler(level, pos);
        }
        if (heat > 0) {
            level.scheduleTick(pos, this, Woken.INTERVAL);
        }
    }

    private static void tellBoiler(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos.above()) instanceof FluidTankBlockEntity tank) {
            tank.updateBoilerTemperature();
        }
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!level.isClientSide && !old.is(this)) {
            tellBoiler(level, pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
        super.onRemove(state, level, pos, now, moving);
        if (!level.isClientSide && !now.is(this)) {
            tellBoiler(level, pos);
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90
            ? state.setValue(AXIS, state.getValue(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X) : state;
    }
}
