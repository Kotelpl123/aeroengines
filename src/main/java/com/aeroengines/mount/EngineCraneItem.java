package com.aeroengines.mount;

import com.aeroengines.ModRegistry;
import com.aeroengines.block.Surroundings;
import com.aeroengines.item.HintItem;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;

public class EngineCraneItem extends HintItem {
    public EngineCraneItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        BlockPlaceContext place = new BlockPlaceContext(context);
        if (!place.canPlace()) {
            return InteractionResult.FAIL;
        }
        BlockPos pos = place.getClickedPos();
        // it is an entity and stands in the world, on the craft and not among the craft's blocks
        Vec3 at = Surroundings.toWorld(context.getLevel(), Vec3.atBottomCenterOf(pos));
        if (context.getLevel() instanceof ServerLevel level) {
            EngineCrane crane = new EngineCrane(ModRegistry.ENGINE_CRANE.get(), level);
            crane.moveTo(at.x, at.y, at.z, context.getRotation(), 0);
            if (!level.noCollision(crane, crane.getBoundingBox().deflate(0.05))) {
                return InteractionResult.FAIL;
            }
            level.addFreshEntity(crane);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.NETHERITE_BLOCK_PLACE, SoundSource.BLOCKS, 0.8f, 0.8f);
        }
        context.getItemInHand().consume(1, context.getPlayer());
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }
}
