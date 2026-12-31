package com.aeroengines.block;

import com.aeroengines.ModRegistry;
import com.aeroengines.sim.EngineSpec;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import dev.ryanhcode.sable.api.block.BlockSubLevelCollisionShape;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/** A jet or rocket engine: pushes the craft it is part of the way it points. */
public class ThrustEngineBlock extends DirectionalBlock
    implements IBE<ThrustEngineBlockEntity>, EngineBlock, IWrenchable, BlockSubLevelCollisionShape {
    private final EngineSpec spec;

    public ThrustEngineBlock(EngineSpec spec, Properties properties) {
        super(properties);
        this.spec = spec;
        registerDefaultState(defaultBlockState().setValue(WEIGHT, USUAL_WEIGHT));
    }

    @Override
    protected MapCodec<? extends DirectionalBlock> codec() {
        return simpleCodec(p -> new ThrustEngineBlock(spec, p));
    }

    @Override
    public EngineSpec spec() {
        return spec;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, WEIGHT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(WEIGHT, weightOf(context.getItemInHand())).setValue(FACING, EngineInteraction.facing(context, spec));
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
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        return EngineInteraction.use(stack, level, pos, player, hand, hit.getDirection());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return EngineInteraction.useEmpty(level, pos, player);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return EngineInteraction.refusesWrench(context, false) ? InteractionResult.SUCCESS : IWrenchable.super.onWrenched(state, context);
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        return EngineInteraction.refusesWrench(context, true) ? InteractionResult.SUCCESS : IWrenchable.super.onSneakWrenched(state, context);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return EngineInteraction.withBolts(super.getDrops(state, params), params);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return EngineGeometry.shape(spec, state.getValue(FACING), level, pos);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return EngineGeometry.shape(spec, state.getValue(FACING));
    }

    @Override
    public VoxelShape getSubLevelCollisionShape(BlockGetter level, BlockState state) {
        return EngineGeometry.unitShape(spec, state.getValue(FACING));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return EngineGeometry.of(spec).drawnWhole() ? RenderShape.ENTITYBLOCK_ANIMATED : RenderShape.MODEL;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof EngineHost host ? host.core().comparatorSignal() : 0;
    }

    @Override
    public Class<ThrustEngineBlockEntity> getBlockEntityClass() {
        return ThrustEngineBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ThrustEngineBlockEntity> getBlockEntityType() {
        return ModRegistry.THRUST_ENGINE_BE.get();
    }
}
