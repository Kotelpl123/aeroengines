package com.aeroengines.exhaust;

import com.aeroengines.block.EngineCore;
import com.aeroengines.block.EngineHost;
import com.aeroengines.block.Surroundings;
import com.aeroengines.sim.EngineSpec;
import com.aeroengines.sim.ExhaustFlow;
import com.aeroengines.sim.ExhaustPiece;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * The pipes an engine breathes out through, followed from the engine to where they end. The server and the client each
 * follow them on their own, so nothing about them is sent.
 */
public final class ExhaustLine {
    /** More pieces than this are not followed. */
    public static final int LONGEST = 128;
    /** An engine without any pipes. */
    public static final ExhaustLine NONE = new ExhaustLine(List.of(), List.of(), List.of(), List.of(), 0);

    /**
     * Where gas comes out.
     *
     * @param from  the last piece
     * @param reach how far from the middle of that piece it ends
     * @param share how much of all the gas
     * @param noise what is left of the noise
     * @param smoke what is left of the smoke
     */
    public record Outlet(BlockPos from, Direction side, double reach, double share, double noise, double smoke, boolean flames, boolean underWater) {
        private Outlet through(ExhaustPiece piece) {
            return new Outlet(from, side, reach, share, noise * piece.noise, smoke * piece.smoke, flames && !piece.stopsFlames, underWater);
        }

        private Outlet shared(double by) {
            return new Outlet(from, side, reach, share * by, noise, smoke, flames, underWater);
        }

        /** The middle of the opening, where the blocks are. */
        public Vec3 mouth() {
            return Vec3.atCenterOf(from).add(Vec3.atLowerCornerOf(side.getNormal()).scale(reach));
        }
    }

    /** A piece of the pipes, the side that the gas comes in on, and how many pieces are between it and the engine. */
    public record Step(BlockPos at, Direction back, int behind) {
    }

    /** Where pipes are joined to the engine. */
    public final List<ExhaustPorts.Port> ports;
    public final List<Outlet> outlets;
    public final List<BlockPos> pieces;
    public final List<Step> steps;
    /** Other engines that breathe out through the same pipes. */
    public final List<BlockPos> others;
    /** See {@link ExhaustFlow}; infinite when the gas has no way out. */
    public final double resistance;
    /** What is left of the noise and of the smoke, all outlets together. */
    public final double noise, smoke;

    private ExhaustLine(List<ExhaustPorts.Port> ports, List<Outlet> outlets, List<Step> steps, List<BlockPos> others, double resistance) {
        this.ports = ports;
        this.outlets = outlets;
        this.steps = steps;
        pieces = steps.stream().map(Step::at).toList();
        this.others = others;
        this.resistance = resistance;
        noise = ports.isEmpty() ? 1 : outlets.stream().mapToDouble(o -> o.share * o.noise).sum();
        smoke = ports.isEmpty() ? 1 : outlets.stream().mapToDouble(o -> o.share * o.smoke).sum();
    }

    public boolean isConnected() {
        return !ports.isEmpty();
    }

    /** There are pipes, and all of them are closed. */
    public boolean isPlugged() {
        return isConnected() && outlets.isEmpty();
    }

    /** Share of the power that the engine loses. */
    public double loss(Level level, EngineSpec spec) {
        if (!isConnected()) {
            return 0;
        }
        double kw = spec.powerKw;
        for (BlockPos other : others) {
            EngineCore core = engine(level, other);
            if (core != null && core.sim.isLit()) {
                kw += core.sim.spec.powerKw;
            }
        }
        return ExhaustFlow.loss(spec, resistance, kw);
    }

    /** How loud the engine is, compared with one without pipes. */
    public double loudness(EngineSpec spec) {
        return isConnected() ? ExhaustFlow.noise(spec, isPlugged() ? 0 : noise) : 1;
    }

    /** How much of its sound has lost the high tones, 0..1. */
    public double muffled() {
        return isConnected() ? Math.min(1, Math.max(0, 1.15 * (1 - noise))) : 0;
    }

    /** Rouses the pieces that do something while an engine runs. */
    public void wake(ServerLevel level) {
        Woken.wake(level, this);
    }

    public static ExhaustLine of(Level level, BlockPos engine, EngineSpec spec, Direction facing) {
        Tracer tracer = null;
        List<ExhaustPorts.Port> joined = new ArrayList<>();
        List<Branch> branches = new ArrayList<>();
        for (ExhaustPorts.Port port : ExhaustPorts.of(spec)) {
            BlockPos at = port.block(engine, facing);
            Direction back = port.side(facing).getOpposite();
            if (!level.isLoaded(at) || !ExhaustPart.opensTo(level.getBlockState(at), back) || !engine.equals(ExhaustPorts.find(level, at, back))) {
                continue;
            }
            if (tracer == null) {
                tracer = new Tracer(level, engine);
            }
            joined.add(port);
            if (!tracer.seen.contains(at.asLong())) {
                branches.add(tracer.follow(at, back, 0));
            }
        }
        if (joined.isEmpty()) {
            return NONE;
        }
        Branch all = Branch.join(branches);
        return new ExhaustLine(List.copyOf(joined), List.copyOf(all.outlets), List.copyOf(tracer.steps), List.copyOf(tracer.engines), all.resistance);
    }

    /** What is behind a piece, seen from the engine. */
    private record Branch(double resistance, List<Outlet> outlets) {
        static final Branch CLOSED = new Branch(Double.POSITIVE_INFINITY, List.of());

        static Branch join(List<Branch> branches) {
            double through = branches.stream().mapToDouble(b -> ExhaustFlow.letsThrough(b.resistance)).sum();
            if (through == 0) {
                return CLOSED;
            }
            List<Outlet> outlets = new ArrayList<>();
            for (Branch b : branches) {
                double share = ExhaustFlow.letsThrough(b.resistance) / through;
                b.outlets.forEach(o -> outlets.add(o.shared(share)));
            }
            return new Branch(ExhaustFlow.parallel(branches.stream().mapToDouble(Branch::resistance).toArray()), outlets);
        }

        Branch behind(double more) {
            return new Branch(resistance + more, outlets);
        }
    }

    private static final class Tracer {
        private final Level level;
        private final BlockPos engine;
        private final LongSet seen = new LongOpenHashSet();
        private final List<Step> steps = new ArrayList<>();
        private final List<BlockPos> engines = new ArrayList<>();

        Tracer(Level level, BlockPos engine) {
            this.level = level;
            this.engine = engine;
        }

        Branch follow(BlockPos pos, Direction from, int behind) {
            BlockState state = level.getBlockState(pos);
            ExhaustPart part = (ExhaustPart) state.getBlock();
            seen.add(pos.asLong());
            steps.add(new Step(pos, from, behind));
            List<Branch> ways = new ArrayList<>(2);
            for (Direction d : Direction.values()) {
                if (d == from || !part.opens(state, d)) {
                    continue;
                }
                BlockPos other = ExhaustPorts.find(level, pos, d);
                if (other != null) {
                    if (!other.equals(engine) && !engines.contains(other)) {
                        engines.add(other);
                    }
                    continue;
                }
                BlockPos next = pos.relative(d);
                BlockState there = level.isLoaded(next) ? level.getBlockState(next) : null;
                Branch way;
                if (there != null && ExhaustPart.opensTo(there, d.getOpposite())) {
                    if (seen.contains(next.asLong()) || steps.size() >= LONGEST) {
                        continue;
                    }
                    way = follow(next, d.getOpposite(), behind + 1);
                } else {
                    way = outlet(pos, d, there, part.piece());
                }
                ways.add(d == from.getOpposite() ? way : way.behind(ExhaustFlow.BEND));
            }
            Branch all = Branch.join(ways);
            if (all.outlets.isEmpty()) {
                return Branch.CLOSED;
            }
            ExhaustPiece piece = part.piece();
            return new Branch(all.resistance + piece.resistance + (ways.size() > 1 ? ExhaustFlow.JUNCTION : 0),
                all.outlets.stream().map(o -> o.through(piece)).toList());
        }

        private Branch outlet(BlockPos pos, Direction side, BlockState there, ExhaustPiece last) {
            BlockPos next = pos.relative(side);
            if (there != null && isClosedBy(level, there, next, side.getOpposite())) {
                return Branch.CLOSED;
            }
            Vec3 world = Surroundings.toWorld(level, Vec3.atCenterOf(next));
            BlockPos at = BlockPos.containing(world);
            boolean water = there != null && there.getFluidState().is(FluidTags.WATER) || level.getFluidState(at).is(FluidTags.WATER);
            double end = switch (last) {
                case EXHAUST_TIP -> 0.12;
                case RAIN_FLAP -> 0.35;
                default -> ExhaustFlow.OPEN_END;
            };
            if (water) {
                end += ExhaustFlow.UNDER_WATER;
            } else if (last != ExhaustPiece.RAIN_FLAP && level.isRainingAt(at)
                && Surroundings.directionToWorld(level, Vec3.atCenterOf(pos), Vec3.atLowerCornerOf(side.getNormal())).y > 0.7) {
                end += ExhaustFlow.RAIN;
            }
            return new Branch(end, List.of(new Outlet(pos, side, ExhaustEndBlock.reach(level.getBlockState(pos), side), 1, water ? 0.4 : 1, water ? 0.3 : 1, !water, water)));
        }
    }

    /** Whether a block shuts an opening that this side of it lies against. */
    static boolean isClosedBy(Level level, BlockState state, BlockPos pos, Direction side) {
        return !state.isAir() && Block.isFaceFull(state.getCollisionShape(level, pos), side);
    }

    private static EngineCore engine(Level level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof EngineHost host ? host.core() : null;
    }

    /** Running engines whose gas can get to this piece. */
    public static List<EngineCore> engines(Level level, BlockPos piece) {
        List<EngineCore> found = new ArrayList<>();
        LongSet seen = new LongOpenHashSet();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        open.add(piece);
        seen.add(piece.asLong());
        while (!open.isEmpty()) {
            BlockPos pos = open.poll();
            BlockState state = level.getBlockState(pos);
            for (Direction d : Direction.values()) {
                if (!ExhaustPart.opensTo(state, d)) {
                    continue;
                }
                BlockPos at = ExhaustPorts.find(level, pos, d);
                if (at != null) {
                    EngineCore core = engine(level, at);
                    if (core != null && core.sim.isLit() && !found.contains(core)) {
                        found.add(core);
                    }
                    continue;
                }
                BlockPos next = pos.relative(d);
                if (seen.size() < LONGEST && level.isLoaded(next) && ExhaustPart.opensTo(level.getBlockState(next), d.getOpposite()) && seen.add(next.asLong())) {
                    open.add(next);
                }
            }
        }
        return found;
    }
}
