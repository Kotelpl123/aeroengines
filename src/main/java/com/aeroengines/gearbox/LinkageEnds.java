package com.aeroengines.gearbox;

import com.aeroengines.block.Surroundings;
import com.aeroengines.panel.InstrumentPanelBlock;
import com.aeroengines.sim.GearboxSpec;
import com.aeroengines.sim.Linkage;
import com.aeroengines.sim.LinkageRoute;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Where rods and cables are fixed to levers and gearboxes, and what stands between the two. */
public final class LinkageEnds {
    /** How far a cable is from the lever's box where it leaves its gland [m]. */
    private static final float GLAND = 0.05f;
    /** On a gearbox, from the middle of the selector's shaft: the pin of its arm, and where the bracket holds the sheath [m]. */
    public static final float PIN = 0.045f, ABOVE = 0.056f, BRACKET = 0.118f;
    /** How far out a cable runs straight, so that it is clear of the case and its flanges before it bends [m]. */
    private static final float EDGE = 0.56f;
    /** Half of how high and wide the flanges at the ends of a gearbox are, and how far round they are, with room for a rod [m]. */
    private static final double FLANGE = 0.190, ROUND = 0.215;
    private static final double STEP = 1 / 16.0;

    private LinkageEnds() {
    }

    /**
     * One end, counted from the corner of its block.
     *
     * @param foot  where its fitting is screwed on
     * @param frame turns the fitting: its z axis stands out from what it is screwed to, and a cable leaves a gearbox along its x axis
     * @param fixed where the rod or cable begins
     * @param at    from where on it can go any way
     * @param out   which way it leaves
     */
    public record End(Vec3 foot, Quaternionf frame, Vec3 fixed, Vec3 at, Vec3 out) {
        public LinkageRoute.Held held() {
            return new LinkageRoute.Held(new double[]{at.x, at.y, at.z}, new double[]{out.x, out.y, out.z}, fixed == at ? null : new double[]{fixed.x, fixed.y, fixed.z});
        }

        /** The same, counted from the corner of another block. */
        public End from(BlockPos own, BlockPos other) {
            Vec3 by = Vec3.atLowerCornerOf(own.subtract(other));
            Vec3 moved = at.add(by);
            return new End(foot.add(by), frame, fixed == at ? moved : fixed.add(by), moved, out);
        }
    }

    /** The end at a lever or a gearbox, on the side that suits a neighbour which is there, counted from its corner. */
    public static End at(Level level, BlockPos pos, Linkage linkage, Vec3 towards) {
        BlockState state = level.getBlockState(pos);
        GearboxSpec spec = state.getBlock() instanceof GearboxBlock box ? box.spec : null;
        End best = null;
        double most = Double.NEGATIVE_INFINITY;
        for (int side = 0; side < 4; side++) {
            End end = spec == null ? lever(state, side) : gearbox(state, spec, linkage, side);
            Vector3f x = spec == null ? new Vector3f((float) end.out.x, (float) end.out.y, (float) end.out.z) : end.frame.transform(new Vector3f(1, 0, 0));
            Vec3 way = new Vec3(x.x, x.y, x.z), to = towards.subtract(end.foot);
            double worth = way.dot(to) / Math.max(0.1, to.length());
            if (isSolid(level, Vec3.atLowerCornerOf(pos).add(end.at).add(end.out.scale(0.06)), pos)) {
                worth -= 10;
            }
            if (spec != null && linkage == Linkage.CABLE && side % 2 == 0) {
                worth -= 2.5; // there are the shafts: only if there is no room at the sides
            }
            if (worth > most + 1e-6) {
                most = worth;
                best = end;
            }
        }
        return best;
    }

    /** At the box of a lever, in the middle of one of its four sides. */
    private static End lever(BlockState state, int side) {
        Quaternionf turn = state.hasProperty(GearLeverBlock.FACE) ? InstrumentPanelBlock.turn(state) : new Quaternionf();
        Vector3f out = new Vector3f(side == 0 ? 1 : side == 2 ? -1 : 0, side == 1 ? 1 : side == 3 ? -1 : 0, 0);
        Vector3f foot = new Vector3f(out).mul((float) (side % 2 == 0 ? GearLeverBlock.HALF_WIDTH : GearLeverBlock.HALF_LENGTH)).add(0, 0, (float) (0.5 - GearLeverBlock.DEPTH / 2));
        Quaternionf frame = new Quaternionf(turn).mul(new Quaternionf().rotationTo(new Vector3f(0, 0, 1), out));
        turn.transform(foot);
        turn.transform(out);
        Vec3 at = inBlock(new Vector3f(foot).fma(GLAND, out));
        return new End(inBlock(foot), frame, at, at, new Vec3(out.x, out.y, out.z));
    }

    /** On top of a gearbox, where the shaft of its selector comes out: high enough for the cable to clear the flange behind it. */
    private static End gearbox(BlockState state, GearboxSpec spec, Linkage linkage, int side) {
        Vector3f foot = switch (spec.kind) {
            case MANUAL -> new Vector3f(0, 0.141f, -0.045f);
            case SEQUENTIAL -> new Vector3f(0.060f, 0.152f, -0.025f);
            case CVT -> new Vector3f(0.060f, 0.203f, -0.010f);
            default -> new Vector3f(0, 0.158f, -0.050f);
        };
        float a = side * Mth.HALF_PI;
        Vector3f z = new Vector3f(0, 1, 0), x = new Vector3f(Math.round(Mth.sin(a)), 0, Math.round(Mth.cos(a))), y = new Vector3f(z).cross(x);
        Quaternionf turn = GearboxBlock.turnOf(state), frame = new Quaternionf(turn).mul(new Quaternionf().setFromNormalized(new Matrix3f(x, y, z)));
        turn.transform(foot);
        boolean rod = linkage == Linkage.ROD;
        Vec3 fixed = inBlock(frame.transform(new Vector3f(rod ? 0 : BRACKET, PIN, ABOVE)).add(foot));
        Vec3 at = rod ? fixed : inBlock(frame.transform(new Vector3f(EDGE, PIN, ABOVE)).add(foot));
        Vector3f out = frame.transform(rod ? new Vector3f(0, 0, 1) : new Vector3f(1, 0, 0));
        return new End(inBlock(foot), frame, fixed, at, new Vec3(out.x, out.y, out.z));
    }

    /** From its middle to its corner. */
    private static Vec3 inBlock(Vector3f v) {
        return new Vec3(v.x + 0.5, v.y + 0.5, v.z + 0.5);
    }

    /**
     * The end that a rod goes through instead of leaving it freely; null if there is none.
     *
     * @param foot where it is fixed to the lever, and pin to the gearbox, both in the level
     */
    @Nullable
    static BlockState ownWay(Level level, BlockPos lever, End atLever, BlockPos box, Vec3 foot, Vec3 pin) {
        Vec3 way = pin.subtract(foot).normalize();
        if (way.dot(atLever.out) < -0.05) {
            return level.getBlockState(lever);
        }
        BlockState state = level.getBlockState(box);
        Quaternionf back = GearboxBlock.turnOf(state).conjugate(new Quaternionf());
        for (double far = 0; far < 1; far += 0.02) {
            Vector3f p = back.transform(pin.subtract(way.scale(far)).subtract(Vec3.atCenterOf(box)).toVector3f());
            if (Math.abs(p.z) > 0.5) {
                break;
            }
            if (Math.max(Math.abs(p.x), Math.abs(p.y)) < FLANGE && Math.hypot(p.x, p.y) < ROUND) {
                return state;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ what is in between

    /** @param block the first one that a straight line meets; null if there is none */
    record Obstacle(double metres, @Nullable BlockState block) {
    }

    /** How much of the straight line between two points is inside of blocks, those at its two ends left out. */
    static Obstacle between(Level level, Vec3 a, Vec3 b, BlockPos end, BlockPos otherEnd) {
        double length = a.distanceTo(b), inside = 0;
        BlockState first = null;
        int n = (int) Math.ceil(length / STEP);
        for (int i = 0; i <= n; i++) {
            Vec3 p = a.lerp(b, (double) i / Math.max(1, n));
            BlockPos at = BlockPos.containing(p);
            if (!at.equals(end) && !at.equals(otherEnd) && isSolid(level, p, end)) {
                inside += length / Math.max(1, n);
                first = first == null ? level.getBlockState(at) : first;
            }
        }
        return new Obstacle(inside, first);
    }

    private static boolean isSolid(Level level, Vec3 p, BlockPos except) {
        BlockPos at = BlockPos.containing(p);
        if (at.equals(except) || !level.isLoaded(at)) {
            return false;
        }
        for (AABB part : level.getBlockState(at).getCollisionShape(level, at).toAabbs()) {
            if (part.contains(p.x - at.getX(), p.y - at.getY(), p.z - at.getZ())) {
                return true;
            }
        }
        return false;
    }

    /** Where on a block it was clicked, counted from its corner. The place may be told as it is in the world, or in a craft's own frame. */
    static Vec3 onBlock(Level level, BlockPos pos, Direction face, Vec3 hit) {
        Vec3 corner = Vec3.atLowerCornerOf(pos), in = hit.subtract(corner);
        if (!isIn(in)) {
            in = Surroundings.fromWorld(level, Vec3.atCenterOf(pos), hit).subtract(corner);
        }
        if (!isIn(in)) {
            in = new Vec3(0.5 + 0.5 * face.getStepX(), 0.5 + 0.5 * face.getStepY(), 0.5 + 0.5 * face.getStepZ());
        }
        return new Vec3(Mth.clamp(in.x, 0, 1), Mth.clamp(in.y, 0, 1), Mth.clamp(in.z, 0, 1));
    }

    private static boolean isIn(Vec3 v) {
        return Math.abs(v.x - 0.5) < 0.52 && Math.abs(v.y - 0.5) < 0.52 && Math.abs(v.z - 0.5) < 0.52;
    }
}
