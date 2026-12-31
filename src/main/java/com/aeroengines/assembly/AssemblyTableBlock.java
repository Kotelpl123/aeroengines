package com.aeroengines.assembly;

import com.aeroengines.ModRegistry;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The bench on which engines are put together. It takes two blocks: the one that was placed keeps everything, the other
 * is to the right of whoever stands in front of it.
 */
public class AssemblyTableBlock extends HorizontalDirectionalBlock implements IBE<AssemblyTableBlockEntity> {
    public enum Half implements StringRepresentable {
        MAIN, OTHER;

        @Override
        public String getSerializedName() {
            return this == MAIN ? "main" : "other";
        }
    }

    public static final EnumProperty<Half> HALF = EnumProperty.create("half", Half.class);
    /** Height of the top; the same as in tools/BenchModels. */
    public static final double TOP = 15 / 16.0;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 15, 16);

    public AssemblyTableBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(HALF, Half.MAIN));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(AssemblyTableBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF);
    }

    /** From this half towards the other one. */
    public static Direction towardsOther(BlockState state) {
        Direction right = state.getValue(FACING).getCounterClockWise();
        return state.getValue(HALF) == Half.MAIN ? right : right.getOpposite();
    }

    /** The table that this block is part of. */
    @Nullable
    public static AssemblyTableBlockEntity table(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof AssemblyTableBlock)) {
            return null;
        }
        return level.getBlockEntity(state.getValue(HALF) == Half.MAIN ? pos : pos.relative(towardsOther(state))) instanceof AssemblyTableBlockEntity table ? table : null;
    }

    // ------------------------------------------------------------------ two halves, as with a bed

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        BlockPos other = context.getClickedPos().relative(towardsOther(state));
        Level level = context.getLevel();
        return level.getBlockState(other).canBeReplaced(context) && level.getWorldBorder().isWithinBounds(other) ? state : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) {
            level.setBlock(pos.relative(towardsOther(state)), state.setValue(HALF, Half.OTHER), Block.UPDATE_ALL);
            level.blockUpdated(pos, Blocks.AIR);
            state.updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (side == towardsOther(state)) {
            boolean whole = neighbour.is(this) && neighbour.getValue(HALF) != state.getValue(HALF) && neighbour.getValue(FACING) == state.getValue(FACING);
            return whole ? state : Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, side, neighbour, level, pos, neighbourPos);
    }

    /** In creative the half that holds the drop must not leave one behind. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && state.getValue(HALF) == Half.OTHER) {
            BlockPos main = pos.relative(towardsOther(state));
            BlockState there = level.getBlockState(main);
            if (there.is(this) && there.getValue(HALF) == Half.MAIN) {
                level.setBlock(main, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, 2001, main, Block.getId(there));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        IBE.onRemove(state, level, pos, newState);
    }

    // ------------------------------------------------------------------ work

    /** Whatever is held, the table is opened: the work is done on its screen. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        AssemblyTableBlockEntity table = table(level, pos);
        if (table == null) {
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            player.openMenu(table, table.getBlockPos());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    // ------------------------------------------------------------------ the usual

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /** How far the work has got; 15 when the engine is ready. */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        AssemblyTableBlockEntity table = table(level, pos);
        return table == null ? 0 : table.signal();
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == Half.MAIN ? IBE.super.newBlockEntity(pos, state) : null;
    }

    @Override
    public Class<AssemblyTableBlockEntity> getBlockEntityClass() {
        return AssemblyTableBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends AssemblyTableBlockEntity> getBlockEntityType() {
        return ModRegistry.ASSEMBLY_TABLE_BE.get();
    }

    static Component message(String key, Object... values) {
        return Component.translatable("message.aeroengines." + key, values);
    }
}
