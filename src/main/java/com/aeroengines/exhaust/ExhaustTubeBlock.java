package com.aeroengines.exhaust;

import com.aeroengines.ModRegistry;
import com.aeroengines.sim.ExhaustPiece;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.ItemAbilities;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** A pipe with an arm on each side where something is joined on, or where it is left open. */
public class ExhaustTubeBlock extends ExhaustBlock {
    /** What a pipe has on one of its sides. */
    public enum Arm implements StringRepresentable {
        NONE,
        /** To another piece, or into the open. */
        PIPE,
        /** To the engine itself, which draws its own pipe up to here. */
        ENGINE;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final Map<Direction, EnumProperty<Arm>> ARMS = new EnumMap<>(Direction.class);
    /** Bound with glass fibre against the heat. */
    public static final BooleanProperty WRAPPED = BooleanProperty.create("wrapped");

    static {
        for (Direction d : Direction.values()) {
            ARMS.put(d, EnumProperty.create(d.getSerializedName(), Arm.class));
        }
    }

    /** Half of its width, and how far from the middle an arm begins [pixels]. */
    private static final double HALF = 2.6;
    private static final VoxelShape HUB = Block.box(8 - HALF, 8 - HALF, 8 - HALF, 8 + HALF, 8 + HALF, 8 + HALF);
    private static final VoxelShape[] SHAPES = new VoxelShape[64];

    public ExhaustTubeBlock(Properties properties) {
        super(ExhaustPiece.EXHAUST_TUBE, properties);
        BlockState state = defaultBlockState().setValue(WRAPPED, false);
        for (Direction d : Direction.values()) {
            state = state.setValue(ARMS.get(d), d.getAxis() == Direction.Axis.Y ? Arm.PIPE : Arm.NONE);
        }
        registerDefaultState(state);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(ExhaustTubeBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        ARMS.values().forEach(builder::add);
        builder.add(WRAPPED);
    }

    public static Arm arm(BlockState state, Direction side) {
        return state.getValue(ARMS.get(side));
    }

    @Override
    public boolean opens(BlockState state, Direction side) {
        return arm(state, side) != Arm.NONE;
    }

    @Override
    protected boolean burns(BlockState state) {
        return !state.getValue(WRAPPED);
    }

    private static BlockState with(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return state.setValue(ARMS.get(side), ExhaustPorts.find(level, pos, side) != null ? Arm.ENGINE : Arm.PIPE);
    }

    private static int arms(BlockState state) {
        int n = 0;
        for (Direction d : Direction.values()) {
            n += arm(state, d) != Arm.NONE ? 1 : 0;
        }
        return n;
    }

    // ------------------------------------------------------------------ joining

    /**
     * It joins on to what was clicked, and to all the open ends that point at it. With only one of those it goes straight
     * on; with none it lies along the way it was put down.
     */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction clicked = context.getClickedFace().getOpposite();
        boolean onlyThere = context.getPlayer() != null && context.getPlayer().isShiftKeyDown();
        List<Direction> to = new ArrayList<>();
        for (Direction d : Direction.values()) {
            if ((d == clicked || !onlyThere) && joins(level, pos, d, d == clicked)) {
                to.add(d);
            }
        }
        if (to.isEmpty()) {
            to.add(clicked);
        }
        if (to.size() == 1) {
            to.add(to.getFirst().getOpposite());
        }
        BlockState state = defaultBlockState().setValue(ARMS.get(Direction.UP), Arm.NONE).setValue(ARMS.get(Direction.DOWN), Arm.NONE);
        for (Direction d : to) {
            state = with(state, level, pos, d);
        }
        return state;
    }

    /**
     * Gives a pipe an arm to something that was joined on to it, if there is a pipe here without one. An end that led
     * nowhere goes away then, so that the pipe bends instead of branching.
     */
    static void grow(Level level, BlockPos pos, Direction side) {
        BlockState state = level.getBlockState(pos);
        if (level.isClientSide || !(state.getBlock() instanceof ExhaustTubeBlock) || arm(state, side) != Arm.NONE) {
            return;
        }
        state = with(state, level, pos, side);
        int joined = 1;
        List<Direction> loose = new ArrayList<>();
        for (Direction d : Direction.values()) {
            if (d != side && arm(state, d) != Arm.NONE) {
                if (joins(level, pos, d, false)) {
                    joined++;
                } else {
                    loose.add(d);
                }
            }
        }
        for (Direction d : loose) {
            BlockPos next = pos.relative(d);
            if (joined > 1 || ExhaustLine.isClosedBy(level, level.getBlockState(next), next, d.getOpposite())) {
                state = state.setValue(ARMS.get(d), Arm.NONE);
            }
        }
        level.setBlock(pos, state, Block.UPDATE_ALL);
    }

    /** Notices an engine that has come or gone, also one that reaches over from a few blocks away. */
    static void refresh(LevelAccessor level, BlockPos pos) {
        BlockState state = level.getBlockState(pos), now = state;
        if (!(state.getBlock() instanceof ExhaustTubeBlock)) {
            return;
        }
        for (Direction d : Direction.values()) {
            if (arm(state, d) != Arm.NONE) {
                now = with(now, level, pos, d);
            }
        }
        if (now != state) {
            level.setBlock(pos, now, Block.UPDATE_ALL);
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        return arm(state, side) == Arm.NONE ? state : with(state, level, pos, side);
    }

    // ------------------------------------------------------------------ work on it

    /** The wrench opens the side that was clicked, or takes away the arm that was clicked. */
    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction side = clickedSide(state, context.getClickLocation().subtract(Vec3.atCenterOf(pos)), context.getClickedFace());
        boolean there = arm(state, side) != Arm.NONE;
        if (there && arms(state) == 1) {
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            BlockPos next = pos.relative(side);
            level.setBlock(pos, there ? state.setValue(ARMS.get(side), Arm.NONE) : with(state, level, pos, side), Block.UPDATE_ALL);
            BlockState other = level.getBlockState(next);
            if (other.getBlock() instanceof ExhaustTubeBlock) {
                boolean opens = arm(other, side.getOpposite()) != Arm.NONE;
                if (there && opens && arms(other) > 1) {
                    level.setBlock(next, other.setValue(ARMS.get(side.getOpposite()), Arm.NONE), Block.UPDATE_ALL);
                } else if (!there && !opens) {
                    level.setBlock(next, with(other, level, next, side.getOpposite()), Block.UPDATE_ALL);
                }
            }
            com.simibubi.create.content.equipment.wrench.IWrenchable.playRotateSound(level, pos);
        }
        return InteractionResult.SUCCESS;
    }

    /** @param at from the middle of the block */
    static Direction clickedSide(BlockState state, Vec3 at, Direction face) {
        for (Direction d : Direction.values()) {
            if (arm(state, d) != Arm.NONE && at.dot(Vec3.atLowerCornerOf(d.getNormal())) > HALF / 16 + 0.01) {
                return d;
            }
        }
        return face;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        boolean wrapped = state.getValue(WRAPPED);
        if (!wrapped && stack.is(ModRegistry.EXHAUST_WRAP.get())) {
            if (!level.isClientSide) {
                level.setBlock(pos, state.setValue(WRAPPED, true), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 1, 0.8f);
                stack.consume(1, player);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (wrapped && stack.canPerformAction(ItemAbilities.SHEARS_CARVE)) {
            if (!level.isClientSide) {
                level.setBlock(pos, state.setValue(WRAPPED, false), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 1, 1);
                stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
                popResource(level, pos, ModRegistry.EXHAUST_WRAP.toStack());
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    // ------------------------------------------------------------------ shape

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int mask = 0;
        for (Direction d : Direction.values()) {
            mask |= arm(state, d) == Arm.PIPE ? 1 << d.get3DDataValue() : 0;
        }
        VoxelShape shape = SHAPES[mask];
        if (shape == null) {
            shape = HUB;
            for (Direction d : Direction.values()) {
                if ((mask & 1 << d.get3DDataValue()) != 0) {
                    double[] low = new double[3], high = new double[3];
                    for (Direction.Axis axis : Direction.Axis.values()) {
                        int step = d.getAxis() == axis ? d.getAxisDirection().getStep() : 0;
                        low[axis.ordinal()] = step < 0 ? 0 : 8 - HALF;
                        high[axis.ordinal()] = step > 0 ? 16 : 8 + HALF;
                    }
                    shape = Shapes.or(shape, Block.box(low[0], low[1], low[2], high[0], high[1], high[2]));
                }
            }
            SHAPES[mask] = shape;
        }
        return shape;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState turned = state;
        for (Direction d : Direction.values()) {
            turned = turned.setValue(ARMS.get(rotation.rotate(d)), arm(state, d));
        }
        return turned;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState turned = state;
        for (Direction d : Direction.values()) {
            turned = turned.setValue(ARMS.get(mirror.mirror(d)), arm(state, d));
        }
        return turned;
    }

    /** For the item: see {@link ExhaustItem}. */
    @Nullable
    static BlockPos behindEngine(BlockGetter level, BlockPos engine, Direction face) {
        BlockState state = level.getBlockState(engine);
        if (state.getBlock() instanceof com.aeroengines.block.EngineBlock block) {
            Direction facing = state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING);
            for (ExhaustPorts.Port port : ExhaustPorts.of(block.spec())) {
                if (port.distance() > 1 && port.side(facing) == face) {
                    return port.block(engine, facing);
                }
            }
        }
        return null;
    }
}
