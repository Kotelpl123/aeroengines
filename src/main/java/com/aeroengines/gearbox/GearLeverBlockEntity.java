package com.aeroengines.gearbox;

import com.aeroengines.Config;
import com.aeroengines.ModRegistry;
import com.aeroengines.panel.InstrumentPanelBlock;
import com.aeroengines.sim.GearGate;
import com.aeroengines.sim.GearboxSim;
import com.aeroengines.sim.GearboxSpec;
import com.aeroengines.sim.Linkage;
import com.aeroengines.sim.LinkageRoute;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

/**
 * Knows where its gearbox is, counted from itself, which stays true when both become part of a craft. One that touches it
 * works it directly; to one farther away there has to be a {@link Linkage}.
 */
public class GearLeverBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    /** How far away a gearbox may be if nothing has to join them [blocks]. */
    public static final int REACH = 32;
    private static final int LOOK_EVERY = 40;
    /** A cable whose gearbox is gone falls off after so long: when a craft is put together, the gearbox may come a little later [ticks]. */
    private static final int LOOSE = 40;
    /** How many moves of the hand a cable can be behind with. */
    private static final int MOST_MOVES = 6;

    /** A move of the stick that has not got through the cable yet. */
    private record Move(int to, int at, @Nullable UUID by) {
    }

    @Nullable
    private BlockPos offset;
    /** Which box it was made for; empty if any with a lever will do. */
    private String kind = "";
    /** What joins them; null if nothing does. Its clips are counted from this block. */
    @Nullable
    private Linkage linkage;
    private List<Laying.Clip> clips = List.of();
    private int metres;
    @Nullable
    private LinkageRoute route;
    private BlockState routeHere, routeThere;
    private final Deque<Move> moves = new ArrayDeque<>();
    /** Where the last of these moves goes; null if there is none. */
    @Nullable
    private Integer hand;
    private int age, shown, loose;
    private boolean upWasOn, downWasOn, sidesKnown;

    // ---- client only: where the stick is on the plate, and was a tick ago; how long ago a sequential one was pushed ----
    public final double[] stick = new double[2], before = new double[2];
    /** How far the arm on the gearbox is pushed, in the same way. */
    public double arm, armBefore;
    private int seenHand, seenLever;
    private double pushed, armPushed;

    public GearLeverBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    /** The gearbox it is connected to; null if there is none. */
    @Nullable
    public GearboxBlockEntity gearbox() {
        if (offset == null || level == null || !isJoined()) {
            return null;
        }
        BlockPos at = worldPosition.offset(offset);
        return level.isLoaded(at) && level.getBlockEntity(at) instanceof GearboxBlockEntity box && box.spec.kind.shifts() ? box : null;
    }

    private static boolean isTouching(BlockPos offset) {
        return Math.max(Math.abs(offset.getX()), Math.max(Math.abs(offset.getY()), Math.abs(offset.getZ()))) <= 1;
    }

    private boolean isJoined() {
        return linkage != null || isTouching(offset) || !Config.LINKAGES.get();
    }

    /** What to tell somebody whose lever has no gearbox. */
    static String whyNone() {
        return Config.LINKAGES.get() ? "lever_apart" : "lever_no_gearbox";
    }

    // ------------------------------------------------------------------ rods and cables

    @Nullable
    public Linkage linkage() {
        return linkage;
    }

    /** What the rod or cable was made of. */
    public ItemStack pieces() {
        return linkage == null ? ItemStack.EMPTY : ModRegistry.LINKAGES.get(linkage).toStack(Math.max(1, metres));
    }

    /** @param clips from here to there, counted from this block */
    public void link(Linkage with, List<Laying.Clip> clips, BlockPos box, int metres) {
        linkage = with;
        this.clips = List.copyOf(clips);
        this.metres = metres;
        offset = box.subtract(worldPosition);
        kind = level.getBlockEntity(box) instanceof GearboxBlockEntity be ? be.spec.id : "";
        changedLinkage();
    }

    /** Takes the rod or cable off, and gives it back. */
    public ItemStack unlink() {
        ItemStack pieces = pieces();
        if (linkage != null) {
            linkage = null;
            clips = List.of();
            metres = 0;
            offset = null;
            changedLinkage();
        }
        return pieces;
    }

    private void changedLinkage() {
        route = null;
        moves.clear();
        hand = null;
        loose = 0;
        notifyUpdate();
    }

    /** How the rod or cable runs, counted from the corner of this block; null if there is none, or nothing at its other end. */
    @Nullable
    public LinkageRoute route() {
        GearboxBlockEntity box = gearbox();
        if (linkage == null || box == null) {
            return null;
        }
        // either end can be turned round with a wrench
        if (route == null || routeHere != getBlockState() || routeThere != box.getBlockState()) {
            routeHere = getBlockState();
            routeThere = box.getBlockState();
            List<LinkageRoute.Held> held = new ArrayList<>();
            held.add(leverEnd().held());
            clips.forEach(clip -> held.add(clip.held()));
            held.add(gearboxEnd().held());
            route = new LinkageRoute(linkage, held);
        }
        return route;
    }

    public LinkageEnds.End leverEnd() {
        return LinkageEnds.at(level, worldPosition, linkage, clips.isEmpty() ? Vec3.atCenterOf(offset) : clips.getFirst().at());
    }

    /** Counted from the corner of this block, too. */
    public LinkageEnds.End gearboxEnd() {
        BlockPos box = worldPosition.offset(offset);
        Vec3 before = clips.isEmpty() ? new Vec3(0.5, 0.5, 0.5) : clips.getLast().at();
        return LinkageEnds.at(level, box, linkage, before.subtract(Vec3.atLowerCornerOf(offset))).from(box, worldPosition);
    }

    public List<Laying.Clip> clips() {
        return clips;
    }

    // ------------------------------------------------------------------ finding a gearbox

    /** Without anything in between. @return false if it is too far for that, or there is no gearbox with a lever there */
    public boolean connect(BlockPos to) {
        if (Config.LINKAGES.get() ? !isTouching(to.subtract(worldPosition)) : !to.closerThan(worldPosition, REACH + 0.5)) {
            return false;
        }
        if (!(level.getBlockEntity(to) instanceof GearboxBlockEntity box) || !box.spec.kind.shifts()) {
            return false;
        }
        offset = to.subtract(worldPosition);
        kind = box.spec.id;
        linkage = null;
        clips = List.of();
        metres = 0;
        changedLinkage();
        return true;
    }

    /** To the nearest gearbox that it can work without anything in between, of its own kind if it has had one. */
    public boolean connectNearest() {
        BlockPos best = null;
        double least = REACH * REACH;
        int r = SectionPos.blockToSectionCoord(REACH + 15), x = SectionPos.blockToSectionCoord(worldPosition.getX()), z = SectionPos.blockToSectionCoord(worldPosition.getZ());
        for (int cx = x - r; cx <= x + r; cx++) {
            for (int cz = z - r; cz <= z + r; cz++) {
                if (!level.hasChunk(cx, cz)) {
                    continue;
                }
                for (BlockEntity be : level.getChunk(cx, cz).getBlockEntities().values()) {
                    double far = be.getBlockPos().distSqr(worldPosition);
                    if (far <= least && (isTouching(be.getBlockPos().subtract(worldPosition)) || !Config.LINKAGES.get()) && be instanceof GearboxBlockEntity box && !be.isRemoved() && box.spec.kind.shifts() && (kind.isEmpty() || kind.equals(box.spec.id))) {
                        least = far;
                        best = be.getBlockPos();
                    }
                }
            }
        }
        return best != null && connect(best);
    }

    /** Somebody clicks the plate there: x to the right and y up, from its middle. */
    public void click(Player player, double x, double y) {
        GearboxBlockEntity box = gearbox();
        if (box == null) {
            GearboxInteraction.tell(player, whyNone());
            return;
        }
        Integer to = GearGate.of(box.spec).pick(x, y, handAt(box));
        if (to != null) {
            move(box, to, player);
        }
    }

    /** Where the hand has put the stick: the lever of the box gets there when all that is on its way through the cable has arrived. */
    private int handAt(GearboxBlockEntity box) {
        return hand != null ? hand : box.sim.lever;
    }

    /** The stick is moved, by a hand or a signal: a rod takes that along at once, a cable a little later. */
    private void move(GearboxBlockEntity box, int to, @Nullable Player player) {
        LinkageRoute route = route();
        BlockState block = linkage == Linkage.ROD && route != null ? Laying.inTheWay(level, worldPosition, route, box.getBlockPos()) : null;
        if (block != null) {
            if (player != null) {
                GearboxInteraction.tell(player, "linkage_rod_stuck", block.getBlock().getName());
            }
            return;
        }
        int delay = route == null ? 0 : route.delay();
        if (delay == 0) {
            if (arrive(box, to, player) == GearboxSim.Answer.DONE) {
                clack();
            }
        } else if (moves.size() < MOST_MOVES && to != handAt(box) && to >= box.spec.leverFrom() && to <= box.spec.leverTo()) {
            moves.add(new Move(to, age + delay, player == null ? null : player.getUUID()));
            hand = to;
            sendData();
            clack();
        }
    }

    private static GearboxSim.Answer arrive(GearboxBlockEntity box, int to, @Nullable Player player) {
        return player == null ? box.moveTo(to) : GearboxInteraction.shift(box, to, player);
    }

    private void clack() {
        level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.5f, 0.7f);
    }

    @Override
    public void tick() {
        super.tick();
        GearboxBlockEntity box = gearbox();
        if (level.isClientSide) {
            follow(box);
            return;
        }
        if (box != null) {
            loose = 0;
            while (!moves.isEmpty() && moves.peek().at <= age) {
                Move move = moves.poll();
                arrive(box, move.to, move.by == null ? null : level.getPlayerByUUID(move.by));
                if (moves.isEmpty()) {
                    hand = null; // if the gear did not go in, the stick comes back
                    sendData();
                }
            }
        } else if (linkage != null) {
            moves.clear();
            hand = null;
            if (level.isLoaded(worldPosition.offset(offset)) && ++loose > LOOSE) {
                Block.popResource(level, worldPosition, unlink());
            }
        } else if (age % LOOK_EVERY == 0) {
            connectNearest();
        }
        age++;
        readRedstone(box);
        int now = box == null ? 0 : box.comparatorSignal();
        if (now != shown) {
            shown = now;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    /** A pulse on its right side shifts up, one on its left side down. */
    private void readRedstone(@Nullable GearboxBlockEntity box) {
        Vector3f v = InstrumentPanelBlock.turn(getBlockState()).transform(new Vector3f(-1, 0, 0));
        Direction right = Direction.getNearest(v.x, v.y, v.z), left = right.getOpposite();
        boolean up = level.hasSignal(worldPosition.relative(right), right), down = level.hasSignal(worldPosition.relative(left), left);
        if (sidesKnown && box != null && (up && !upWasOn || down && !downWasOn)) {
            move(box, handAt(box) + (up && !upWasOn ? 1 : -1), null);
        }
        upWasOn = up;
        downWasOn = down;
        sidesKnown = true;
    }

    // ------------------------------------------------------------------ client

    /** The stick takes a moment to get where the hand puts it, and the arm on the box where the lever of the box is. */
    private void follow(@Nullable GearboxBlockEntity box) {
        double[] to = new double[2];
        double armTo = 0;
        if (box != null) {
            int at = handAt(box);
            to = GearGate.of(box.spec).stick(at);
            armTo = GearGate.of(box.spec).stick(box.sim.lever)[1];
            if (box.spec.kind == GearboxSpec.Kind.SEQUENTIAL) {
                pushed = at != seenHand ? Math.signum(at - seenHand) : 0.6 * pushed;
                armPushed = box.sim.lever != seenLever ? Math.signum(box.sim.lever - seenLever) : 0.6 * armPushed;
                to[1] = GearGate.PUSH * pushed;
                armTo = GearGate.PUSH * armPushed;
            }
            seenHand = at;
            seenLever = box.sim.lever;
        }
        armBefore = arm;
        arm += 0.5 * (armTo - arm);
        // through the middle of the gate, not across the plate
        boolean across = Math.abs(to[0] - stick[0]) > 0.02;
        for (int i = 0; i < 2; i++) {
            before[i] = stick[i];
        }
        if (across && Math.abs(stick[1]) > 0.02) {
            stick[1] *= 0.3;
        } else {
            stick[0] += 0.5 * (to[0] - stick[0]);
            stick[1] += (across ? 0 : 0.5) * (to[1] - stick[1]);
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        GearboxBlockEntity box = gearbox();
        if (box == null) {
            return false;
        }
        GearboxReadout.add(box, tooltip, isPlayerSneaking);
        LinkageRoute route = route();
        if (route != null) {
            GearboxReadout.linkage(route, tooltip);
        }
        return true;
    }

    // ------------------------------------------------------------------ saving

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (offset != null) {
            tag.putIntArray("Gearbox", new int[]{offset.getX(), offset.getY(), offset.getZ()});
        }
        tag.putString("Kind", kind);
        tag.putString("Linkage", linkage == null ? "" : linkage.id);
        if (linkage != null) {
            tag.putInt("Metres", metres);
            if (clientPacket && hand != null) {
                tag.putInt("Hand", hand);
            }
            Laying.Clip.CODEC.listOf().encodeStart(NbtOps.INSTANCE, clips).ifSuccess(list -> tag.put("Clips", list));
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        int[] to = tag.getIntArray("Gearbox");
        offset = to.length == 3 ? new BlockPos(to[0], to[1], to[2]) : null;
        kind = tag.getString("Kind");
        linkage = Linkage.byId(tag.getString("Linkage"));
        metres = tag.getInt("Metres");
        clips = tag.contains("Clips") ? Laying.Clip.CODEC.listOf().parse(NbtOps.INSTANCE, tag.get("Clips")).result().orElse(List.of()) : List.of();
        if (offset != null && !tag.contains("Linkage") && !isTouching(offset)) {
            // from before levers needed anything to reach their gearbox: it gets a cable, so that it goes on working
            linkage = Linkage.CABLE;
            metres = (int) Math.ceil(Math.sqrt(offset.distSqr(BlockPos.ZERO)));
        }
        if (clientPacket) {
            hand = tag.contains("Hand") ? tag.getInt("Hand") : null;
        }
        route = null;
    }
}
