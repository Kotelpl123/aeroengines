package com.aeroengines.exhaust;

import com.aeroengines.Config;
import com.aeroengines.block.EngineCore;
import com.aeroengines.block.Surroundings;
import com.aeroengines.sim.EngineSpec;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.Tags;

/**
 * Exhaust gas that gathers in the room where an engine breathes out. A room that is open anywhere, or very large, airs
 * itself. This is why exhaust pipes lead outside.
 */
public final class Fumes {
    public static final int INTERVAL = 20;
    /** Rooms with more blocks of air than this are too large to fill. */
    public static final int LARGEST = 800;
    /** From here on one smells it, gets dizzy, and is poisoned. */
    public static final double SMELL = 0.25, DIZZY = 0.5, POISON = 0.85;
    /** How much a 100 kW engine at full power fills a room of one block in a second. */
    private static final double RATE = 0.45;

    /** How bad the air is, 0..1. */
    private double level;

    public double level() {
        return level;
    }

    public void tick(ServerLevel world, EngineCore core, BlockPos engine) {
        boolean lit = core.sim.isLit();
        if (!lit && level == 0 || !Config.FUMES.get()) {
            level = 0;
            return;
        }
        LongSet room = new LongOpenHashSet();
        double getsIn = 0;
        if (!core.line.isConnected()) {
            getsIn = fill(world, engine, room) ? 1 : 0;
        } else {
            for (ExhaustLine.Outlet outlet : core.line.outlets) {
                if (!outlet.underWater() && fill(world, outlet.from().relative(outlet.side()), room)) {
                    getsIn += outlet.share() * outlet.smoke();
                }
            }
        }
        if (getsIn > 0 && lit) {
            EngineSpec spec = core.sim.spec;
            double works = 0.3 + 0.7 * Mth.clamp(core.sim.exhaustKw() / spec.powerKw, 0, 1);
            level = Math.min(1, level + RATE * getsIn * works * Math.sqrt(spec.powerKw / 100) * INTERVAL / 20 / room.size());
        } else {
            level = Math.max(0, level - (room.isEmpty() ? 0.2 : 0.02) * INTERVAL / 20);
        }
        if (level >= SMELL && !room.isEmpty()) {
            affect(world, core, engine, room);
        }
    }

    /** Adds the room round this place to the others. @return false if it is open to the outside, or no room at all */
    private static boolean fill(ServerLevel level, BlockPos from, LongSet room) {
        if (room.contains(from.asLong())) {
            return true;
        }
        LongSet found = new LongOpenHashSet();
        LongArrayFIFOQueue open = new LongArrayFIFOQueue();
        found.add(from.asLong());
        open.enqueue(from.asLong());
        while (!open.isEmpty()) {
            BlockPos pos = BlockPos.of(open.dequeueLong());
            if (found.size() > LARGEST || !level.isLoaded(pos) || pos.getY() >= level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ())) {
                return false;
            }
            BlockState here = level.getBlockState(pos);
            for (Direction d : Direction.values()) {
                BlockPos next = pos.relative(d);
                if (found.contains(next.asLong()) || !pos.equals(from) && holds(level, here, pos, d) || holds(level, level.getBlockState(next), next, d.getOpposite())) {
                    continue;
                }
                found.add(next.asLong());
                open.enqueue(next.asLong());
            }
        }
        room.addAll(found);
        return true;
    }

    /** Whether no gas gets through this side of a block. */
    private static boolean holds(ServerLevel level, BlockState state, BlockPos pos, Direction side) {
        if (state.isAir()) {
            return false;
        }
        VoxelShape shape = state.getCollisionShape(level, pos);
        return !shape.isEmpty() && Block.isFaceFull(shape, side) || state.is(Tags.Blocks.GLASS_PANES) || !state.getFluidState().isEmpty();
    }

    private void affect(ServerLevel world, EngineCore core, BlockPos engine, LongSet room) {
        Vec3 centre = Vec3.atCenterOf(engine);
        AABB box = null;
        for (long at : room) {
            Vec3 cell = Vec3.atCenterOf(BlockPos.of(at));
            box = box == null ? new AABB(cell, cell) : box.minmax(new AABB(cell, cell));
        }
        // the craft may be turned any way
        double reach = 1 + new Vec3(box.getXsize(), box.getYsize(), box.getZsize()).length() / 2;
        AABB near = AABB.ofSize(Surroundings.toWorld(world, box.getCenter()), 2 * reach, 2 * reach, 2 * reach);
        for (LivingEntity one : world.getEntitiesOfClass(LivingEntity.class, near, e -> e.isAlive() && !e.isSpectator())) {
            if (!room.contains(BlockPos.containing(Surroundings.fromWorld(world, centre, one.getEyePosition())).asLong())
                || one instanceof Player player && player.isCreative() || one.hasEffect(MobEffects.WATER_BREATHING)) {
                continue;
            }
            if (one instanceof Player player) {
                player.displayClientMessage(Component.translatable(level < DIZZY ? "message.aeroengines.fumes_smell"
                    : level < POISON ? "message.aeroengines.fumes_dizzy" : "message.aeroengines.fumes_poison"), true);
            }
            if (level >= DIZZY) {
                one.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 160, 0, true, false, true));
            }
            if (level >= POISON) {
                one.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0, true, false, true));
            }
        }
    }
}
