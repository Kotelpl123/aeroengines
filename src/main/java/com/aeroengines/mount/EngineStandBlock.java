package com.aeroengines.mount;

import com.aeroengines.Config;
import com.aeroengines.ModRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A frame with rubber feet between an engine and what carries it, on a floor, a wall or a ceiling. FACING is where the
 * engine goes. It has four bolts of its own, and holds nothing until they are tight.
 */
public class EngineStandBlock extends DirectionalBlock {
    public static final int COUNT = 4;
    /** See {@link Bolted#work}. */
    public static final IntegerProperty BOLTS = IntegerProperty.create("bolts", 0, 2 * COUNT);
    private static final VoxelShape[] SHAPES = {
        box(0.5, 0, 0.5, 15.5, 16, 15.5), box(0.5, 0, 0.5, 15.5, 16, 15.5), box(0.5, 0.5, 0, 15.5, 15.5, 16),
        box(0.5, 0.5, 0, 15.5, 15.5, 16), box(0, 0.5, 0.5, 16, 15.5, 15.5), box(0, 0.5, 0.5, 16, 15.5, 15.5)};

    public EngineStandBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.UP).setValue(BOLTS, 0));
    }

    /** The stand's bolts, which are in its block state. */
    record Work(Level level, BlockPos pos) implements Bolted {
        @Override
        public int bolts() {
            return COUNT;
        }

        @Override
        public int work() {
            BlockState state = level.getBlockState(pos);
            return state.getBlock() instanceof EngineStandBlock ? state.getValue(BOLTS) : 0;
        }

        @Override
        public void setWork(int work) {
            level.setBlock(pos, level.getBlockState(pos).setValue(BOLTS, work), Block.UPDATE_ALL);
            level.scheduleTick(pos, level.getBlockState(pos).getBlock(), EngineMount.PATIENCE);
        }

        @Nullable
        @Override
        public Component obstacle(boolean loosening) {
            return null;
        }
    }

    public static boolean isBolted(BlockState state) {
        return state.getValue(BOLTS) == 2 * COUNT;
    }

    @Override
    protected MapCodec<? extends DirectionalBlock> codec() {
        return simpleCodec(EngineStandBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, BOLTS);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(FACING, context.getClickedFace());
        return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        BlockPos base = pos.relative(facing.getOpposite());
        return level.getBlockState(base).isFaceSturdy(level, base, facing, SupportType.CENTER);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!old.is(this)) {
            level.scheduleTick(pos, this, EngineMount.PATIENCE);
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        return side == state.getValue(FACING).getOpposite() && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState()
            : super.updateShape(state, side, neighbour, level, pos, neighbourPos);
    }

    /** Hands hold it on a wall or a ceiling for a while, and a few bolts for longer; without any it drops in the end. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(FACING) == Direction.UP || isBolted(state) || !Config.BOLTS.get()) {
            return;
        }
        if (state.getValue(BOLTS) == 0) {
            level.destroyBlock(pos, true);
        } else {
            level.scheduleTick(pos, this, EngineMount.PATIENCE);
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return Bolting.use(stack, level, pos, player, hand);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>(super.getDrops(state, params));
        int bolts = Math.min(COUNT, state.getValue(BOLTS));
        if (!drops.isEmpty() && bolts > 0) {
            drops.add(ModRegistry.ENGINE_BOLT.toStack(bolts));
        }
        return drops;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(FACING).get3DDataValue()];
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}
