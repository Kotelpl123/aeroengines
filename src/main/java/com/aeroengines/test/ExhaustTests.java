package com.aeroengines.test;

import com.aeroengines.AeroEngines;
import com.aeroengines.ModFluids;
import com.aeroengines.ModRegistry;
import com.aeroengines.block.EngineCore;
import com.aeroengines.block.EngineGeometry;
import com.aeroengines.block.EngineHost;
import com.aeroengines.exhaust.ExhaustBlock;
import com.aeroengines.exhaust.ExhaustDeviceBlock;
import com.aeroengines.exhaust.ExhaustEndBlock;
import com.aeroengines.exhaust.ExhaustHeaterBlock;
import com.aeroengines.exhaust.ExhaustLine;
import com.aeroengines.exhaust.ExhaustPorts;
import com.aeroengines.exhaust.ExhaustTubeBlock;
import com.aeroengines.exhaust.ExhaustTubeBlock.Arm;
import com.aeroengines.exhaust.Fumes;
import com.aeroengines.sim.EngineSim;
import com.aeroengines.sim.EngineSpec;
import com.aeroengines.sim.ExhaustPiece;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.decoration.steamWhistle.WhistleBlock;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static net.minecraft.core.Direction.*;

/** Exhaust pipes, mufflers, and what the gas does; not in the jar. */
@GameTestHolder(AeroEngines.MODID)
@PrefixGameTestTemplate(false)
public class ExhaustTests {
    private static final String EMPTY = "empty", BATCH = "exhaust";
    private static final BlockPos MIDDLE = new BlockPos(5, 3, 5);

    // ------------------------------------------------------------------ helpers

    private static Block block(ExhaustPiece piece) {
        return ModRegistry.EXHAUST.get(piece).get();
    }

    private static ItemStack item(ExhaustPiece piece) {
        return new ItemStack(block(piece));
    }

    /** With its tanks full and the lever at that notch. */
    private static EngineCore engine(GameTestHelper helper, EngineSpec spec, BlockPos at, Direction facing, int lever) {
        helper.setBlock(at, ModRegistry.ENGINES.get(spec).get().defaultBlockState().setValue(BlockStateProperties.FACING, facing));
        IFluidHandler tanks = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(at), null);
        tanks.fill(new FluidStack((spec.fuel == EngineSpec.Fuel.AVGAS ? ModFluids.AVGAS : ModFluids.JET_FUEL).source.get(), 1_000_000), IFluidHandler.FluidAction.EXECUTE);
        if (spec.usesCoolant()) {
            tanks.fill(new FluidStack(Fluids.WATER, 1_000_000), IFluidHandler.FluidAction.EXECUTE);
        }
        if (lever > 0) {
            Direction side = facing.getAxis() == Axis.Z ? EAST : SOUTH;
            helper.setBlock(at.below().relative(side), Blocks.STONE);
            helper.setBlock(at.relative(side), Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState().setValue(BlockStateProperties.POWER, lever));
        }
        return ((EngineHost) helper.getBlockEntity(at)).core();
    }

    private static Player player(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(5, 2, 1))));
        return player;
    }

    private static BlockHitResult hit(GameTestHelper helper, BlockPos at, Direction side) {
        BlockPos pos = helper.absolutePos(at);
        return new BlockHitResult(Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(side.getNormal()).scale(0.5)), side, pos, false);
    }

    /** Puts a piece against a side of a block, as a player does. */
    private static void put(GameTestHelper helper, ExhaustPiece piece, BlockPos on, Direction side) {
        Player player = player(helper);
        ItemStack stack = item(piece);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        boolean done = stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit(helper, on, side))).consumesAction();
        helper.assertTrue(done, piece + " cannot be put on the " + side + " side of " + on);
    }

    private static ItemStack use(GameTestHelper helper, ItemStack stack, BlockPos at) {
        Player player = player(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        helper.getBlockState(at).useItemOn(stack, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit(helper, at, UP));
        return stack;
    }

    private static void wrench(GameTestHelper helper, BlockPos at, Direction side) {
        BlockState state = helper.getBlockState(at);
        ((ExhaustBlock) state.getBlock()).onWrenched(state, new UseOnContext(player(helper), InteractionHand.MAIN_HAND, hit(helper, at, side)));
    }

    /** The arms of a pipe, such as "up=PIPE west=ENGINE". */
    private static String arms(GameTestHelper helper, BlockPos at) {
        BlockState state = helper.getBlockState(at);
        if (!(state.getBlock() instanceof ExhaustTubeBlock)) {
            return "no pipe but " + state;
        }
        Map<String, Arm> arms = new TreeMap<>();
        for (Direction d : Direction.values()) {
            if (ExhaustTubeBlock.arm(state, d) != Arm.NONE) {
                arms.put(d.getName(), ExhaustTubeBlock.arm(state, d));
            }
        }
        return arms.toString();
    }

    private static void armsAre(GameTestHelper helper, BlockPos at, String wanted) {
        helper.assertTrue(arms(helper, at).equalsIgnoreCase(wanted), at.toShortString() + " has " + arms(helper, at) + " and not " + wanted);
    }

    private static void line(GameTestHelper helper, BlockPos engine, ExhaustPiece... pieces) {
        BlockPos on = engine;
        for (ExhaustPiece piece : pieces) {
            put(helper, piece, on, WEST);
            on = on.west();
        }
    }

    private static int dropped(GameTestHelper helper, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(MIDDLE)).inflate(7)).stream()
            .map(ItemEntity::getItem).filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    private static void running(GameTestHelper helper, EngineCore core) {
        helper.assertTrue(core.sim.phase == EngineSim.Phase.RUNNING, core.sim.phase + " / " + core.sim.trouble);
    }

    // ------------------------------------------------------------------ putting it together

    @GameTest(template = EMPTY, timeoutTicks = 20, batch = BATCH)
    public static void pipesBendAndBranch(GameTestHelper helper) {
        engine(helper, EngineSpec.BOXER, MIDDLE, NORTH, 0);
        BlockPos first = MIDDLE.west();
        put(helper, ExhaustPiece.EXHAUST_TUBE, MIDDLE, WEST);
        armsAre(helper, first, "{east=ENGINE, west=PIPE}");
        // the open end that leads nowhere turns up
        put(helper, ExhaustPiece.EXHAUST_TUBE, first, UP);
        armsAre(helper, first, "{east=ENGINE, up=PIPE}");
        armsAre(helper, first.above(), "{down=PIPE, up=PIPE}");
        // no loose end left: now it branches
        put(helper, ExhaustPiece.EXHAUST_TUBE, first, WEST);
        armsAre(helper, first, "{east=ENGINE, up=PIPE, west=PIPE}");
        armsAre(helper, first.west(), "{east=PIPE, west=PIPE}");
        // a pipe between two others joins both
        put(helper, ExhaustPiece.EXHAUST_TUBE, first.west(), WEST);
        put(helper, ExhaustPiece.EXHAUST_TUBE, first.west(2), UP);
        armsAre(helper, first.west(2), "{east=PIPE, up=PIPE}");
        // the wrench takes an arm away on both sides, and puts it back
        wrench(helper, first, WEST);
        armsAre(helper, first, "{east=ENGINE, up=PIPE}");
        armsAre(helper, first.west(), "{west=PIPE}");
        wrench(helper, first, WEST);
        armsAre(helper, first, "{east=ENGINE, up=PIPE, west=PIPE}");
        armsAre(helper, first.west(), "{east=PIPE, west=PIPE}");
        // the engine goes: what led to it is an open end
        helper.setBlock(MIDDLE, Blocks.AIR);
        armsAre(helper, first, "{east=PIPE, up=PIPE, west=PIPE}");
        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 20, batch = BATCH)
    public static void mufflersAndEndsTurnToThePipe(GameTestHelper helper) {
        engine(helper, EngineSpec.BOXER, MIDDLE, NORTH, 0);
        line(helper, MIDDLE, ExhaustPiece.CHAMBER_MUFFLER, ExhaustPiece.EXHAUST_HEATER, ExhaustPiece.CATALYTIC_CONVERTER, ExhaustPiece.EXHAUST_TIP);
        helper.assertTrue(helper.getBlockState(MIDDLE.west()).getValue(ExhaustDeviceBlock.AXIS) == Axis.X, "the muffler lies across");
        helper.assertTrue(helper.getBlockState(MIDDLE.west(2)).getValue(ExhaustHeaterBlock.AXIS) == Axis.X, "the heater lies across");
        helper.assertTrue(helper.getBlockState(MIDDLE.west(4)).getValue(ExhaustEndBlock.FACING) == WEST, "the tip points at " + helper.getBlockState(MIDDLE.west(4)));
        ExhaustLine line = ExhaustLine.of(helper.getLevel(), helper.absolutePos(MIDDLE), EngineSpec.BOXER, NORTH);
        helper.assertTrue(line.pieces.size() == 4 && line.outlets.size() == 1, line.pieces.size() + " pieces, " + line.outlets.size() + " outlets");
        helper.assertTrue(line.outlets.getFirst().side() == WEST && !line.outlets.getFirst().flames(), "outlet: " + line.outlets.getFirst());
        double end = Vec3.atCenterOf(helper.absolutePos(MIDDLE.west(4))).distanceTo(line.outlets.getFirst().mouth());
        helper.assertTrue(Math.abs(end - 0.18) < 1e-6, "smoke comes out " + end + " from the middle of the tip");
        double noise = ExhaustPiece.CHAMBER_MUFFLER.noise * ExhaustPiece.EXHAUST_HEATER.noise * ExhaustPiece.CATALYTIC_CONVERTER.noise * ExhaustPiece.EXHAUST_TIP.noise;
        helper.assertTrue(Math.abs(line.noise - noise) < 1e-6, "noise left: " + line.noise);
        helper.succeed();
    }

    /** Clicked on the back, a pipe goes behind the whole engine, and is found there whichever way the engine points. */
    @GameTest(template = EMPTY, timeoutTicks = 20, batch = BATCH)
    public static void pipesJoinBehindLongEngines(GameTestHelper helper) {
        BlockPos at = new BlockPos(5, 5, 5); // room for the longest one, up and down
        int tried = 0;
        for (EngineSpec spec : EngineSpec.ALL) {
            for (Direction facing : Direction.values()) {
                List<ExhaustPorts.Port> ports = ExhaustPorts.of(spec);
                helper.assertTrue(ports.isEmpty() != spec.hasExhaustPipes(), spec.id);
                if (ports.isEmpty()) {
                    continue;
                }
                EngineCore core = engine(helper, spec, at, facing, 0);
                ExhaustPorts.Port behind = ports.stream().filter(p -> p.side(facing) == facing.getOpposite()).findFirst().orElseThrow();
                helper.assertTrue(behind.distance() + 0.5 > EngineGeometry.of(spec).rear(), spec.id + " sticks out of the pipe behind it");
                put(helper, ExhaustPiece.EXHAUST_TUBE, at, facing.getOpposite());
                BlockPos pipe = at.relative(facing.getOpposite(), behind.distance());
                helper.assertTrue(helper.getBlockState(pipe).getBlock() instanceof ExhaustTubeBlock, spec.id + " " + facing + ": no pipe at " + pipe);
                helper.assertTrue(ExhaustTubeBlock.arm(helper.getBlockState(pipe), facing) == Arm.ENGINE, spec.id + " " + facing + ": " + arms(helper, pipe));
                core.followPipes();
                helper.assertTrue(core.line.ports.equals(List.of(behind)) && core.line.outlets.size() == 1, spec.id + " " + facing + " is not joined");
                helper.setBlock(at, Blocks.AIR);
                helper.assertTrue(ExhaustTubeBlock.arm(helper.getBlockState(pipe), facing) == Arm.PIPE, spec.id + " " + facing + " is gone, the pipe does not know");
                helper.setBlock(pipe, Blocks.AIR);
                tried++;
            }
        }
        helper.assertTrue(tried == 60, "tried " + tried);
        helper.succeed();
    }

    /** Two pipes are better than one, and engines that share one get in each other's way. */
    @GameTest(template = EMPTY, timeoutTicks = 20, batch = BATCH)
    public static void gasTakesTheEasyWay(GameTestHelper helper) {
        EngineCore core = engine(helper, EngineSpec.RADIAL, MIDDLE, NORTH, 0);
        put(helper, ExhaustPiece.EXHAUST_TUBE, MIDDLE, WEST);
        core.followPipes();
        double one = core.line.resistance;
        put(helper, ExhaustPiece.EXHAUST_TUBE, MIDDLE, EAST);
        core.followPipes();
        helper.assertTrue(core.line.outlets.size() == 2 && Math.abs(core.line.resistance - one / 4) < 1e-6, "two pipes: " + core.line.resistance + ", one: " + one);
        // a muffler on one side: most of the gas, and of the noise, goes out on the other
        put(helper, ExhaustPiece.CHAMBER_MUFFLER, MIDDLE.west(), WEST);
        core.followPipes();
        double open = core.line.outlets.stream().filter(o -> o.side() == EAST).findFirst().orElseThrow().share();
        helper.assertTrue(open > 0.6 && open < 0.8, "through the open pipe: " + open);
        helper.assertTrue(core.line.noise > 0.7, "one muffler for two pipes leaves " + core.line.noise);
        // shut it, and everything goes through the muffler
        helper.setBlock(MIDDLE.east(2), Blocks.STONE);
        core.followPipes();
        helper.assertTrue(core.line.outlets.size() == 1 && core.line.noise < 0.3 && !core.line.isPlugged(), "one end is shut: " + core.line.outlets);
        helper.setBlock(MIDDLE.west(3), Blocks.STONE);
        core.followPipes();
        helper.assertTrue(core.line.isPlugged() && core.conditions.pipesPlugged, "both ends are shut");
        // under water it bubbles out, which is harder and quieter
        helper.setBlock(MIDDLE.west(3), Blocks.WATER);
        core.followPipes();
        helper.assertTrue(core.line.outlets.size() == 1 && core.line.outlets.getFirst().underWater(), "under water: " + core.line.outlets);
        helper.setBlock(MIDDLE.west(3), Blocks.AIR);
        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 20, batch = BATCH)
    public static void enginesShareAPipe(GameTestHelper helper) {
        BlockPos left = new BlockPos(3, 3, 5), pipe = left.east(), right = pipe.east();
        EngineCore a = engine(helper, EngineSpec.BOXER, left, NORTH, 0), b = engine(helper, EngineSpec.BOXER, right, NORTH, 0);
        put(helper, ExhaustPiece.EXHAUST_TUBE, left, EAST);
        armsAre(helper, pipe, "{east=ENGINE, west=ENGINE}");
        a.followPipes();
        helper.assertTrue(a.line.isPlugged(), "there is no way out yet");
        put(helper, ExhaustPiece.EXHAUST_TIP, pipe, UP);
        armsAre(helper, pipe, "{east=ENGINE, up=PIPE, west=ENGINE}");
        a.followPipes();
        b.followPipes();
        helper.assertTrue(a.line.outlets.size() == 1 && a.line.others.equals(List.of(helper.absolutePos(right))), "a: " + a.line.others);
        helper.assertTrue(b.line.outlets.size() == 1 && b.line.others.equals(List.of(helper.absolutePos(left))), "b: " + b.line.others);
        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 20, batch = BATCH)
    public static void heatTapeGoesOnAndComesOff(GameTestHelper helper) {
        helper.setBlock(MIDDLE, block(ExhaustPiece.EXHAUST_TUBE));
        ItemStack tape = use(helper, ModRegistry.EXHAUST_WRAP.toStack(3), MIDDLE);
        helper.assertTrue(helper.getBlockState(MIDDLE).getValue(ExhaustTubeBlock.WRAPPED) && tape.getCount() == 2, "tape left: " + tape.getCount());
        helper.assertTrue(use(helper, tape, MIDDLE).getCount() == 2, "wound on twice");
        ItemStack shears = use(helper, new ItemStack(Items.SHEARS), MIDDLE);
        helper.assertFalse(helper.getBlockState(MIDDLE).getValue(ExhaustTubeBlock.WRAPPED), "still on");
        helper.assertTrue(shears.getDamageValue() == 1 && dropped(helper, ModRegistry.EXHAUST_WRAP.get()) == 1, "not given back");
        use(helper, tape, MIDDLE);
        helper.getLevel().destroyBlock(helper.absolutePos(MIDDLE), true);
        helper.assertTrue(dropped(helper, ModRegistry.EXHAUST_WRAP.get()) == 2, "tape is lost with the pipe");
        helper.assertTrue(dropped(helper, block(ExhaustPiece.EXHAUST_TUBE).asItem()) == 1, "no pipe dropped");
        for (ExhaustPiece piece : ExhaustPiece.values()) {
            if (piece != ExhaustPiece.EXHAUST_TUBE) {
                helper.setBlock(MIDDLE, block(piece));
                helper.getLevel().destroyBlock(helper.absolutePos(MIDDLE), true);
                helper.assertTrue(dropped(helper, block(piece).asItem()) == 1, piece + " does not drop");
            }
        }
        helper.succeed();
    }

    /** They are thin pipes: neither a torch nor an engine stays on them. */
    @GameTest(template = EMPTY, timeoutTicks = 20, batch = BATCH)
    public static void pipesHoldNothingUp(GameTestHelper helper) {
        for (ExhaustPiece piece : ExhaustPiece.values()) {
            helper.setBlock(MIDDLE, block(piece));
            BlockState state = helper.getBlockState(MIDDLE);
            for (Direction side : Direction.values()) {
                helper.assertFalse(state.isFaceSturdy(helper.getLevel(), helper.absolutePos(MIDDLE), side), piece + " holds something " + side);
            }
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------ with a running engine

    /** Runs with its muffler, loses some power, and dies when the pipe is stopped up. */
    @GameTest(template = EMPTY, timeoutTicks = 900, batch = BATCH)
    public static void aStoppedUpPipeKillsTheEngine(GameTestHelper helper) {
        EngineCore core = engine(helper, EngineSpec.BOXER, MIDDLE, NORTH, 6);
        line(helper, MIDDLE, ExhaustPiece.EXHAUST_TUBE, ExhaustPiece.CHAMBER_MUFFLER, ExhaustPiece.RAIN_FLAP);
        BlockPos flap = MIDDLE.west(3);
        helper.assertFalse(helper.getBlockState(flap).getValue(BlockStateProperties.OPEN), "open before the start");
        helper.startSequence()
            .thenWaitUntil(() -> running(helper, core))
            .thenWaitUntil(() -> helper.assertTrue(helper.getBlockState(flap).getValue(BlockStateProperties.OPEN), "the flap stays shut"))
            .thenExecute(() -> {
                helper.assertTrue(core.conditions.exhaustLoss > 0.02 && core.conditions.exhaustLoss < 0.15, "loses " + core.conditions.exhaustLoss);
                helper.assertTrue(core.line.loudness(EngineSpec.BOXER) < 0.5, "as loud as " + core.line.loudness(EngineSpec.BOXER));
                helper.setBlock(flap.west(), Blocks.STONE);
            })
            .thenWaitUntil(() -> helper.assertTrue(!core.sim.isLit() && core.sim.trouble == EngineSim.Trouble.EXHAUST_BLOCKED, core.sim.phase + " / " + core.sim.trouble))
            .thenWaitUntil(() -> helper.assertFalse(helper.getBlockState(flap).getValue(BlockStateProperties.OPEN), "the flap stays open"))
            .thenSucceed();
    }

    /** A V12 breathes through the exchanger under a tank, with a whistle on it: a boiler. */
    @GameTest(template = EMPTY, timeoutTicks = 1500, batch = BATCH)
    public static void exhaustHeatsABoiler(GameTestHelper helper) {
        EngineCore core = engine(helper, EngineSpec.V12, MIDDLE, NORTH, 8);
        line(helper, MIDDLE, ExhaustPiece.EXHAUST_TUBE, ExhaustPiece.EXHAUST_HEATER, ExhaustPiece.EXHAUST_TUBE);
        BlockPos heater = MIDDLE.west(2), tank = heater.above();
        helper.setBlock(tank, AllBlocks.FLUID_TANK.getDefaultState());
        helper.setBlock(tank.north(), AllBlocks.STEAM_WHISTLE.getDefaultState().setValue(WhistleBlock.WALL, true).setValue(WhistleBlock.FACING, SOUTH));
        helper.onEachTick(() -> {
            if (core.sim.isLit()) {
                core.sim.temperature = Math.max(core.sim.temperature, EngineSim.WARM + 2);
            }
        });
        helper.startSequence()
            .thenIdle(20)
            .thenExecute(() -> {
                FluidTankBlockEntity boiler = helper.getBlockEntity(tank);
                helper.assertTrue(boiler.boiler.isActive(), "no boiler");
                helper.assertTrue(boiler.boiler.activeHeat == 0 && !boiler.boiler.passiveHeat, "warm before the start");
            })
            .thenWaitUntil(() -> {
                running(helper, core);
                helper.assertTrue(helper.getBlockState(heater).getValue(ExhaustHeaterBlock.HEAT) > 0, "cold, at " + core.sim.exhaustKw() + " kW");
            })
            .thenIdle(5)
            .thenExecute(() -> {
                FluidTankBlockEntity boiler = helper.getBlockEntity(tank);
                helper.assertTrue(boiler.boiler.activeHeat > 0 || boiler.boiler.passiveHeat, "the heat does not get into the boiler");
                helper.setBlock(MIDDLE.east(), Blocks.AIR); // lever off
            })
            .thenWaitUntil(() -> helper.assertTrue(helper.getBlockState(heater).getValue(ExhaustHeaterBlock.HEAT) == 0, "still hot"))
            .thenIdle(5)
            .thenExecute(() -> {
                FluidTankBlockEntity boiler = helper.getBlockEntity(tank);
                helper.assertTrue(boiler.boiler.activeHeat == 0 && !boiler.boiler.passiveHeat, "the boiler stays warm");
            })
            .thenSucceed();
    }

    /** One pig leans against a bare pipe, the other against one with tape round it. */
    @GameTest(template = EMPTY, timeoutTicks = 900, batch = BATCH)
    public static void hotPipesBurn(GameTestHelper helper) {
        for (int x = 1; x <= 7; x++) {
            for (int z = 3; z <= 7; z++) {
                helper.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
            }
        }
        EngineCore core = engine(helper, EngineSpec.BOXER, new BlockPos(6, 3, 5), NORTH, 6);
        line(helper, new BlockPos(6, 3, 5), ExhaustPiece.EXHAUST_TUBE, ExhaustPiece.EXHAUST_TUBE, ExhaustPiece.EXHAUST_TUBE, ExhaustPiece.EXHAUST_TUBE);
        use(helper, ModRegistry.EXHAUST_WRAP.toStack(), new BlockPos(2, 3, 5));
        use(helper, ModRegistry.EXHAUST_WRAP.toStack(), new BlockPos(3, 3, 5));
        Pig bare = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(5.5, 3, 4.86)), taped = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(2.5, 3, 4.86));
        float whole = bare.getHealth();
        helper.startSequence()
            .thenIdle(15)
            .thenExecute(() -> helper.assertTrue(bare.getHealth() == whole, "burnt by a cold pipe"))
            .thenWaitUntil(() -> running(helper, core))
            .thenWaitUntil(() -> helper.assertTrue(bare.getHealth() < whole, "does not burn, at " + bare.position()))
            .thenIdle(30)
            .thenExecute(() -> helper.assertTrue(taped.getHealth() == whole, "burnt through the tape"))
            .thenSucceed();
    }

    // ------------------------------------------------------------------ fumes

    /** A room of glass with an engine in it, seven blocks long inside. The engine turns nothing, so it takes a few minutes. */
    private static void room(GameTestHelper helper) {
        for (BlockPos p : BlockPos.betweenClosed(1, 1, 1, 9, 6, 9)) {
            boolean wall = p.getX() == 1 || p.getX() == 9 || p.getY() == 1 || p.getY() == 6 || p.getZ() == 1 || p.getZ() == 9;
            helper.setBlock(p.immutable(), wall ? Blocks.GLASS : Blocks.AIR);
        }
    }

    @GameTest(template = EMPTY, timeoutTicks = 9000, batch = BATCH + "_fumes1")
    public static void fumesFillAClosedRoom(GameTestHelper helper) {
        room(helper);
        EngineCore core = engine(helper, EngineSpec.RADIAL, MIDDLE, NORTH, 13);
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(2.5, 2, 2.5));
        helper.startSequence()
            .thenWaitUntil(() -> helper.assertTrue(pig.hasEffect(MobEffects.CONFUSION), "not dizzy yet: " + core.fumes()))
            .thenExecute(() -> helper.assertTrue(core.fumes() >= Fumes.DIZZY && core.fumes() < Fumes.POISON, "dizzy at " + core.fumes()))
            .thenWaitUntil(() -> helper.assertTrue(pig.hasEffect(MobEffects.POISON), "not poisoned yet: " + core.fumes()))
            .thenExecute(() -> helper.setBlock(new BlockPos(5, 6, 5), Blocks.AIR)) // a hole in the roof
            .thenWaitUntil(() -> helper.assertTrue(core.fumes() < 0.05 && core.sim.isLit(), "still full: " + core.fumes()))
            .thenSucceed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 1200, batch = BATCH + "_fumes2")
    public static void pipesLeadFumesOutside(GameTestHelper helper) {
        room(helper);
        EngineCore core = engine(helper, EngineSpec.RADIAL, MIDDLE, NORTH, 6);
        put(helper, ExhaustPiece.EXHAUST_TUBE, MIDDLE, UP);
        put(helper, ExhaustPiece.EXHAUST_TUBE, MIDDLE.above(), UP);
        helper.setBlock(MIDDLE.above(3), Blocks.AIR);
        put(helper, ExhaustPiece.EXHAUST_TUBE, MIDDLE.above(2), UP); // through the roof
        int[] ran = {0};
        helper.onEachTick(() -> ran[0] += core.sim.isLit() ? 1 : 0);
        helper.succeedWhen(() -> {
            helper.assertTrue(core.fumes() == 0, "leaks into the room: " + core.fumes());
            helper.assertTrue(core.line.isConnected() && core.line.outlets.size() == 1, "not joined");
            helper.assertTrue(ran[0] > 400, "ran for " + ran[0]);
        });
    }

    // ------------------------------------------------------------------ on a craft

    @GameTest(template = EMPTY, timeoutTicks = 900, batch = BATCH + "_craft", skyAccess = true)
    public static void pipesComeAlongOnACraft(GameTestHelper helper) {
        for (BlockPos p : BlockPos.betweenClosed(0, 1, 0, 10, 1, 10)) {
            helper.setBlock(p.immutable(), Blocks.STONE);
        }
        for (BlockPos p : BlockPos.betweenClosed(2, 2, 3, 7, 2, 7)) {
            helper.setBlock(p.immutable(), Blocks.IRON_BLOCK);
        }
        engine(helper, EngineSpec.V12, MIDDLE, NORTH, 6);
        put(helper, ExhaustPiece.EXHAUST_TUBE, MIDDLE, SOUTH);
        BlockPos behind = MIDDLE.south(2);
        put(helper, ExhaustPiece.EXHAUST_TUBE, behind, UP);
        put(helper, ExhaustPiece.RAIN_FLAP, behind.above(), UP);
        ServerSubLevel[] craft = {null};
        EngineCore[] core = {null};
        helper.startSequence()
            .thenIdle(10)
            .thenExecute(() -> {
                List<BlockPos> blocks = new ArrayList<>();
                BlockPos a = helper.absolutePos(new BlockPos(2, 2, 3)), b = helper.absolutePos(new BlockPos(7, 6, 7));
                BoundingBox3i box = new BoundingBox3i(Math.min(a.getX(), b.getX()), a.getY(), Math.min(a.getZ(), b.getZ()), Math.max(a.getX(), b.getX()), b.getY(), Math.max(a.getZ(), b.getZ()));
                BlockPos.betweenClosed(a, b).forEach(p -> {
                    if (!helper.getLevel().getBlockState(p).isAir()) {
                        blocks.add(p.immutable());
                    }
                });
                craft[0] = SubLevelAssemblyHelper.assembleBlocks(helper.getLevel(), blocks.getFirst(), blocks, box);
                var plot = craft[0].getPlot().getBoundingBox();
                for (BlockPos p : BlockPos.betweenClosed(plot.minX(), plot.minY(), plot.minZ(), plot.maxX(), plot.maxY(), plot.maxZ())) {
                    if (craft[0].getLevel().getBlockEntity(p) instanceof EngineHost host) {
                        core[0] = host.core();
                    }
                }
                helper.assertTrue(core[0] != null, "the engine did not come along");
            })
            .thenWaitUntil(() -> {
                running(helper, core[0]);
                helper.assertTrue(core[0].line.outlets.size() == 1 && core[0].line.pieces.size() == 3, "the line on the craft: " + core[0].line.pieces.size() + " pieces");
                BlockState flap = craft[0].getLevel().getBlockState(core[0].line.outlets.getFirst().from());
                helper.assertTrue(flap.getValue(BlockStateProperties.OPEN), "the flap stays shut");
            })
            .thenExecute(() -> SubLevelContainer.getContainer(helper.getLevel()).removeSubLevel(craft[0], SubLevelRemovalReason.REMOVED))
            .thenSucceed();
    }
}
