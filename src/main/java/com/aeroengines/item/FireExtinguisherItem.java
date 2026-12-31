package com.aeroengines.item;

import com.aeroengines.ModRegistry;
import com.aeroengines.block.EngineHost;
import com.aeroengines.block.Surroundings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Puts out engines, fires and whoever burns, as long as the trigger is held. */
public class FireExtinguisherItem extends HintItem {
    private static final double REACH = 5;
    /** How much of an engine fire one puff takes away. */
    private static final double PUFF = 0.22;

    public FireExtinguisherItem(Properties properties) {
        super(properties.durability(60).setNoRepair());
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return false;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.getDamageValue() >= stack.getMaxDamage() - 1) {
            return InteractionResultHolder.fail(stack); // empty: it stays in the hand, to be filled again
        }
        if (level instanceof ServerLevel server) {
            spray(server, player);
            if (!player.hasInfiniteMaterials()) {
                stack.setDamageValue(stack.getDamageValue() + 1);
            }
        }
        return InteractionResultHolder.consume(stack);
    }

    private static void spray(ServerLevel level, Player player) {
        Vec3 from = player.getEyePosition(), look = player.getLookAngle();
        BlockHitResult hit = level.clip(new ClipContext(from, from.add(look.scale(REACH)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        Vec3 end = hit.getType() == HitResult.Type.MISS ? from.add(look.scale(REACH)) : Surroundings.toWorld(level, hit.getLocation());
        if (hit.getType() != HitResult.Type.MISS) {
            for (BlockPos pos : BlockPos.betweenClosed(hit.getBlockPos().offset(-1, -1, -1), hit.getBlockPos().offset(1, 1, 1))) {
                if (level.getBlockState(pos).getBlock() instanceof BaseFireBlock) {
                    level.removeBlock(pos, false);
                } else if (level.getBlockEntity(pos) instanceof EngineHost engine) {
                    engine.core().extinguish(PUFF);
                }
            }
        }
        for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(0.8), LivingEntity::isOnFire)) {
            one.clearFire();
        }
        // cold white gas shoots out of the horn in the player's hand, is slowed down by the air and spreads
        Vec3 side = look.cross(new Vec3(0, 1, 0)).normalize().scale(player.getMainArm() == HumanoidArm.RIGHT ? 0.35 : -0.35);
        Vec3 nozzle = from.add(look.scale(0.9)).add(side).add(0, -0.35, 0), way = end.subtract(nozzle).normalize();
        for (int i = 0; i < 5; i++) {
            Vec3 v = way.scale(0.40 + 0.14 * level.random.nextDouble()).add(new Vec3(level.random.nextGaussian(), level.random.nextGaussian(), level.random.nextGaussian()).scale(0.022));
            level.sendParticles(ModRegistry.cloud(ModRegistry.DUST, 0.5, 0xF4F7FA), nozzle.x, nozzle.y, nozzle.z, 0, v.x, v.y, v.z, 1);
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.5f, 1.6f);
    }
}
