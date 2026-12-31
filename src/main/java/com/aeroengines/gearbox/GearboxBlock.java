package com.aeroengines.gearbox;

import com.aeroengines.EngineBuild;
import com.aeroengines.ModRegistry;
import com.aeroengines.block.EngineBlock;
import com.aeroengines.sim.Effect;
import com.aeroengines.sim.GearboxSpec;
import com.aeroengines.sim.Tuning;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import dev.ryanhcode.sable.api.block.BlockSubLevelCollisionShape;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * A gearbox. It faces the way its output shaft points; the engine is behind it. A {@link GearboxSpec.Kind#BEVEL bevel}
 * box has its input on one of the four sides instead, and a {@link GearboxSpec.Kind#ROTOR helicopter's} the rotor mast on top.
 */
public class GearboxBlock extends DirectionalKineticBlock implements IBE<GearboxBlockEntity>, BlockSubLevelCollisionShape {
    /** For the bevel box: how it is turned round its output shaft, in quarters. */
    public static final IntegerProperty TURN = IntegerProperty.create("turn", 0, 3);
    /** As in {@link EngineBlock#WEIGHT}: Sable looks up masses by it. */
    public static final IntegerProperty WEIGHT = EngineBlock.WEIGHT;

    private static final Map<BlockState, VoxelShape> SHAPES = new HashMap<>();

    public final GearboxSpec spec;

    /** For one kind of box; only the bevel one can be turned round its shaft. */
    public static GearboxBlock of(GearboxSpec spec, Properties properties) {
        return spec.kind == GearboxSpec.Kind.BEVEL ? new Bevel(spec, properties) : new GearboxBlock(spec, properties);
    }

    private GearboxBlock(GearboxSpec spec, Properties properties) {
        super(properties);
        this.spec = spec;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(WEIGHT, EngineBlock.USUAL_WEIGHT));
    }

    private static final class Bevel extends GearboxBlock {
        Bevel(GearboxSpec spec, Properties properties) {
            super(spec, properties);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder.add(TURN));
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(WEIGHT));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(p -> of(spec, p));
    }

    // ------------------------------------------------------------------ which way it points

    /** The turn from the model, whose output is north and whose sump is down, to how it stands. */
    public static Quaternionf turnOf(BlockState state) {
        Quaternionf q = switch (state.getValue(FACING)) {
            case NORTH -> new Quaternionf();
            case SOUTH -> new Quaternionf().rotationY(Mth.PI);
            case EAST -> new Quaternionf().rotationY(-Mth.HALF_PI);
            case WEST -> new Quaternionf().rotationY(Mth.HALF_PI);
            case UP -> new Quaternionf().rotationX(Mth.HALF_PI);
            case DOWN -> new Quaternionf().rotationX(-Mth.HALF_PI);
        };
        return state.hasProperty(TURN) ? q.rotateZ(state.getValue(TURN) * Mth.HALF_PI) : q;
    }

    private static Direction turned(BlockState state, Direction inModel) {
        Vector3f v = turnOf(state).transform(new Vector3f(inModel.getStepX(), inModel.getStepY(), inModel.getStepZ()));
        return Direction.getNearest(v.x, v.y, v.z);
    }

    public static Direction output(BlockState state) {
        return state.getValue(FACING);
    }

    /** Where the engine goes. */
    public static Direction input(BlockState state) {
        return state.hasProperty(TURN) ? turned(state, Direction.DOWN) : state.getValue(FACING).getOpposite();
    }

    /** The rotor mast; null if it has none. */
    public Direction mast(BlockState state) {
        return spec.kind == GearboxSpec.Kind.ROTOR ? turned(state, Direction.UP) : null;
    }

    /**
     * Speed of the shaft on this side for one turn of the input, as Create counts it: round the axis of the shaft.
     *
     * @param ratio turns of the output for one of the input
     */
    public float share(BlockState state, Direction side, double ratio) {
        Direction in = input(state);
        if (side == in) {
            return 1;
        }
        if (side == output(state)) {
            // a helicopter's tail shaft goes straight through, only the mast is geared down
            return spec.kind == GearboxSpec.Kind.ROTOR ? ratio == 0 ? 0 : 1 : (float) ratio * hand(in, side);
        }
        return side == mast(state) ? (float) ratio * hand(in, side) : 0;
    }

    /** Which way bevel gears turn the shaft on another side: the same as in Create's own gearbox. */
    private static int hand(Direction in, Direction out) {
        return in.getAxis() == out.getAxis() ? 1 : in.getAxisDirection() == out.getAxisDirection() ? -1 : 1;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(WEIGHT, weightOf(context.getItemInHand()));
        boolean sneaking = context.getPlayer() != null && context.getPlayer().isShiftKeyDown();
        Direction shaft = sneaking ? null : getPreferredFacing(context), look = context.getNearestLookingDirection();
        if (spec.kind == GearboxSpec.Kind.BEVEL) {
            Direction in = shaft != null ? shaft : context.getClickedFace().getOpposite();
            for (Direction out : context.getNearestLookingDirections()) {
                if (out.getAxis() != in.getAxis()) {
                    return withInput(state.setValue(FACING, out), in);
                }
            }
            return state;
        }
        if (spec.kind == GearboxSpec.Kind.ROTOR) {
            Direction front = context.getHorizontalDirection();
            return state.setValue(FACING, shaft != null && shaft.getAxis().isHorizontal() ? shaft.getOpposite() : sneaking ? front.getOpposite() : front);
        }
        // behind an engine or a shaft if there is one, else away from whoever puts it down
        return state.setValue(FACING, shaft != null ? shaft.getOpposite() : sneaking ? look.getOpposite() : look);
    }

    private static BlockState withInput(BlockState state, Direction in) {
        for (int turn = 0; turn < 4; turn++) {
            BlockState now = state.setValue(TURN, turn);
            if (input(now) == in) {
                return now;
            }
        }
        return state;
    }

    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction side) {
        if (state.hasProperty(TURN) && side.getAxis() == state.getValue(FACING).getAxis()) {
            return state.cycle(TURN);
        }
        if (spec.kind == GearboxSpec.Kind.ROTOR) {
            return state.setValue(FACING, state.getValue(FACING).getClockWise());
        }
        return super.getRotatedBlockState(state, side);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        BlockState now = super.rotate(state, rotation);
        return state.hasProperty(TURN) ? withInput(now, rotation.rotate(input(state))) : now;
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        BlockState now = state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
        return state.hasProperty(TURN) ? withInput(now, mirror.mirror(input(state))) : now;
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction side) {
        return side == output(state) || side == input(state) || side == mast(state);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(FACING).getAxis();
    }

    @Override
    protected boolean areStatesKineticallyEquivalent(BlockState before, BlockState now) {
        return before.getBlock() == now.getBlock() && before.setValue(WEIGHT, 0) == now.setValue(WEIGHT, 0);
    }

    // ------------------------------------------------------------------ hands

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return GearboxInteraction.use(stack, level, pos, player, hand);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return GearboxInteraction.useEmpty(level, pos, player);
    }

    // ------------------------------------------------------------------ shape

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.computeIfAbsent(state.setValue(WEIGHT, 0), s -> {
            Vector3f a = turnOf(s).transform(new Vector3f(-(float) spec.halfWidth, (float) (spec.rise - spec.halfHeight), -0.46f));
            Vector3f b = turnOf(s).transform(new Vector3f((float) spec.halfWidth, (float) (spec.rise + spec.halfHeight), 0.46f));
            return net.minecraft.world.phys.shapes.Shapes.box(edge(Math.min(a.x, b.x)), edge(Math.min(a.y, b.y)), edge(Math.min(a.z, b.z)),
                edge(Math.max(a.x, b.x)), edge(Math.max(a.y, b.y)), edge(Math.max(a.z, b.z)));
        });
    }

    /** On a grid of 1/64, so that the shape does not depend on rounding. */
    private static double edge(float v) {
        return Mth.clamp(Math.round((v + 0.5) * 64) / 64.0, 0, 1);
    }

    @Override
    public VoxelShape getSubLevelCollisionShape(BlockGetter level, BlockState state) {
        return getShape(state, level, BlockPos.ZERO, CollisionContext.empty());
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    // ------------------------------------------------------------------ the rest

    private int weightOf(ItemStack stack) {
        EngineBuild build = stack.get(ModRegistry.BUILD.get());
        return build == null ? EngineBlock.USUAL_WEIGHT : Mth.clamp((int) Math.round((tuning(build).factor(Effect.MASS) - 0.6) / 0.05), 0, 12);
    }

    /** What the way it was built changes about a gearbox. */
    public static Tuning tuning(EngineBuild build) {
        return Tuning.of(null, build.materials(), build.quality(), build.known());
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof GearboxBlockEntity box ? box.comparatorSignal() : 0;
    }

    @Override
    public Class<GearboxBlockEntity> getBlockEntityClass() {
        return GearboxBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends GearboxBlockEntity> getBlockEntityType() {
        return ModRegistry.GEARBOX_BE.get();
    }
}
