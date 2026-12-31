package com.aeroengines.mount;

import com.aeroengines.Config;
import com.aeroengines.ModRegistry;
import com.aeroengines.block.EngineCore;
import com.aeroengines.block.EngineHost;
import com.aeroengines.block.Surroundings;
import com.aeroengines.sim.EngineSim;
import com.aeroengines.sim.EngineSpec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What holds an engine in its place: bolts, which go into the block beside it or into an {@link EngineStandBlock engine
 * stand}. One that is not bolted stays only while it lies on something, or while a crane or somebody's hands hold it, and
 * never once it runs.
 */
public final class EngineMount implements Bolted {
    /** How long hands hold an engine that lies on nothing, after the last bolt was touched [ticks]. */
    public static final int PATIENCE = 600;
    private static final int STEP = 5, SHORT = 20;
    /** A craft that moves faster than this, or leans further, throws off whatever only lies on it. */
    private static final double SPEED = 2, LEVEL = Math.cos(Math.toRadians(20));

    /** What there is on one side of the engine. */
    public enum Base {
        NOTHING,
        /** A stand that is not bolted down itself. */
        LOOSE_STAND,
        FIRM
    }

    private final EngineCore core;
    private final BlockEntity be;
    private final EngineHost host;
    /** Engines from worlds of before there were bolts count as bolted. */
    private int work;
    /** Where the bolts go; null while there are none, and for engines from older worlds. */
    @Nullable
    private Direction side;
    private int patience = 5 * SHORT;
    private long craneUntil = Long.MIN_VALUE;
    private int age;

    public EngineMount(EngineCore core, BlockEntity be, EngineHost host) {
        this.core = core;
        this.be = be;
        this.host = host;
        work = 2 * bolts();
    }

    // ------------------------------------------------------------------ bolts

    /** The heavier the engine, the more of them. */
    public static int bolts(EngineSpec spec) {
        return spec.massKg <= 100 ? 4 : spec.massKg <= 1000 ? 6 : 8;
    }

    @Override
    public int bolts() {
        return bolts(core.spec);
    }

    @Override
    public int work() {
        return work;
    }

    @Nullable
    public Direction side() {
        return side;
    }

    @Override
    public void setWork(int work) {
        if (this.work == 0 && work > 0 || side != null && base(side) == Base.NOTHING) {
            side = choose(side);
        }
        this.work = work;
        if (work == 0) {
            side = null;
        }
        // a few bolts hold it for a while, and so do hands if it is not too heavy for them
        patience = work > 0 || !Lifting.needsCrane(core.asItem()) ? PATIENCE : 3 * SHORT;
        changed();
    }

    @Nullable
    @Override
    public Component obstacle(boolean loosening) {
        if (isRunning()) {
            return Bolting.text("stop_first");
        }
        return !loosening && work == 0 && choose(null) == null ? Bolting.text("nothing_to_bolt_to") : null;
    }

    /** Somebody has just put the engine here, or a crane has, against the block on this side. */
    public void placed(@Nullable Direction against) {
        work = 0;
        side = against != null && base(against) != Base.NOTHING ? against : null;
        patience = PATIENCE;
        changed();
    }

    private void changed() {
        be.setChanged();
        if (be.getLevel() != null && !be.getLevel().isClientSide) {
            host.sync();
        }
    }

    // ------------------------------------------------------------------ what it is bolted to

    /** The shaft, the intake and the nozzle have to stay free. */
    public boolean canBoltOn(Direction side) {
        return canBoltOn(core.spec, host.facing(), side);
    }

    public static boolean canBoltOn(EngineSpec spec, Direction facing, Direction side) {
        return switch (spec.family) {
            case PISTON, TURBOSHAFT, ELECTRIC -> side != facing;
            case JET, PULSEJET, RAMJET -> side.getAxis() != facing.getAxis();
            case ROCKET, SOLID, ION -> side != facing.getOpposite();
        };
    }

    public Base base(Direction side) {
        Level level = be.getLevel();
        BlockPos next = be.getBlockPos().relative(side);
        if (level == null || !canBoltOn(side)) {
            return Base.NOTHING;
        }
        if (!level.isLoaded(next)) {
            return Base.FIRM;
        }
        BlockState state = level.getBlockState(next);
        if (state.getBlock() instanceof EngineStandBlock) {
            return state.getValue(EngineStandBlock.FACING) != side.getOpposite() ? Base.NOTHING
                : EngineStandBlock.isBolted(state) ? Base.FIRM : Base.LOOSE_STAND;
        }
        boolean engine = level.getBlockEntity(next) instanceof EngineHost;
        return !engine && state.isFaceSturdy(level, next, side.getOpposite(), SupportType.CENTER) ? Base.FIRM : Base.NOTHING;
    }

    /** Where it is best bolted on: to a stand if there is one, then where it was put against, then to what is under it. */
    @Nullable
    private Direction choose(@Nullable Direction wanted) {
        Level level = be.getLevel();
        for (Direction d : Direction.values()) {
            if (base(d) != Base.NOTHING && level.getBlockState(be.getBlockPos().relative(d)).getBlock() instanceof EngineStandBlock) {
                return d;
            }
        }
        if (wanted == null) {
            wanted = side;
        }
        if (wanted != null && base(wanted) != Base.NOTHING) {
            return wanted;
        }
        for (Direction d : Direction.values()) { // down comes first
            if (base(d) != Base.NOTHING) {
                return d;
            }
        }
        return null;
    }

    /** Whether there is anything beside it that it could be bolted to. */
    public boolean hasBase() {
        return choose(null) != null;
    }

    /** Whether it stays where it is, whatever happens. */
    public boolean holds() {
        return !Config.BOLTS.get() || isBolted() && (side == null || base(side) == Base.FIRM);
    }

    /** Whether it is bolted to a stand that is not bolted down. */
    public boolean isOnLooseStand() {
        Direction to = side != null ? side : choose(null);
        return to != null && base(to) == Base.LOOSE_STAND;
    }

    // ------------------------------------------------------------------ holding on

    private boolean isRunning() {
        return core.sim.phase != EngineSim.Phase.OFF && core.sim.phase != EngineSim.Phase.FAILED;
    }

    /** Called in every tick by the crane whose hook it is on. */
    public void holdByCrane() {
        craneUntil = be.getLevel().getGameTime() + 3;
    }

    /** The crane has let go of it. */
    public void letGo() {
        craneUntil = Long.MIN_VALUE;
        patience = SHORT;
    }

    public void serverTick(ServerLevel level) {
        if (++age % STEP != 0) {
            return;
        }
        if (isBolted() && side != null && base(side) == Base.NOTHING && age <= 2 * SHORT) {
            // the craft was turned when it was taken apart, and the engine's block with it
            Direction turned = choose(null);
            if (turned != null) {
                side = turned;
                changed();
            }
        }
        if (holds()) {
            patience = SHORT;
            return;
        }
        boolean running = isRunning();
        if (!running && level.getGameTime() <= craneUntil) {
            patience = Math.max(patience, SHORT);
            return;
        }
        if (!running && lies(level)) {
            patience = Math.max(patience, SHORT);
            return;
        }
        boolean baseGone = side != null && base(side) == Base.NOTHING;
        patience = Math.min(patience, running || baseGone || isMoving(level) ? SHORT : PATIENCE) - STEP;
        if (patience <= 0) {
            fall(level);
        }
    }

    /** Whether it lies on something that is level and at rest. */
    private boolean lies(ServerLevel level) {
        Vec3 centre = Vec3.atCenterOf(be.getBlockPos());
        for (Direction d : Direction.values()) {
            if (Surroundings.directionToWorld(level, centre, Vec3.atLowerCornerOf(d.getNormal())).y < -LEVEL) {
                BlockPos below = be.getBlockPos().relative(d);
                return !level.getBlockState(below).getCollisionShape(level, below).isEmpty() && !isMoving(level);
            }
        }
        return false;
    }

    private boolean isMoving(ServerLevel level) {
        return Surroundings.velocity(level, Vec3.atCenterOf(be.getBlockPos())).length() > SPEED;
    }

    /** The engine comes off and drops, with what it was moving at; and so does a stand that was not bolted down. */
    private void fall(ServerLevel level) {
        BlockPos pos = be.getBlockPos();
        Vec3 centre = Vec3.atCenterOf(pos), at = Surroundings.toWorld(level, centre);
        Vec3 forward = Surroundings.directionToWorld(level, centre, Vec3.atLowerCornerOf(host.facing().getNormal()));
        Vec3 speed = Surroundings.velocity(level, centre).scale(1 / 20.0);
        boolean running = isRunning();
        if (running || isMoving(level)) {
            // it jumps to one side: straight up it would only come down in the same place again
            double way = level.random.nextDouble() * 2 * Math.PI;
            speed = speed.add(0.15 * Math.cos(way), 0.25, 0.15 * Math.sin(way));
        }
        if (running && !core.spec.family.drivesShaft()) {
            speed = speed.add(forward.scale(0.6));
        }
        ItemStack stack = core.asItem();
        BlockState state = be.getBlockState().setValue(BlockStateProperties.FACING, Direction.getNearest(forward.x, forward.y, forward.z));
        CompoundTag data = core.saveLoose(level.registryAccess());
        int bolts = side == null ? 0 : boltsIn();
        BlockPos stand = side != null && base(side) == Base.LOOSE_STAND ? pos.relative(side) : null;

        level.removeBlock(pos, false);
        if (stand != null) {
            level.destroyBlock(stand, true);
        }
        if (bolts > 0) {
            Block.popResource(level, BlockPos.containing(at), ModRegistry.ENGINE_BOLT.toStack(bolts));
        }
        FallingEngine.drop(level, at, speed, state, data, stack);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1.5f, 0.6f);
        for (Player player : level.players()) {
            if (player.position().closerThan(at, 24)) {
                Bolting.tell(player, "fell_off", stack.getHoverName());
            }
        }
    }

    // ------------------------------------------------------------------ saving

    public void write(CompoundTag tag) {
        tag.putByte("Bolts", (byte) work);
        tag.putByte("BoltedTo", (byte) (side == null ? -1 : side.get3DDataValue()));
    }

    public void read(CompoundTag tag) {
        if (tag.contains("Bolts")) {
            work = Math.min(tag.getByte("Bolts"), 2 * bolts());
            byte to = tag.getByte("BoltedTo");
            side = to < 0 ? null : Direction.from3DDataValue(to);
        } else {
            work = 2 * bolts();
            side = null;
        }
    }
}
