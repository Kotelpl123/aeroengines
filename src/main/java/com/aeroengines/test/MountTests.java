package com.aeroengines.test;

import com.aeroengines.AeroEngines;
import com.aeroengines.EngineWear;
import com.aeroengines.ModRegistry;
import com.aeroengines.assembly.AssemblyTableBlockEntity;
import com.aeroengines.assembly.Hand;
import com.aeroengines.assembly.Tool;
import com.aeroengines.block.EngineCore;
import com.aeroengines.block.EngineGeometry;
import com.aeroengines.block.EngineHost;
import com.aeroengines.item.EngineItem;
import com.aeroengines.mount.CraneShape;
import com.aeroengines.mount.EngineCrane;
import com.aeroengines.mount.EngineCrane.Job;
import com.aeroengines.mount.EngineMount;
import com.aeroengines.mount.EngineStandBlock;
import com.aeroengines.mount.FallingEngine;
import com.aeroengines.mount.Lifting;
import com.aeroengines.sim.EngineSim;
import com.aeroengines.sim.EngineSpec;
import com.simibubi.create.AllItems;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;

/** What engines weigh, the crane that lifts them, and the bolts and stands that hold them; not in the jar. */
@GameTestHolder(AeroEngines.MODID)
@PrefixGameTestTemplate(false)
public class MountTests {
    private static final String EMPTY = "empty", BATCH = "mount";
    private static final BlockPos MIDDLE = new BlockPos(5, 2, 5);

    // ------------------------------------------------------------------ helpers

    private static ItemStack engine(EngineSpec spec) {
        return ModRegistry.ENGINES.get(spec).toStack();
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x <= 10; x++) {
            for (int z = 0; z <= 10; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }

    private static Player player(GameTestHelper helper, GameType mode) {
        Player player = helper.makeMockPlayer(mode);
        player.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(5, 2, 2))));
        player.setYRot(0); // south
        player.getInventory().clearContent();
        player.getAbilities().instabuild = mode == GameType.CREATIVE;
        return player;
    }

    private static BlockHitResult hit(GameTestHelper helper, BlockPos block, Direction side) {
        BlockPos pos = helper.absolutePos(block);
        return new BlockHitResult(Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(side.getNormal()).scale(0.5)), side, pos, false);
    }

    /** Puts something down as a player does; whether that worked. */
    private static boolean put(GameTestHelper helper, Player player, ItemStack stack, BlockPos on, Direction side) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit(helper, on, side))).consumesAction();
    }

    private static void click(GameTestHelper helper, Player player, ItemStack stack, BlockPos at) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        helper.getBlockState(at).useItemOn(stack, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit(helper, at, Direction.UP));
    }

    private static ItemStack tool(Tool tool) {
        return ModRegistry.TOOLS.get(tool).toStack();
    }

    private static EngineCore core(GameTestHelper helper, BlockPos at) {
        return helper.getLevel().getBlockEntity(helper.absolutePos(at)) instanceof EngineHost host ? host.core() : null;
    }

    /** Bolts of an engine or a stand, all at once. */
    private static void bolt(GameTestHelper helper, BlockPos at) {
        click(helper, player(helper, GameType.CREATIVE), tool(Tool.ENGINE_SPANNER), at);
    }

    private static EngineCrane crane(GameTestHelper helper, double x, double y, double z) {
        EngineCrane crane = new EngineCrane(ModRegistry.ENGINE_CRANE.get(), helper.getLevel());
        Vec3 at = helper.absoluteVec(new Vec3(x, y, z));
        crane.moveTo(at.x, at.y, at.z, 0, 0);
        helper.getLevel().addFreshEntity(crane);
        return crane;
    }

    private static <E extends Entity> List<E> near(GameTestHelper helper, Class<E> kind) {
        return helper.getLevel().getEntitiesOfClass(kind, new AABB(helper.absolutePos(new BlockPos(5, 5, 5))).inflate(7));
    }

    private static int dropped(GameTestHelper helper, Item item) {
        return near(helper, ItemEntity.class).stream().map(ItemEntity::getItem).filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    // ------------------------------------------------------------------ pointing at it

    /** What somebody finds who points at that place of the block from the north. */
    private static BlockPos pointedAt(GameTestHelper helper, BlockPos block, double x, double y) {
        Vec3 to = Vec3.atLowerCornerOf(helper.absolutePos(block)).add(x, y, 1.1);
        return helper.getLevel().clip(new ClipContext(to.add(0, 0, -3), to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, CollisionContext.empty())).getBlockPos();
    }

    /** The bolts are on the plate, beside a small engine: pointing at one of them is pointing at the engine. */
    @GameTest(template = EMPTY, timeoutTicks = 20, batch = BATCH)
    public static void boltsOnThePlateCanBePointedAt(GameTestHelper helper) {
        BlockPos wall = MIDDLE.south();
        helper.setBlock(wall, Blocks.STONE);
        Player player = player(helper, GameType.SURVIVAL);
        helper.assertTrue(put(helper, player, engine(EngineSpec.ELECTRIC), wall, Direction.NORTH), "the electric engine does not go on the wall");
        BlockPos engine = helper.absolutePos(MIDDLE), stone = helper.absolutePos(wall);
        helper.assertTrue(pointedAt(helper, MIDDLE, 0.86, 0.83).equals(stone), "there is a plate before there are bolts");
        click(helper, player, ModRegistry.ENGINE_BOLT.toStack(), MIDDLE);
        for (double x : new double[]{0.14, 0.86}) {
            for (double y : new double[]{0.17, 0.83}) {
                helper.assertTrue(pointedAt(helper, MIDDLE, x, y).equals(engine), "the bolt at " + x + ", " + y + " cannot be pointed at");
            }
        }
        VoxelShape solid = helper.getBlockState(MIDDLE).getCollisionShape(helper.getLevel(), engine);
        helper.assertTrue(solid.bounds().maxX < 0.9, "the plate is in the way of players");
        helper.succeed();
    }

    // ------------------------------------------------------------------ weight

    /** An engine that takes clearly less room than another is never the heavier one. */
    @GameTest(template = EMPTY, timeoutTicks = 20, batch = BATCH)
    public static void smallerEnginesAreLighter(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (EngineSpec small : EngineSpec.ALL) {
            for (EngineSpec big : EngineSpec.ALL) {
                if (EngineGeometry.of(small).volume() * 1.5 <= EngineGeometry.of(big).volume() && small.massKg >= big.massKg) {
                    wrong.add(small.id + " " + small.massKg + " kg, but " + big.id + " " + big.massKg);
                }
            }
        }
        helper.assertTrue(wrong.isEmpty(), wrong.toString());
        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 20, batch = BATCH)
    public static void heavyEnginesAreNotForHands(GameTestHelper helper) {
        floor(helper);
        for (GameType mode : new GameType[]{GameType.SURVIVAL, GameType.CREATIVE}) {
            Player player = player(helper, mode);
            ItemStack heavy = engine(EngineSpec.V12), light = engine(EngineSpec.ELECTRIC);
            helper.assertTrue(!put(helper, player, heavy, MIDDLE.below(), Direction.UP) && heavy.getCount() == 1 && core(helper, MIDDLE) == null, mode + ": a V12 put down by hand");
            helper.assertTrue(put(helper, player, light, MIDDLE.below(), Direction.UP) && core(helper, MIDDLE) != null, mode + ": the electric motor cannot be put down");
            helper.setBlock(MIDDLE, Blocks.AIR);
        }
        Player player = player(helper, GameType.SURVIVAL);
        for (EngineSpec spec : EngineSpec.ALL) {
            Vec3 at = player.position();
            ItemEntity lying = new ItemEntity(helper.getLevel(), at.x, at.y, at.z, engine(spec));
            lying.setNoPickUpDelay();
            helper.getLevel().addFreshEntity(lying);
            lying.playerTouch(player);
            helper.assertTrue(lying.isRemoved() == spec.massKg <= 100 && player.getInventory().hasAnyMatching(s -> !s.isEmpty()) == spec.massKg <= 100, spec.id + " of " + spec.massKg + " kg, picked up: " + lying.isRemoved());
            lying.discard();
            player.getInventory().clearContent();
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 20, batch = BATCH)
    public static void carriedEnginesSlowDown(GameTestHelper helper) {
        Player player = player(helper, GameType.SURVIVAL);
        double free = player.getAttributeValue(Attributes.MOVEMENT_SPEED), before = free;
        for (int i = 1; i <= 12; i++) {
            player.getInventory().setItem(i, engine(EngineSpec.ION));
            Lifting.slowDown(player);
            double now = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
            helper.assertTrue(i > 2 ? now <= before && now > 0.09 * free : now < before, i + " engines: " + now + " after " + before);
            before = now;
        }
        player.getInventory().clearContent();
        Lifting.slowDown(player);
        helper.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) == free, "still slow with nothing");
        helper.succeed();
    }

    // ------------------------------------------------------------------ bolts

    @GameTest(template = EMPTY, timeoutTicks = 20, batch = BATCH)
    public static void boltsGoInAndComeOut(GameTestHelper helper) {
        floor(helper);
        Player player = player(helper, GameType.SURVIVAL);
        put(helper, player, engine(EngineSpec.ELECTRIC), MIDDLE.below(), Direction.UP);
        EngineMount mount = core(helper, MIDDLE).mount;
        helper.assertTrue(mount.work() == 0 && !mount.holds() && mount.bolts() == 4 && mount.hasBase(), "new: " + mount.work());
        ItemStack bolts = ModRegistry.ENGINE_BOLT.toStack(10);
        ItemStack spanner = tool(Tool.ENGINE_SPANNER);
        for (int i = 0; i < 3; i++) {
            click(helper, player, bolts, MIDDLE);
        }
        click(helper, player, spanner, MIDDLE);
        helper.assertTrue(mount.work() == 3 && mount.side() == Direction.DOWN, "tightened with a bolt missing: " + mount.work() + " " + mount.side());
        for (int i = 0; i < 3; i++) {
            click(helper, player, bolts, MIDDLE);
        }
        helper.assertTrue(mount.work() == 4 && bolts.getCount() == 6 && !mount.holds(), "all in: " + mount.work() + ", left " + bolts.getCount());
        for (int i = 0; i < 4; i++) {
            helper.assertFalse(mount.isBolted(), "tight after " + i);
            click(helper, player, spanner, MIDDLE);
        }
        helper.assertTrue(mount.isBolted() && mount.holds(), "not tight");
        // Create's wrench neither turns it nor takes it away
        ItemStack wrench = AllItems.WRENCH.asStack();
        for (boolean sneaking : new boolean[]{false, true}) {
            Direction before = helper.getBlockState(MIDDLE).getValue(BlockStateProperties.FACING);
            player.setShiftKeyDown(sneaking);
            player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
            wrench.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit(helper, MIDDLE, Direction.UP)));
            helper.assertTrue(core(helper, MIDDLE) != null && helper.getBlockState(MIDDLE).getValue(BlockStateProperties.FACING) == before, "the wrench moved it, sneaking: " + sneaking);
        }
        // mined: the bolts come along
        var drops = Block.getDrops(helper.getBlockState(MIDDLE), helper.getLevel(), helper.absolutePos(MIDDLE), helper.getBlockEntity(MIDDLE));
        helper.assertTrue(drops.size() == 2 && drops.stream().anyMatch(s -> s.is(ModRegistry.ENGINE_BOLT.get()) && s.getCount() == 4), "drops " + drops);
        // out again, two at a time
        player.getInventory().clearContent();
        for (int i = 0; i < 4; i++) {
            helper.assertTrue(mount.work() == 8 - 2 * i, "loosened to " + mount.work());
            click(helper, player, tool(Tool.IMPACT_DRIVER), MIDDLE);
        }
        helper.assertTrue(mount.work() == 0 && mount.side() == null && player.getInventory().countItem(ModRegistry.ENGINE_BOLT.get()) == 4, "back: " + player.getInventory().countItem(ModRegistry.ENGINE_BOLT.get()));
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        wrench.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit(helper, MIDDLE, Direction.UP)));
        helper.assertTrue(core(helper, MIDDLE) == null, "the wrench does not take a loose light one");
        helper.succeed();
    }

    /** With the spanner in one hand and bolts in the other nothing has to be swapped. */
    @GameTest(template = EMPTY, timeoutTicks = 20, batch = BATCH)
    public static void bothHandsBolt(GameTestHelper helper) {
        floor(helper);
        Player player = player(helper, GameType.SURVIVAL);
        put(helper, player, engine(EngineSpec.WANKEL), MIDDLE.below(), Direction.UP);
        EngineMount mount = core(helper, MIDDLE).mount;
        player.setItemInHand(InteractionHand.MAIN_HAND, tool(Tool.TORQUE_WRENCH));
        player.setItemInHand(InteractionHand.OFF_HAND, ModRegistry.ENGINE_BOLT.toStack(4));
        for (int i = 0; i < 8; i++) {
            for (InteractionHand hand : InteractionHand.values()) { // as the game does it: the other hand if this one passes
                var result = helper.getBlockState(MIDDLE).useItemOn(player.getItemInHand(hand), helper.getLevel(), player, hand, hit(helper, MIDDLE, Direction.UP));
                if (result.consumesAction()) {
                    break;
                }
            }
        }
        helper.assertTrue(mount.isBolted() && player.getOffhandItem().isEmpty(), "at " + mount.work() + ", " + player.getOffhandItem());
        helper.succeed();
    }

    /** Shafts, intakes and nozzles stay free; anything else beside it that is solid will do, but not another engine. */
    @GameTest(template = EMPTY, timeoutTicks = 20, batch = BATCH)
    public static void boltsGoWhereTheyShould(GameTestHelper helper) {
        for (EngineSpec spec : EngineSpec.ALL) {
            for (Direction facing : new Direction[]{Direction.NORTH, Direction.UP}) {
                helper.setBlock(MIDDLE, ModRegistry.ENGINES.get(spec).get().defaultBlockState().setValue(BlockStateProperties.FACING, facing));
                EngineMount mount = core(helper, MIDDLE).mount;
                boolean front = mount.canBoltOn(facing), rear = mount.canBoltOn(facing.getOpposite());
                boolean wanted = switch (spec.family) {
                    case PISTON, TURBOSHAFT, ELECTRIC -> !front && rear;
                    case JET, PULSEJET, RAMJET -> !front && !rear;
                    case ROCKET, SOLID, ION -> front && !rear;
                };
                helper.assertTrue(wanted, spec.id + ": front " + front + ", rear " + rear);
                for (Direction side : Direction.values()) {
                    helper.assertTrue(side.getAxis() == facing.getAxis() || mount.canBoltOn(side), spec.id + " not on " + side);
                    helper.assertTrue(mount.base(side) == EngineMount.Base.NOTHING, spec.id + " bolted to air");
                }
                helper.assertFalse(mount.hasBase(), spec.id + " has something to hold on to");
                helper.setBlock(MIDDLE, Blocks.AIR);
            }
        }
        helper.setBlock(MIDDLE, ModRegistry.ENGINES.get(EngineSpec.ELECTRIC).get().defaultBlockState());
        EngineMount mount = core(helper, MIDDLE).mount;
        helper.setBlock(MIDDLE.below(), ModRegistry.ENGINES.get(EngineSpec.BOXER).get().defaultBlockState());
        helper.assertFalse(mount.hasBase(), "bolted to another engine");
        helper.setBlock(MIDDLE.below(), Blocks.STONE);
        helper.assertTrue(mount.base(Direction.DOWN) == EngineMount.Base.FIRM, "not on stone");
        helper.succeed();
    }

    /** Whatever they are put on, and however the player looks at it: only a rocket on its nozzle cannot be bolted there. */
    @GameTest(template = EMPTY, timeoutTicks = 20, batch = BATCH)
    public static void enginesArePutDownSoThatTheyCanBeBolted(GameTestHelper helper) {
        helper.setBlock(MIDDLE, Blocks.STONE);
        Player player = player(helper, GameType.SURVIVAL);
        for (EngineSpec spec : EngineSpec.ALL) {
            ItemStack stack = engine(spec);
            for (Direction side : Direction.values()) {
                for (int turn : new int[]{-25, 0, 25}) {
                    Direction look = side.getOpposite();
                    player.setYRot((look.getAxis().isHorizontal() ? look.toYRot() : 0) + turn);
                    player.setYHeadRot(player.getYRot());
                    player.setXRot(look == Direction.DOWN ? 70 : look == Direction.UP ? -70 : 10);
                    Direction facing = ((EngineItem) stack.getItem()).facing(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack, hit(helper, MIDDLE, side)));
                    boolean upright = facing == Direction.UP && look == Direction.DOWN && (spec.usesOxidizer() || spec.family == EngineSpec.Family.SOLID);
                    helper.assertTrue(upright || EngineMount.canBoltOn(spec, facing, look), spec.id + " on the " + side + " side points " + facing);
                }
            }
        }
        helper.succeed();
    }

    /** Engines from before there were bolts stay where they are, and what has been bolted on is saved. */
    @GameTest(template = EMPTY, timeoutTicks = 60, batch = BATCH)
    public static void olderWorldsKeepTheirEngines(GameTestHelper helper) {
        helper.setBlock(MIDDLE, ModRegistry.ENGINES.get(EngineSpec.V12).get().defaultBlockState());
        var registries = helper.getLevel().registryAccess();
        BlockEntity be = helper.getBlockEntity(MIDDLE);
        CompoundTag tag = be.saveWithoutMetadata(registries);
        helper.assertTrue(tag.getCompound(AeroEngines.MODID).contains("Bolts"), "not saved: " + tag);
        tag.getCompound(AeroEngines.MODID).remove("Bolts");
        tag.getCompound(AeroEngines.MODID).remove("BoltedTo");
        EngineMount mount = core(helper, MIDDLE).mount;
        mount.setWork(0);
        be.loadWithComponents(tag, registries);
        helper.assertTrue(mount.isBolted() && mount.holds() && mount.side() == null, "an old one is loose");
        // one of today's
        helper.setBlock(MIDDLE.below(), Blocks.STONE);
        mount.placed(Direction.DOWN);
        mount.setWork(5);
        tag = be.saveWithoutMetadata(registries);
        mount.setWork(0);
        be.loadWithComponents(tag, registries);
        helper.assertTrue(mount.work() == 5 && mount.side() == Direction.DOWN && !mount.isBolted(), "loaded as " + mount.work() + " " + mount.side());
        be.loadWithComponents(oldTag(tag), registries);
        helper.setBlock(MIDDLE.below(), Blocks.AIR);
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(core(helper, MIDDLE) != null, "an old engine fell out of the sky");
            helper.succeed();
        });
    }

    private static CompoundTag oldTag(CompoundTag tag) {
        CompoundTag old = tag.copy();
        old.getCompound(AeroEngines.MODID).remove("Bolts");
        old.getCompound(AeroEngines.MODID).remove("BoltedTo");
        return old;
    }

    // ------------------------------------------------------------------ coming off

    /** From a wall onto the floor below: it is a loose block again, with what was in it, and the worse for the fall. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = BATCH)
    public static void looseEngineFallsOffTheWall(GameTestHelper helper) {
        floor(helper);
        BlockPos wall = new BlockPos(5, 8, 7), at = wall.north();
        helper.setBlock(wall, Blocks.STONE);
        Player player = player(helper, GameType.SURVIVAL);
        ItemStack stack = engine(EngineSpec.ELECTRIC);
        stack.set(ModRegistry.WEAR.get(), EngineWear.of(0.9, 0.5, 0));
        helper.assertTrue(put(helper, player, stack, wall, Direction.NORTH), "not placed");
        ItemStack bolts = ModRegistry.ENGINE_BOLT.toStack(2);
        click(helper, player, bolts, at);
        click(helper, player, bolts, at);
        helper.startSequence().thenIdle(60).thenExecute(() -> {
            helper.assertTrue(core(helper, at) != null, "hands do not hold it");
            core(helper, at).mount.letGo();
        }).thenWaitUntil(() -> helper.assertTrue(core(helper, at) == null, "still on the wall")).thenWaitUntil(() -> {
            EngineCore core = core(helper, new BlockPos(5, 2, 6));
            helper.assertTrue(core != null, "not on the floor yet: " + near(helper, FallingEngine.class));
            helper.assertTrue(core.mount.work() == 0 && core.sim.condition < 0.8 && core.sim.condition > 0.3, "landed with " + core.mount.work() + " bolts, condition " + core.sim.condition);
            helper.assertTrue(dropped(helper, ModRegistry.ENGINE_BOLT.get()) == 2 && dropped(helper, stack.getItem()) == 0 && dropped(helper, engine(EngineSpec.ELECTRIC).getItem()) == 0, "bolts: " + dropped(helper, ModRegistry.ENGINE_BOLT.get()));
        }).thenIdle(60).thenExecute(() -> helper.assertTrue(core(helper, new BlockPos(5, 2, 6)) != null, "fell again from the floor")).thenSucceed();
    }

    /** Where there is no room for a block it is an item, with all that was special about it. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = BATCH)
    public static void looseEngineLandsOnSomethingAsAnItem(GameTestHelper helper) {
        floor(helper);
        BlockPos wall = new BlockPos(5, 6, 7), at = wall.north();
        helper.setBlock(wall, Blocks.STONE);
        helper.setBlock(new BlockPos(5, 2, 6), Blocks.TORCH);
        ItemStack stack = engine(EngineSpec.WANKEL);
        stack.set(ModRegistry.WEAR.get(), EngineWear.of(0.7, 0.25, 0));
        put(helper, player(helper, GameType.SURVIVAL), stack, wall, Direction.NORTH);
        core(helper, at).mount.letGo();
        helper.succeedWhen(() -> {
            ItemStack lying = near(helper, ItemEntity.class).stream().map(ItemEntity::getItem).filter(s -> s.is(engine(EngineSpec.WANKEL).getItem())).findFirst().orElse(ItemStack.EMPTY);
            EngineWear wear = lying.get(ModRegistry.WEAR.get());
            helper.assertTrue(wear != null && wear.condition() < 0.65 && wear.starter() == 0.25f, "lies as " + lying + " " + wear);
        });
    }

    /** One that only lies there stays while it is off, and jumps off once it runs. A bolted one runs on. */
    @GameTest(template = EMPTY, timeoutTicks = 900, batch = BATCH)
    public static void runningEnginesNeedBolts(GameTestHelper helper) {
        floor(helper);
        BlockPos loose = new BlockPos(2, 2, 5), tight = new BlockPos(8, 2, 5);
        for (BlockPos at : new BlockPos[]{loose, tight}) {
            put(helper, player(helper, GameType.SURVIVAL), engine(EngineSpec.SMALL_ROCKET), at.below(), Direction.UP);
            EngineCore core = core(helper, at);
            core.fuel.setFluid(new net.neoforged.neoforge.fluids.FluidStack(com.aeroengines.ModFluids.JET_FUEL.source.get(), core.spec.fuelTankMb));
            core.second.setFluid(new net.neoforged.neoforge.fluids.FluidStack(com.aeroengines.ModFluids.LIQUID_OXYGEN.source.get(), core.spec.secondTankMb));
        }
        helper.setBlock(tight, helper.getBlockState(tight).setValue(BlockStateProperties.FACING, Direction.SOUTH));
        helper.setBlock(loose, helper.getBlockState(loose).setValue(BlockStateProperties.FACING, Direction.SOUTH));
        bolt(helper, tight);
        helper.assertTrue(core(helper, tight).mount.holds() && !core(helper, loose).mount.holds(), "bolted the wrong one");
        helper.startSequence().thenIdle(100).thenExecute(() -> {
            helper.assertTrue(core(helper, loose) != null, "does not even lie still");
            for (BlockPos at : new BlockPos[]{loose, tight}) {
                helper.setBlock(at.above(), Blocks.REDSTONE_BLOCK);
            }
        }).thenWaitUntil(() -> helper.assertTrue(core(helper, loose) == null, "the loose one is still there"))
            .thenExecute(() -> helper.assertTrue(core(helper, tight) != null && core(helper, tight).sim.phase != EngineSim.Phase.OFF, "the bolted one does not run"))
            .thenIdle(40).thenExecute(() -> helper.assertTrue(core(helper, tight) != null, "the bolted one came off")).thenSucceed();
    }

    // ------------------------------------------------------------------ the stand

    @GameTest(template = EMPTY, timeoutTicks = 200, batch = BATCH)
    public static void standHasToBeBoltedToo(GameTestHelper helper) {
        floor(helper);
        Player player = player(helper, GameType.SURVIVAL);
        BlockPos at = MIDDLE.above();
        helper.assertTrue(put(helper, player, ModRegistry.ENGINE_STAND_ITEM.toStack(), MIDDLE.below(), Direction.UP) && helper.getBlockState(MIDDLE).getValue(EngineStandBlock.FACING) == Direction.UP, "no stand");
        helper.assertTrue(put(helper, player, engine(EngineSpec.ELECTRIC), MIDDLE, Direction.UP) && core(helper, at) != null, "no engine on it");
        EngineMount mount = core(helper, at).mount;
        bolt(helper, at);
        helper.assertTrue(mount.isBolted() && mount.side() == Direction.DOWN && !mount.holds() && mount.isOnLooseStand(), "a loose stand holds");
        ItemStack bolts = ModRegistry.ENGINE_BOLT.toStack(9), spanner = tool(Tool.ENGINE_SPANNER);
        for (int i = 0; i < 5; i++) {
            click(helper, player, bolts, MIDDLE);
        }
        helper.assertTrue(bolts.getCount() == 5 && !mount.holds(), "bolts left " + bolts.getCount());
        for (int i = 0; i < 4; i++) {
            click(helper, player, spanner, MIDDLE);
        }
        helper.assertTrue(EngineStandBlock.isBolted(helper.getBlockState(MIDDLE)) && mount.holds(), "a bolted stand does not hold");
        // both come down when what the stand is bolted to goes
        helper.destroyBlock(MIDDLE.below());
        helper.assertTrue(helper.getBlockState(MIDDLE).isAir() && !mount.holds(), "the stand hangs in the air");
        helper.succeedWhen(() -> {
            helper.assertTrue(core(helper, at) == null, "the engine hangs in the air");
            helper.assertTrue(dropped(helper, ModRegistry.ENGINE_STAND_ITEM.get()) == 1 && dropped(helper, ModRegistry.ENGINE_BOLT.get()) == 8, "dropped " + dropped(helper, ModRegistry.ENGINE_BOLT.get()) + " bolts");
        });
    }

    /** On a wall and under a ceiling too, where nobody holds a stand without bolts for ever. */
    @GameTest(template = EMPTY, timeoutTicks = 700, batch = BATCH)
    public static void standsOnWallsAndCeilings(GameTestHelper helper) {
        BlockPos wall = new BlockPos(5, 5, 9), ceiling = new BlockPos(2, 9, 2), other = new BlockPos(8, 5, 9);
        Player player = player(helper, GameType.SURVIVAL);
        for (BlockPos on : new BlockPos[]{wall, ceiling, other}) {
            helper.setBlock(on, Blocks.STONE);
            Direction side = on == ceiling ? Direction.DOWN : Direction.NORTH;
            helper.assertTrue(put(helper, player, ModRegistry.ENGINE_STAND_ITEM.toStack(), on, side) && helper.getBlockState(on.relative(side)).getValue(EngineStandBlock.FACING) == side, "no stand on " + side);
        }
        bolt(helper, wall.north());
        bolt(helper, ceiling.below());
        helper.assertTrue(put(helper, player, engine(EngineSpec.ELECTRIC), ceiling.below(), Direction.DOWN), "no engine under the ceiling");
        bolt(helper, ceiling.below(2));
        helper.assertTrue(core(helper, ceiling.below(2)).mount.holds() && core(helper, ceiling.below(2)).mount.side() == Direction.UP, "does not hang on the ceiling");
        helper.runAfterDelay(590, () -> helper.assertBlockPresent(ModRegistry.ENGINE_STAND.get(), other.north()));
        helper.runAfterDelay(640, () -> {
            helper.assertBlockPresent(ModRegistry.ENGINE_STAND.get(), wall.north());
            helper.assertTrue(core(helper, ceiling.below(2)) != null, "the bolted engine came down");
            helper.assertBlockPresent(Blocks.AIR, other.north());
            helper.succeed();
        });
    }

    // ------------------------------------------------------------------ the crane

    /** The whole way of a heavy engine: off the table, against a wall, bolted, unbolted, and back onto the table. */
    @GameTest(template = EMPTY, timeoutTicks = 700, batch = BATCH)
    public static void craneCarriesAHeavyEngine(GameTestHelper helper) {
        floor(helper);
        Player player = player(helper, GameType.SURVIVAL);
        BlockPos stand = new BlockPos(1, 2, 5), wall = new BlockPos(6, 4, 8), at = wall.north();
        helper.setBlock(wall, Blocks.STONE);
        helper.assertTrue(put(helper, player, ModRegistry.ASSEMBLY_TABLE.toStack(), stand.below(), Direction.UP), "no table");
        AssemblyTableBlockEntity table = helper.getBlockEntity(stand);
        ItemStack engine = engine(EngineSpec.V12);
        engine.set(ModRegistry.WEAR.get(), EngineWear.of(0.6, 0.4, 0));
        table.load(new Worker.Free(engine.copy()));
        Hand hand = new Worker.Free(ItemStack.EMPTY);
        helper.assertTrue(table.isFinished() && !table.take(hand, player) && table.isFinished() && hand.get().isEmpty(), "taken with bare hands");
        EngineCrane crane = crane(helper, 3.5, 2, 4.5);
        helper.assertTrue(EngineCrane.freeNear(helper.getLevel(), helper.absolutePos(stand)) == crane, "the crane is not seen");
        helper.assertTrue(table.take(hand, player) && hand.get().isEmpty() && ItemStack.matches(crane.engine(), engine) && table.engine() == null, "not on the hook: " + crane.engine());
        crane.interact(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(crane.isPulledBy(player) && EngineCrane.pulledBy(player) == crane && !crane.isFree(), "nobody has the handle");
        helper.startSequence().thenIdle(40).thenExecute(() -> {
            BlockHitResult hit = hit(helper, wall, Direction.NORTH);
            helper.assertTrue(crane.jobAt(hit) == Job.PUT_DOWN && player.distanceTo(crane) < 3.2, "would " + crane.jobAt(hit) + ", " + player.distanceTo(crane) + " away");
            // as from a player's click
            var event = NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, hit.getBlockPos(), hit));
            helper.assertTrue(event.isCanceled() && crane.jobAt(hit) == Job.WAIT, "the click went elsewhere");
        }).thenWaitUntil(() -> helper.assertTrue(core(helper, at) != null, "not let down yet"))
            .thenExecute(() -> {
                EngineCore core = core(helper, at);
                helper.assertTrue(core.mount.work() == 0 && core.sim.condition == 0.6f && crane.engine().isEmpty() && !crane.isPulled() && helper.absolutePos(at).equals(crane.hooked()), "down, but " + core.sim.condition + " " + crane.hooked());
            }).thenIdle(120).thenExecute(() -> {
                helper.assertTrue(core(helper, at) != null && crane.hooked() != null, "the chain does not hold it");
                ItemStack bolts = ModRegistry.ENGINE_BOLT.toStack(6);
                click(helper, player, bolts, at);
                crane.interact(player, InteractionHand.OFF_HAND);
                helper.assertTrue(core(helper, at) != null && crane.hooked() != null, "the chain came off a loose engine");
                for (int i = 0; i < 5; i++) {
                    click(helper, player, bolts, at);
                }
                for (int i = 0; i < 6; i++) {
                    click(helper, player, tool(Tool.ENGINE_SPANNER), at);
                }
                helper.assertTrue(core(helper, at).mount.holds(), "not bolted: " + core(helper, at).mount.work());
            }).thenWaitUntil(() -> helper.assertTrue(crane.isFree(), "the crane does not let go"))
            .thenIdle(60).thenExecute(() -> {
                helper.assertTrue(core(helper, at) != null, "bolted, but it came off");
                // down again: hook on, take the bolts out, lift
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                crane.interact(player, InteractionHand.MAIN_HAND);
                helper.assertTrue(crane.jobAt(hit(helper, at, Direction.NORTH)) == Job.HOOK_ON, "would " + crane.jobAt(hit(helper, at, Direction.NORTH)));
                crane.start(Job.HOOK_ON, player, hit(helper, at, Direction.NORTH));
                player.setShiftKeyDown(true);
                for (int i = 0; i < 12; i++) {
                    click(helper, player, tool(Tool.ENGINE_SPANNER), at);
                }
                player.setShiftKeyDown(false);
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                helper.assertTrue(core(helper, at).mount.work() == 0 && player.getInventory().countItem(ModRegistry.ENGINE_BOLT.get()) == 6, "left: " + core(helper, at).mount.work());
            }).thenIdle(100).thenExecute(() -> {
                helper.assertTrue(core(helper, at) != null, "fell off the hook");
                crane.interact(player, InteractionHand.MAIN_HAND);
                helper.assertTrue(core(helper, at) == null && crane.engine().is(engine.getItem()) && Math.abs(crane.engine().get(ModRegistry.WEAR.get()).condition() - 0.6) < 0.011, "not back on the hook: " + crane.engine());
                BlockHitResult onTable = hit(helper, stand, Direction.UP);
                helper.assertTrue(crane.jobAt(onTable) == Job.PUT_ON_TABLE, "would " + crane.jobAt(onTable));
                crane.start(Job.PUT_ON_TABLE, player, onTable);
                helper.assertTrue(crane.isFree() && table.isFinished(), "not on the table");
                helper.assertTrue(crane.jobAt(onTable) == Job.TAKE_FROM_TABLE, "would " + crane.jobAt(onTable));
                crane.discard();
                helper.succeed();
            });
    }

    /** From the ground onto the hook, and through a save. */
    @GameTest(template = EMPTY, timeoutTicks = 100, batch = BATCH)
    public static void cranePicksUpAndIsSaved(GameTestHelper helper) {
        floor(helper);
        Player player = player(helper, GameType.SURVIVAL);
        ItemStack item = ModRegistry.ENGINE_CRANE_ITEM.toStack();
        helper.assertTrue(put(helper, player, item, new BlockPos(5, 1, 6), Direction.UP) && item.isEmpty() && near(helper, EngineCrane.class).size() == 1, "no crane");
        EngineCrane crane = near(helper, EngineCrane.class).getFirst();
        Vec3 at = helper.absoluteVec(new Vec3(7.5, 2, 6.5));
        ItemEntity lying = new ItemEntity(helper.getLevel(), at.x, at.y, at.z, engine(EngineSpec.HEAVY_ROCKET), 0, 0, 0);
        helper.getLevel().addFreshEntity(lying);
        helper.assertTrue(lying.lifespan > 1_000_000_000 || lying.getItem().getEntityLifespan(helper.getLevel()) > 1_000_000_000, "it vanishes");
        BlockHitResult ground = hit(helper, new BlockPos(7, 1, 6), Direction.UP);
        helper.assertTrue(crane.jobAt(ground) == Job.PICK_UP, "would " + crane.jobAt(ground));
        crane.start(Job.PICK_UP, player, ground);
        helper.assertTrue(lying.isRemoved() && crane.engine().is(engine(EngineSpec.HEAVY_ROCKET).getItem()), "not picked up");
        // too far away
        BlockHitResult far = hit(helper, new BlockPos(5, 1, 0), Direction.UP);
        crane.start(Job.PUT_DOWN, player, far);
        helper.assertTrue(crane.jobAt(far) == Job.PUT_DOWN, "reaches that far");
        // sneaking hands get only a light one off the hook
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(true);
        crane.interact(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(!crane.engine().isEmpty() && !crane.isPulled(), "8400 kg in the pocket");
        CompoundTag tag = crane.saveWithoutId(new CompoundTag());
        EngineCrane loaded = new EngineCrane(ModRegistry.ENGINE_CRANE.get(), helper.getLevel());
        loaded.load(tag);
        helper.assertTrue(ItemStack.matches(loaded.engine(), crane.engine()) && loaded.hooked() == null, "loaded with " + loaded.engine());
        // broken: nothing is lost
        crane.hurt(helper.getLevel().damageSources().playerAttack(player), 100);
        helper.assertTrue(crane.isRemoved() && dropped(helper, engine(EngineSpec.HEAVY_ROCKET).getItem()) == 1 && dropped(helper, ModRegistry.ENGINE_CRANE_ITEM.get()) == 1, "lost with the crane");
        helper.succeed();
    }

    /** Every engine hangs clear of the floor and of the crane's own mast, and can be let down and bolted. */
    @GameTest(template = EMPTY, timeoutTicks = 400, batch = BATCH)
    public static void craneFitsEveryEngine(GameTestHelper helper) {
        floor(helper);
        Player player = player(helper, GameType.SURVIVAL);
        for (EngineSpec spec : EngineSpec.ALL) {
            EngineGeometry size = EngineGeometry.of(spec);
            CraneShape shape = CraneShape.carrying(size);
            for (double lift : new double[]{0, 0.5, 1}) {
                double a = Math.toRadians(CraneShape.angle(lift));
                double below = shape.height() + shape.length() * Math.sin(a) - CraneShape.HANGS - CraneShape.sling(size) - 2 * size.halfHeight();
                double out = shape.length() * Math.cos(a) - size.halfWidth();
                helper.assertTrue(below > 0.05 && below < 5 && out > 0.1, spec.id + " at " + lift + ": " + below + " above the floor, " + out + " from the mast");
            }
            helper.assertTrue(shape.height() < 8 && shape.length() < 5, spec.id + ": " + shape);
        }
        EngineCrane crane = crane(helper, 3.5, 2, 5.5);
        crane.pull(player);
        List<EngineSpec> left = new ArrayList<>(EngineSpec.ALL);
        BlockPos at = new BlockPos(6, 2, 6);
        helper.onEachTick(() -> {
            EngineCore core = core(helper, at);
            if (crane.hooked() != null && core == null) {
                helper.assertTrue(crane.hooked().equals(helper.absolutePos(at)), "let down at " + crane.hooked());
            } else if (crane.hooked() != null) {
                helper.assertTrue(core.spec == left.getFirst() && !core.mount.holds(), "let down " + core.spec.id);
                bolt(helper, at);
                helper.assertTrue(core.mount.holds() || !core.mount.hasBase(), core.spec.id + " cannot be bolted, facing " + helper.getBlockState(at).getValue(BlockStateProperties.FACING));
                helper.assertTrue(core.mount.bolts() == (core.spec.massKg <= 100 ? 4 : core.spec.massKg <= 1000 ? 6 : 8), core.spec.id + " has " + core.mount.bolts() + " bolts");
                helper.setBlock(at, Blocks.AIR);
                left.removeFirst();
                if (left.isEmpty()) {
                    crane.discard();
                    helper.succeed();
                }
            } else if (crane.isFree() && !left.isEmpty()) {
                crane.hook().set(engine(left.getFirst()));
                if (!crane.isPulled()) {
                    crane.pull(player);
                }
                crane.start(crane.jobAt(hit(helper, at.below(), Direction.UP)), player, hit(helper, at.below(), Direction.UP));
            }
        });
    }

    // ------------------------------------------------------------------ on a craft

    private static ServerSubLevel assemble(GameTestHelper helper, BlockPos from, BlockPos to) {
        BlockPos a = helper.absolutePos(from), b = helper.absolutePos(to);
        BoundingBox3i box = new BoundingBox3i(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()),
            Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()));
        List<BlockPos> blocks = new ArrayList<>();
        BlockPos.betweenClosed(a, b).forEach(p -> {
            if (!helper.getLevel().getBlockState(p).isAir()) {
                blocks.add(p.immutable());
            }
        });
        return SubLevelAssemblyHelper.assembleBlocks(helper.getLevel(), blocks.getFirst(), blocks, box);
    }

    private static EngineCore coreOn(ServerSubLevel craft) {
        var box = craft.getPlot().getBoundingBox();
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (craft.getLevel().getBlockEntity(p) instanceof EngineHost host) {
                return host.core();
            }
        }
        return null;
    }

    /** Two crafts pushed off alike: the engine that only lies on its craft is left behind. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "mount_craft", skyAccess = true)
    public static void looseEngineIsLeftBehindByItsCraft(GameTestHelper helper) {
        BlockPos loose = new BlockPos(2, 4, 5), tight = new BlockPos(8, 4, 5);
        ServerSubLevel[] crafts = new ServerSubLevel[2];
        for (int i = 0; i < 2; i++) {
            BlockPos at = i == 0 ? loose : tight;
            helper.setBlock(at.below(2), Blocks.STONE);
            helper.setBlock(at.below(), Blocks.STONE);
            helper.assertTrue(put(helper, player(helper, GameType.SURVIVAL), engine(EngineSpec.ELECTRIC), at.below(), Direction.UP), "not placed");
            if (i == 1) {
                bolt(helper, at);
            }
            crafts[i] = assemble(helper, at.below(2), at);
            EngineCore core = coreOn(crafts[i]);
            helper.assertTrue(core != null && core.mount.work() == (i == 0 ? 0 : 8) && core.mount.holds() == (i == 1), "came along with other bolts");
        }
        helper.runAfterDelay(3, () -> {
            for (ServerSubLevel craft : crafts) {
                RigidBodyHandle.of(craft).addLinearAndAngularVelocity(new Vector3d(0, 30, 0), new Vector3d());
            }
        });
        helper.runAfterDelay(35, () -> {
            boolean gone = coreOn(crafts[0]) == null, stays = coreOn(crafts[1]) != null;
            List<FallingEngine> falling = helper.getLevel().getEntitiesOfClass(FallingEngine.class, new AABB(helper.absolutePos(MIDDLE)).inflate(40));
            int landed = 0;
            for (BlockPos p : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(-2, -2, -2)), helper.absolutePos(new BlockPos(12, 20, 12)))) {
                landed += helper.getLevel().getBlockEntity(p) instanceof EngineHost ? 1 : 0;
            }
            for (ServerSubLevel craft : crafts) {
                SubLevelContainer.getContainer(helper.getLevel()).removeSubLevel(craft, SubLevelRemovalReason.REMOVED);
            }
            falling.forEach(Entity::discard);
            helper.assertTrue(gone && stays, "loose one gone: " + gone + ", bolted one there: " + stays);
            helper.assertTrue(falling.size() + landed == 1, falling.size() + " fall and " + landed + " lie in the world");
            helper.succeed();
        });
    }

    /** A crane beside a craft puts an engine onto it, among its blocks. */
    @GameTest(template = EMPTY, timeoutTicks = 400, batch = "mount_craft2", skyAccess = true)
    public static void cranePutsAnEngineOnACraft(GameTestHelper helper) {
        Near.run(helper, MountTests::cranePutsAnEngineOnACraftHere);
    }

    private static void cranePutsAnEngineOnACraftHere(GameTestHelper helper) {
        floor(helper);
        for (int x = 5; x <= 7; x++) {
            for (int z = 5; z <= 7; z++) {
                helper.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
            }
        }
        // the physics have to know the new floor first, or the craft falls through it
        helper.runAfterDelay(10, () -> cranePutsAnEngineOn(helper, assemble(helper, new BlockPos(5, 2, 5), new BlockPos(7, 2, 7))));
    }

    private static void cranePutsAnEngineOn(GameTestHelper helper, ServerSubLevel craft) {
        Player player = player(helper, GameType.SURVIVAL);
        EngineCrane crane = crane(helper, 3.5, 2, 4.5);
        crane.setEngine(engine(EngineSpec.V12));
        helper.startSequence().thenIdle(20).thenExecute(() -> {
            var box = craft.getPlot().getBoundingBox();
            BlockPos deck = new BlockPos((box.minX() + box.maxX()) / 2, box.maxY(), (box.minZ() + box.maxZ()) / 2);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(deck).add(0, 0.5, 0), Direction.UP, deck, false);
            helper.assertTrue(crane.jobAt(hit) == Job.PUT_DOWN, "would " + crane.jobAt(hit));
            crane.start(Job.PUT_DOWN, player, hit);
        }).thenWaitUntil(() -> helper.assertTrue(coreOn(craft) != null && crane.hooked() != null,
                "not on the craft yet: " + coreOn(craft) + ", " + crane.engine() + " on the hook, " + crane.hooked() + ", craft at " + craft.logicalPose().position() + ", crane at " + crane.position()))
            .thenIdle(40).thenExecute(() -> {
                EngineCore core = coreOn(craft);
                helper.assertTrue(core != null && core.spec == EngineSpec.V12 && !core.mount.holds() && crane.hooked() != null, "came off the hook");
                double off = crane.hookedTop().distanceTo(helper.absoluteVec(new Vec3(6.5, 4, 6.5)));
                helper.assertTrue(off < 1.5, "the chain leads " + off + " away");
                core.mount.setWork(2 * core.mount.bolts());
                helper.assertTrue(core.mount.holds(), "cannot be bolted to the craft");
            }).thenWaitUntil(() -> helper.assertTrue(crane.isFree(), "holds on")).thenExecute(() -> {
                SubLevelContainer.getContainer(helper.getLevel()).removeSubLevel(craft, SubLevelRemovalReason.REMOVED);
                crane.discard();
                helper.succeed();
            });
    }
}
