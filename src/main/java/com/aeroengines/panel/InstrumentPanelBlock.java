package com.aeroengines.panel;

import com.aeroengines.ModRegistry;
import com.aeroengines.sim.PanelFace;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Six round instruments, warning lights and two switches for one engine. It hangs on a wall, lies on a console or overhead,
 * and turns its top away from the pilot who put it there.
 */
public class InstrumentPanelBlock extends HorizontalDirectionalBlock implements IBE<InstrumentPanelBlockEntity>, IWrenchable {
    public static final EnumProperty<AttachFace> FACE = BlockStateProperties.ATTACH_FACE;
    /** The face of the panel, in blocks from its back. */
    public static final double DEPTH = 3 / 16.0;
    private static final VoxelShape FLOOR = Block.box(0, 0, 0, 16, 3, 16), CEILING = Block.box(0, 13, 0, 16, 16, 16),
        NORTH = Block.box(0, 0, 13, 16, 16, 16), SOUTH = Block.box(0, 0, 0, 16, 16, 3), WEST = Block.box(13, 0, 0, 16, 16, 16), EAST = Block.box(0, 0, 0, 3, 16, 16);

    /** How far from the middle of a switch a click still finds it [blocks]. */
    private static final double SWITCH_ROOM = 0.075;

    public InstrumentPanelBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(FACE, AttachFace.WALL));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(InstrumentPanelBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FACE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction side = context.getClickedFace();
        AttachFace face = side == Direction.UP ? AttachFace.FLOOR : side == Direction.DOWN ? AttachFace.CEILING : AttachFace.WALL;
        return defaultBlockState().setValue(FACE, face).setValue(FACING, face == AttachFace.WALL ? side : context.getHorizontalDirection().getOpposite());
    }

    /** The turn from the panel as it is modelled, on a wall and facing north, to how it is put up. Same as in the blockstate file. */
    public static Quaternionf turn(BlockState state) {
        float y = switch (state.getValue(FACING)) {
            case EAST -> 90;
            case SOUTH -> 180;
            case WEST -> 270;
            default -> 0;
        };
        float x = switch (state.getValue(FACE)) {
            case FLOOR -> 270;
            case WALL -> 0;
            case CEILING -> 90;
        };
        return new Quaternionf().rotationYXZ((float) Math.toRadians(-y), (float) Math.toRadians(-x), 0);
    }

    /** A place in its block, 0..1, as x to the right and y up from the middle of the panel, as the pilot sees it. */
    public static Vector3f onFace(BlockState state, Vec3 inBlock) {
        Vector3f v = new Vector3f((float) inBlock.x - 0.5f, (float) inBlock.y - 0.5f, (float) inBlock.z - 0.5f);
        turn(state).transformInverse(v);
        return v.mul(-1, 1, -1);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACE)) {
            case FLOOR -> FLOOR;
            case CEILING -> CEILING;
            case WALL -> switch (state.getValue(FACING)) {
                case SOUTH -> SOUTH;
                case WEST -> WEST;
                case EAST -> EAST;
                default -> NORTH;
            };
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof InstrumentPanelBlockEntity panel)) {
            return InteractionResult.PASS;
        }
        Vector3f at = onFace(state, hit.getLocation().subtract(Vec3.atLowerCornerOf(pos)));
        if (Math.abs(at.y - PanelFace.SWITCH_Y) > SWITCH_ROOM + 0.02) {
            return InteractionResult.PASS;
        }
        boolean cock = Math.abs(at.x - PanelFace.COCK_X) <= SWITCH_ROOM, heat = Math.abs(at.x - PanelFace.HEAT_X) <= SWITCH_ROOM;
        if (!cock && !heat) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            panel.flip(player, cock);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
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
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    /** Full signal while a warning light is on. */
    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof InstrumentPanelBlockEntity panel && panel.warns() ? 15 : 0;
    }

    @Override
    public Class<InstrumentPanelBlockEntity> getBlockEntityClass() {
        return InstrumentPanelBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends InstrumentPanelBlockEntity> getBlockEntityType() {
        return ModRegistry.INSTRUMENT_PANEL_BE.get();
    }
}
