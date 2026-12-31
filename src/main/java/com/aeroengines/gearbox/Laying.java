package com.aeroengines.gearbox;

import com.aeroengines.sim.Linkage;
import com.aeroengines.sim.LinkageRoute;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A rod or cable that somebody has begun to lay and still holds the other end of.
 *
 * @param from  the lever or the gearbox where it begins
 * @param clips what it is clipped to so far, counted from that block
 */
public record Laying(BlockPos from, List<Clip> clips) {
    /** @param at where on the face of a block the clip sits, counted from the corner of the block where the cable begins */
    public record Clip(Vec3 at, Direction face) {
        public static final Codec<Clip> CODEC = RecordCodecBuilder.create(i -> i.group(
            Vec3.CODEC.fieldOf("at").forGetter(Clip::at), Direction.CODEC.fieldOf("face").forGetter(Clip::face)).apply(i, Clip::new));
        /** How far the middle of the cable is from the wall [m]. */
        private static final double OFF = 0.022;

        public Clip from(BlockPos before, BlockPos now) {
            return new Clip(at.add(before.getX() - now.getX(), before.getY() - now.getY(), before.getZ() - now.getZ()), face);
        }

        LinkageRoute.Held held() {
            double[] out = {face.getStepX(), face.getStepY(), face.getStepZ()};
            return new LinkageRoute.Held(new double[]{at.x + OFF * out[0], at.y + OFF * out[1], at.z + OFF * out[2]}, out);
        }
    }

    public static final Codec<Laying> CODEC = RecordCodecBuilder.create(i -> i.group(
        BlockPos.CODEC.fieldOf("from").forGetter(Laying::from), Clip.CODEC.listOf().fieldOf("clips").forGetter(Laying::clips)).apply(i, Laying::new));
    public static final StreamCodec<ByteBuf, Laying> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    /** How much wall a cable can be put through between two clips [m]: one that is a block thick, a little aslant. */
    private static final double WALL = 1.5;

    /**
     * What would come of clicking somewhere.
     *
     * @param route    from where it begins to there; null if that is much too far away
     * @param finishes whether that is its other end
     * @param problem  why it cannot be done; null if it can
     */
    public record Plan(@Nullable LinkageRoute route, boolean finishes, @Nullable Component problem) {
    }

    Laying with(Clip clip) {
        List<Clip> all = new ArrayList<>(clips);
        all.add(clip);
        return new Laying(from, List.copyOf(all));
    }

    Laying withoutLast() {
        return new Laying(from, List.copyOf(clips.subList(0, clips.size() - 1)));
    }

    /** Whether it begins at a lever, which it does not if it begins at a gearbox. Null if neither is there any more. */
    @Nullable
    public Boolean isFromLever(Level level) {
        BlockEntity be = level.isLoaded(from) ? level.getBlockEntity(from) : null;
        return be instanceof GearLeverBlockEntity ? Boolean.TRUE : be instanceof GearboxBlockEntity box && box.spec.kind.shifts() ? Boolean.FALSE : null;
    }

    /** The clip that a click on the face of a block makes. */
    Clip clip(Level level, BlockPos pos, Direction face, Vec3 hit) {
        return new Clip(LinkageEnds.onBlock(level, pos, face, hit), face).from(pos, from);
    }

    /** @param pieces how many metres of it there are; negative for as many as it takes */
    public Plan plan(Level level, Linkage linkage, BlockPos pos, Direction face, Vec3 hit, int pieces) {
        if (!from.closerThan(pos, linkage.reach + 4)) { // such as from a craft to the ground, whose blocks are millions of metres apart
            return new Plan(null, false, tooLong(linkage));
        }
        BlockEntity be = level.getBlockEntity(pos);
        boolean fromLever = Boolean.TRUE.equals(isFromLever(level));
        boolean finishes = fromLever ? be instanceof GearboxBlockEntity box && box.spec.kind.shifts() : be instanceof GearLeverBlockEntity;
        List<LinkageRoute.Held> held = new ArrayList<>();
        Clip next = clip(level, pos, face, hit);
        Vec3 origin = Vec3.atLowerCornerOf(from), target = finishes ? Vec3.atCenterOf(pos).subtract(origin) : next.at;
        clips.forEach(clip -> held.add(clip.held()));
        LinkageEnds.End first = LinkageEnds.at(level, from, linkage, clips.isEmpty() ? target : clips.getFirst().at), other = null;
        if (finishes) {
            Vec3 last = clips.isEmpty() ? new Vec3(0.5, 0.5, 0.5) : clips.getLast().at; // as in GearLeverBlockEntity
            other = LinkageEnds.at(level, pos, linkage, last.add(origin).subtract(Vec3.atLowerCornerOf(pos))).from(pos, from);
        }
        held.addFirst(first.held());
        held.add(finishes ? other.held() : next.held());
        LinkageRoute route = new LinkageRoute(linkage, held);
        double[] a = held.get(held.size() - 2).at(), b = held.getLast().at();
        Component problem = null;
        if (linkage == Linkage.ROD && !finishes) {
            problem = say("linkage_only_straight");
        } else if (route.length > linkage.reach) {
            problem = tooLong(linkage);
        } else {
            LinkageEnds.Obstacle in = LinkageEnds.between(level, origin.add(a[0], a[1], a[2]), origin.add(b[0], b[1], b[2]), from, finishes ? pos : from);
            BlockState own = linkage != Linkage.ROD ? null : fromLever ? LinkageEnds.ownWay(level, from, first, pos, first.foot().add(origin), other.at().add(origin))
                : LinkageEnds.ownWay(level, pos, other, from, other.foot().add(origin), first.at().add(origin));
            // while it is being laid, its loose end may still go any way
            double bent = finishes ? route.bent : 0;
            if (own != null) {
                problem = say("linkage_rod_blocked", own.getBlock().getName());
            } else if (linkage == Linkage.ROD ? in.block() != null : in.metres() > WALL) {
                problem = say(linkage == Linkage.ROD ? "linkage_rod_blocked" : "linkage_wall", in.block().getBlock().getName());
            } else if (bent > Linkage.MOST_BENT) {
                problem = say("linkage_too_bent");
            } else if (!finishes && clips.size() >= Linkage.MOST_CLIPS) {
                problem = say("linkage_too_many_clips", Linkage.MOST_CLIPS);
            } else if (pieces >= 0 && route.metres() > pieces) {
                problem = say("linkage_too_few", route.metres(), pieces);
            }
        }
        return new Plan(route, finishes, problem);
    }

    private static Component tooLong(Linkage linkage) {
        return say(linkage == Linkage.ROD ? "linkage_rod_too_long" : "linkage_too_long", linkage.reach);
    }

    static Component say(String key, Object... with) {
        return Component.translatable("message.aeroengines." + key, with);
    }

    public static String number(double v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }

    /** What is in the way, such as a block that was put there later. */
    @Nullable
    static BlockState inTheWay(Level level, BlockPos lever, LinkageRoute route, BlockPos box) {
        Vec3 origin = Vec3.atLowerCornerOf(lever);
        double[] a = route.line.getFirst(), b = route.line.getLast();
        return LinkageEnds.between(level, origin.add(a[0], a[1], a[2]), origin.add(b[0], b[1], b[2]), lever, box).block();
    }
}
