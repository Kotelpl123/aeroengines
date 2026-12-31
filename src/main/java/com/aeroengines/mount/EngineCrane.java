package com.aeroengines.mount;

import com.aeroengines.Config;
import com.aeroengines.ModRegistry;
import com.aeroengines.assembly.AssemblyTableBlock;
import com.aeroengines.assembly.AssemblyTableBlockEntity;
import com.aeroengines.assembly.Hand;
import com.aeroengines.block.EngineCore;
import com.aeroengines.block.EngineGeometry;
import com.aeroengines.block.EngineHost;
import com.aeroengines.block.Surroundings;
import com.aeroengines.item.EngineItem;
import com.aeroengines.sim.EngineSpec;
import com.simibubi.create.AllSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * A workshop crane on wheels, for engines that are too heavy for hands. A player takes it by its handle and wheels it
 * along; pointing at something then says what the hook does: take an engine off the assembly table, the ground or its
 * mounting, or let one down there. An engine that was let down hangs on the chain until it is bolted.
 */
public class EngineCrane extends VehicleEntity {
    /** How far the hook gets, sideways, down and up [blocks]. */
    public static final double REACH = 5.5, DOWN = 3, UP = 6;
    /** Where the boom is, 0 low and 1 high: with nothing to do, holding an engine in its place, carrying one. */
    private static final float IDLE = 0.35f, LOW = 0, HIGH = 1, LIFT_SPEED = 0.04f;
    /** How fast mast and boom slide out [m per tick]. */
    private static final double SLIDE_SPEED = 0.12;
    /** The handle slips out of the hand from this far on [blocks]. */
    private static final double SLIPS = 6;
    private static final double BESIDE = 2.4;
    private static final float ASIDE = 38;

    private static final EntityDataAccessor<ItemStack> ENGINE = SynchedEntityData.defineId(EngineCrane.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Integer> PULLER = SynchedEntityData.defineId(EngineCrane.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Optional<BlockPos>> HOOKED = SynchedEntityData.defineId(EngineCrane.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<Boolean> LOWERING = SynchedEntityData.defineId(EngineCrane.class, EntityDataSerializers.BOOLEAN);

    /** What the hook would do with what is pointed at. */
    public enum Job {
        NOTHING, WAIT, PUT_DOWN, PUT_ON_TABLE, TAKE_FROM_TABLE, LIFT, HOOK_ON, PICK_UP
    }

    /** On the server: who has the handle. */
    @Nullable
    private Player puller;
    /** On the server: where the engine is on its way down to. */
    @Nullable
    private Target target;
    /** Whether the engine it holds in its place has been loose since it was hooked on. */
    private boolean wasLoose;
    private float lift = IDLE, liftBefore = IDLE;
    /** On the client, for the looks of it. */
    private CraneShape shape = CraneShape.SMALL, shapeBefore = CraneShape.SMALL;

    private int lerpSteps;
    private double lerpX, lerpY, lerpZ, lerpYRot;

    private record Target(Player by, BlockHitResult hit, Direction facing) {
    }

    public EngineCrane(EntityType<? extends EngineCrane> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ENGINE, ItemStack.EMPTY).define(PULLER, -1).define(HOOKED, Optional.empty()).define(LOWERING, false);
    }

    // ------------------------------------------------------------------ state

    /** What hangs on the hook. */
    public ItemStack engine() {
        return entityData.get(ENGINE);
    }

    public void setEngine(ItemStack stack) {
        entityData.set(ENGINE, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
    }

    /** The block of the engine that it holds in its place. */
    @Nullable
    public BlockPos hooked() {
        return entityData.get(HOOKED).orElse(null);
    }

    private void hookOn(@Nullable BlockPos pos) {
        entityData.set(HOOKED, Optional.ofNullable(pos));
        wasLoose = false;
        if (pos != null && !level().isClientSide) {
            Vec3 to = hookedTop().subtract(position()); // the boom points at it
            if (to.horizontalDistance() > 0.3) {
                setYRot((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
            }
        }
    }

    public boolean isPulled() {
        return entityData.get(PULLER) >= 0;
    }

    public boolean isPulledBy(Player player) {
        return entityData.get(PULLER) == player.getId();
    }

    /** Whether there is nothing on the hook and nothing about to be. */
    public boolean isFree() {
        return !isRemoved() && engine().isEmpty() && hooked() == null;
    }

    /** How high the boom is: 0 to 1. */
    public float lift(float partialTick) {
        return Mth.lerp(partialTick, liftBefore, lift);
    }

    private float liftWanted() {
        return entityData.get(LOWERING) ? LOW : hooked() != null ? CraneShape.HOLDS : engine().isEmpty() ? IDLE : HIGH;
    }

    public CraneShape shape(float partialTick) {
        return shapeBefore.mix(shape, partialTick);
    }

    private CraneShape shapeWanted() {
        if (engine().getItem() instanceof EngineItem item) {
            return CraneShape.carrying(EngineGeometry.of(item.spec()));
        }
        EngineCore core = hooked() == null ? null : core(hooked());
        if (core == null) {
            return CraneShape.SMALL;
        }
        Vec3 top = hookedTop().subtract(position());
        return CraneShape.holding(EngineGeometry.of(core.spec), top.horizontalDistance(), top.y);
    }

    /** Where the chain is fixed to the engine that it holds in its place; the crane's own place if there is none. */
    public Vec3 hookedTop() {
        BlockPos pos = hooked();
        if (pos == null || !(level().getBlockEntity(pos) instanceof EngineHost host)) {
            return position();
        }
        // the engine's middle is behind its block
        EngineGeometry size = EngineGeometry.of(host.core().spec);
        double back = host.facing().getAxis().isVertical() ? 0 : (size.front() + size.rear()) / 2 - 0.5;
        return Surroundings.toWorld(level(), Vec3.atCenterOf(pos).relative(host.facing(), -back)).add(0, size.above(host.facing()), 0);
    }

    /** Which way the engine that it holds in its place points, in the world. */
    public Vec3 hookedFacing() {
        BlockPos pos = hooked();
        return pos == null || !(level().getBlockEntity(pos) instanceof EngineHost host) ? Vec3.ZERO
            : Surroundings.directionToWorld(level(), Vec3.atCenterOf(pos), Vec3.atLowerCornerOf(host.facing().getNormal()));
    }

    /** What it holds in its place; null if that is nothing. */
    @Nullable
    public EngineSpec hookedSpec() {
        EngineCore core = hooked() == null ? null : core(hooked());
        return core == null ? null : core.spec;
    }

    /** By how much it slows down whoever pulls it. */
    double drag() {
        return 0.15 + Math.min(0.35, engine().isEmpty() ? 0 : 0.05 + Lifting.massKg(engine()) / 25000);
    }

    /** The crane whose handle this player has. */
    @Nullable
    public static EngineCrane pulledBy(Player player) {
        List<EngineCrane> near = player.level().getEntitiesOfClass(EngineCrane.class, player.getBoundingBox().inflate(SLIPS + 2), c -> c.isPulledBy(player));
        return near.isEmpty() ? null : near.getFirst();
    }

    /** The nearest crane with an empty hook that gets to this place, which may be on a craft. */
    @Nullable
    public static EngineCrane freeNear(Level level, BlockPos pos) {
        Vec3 at = Surroundings.toWorld(level, Vec3.atCenterOf(pos));
        return level.getEntitiesOfClass(EngineCrane.class, AABB.ofSize(at, 2 * REACH, 2 * UP, 2 * REACH), c -> c.isFree() && c.reaches(at)).stream()
            .min(Comparator.comparingDouble(c -> c.distanceToSqr(at))).orElse(null);
    }

    public boolean reaches(Vec3 world) {
        double x = world.x - getX(), y = world.y - getY(), z = world.z - getZ();
        return x * x + z * z <= REACH * REACH && y >= -DOWN && y <= UP;
    }

    private boolean reaches(BlockPos pos) {
        return reaches(Surroundings.toWorld(level(), Vec3.atCenterOf(pos)));
    }

    /** The hook, for the assembly table to hang an engine on or take one from. */
    public Hand hook() {
        return new Hook();
    }

    /** A hand that nothing is too heavy for. */
    public final class Hook implements Hand {
        @Override
        public ItemStack get() {
            return engine();
        }

        @Override
        public void set(ItemStack stack) {
            if (engine().isEmpty() && !stack.isEmpty()) {
                lift = liftBefore = LOW;
                sound(SoundEvents.CHAIN_PLACE, 0.7f);
            }
            setEngine(stack);
        }
    }

    // ------------------------------------------------------------------ the handle

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof EngineItem) {
            if (isFree()) {
                hook().set(held);
                held.consume(1, player);
            } else {
                Bolting.tell(player, "hook_taken");
            }
        } else if (hooked() != null) {
            unhook(player);
        } else if (player.isSecondaryUseActive() && !engine().isEmpty() && target == null && !Lifting.isTooHeavyFor(player, engine())) {
            ItemHandlerHelper.giveItemToPlayer(player, engine());
            setEngine(ItemStack.EMPTY);
        } else if (!player.isSecondaryUseActive() && !isPulled() && pulledBy(player) == null) {
            pull(player);
        }
        return InteractionResult.CONSUME;
    }

    /** Gives somebody the handle; null: nobody has it. */
    public void pull(@Nullable Player player) {
        puller = player;
        entityData.set(PULLER, player == null ? -1 : player.getId());
        if (player != null) {
            sound(SoundEvents.CHAIN_STEP, 1);
            Bolting.tell(player, "crane_taken");
        }
    }

    /** Takes the chain off the engine it holds, if that is bolted; takes it back up, if it is not at all. */
    private void unhook(Player player) {
        EngineCore core = core(hooked());
        int work = core == null ? 0 : core.mount.work();
        if (core == null || core.mount.holds()) {
            release();
            Bolting.tell(player, "unhooked");
        } else if (work == 0) {
            lift(player, hooked());
        } else {
            Bolting.tell(player, !core.mount.isBolted() ? "chain_stays" : core.mount.isOnLooseStand() ? "stand_loose" : "base_gone");
        }
    }

    private void release() {
        EngineCore core = hooked() == null ? null : core(hooked());
        if (core != null) {
            core.mount.letGo();
        }
        hookOn(null);
        sound(SoundEvents.CHAIN_BREAK, 1.1f);
    }

    @Nullable
    private EngineCore core(BlockPos pos) {
        return level().getBlockEntity(pos) instanceof EngineHost host ? host.core() : null;
    }

    // ------------------------------------------------------------------ the hook

    /** With the handle in the hand, a right click on a block is for the crane. */
    static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        EngineCrane crane = player.isSpectator() || player.isShiftKeyDown() ? null : pulledBy(player);
        Job job = crane == null ? Job.NOTHING : crane.jobAt(event.getHitVec());
        if (job != Job.NOTHING) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
            if (!event.getLevel().isClientSide) {
                crane.start(job, player, event.getHitVec());
            }
        }
    }

    /** What a right click there means; the same on both sides. */
    public Job jobAt(BlockHitResult hit) {
        if (hooked() != null) {
            return Job.NOTHING;
        }
        if (entityData.get(LOWERING)) {
            return Job.WAIT;
        }
        BlockPos pos = hit.getBlockPos();
        AssemblyTableBlockEntity table = AssemblyTableBlock.table(level(), pos);
        if (!engine().isEmpty()) {
            return table != null ? Job.PUT_ON_TABLE : Job.PUT_DOWN;
        }
        if (table != null) {
            return table.isFinished() ? Job.TAKE_FROM_TABLE : Job.NOTHING;
        }
        EngineCore core = core(pos);
        if (core != null) {
            return core.mount.work() == 0 || !Config.BOLTS.get() ? Job.LIFT : Job.HOOK_ON;
        }
        return lying(hit) == null ? Job.NOTHING : Job.PICK_UP;
    }

    /** An engine that lies on the ground there as an item. */
    @Nullable
    private ItemEntity lying(BlockHitResult hit) {
        Vec3 at = Surroundings.toWorld(level(), hit.getLocation());
        return level().getEntitiesOfClass(ItemEntity.class, AABB.ofSize(at, 3, 3, 3), e -> e.getItem().getItem() instanceof EngineItem).stream()
            .min(Comparator.comparingDouble(e -> e.distanceToSqr(at))).orElse(null);
    }

    /** On the server: does it, if the hook gets there. */
    public void start(Job job, Player player, BlockHitResult hit) {
        BlockPos pos = hit.getBlockPos();
        if (job == Job.NOTHING || job == Job.WAIT) {
            return;
        }
        if (!reaches(pos)) {
            Bolting.tell(player, "crane_reach");
            return;
        }
        switch (job) {
            case PUT_DOWN -> lower(player, hit);
            case PUT_ON_TABLE -> {
                AssemblyTableBlockEntity table = AssemblyTableBlock.table(level(), pos);
                if (table == null || !table.load(hook())) {
                    Bolting.tell(player, "table_taken");
                } else {
                    sound(SoundEvents.CHAIN_PLACE, 0.8f);
                }
            }
            case TAKE_FROM_TABLE -> {
                AssemblyTableBlockEntity table = AssemblyTableBlock.table(level(), pos);
                if (table != null) {
                    table.take(hook(), player);
                }
            }
            case LIFT -> lift(player, pos);
            case HOOK_ON -> {
                hookOn(pos);
                pull(null);
                sound(SoundEvents.CHAIN_PLACE, 0.8f);
                Bolting.tell(player, "hooked_on");
            }
            case PICK_UP -> {
                ItemEntity lying = lying(hit);
                if (lying != null) {
                    ItemStack rest = lying.getItem().copy();
                    hook().set(rest.split(1));
                    if (rest.isEmpty()) {
                        lying.discard();
                    } else {
                        lying.setItem(rest);
                    }
                }
            }
        }
    }

    /** Takes up an engine that is not bolted. */
    private void lift(Player player, BlockPos pos) {
        EngineCore core = core(pos);
        if (core == null) {
            return;
        }
        if (core.sim.isLit()) {
            Bolting.tell(player, "stop_first");
            return;
        }
        ItemStack stack = core.asItem();
        level().removeBlock(pos, false);
        hookOn(null);
        setEngine(ItemStack.EMPTY);
        hook().set(stack);
    }

    private void lower(Player player, BlockHitResult hit) {
        BlockPlaceContext context = new BlockPlaceContext(level(), player, InteractionHand.MAIN_HAND, engine(), hit);
        if (!context.canPlace() || !(engine().getItem() instanceof EngineItem item)) {
            Bolting.tell(player, "crane_blocked");
            return;
        }
        if (!reaches(context.getClickedPos())) {
            Bolting.tell(player, "crane_reach");
            return;
        }
        target = new Target(player, hit, item.facing(context));
        entityData.set(LOWERING, true);
        sound(SoundEvents.CHAIN_STEP, 0.6f);
    }

    /** The engine is down: from now on it is a block, which the chain holds until it is bolted. */
    private void setDown() {
        Target to = target;
        target = null;
        entityData.set(LOWERING, false);
        ItemStack stack = engine().copy();
        BlockPos at = to.by.isRemoved() || !reaches(to.hit.getBlockPos()) ? null
            : ((EngineItem) stack.getItem()).lower(new UseOnContext(level(), to.by, InteractionHand.MAIN_HAND, stack, to.hit), to.facing);
        EngineCore core = at == null ? null : core(at);
        if (core == null) {
            Bolting.tell(to.by, "crane_blocked");
            return;
        }
        setEngine(ItemStack.EMPTY);
        if (!core.mount.holds()) {
            hookOn(at);
            pull(null);
            core.mount.holdByCrane();
            Bolting.tell(to.by, "bolt_it", core.mount.bolts());
        }
    }

    // ------------------------------------------------------------------ each tick

    @Override
    public void tick() {
        super.tick();
        if (getHurtTime() > 0) {
            setHurtTime(getHurtTime() - 1);
        }
        if (getDamage() > 0) {
            setDamage(getDamage() - 1);
        }
        liftBefore = lift;
        lift = Mth.approach(lift, liftWanted(), LIFT_SPEED);
        if (level().isClientSide) {
            if (lerpSteps > 0) {
                lerpPositionAndRotationStep(lerpSteps--, lerpX, lerpY, lerpZ, lerpYRot, 0);
            }
            shapeBefore = shape;
            shape = shape.towards(shapeWanted(), SLIDE_SPEED);
            return;
        }
        if (target != null) {
            if (tickCount % 8 == 0) {
                sound(SoundEvents.CHAIN_STEP, 0.6f);
            }
            if (lift <= LOW) {
                setDown();
            }
        }
        if (hooked() != null) {
            hold();
        }
        roll();
    }

    /** Holds the engine that hangs on the chain; lets go of it by itself once it is bolted. */
    private void hold() {
        EngineCore core = core(hooked());
        if (tickCount < 60 && (core == null || !reachesFurther(hooked()))) {
            return; // the craft that the engine is on may take a moment to load
        }
        if (core == null || !reachesFurther(hooked())) {
            release();
            return;
        }
        core.mount.holdByCrane();
        if (!core.mount.holds()) {
            wasLoose = true;
        } else if (wasLoose) {
            release();
            Player near = level().getNearestPlayer(this, 8);
            if (near != null) {
                Bolting.tell(near, "bolted_unhooked");
            }
        }
    }

    private boolean reachesFurther(BlockPos pos) {
        return Surroundings.toWorld(level(), Vec3.atCenterOf(pos)).distanceTo(position()) <= REACH + 4;
    }

    private void roll() {
        Vec3 v = getDeltaMovement();
        double x = 0, z = 0;
        if (puller != null) {
            if (hooked() != null || puller.isRemoved() || !puller.isAlive() || puller.isSpectator() || puller.isShiftKeyDown() || puller.isPassenger()
                || puller.level() != level() || puller.distanceTo(this) > SLIPS) {
                pull(null);
            } else {
                // in front of whoever pushes it, and out of the way of what they look at
                Vec3 to = puller.position().add(Vec3.directionFromRotation(0, puller.getYRot() + ASIDE).scale(BESIDE)).subtract(position());
                double far = to.horizontalDistance();
                if (far > 0.15) {
                    double by = Math.min(0.5, far * 0.4) / far;
                    x = to.x * by;
                    z = to.z * by;
                }
                setYRot(getYRot() + Mth.clamp(Mth.wrapDegrees(puller.getYRot() - getYRot()) * 0.25f, -12, 12));
            }
        }
        applyGravity();
        double fall = onGround() && x == 0 && z == 0 && v.y > -0.1 ? getDeltaMovement().y : getDeltaMovement().y * 0.98;
        setDeltaMovement(x, fall, z);
        move(MoverType.SELF, getDeltaMovement());
        if ((x != 0 || z != 0) && onGround() && tickCount % 12 == 0) {
            sound(AllSoundEvents.WRENCH_ROTATE.getMainEvent(), 0.5f, 0.12f);
        }
    }

    private void sound(SoundEvent sound, float pitch) {
        sound(sound, pitch, 0.8f);
    }

    private void sound(SoundEvent sound, float pitch, float volume) {
        level().playSound(null, getX(), getY() + 1, getZ(), sound, getSoundSource(), volume, pitch);
    }

    // ------------------------------------------------------------------ as an entity

    @Override
    protected double getDefaultGravity() {
        return 0.04;
    }

    @Override
    public float maxUpStep() {
        return 1.05f;
    }

    /** Not in the way of its own handle: whoever has it points past the crane. */
    @Override
    public boolean isPickable() {
        return !isRemoved() && !isPulled();
    }

    @Override
    protected MovementEmission getMovementEmission() {
        return MovementEmission.NONE;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        lerpX = x;
        lerpY = y;
        lerpZ = z;
        lerpYRot = yRot;
        lerpSteps = steps;
    }

    @Override
    public double lerpTargetX() {
        return lerpSteps > 0 ? lerpX : getX();
    }

    @Override
    public double lerpTargetY() {
        return lerpSteps > 0 ? lerpY : getY();
    }

    @Override
    public double lerpTargetZ() {
        return lerpSteps > 0 ? lerpZ : getZ();
    }

    @Override
    public float lerpTargetYRot() {
        return lerpSteps > 0 ? (float) lerpYRot : getYRot();
    }

    /** Big engines stick out of its own box, and so does the chain. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(engine().isEmpty() && hooked() == null ? 1.5 : 6);
    }

    @Override
    protected Item getDropItem() {
        return ModRegistry.ENGINE_CRANE_ITEM.get();
    }

    @Override
    public ItemStack getPickResult() {
        return ModRegistry.ENGINE_CRANE_ITEM.toStack();
    }

    /** What hangs on it is not lost with it. */
    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide && reason.shouldDestroy() && !isRemoved()) {
            if (!engine().isEmpty()) {
                spawnAtLocation(engine(), 0.5f);
                setEngine(ItemStack.EMPTY);
            }
            if (hooked() != null) {
                release();
            }
        }
        super.remove(reason);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (!engine().isEmpty()) {
            tag.put("Engine", engine().save(registryAccess()));
        }
        if (hooked() != null) {
            tag.put("Hooked", NbtUtils.writeBlockPos(hooked()));
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setEngine(ItemStack.parseOptional(registryAccess(), tag.getCompound("Engine")));
        entityData.set(HOOKED, NbtUtils.readBlockPos(tag, "Hooked"));
        lift = liftBefore = liftWanted();
    }
}
