package com.aeroengines.gearbox;

import com.aeroengines.ModRegistry;
import com.aeroengines.assembly.Tool;
import com.aeroengines.assembly.ToolItem;
import com.aeroengines.panel.InstrumentPanelBlock;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The gear lever of a cockpit, joined to a gearbox by a rod or a cable, or right beside it. It stands on the floor, hangs on a wall or overhead, and its plate shows
 * the gears of the box it belongs to. Clicking a gear moves the stick there.
 */
public class GearLeverBlock extends HorizontalDirectionalBlock implements IBE<GearLeverBlockEntity>, IWrenchable {
    public static final EnumProperty<AttachFace> FACE = InstrumentPanelBlock.FACE;
    /** The plate, in blocks from what the lever stands on, and half its width and length. */
    public static final double DEPTH = 4 / 16.0, HALF_WIDTH = 4.5 / 16, HALF_LENGTH = 6 / 16.0;
    private static final Map<BlockState, VoxelShape> SHAPES = new HashMap<>();

    public GearLeverBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(FACE, AttachFace.FLOOR));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(GearLeverBlock::new);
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

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.computeIfAbsent(state, s -> {
            // as it is modelled: on a wall, facing north, so its back is at z = 1
            Vector3f a = InstrumentPanelBlock.turn(s).transform(new Vector3f((float) -HALF_WIDTH, (float) -HALF_LENGTH, 0.5f));
            Vector3f b = InstrumentPanelBlock.turn(s).transform(new Vector3f((float) HALF_WIDTH, (float) HALF_LENGTH, (float) (0.5 - DEPTH)));
            return Shapes.box(edge(Math.min(a.x, b.x)), edge(Math.min(a.y, b.y)), edge(Math.min(a.z, b.z)), edge(Math.max(a.x, b.x)), edge(Math.max(a.y, b.y)), edge(Math.max(a.z, b.z)));
        });
    }

    private static double edge(float v) {
        return Math.round((v + 0.5) * 32) / 32.0;
    }

    /** A spanner takes the rod or cable off again. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!ToolItem.is(stack, Tool.ENGINE_SPANNER) || !(level.getBlockEntity(pos) instanceof GearLeverBlockEntity lever) || lever.linkage() == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            player.getInventory().placeItemBackInInventory(lever.unlink());
            AllSoundEvents.WRENCH_ROTATE.playOnServer(level, pos, 0.8f, 1.1f);
            GearboxInteraction.tell(player, "linkage_off");
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = super.getDrops(state, params);
        if (drops.isEmpty() || !(params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof GearLeverBlockEntity lever) || lever.linkage() == null) {
            return drops;
        }
        List<ItemStack> all = new ArrayList<>(drops);
        all.add(lever.pieces());
        return all;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof GearLeverBlockEntity lever)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            Vector3f at = InstrumentPanelBlock.onFace(state, hit.getLocation().subtract(Vec3.atLowerCornerOf(pos)));
            lever.click(player, at.x, at.y);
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
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
        IBE.onRemove(state, level, pos, now);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    /** The gear that is in: the same as a comparator reads from the gearbox itself. */
    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof GearLeverBlockEntity lever && lever.gearbox() != null ? lever.gearbox().comparatorSignal() : 0;
    }

    @Override
    public Class<GearLeverBlockEntity> getBlockEntityClass() {
        return GearLeverBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends GearLeverBlockEntity> getBlockEntityType() {
        return ModRegistry.GEAR_LEVER_BE.get();
    }
}
