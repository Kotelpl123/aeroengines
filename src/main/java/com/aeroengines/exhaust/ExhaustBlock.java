package com.aeroengines.exhaust;

import com.aeroengines.Config;
import com.aeroengines.block.EngineCore;
import com.aeroengines.sim.ExhaustPiece;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.aeroengines.AeroEngines.id;

/** What all the pieces of an exhaust line have in common: they are hot, and nothing can be fixed to them. */
public abstract class ExhaustBlock extends Block implements ExhaustPart, IWrenchable {
    private static final ResourceKey<DamageType> HOT = ResourceKey.create(Registries.DAMAGE_TYPE, id("hot_exhaust"));
    /** Hot enough to burn from this share of full power on. */
    private static final float DAMAGE = 1;

    private final ExhaustPiece piece;

    ExhaustBlock(ExhaustPiece piece, Properties properties) {
        super(properties);
        this.piece = piece;
    }

    @Override
    public ExhaustPiece piece() {
        return piece;
    }

    /** Whether one gets burnt by touching it while an engine runs. */
    protected boolean burns(BlockState state) {
        return true;
    }

    /** The side on which a pipe that is there already opens towards this place, if there is one; else null. */
    @Nullable
    static Direction joint(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction clicked = context.getClickedFace().getOpposite();
        if (joins(level, pos, clicked, true) || context.getPlayer() != null && context.getPlayer().isShiftKeyDown()) {
            return clicked;
        }
        for (Direction d : Direction.values()) {
            if (joins(level, pos, d, false)) {
                return d;
            }
        }
        return null;
    }

    /** Whether there is something on this side to join on to. A pipe that was clicked grows an arm if it has none here. */
    static boolean joins(BlockGetter level, BlockPos pos, Direction side, boolean clicked) {
        BlockState there = level.getBlockState(pos.relative(side));
        return ExhaustPart.opensTo(there, side.getOpposite()) || clicked && there.getBlock() instanceof ExhaustTubeBlock
            || ExhaustPorts.find(level, pos, side) != null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        for (Direction d : Direction.values()) {
            if (opens(state, d)) {
                ExhaustTubeBlock.grow(level, pos.relative(d), d.getOpposite());
            }
        }
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (level.isClientSide || !(entity instanceof LivingEntity living) || (level.getGameTime() + entity.getId()) % 10 != 0 || !burns(state)
            || !Config.DANGEROUS.get() || living.fireImmune()) {
            return;
        }
        AABB body = entity.getBoundingBox().inflate(0.06).move(-pos.getX(), -pos.getY(), -pos.getZ());
        if (state.getShape(level, pos).toAabbs().stream().noneMatch(body::intersects)) {
            return;
        }
        List<EngineCore> engines = ExhaustLine.engines(level, pos);
        if (!engines.isEmpty()) {
            living.hurt(new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(HOT)), DAMAGE);
        }
    }

    /** Pipes hold nothing: no torches, no engines, no engine stands. */
    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}
