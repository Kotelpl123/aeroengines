package com.aeroengines.block;

import com.aeroengines.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What an engine on fire does to those who stand by, and to what it is built into. */
final class Fire {
    private Fire() {
    }

    /** Called twice a second. */
    static void burn(ServerLevel level, EngineCore core, BlockPos pos, Vec3 centre) {
        double fire = core.sim.fire;
        Vec3 at = Surroundings.toWorld(level, centre);
        double reach = 0.6 + EngineGeometry.of(core.spec).halfWidth() + 0.8 * fire;
        for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(reach), e -> e.isAlive() && !e.isSpectator())) {
            if (one.getBoundingBox().distanceToSqr(at) < reach * reach) {
                one.igniteForSeconds(3);
                one.hurt(level.damageSources().inFire(), 1);
            }
        }
        if (Config.FIRE_SPREADS.get() && level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK) && level.random.nextFloat() < 0.08 * fire) {
            BlockPos beside = pos.relative(Direction.getRandom(level.random));
            for (Direction side : Direction.values()) {
                BlockPos next = beside.relative(side);
                if (level.isEmptyBlock(beside) && level.getBlockState(next).isFlammable(level, next, side.getOpposite())) {
                    level.setBlockAndUpdate(beside, BaseFireBlock.getState(level, beside));
                    return;
                }
            }
        }
    }
}
