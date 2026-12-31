package com.aeroengines.block;

import com.aeroengines.ModRegistry;
import com.aeroengines.exhaust.ExhaustPorts;
import com.aeroengines.sim.EngineSpec;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import dev.ryanhcode.sable.api.block.BlockSubLevelCollisionShape;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/** A piston engine, turboprop or turboshaft: turns the Create shaft in front of it. */
public class ShaftEngineBlock extends DirectionalKineticBlock
    implements IBE<ShaftEngineBlockEntity>, EngineBlock, BlockSubLevelCollisionShape {
    private final EngineSpec spec;

    public ShaftEngineBlock(EngineSpec spec, Properties properties) {
        super(properties);
        this.spec = spec;
        registerDefaultState(defaultBlockState().setValue(WEIGHT, USUAL_WEIGHT));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(WEIGHT));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(p -> new ShaftEngineBlock(spec, p));
    }

    @Override
    public EngineSpec spec() {
        return spec;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // onto a shaft if there is one, like Create's own motors
        Direction preferred = getPreferredFacing(context);
        boolean sneaking = context.getPlayer() != null && context.getPlayer().isShiftKeyDown();
        return defaultBlockState().setValue(WEIGHT, weightOf(context.getItemInHand())).setValue(FACING, preferred != null && !sneaking ? preferred : EngineInteraction.facing(context, spec));
    }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face == state.getValue(FACING);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(FACING).getAxis();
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
        return EngineInteraction.refusesWrench(context, false) ? InteractionResult.SUCCESS : super.onWrenched(state, context);
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        return EngineInteraction.refusesWrench(context, true) ? InteractionResult.SUCCESS : super.onSneakWrenched(state, context);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return EngineInteraction.withBolts(super.getDrops(state, params), params);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        ExhaustPorts.refresh(level, pos, spec, state.getValue(FACING));
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
        super.onRemove(state, level, pos, now, moving);
        ExhaustPorts.refresh(level, pos, spec, state.getValue(FACING));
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
    public Class<ShaftEngineBlockEntity> getBlockEntityClass() {
        return ShaftEngineBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ShaftEngineBlockEntity> getBlockEntityType() {
        return ModRegistry.SHAFT_ENGINE_BE.get();
    }
}
