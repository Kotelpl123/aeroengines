package com.aeroengines.test;

import com.aeroengines.Config;
import com.aeroengines.EngineBuild;
import com.aeroengines.EngineWear;
import com.aeroengines.ModFluids;
import com.aeroengines.ModRegistry;
import com.aeroengines.assembly.Tool;
import com.aeroengines.block.EngineCore;
import com.aeroengines.block.EngineHost;
import com.aeroengines.gearbox.GearLeverBlock;
import com.aeroengines.gearbox.GearLeverBlockEntity;
import com.aeroengines.gearbox.GearboxBlock;
import com.aeroengines.gearbox.GearboxBlockEntity;
import com.aeroengines.gearbox.Laying;
import com.aeroengines.panel.InstrumentPanelBlock;
import com.aeroengines.sim.EngineSim;
import com.aeroengines.sim.EngineSpec;
import com.aeroengines.sim.GearGate;
import com.aeroengines.sim.GearboxSim;
import com.aeroengines.sim.GearboxSpec;
import com.aeroengines.sim.Linkage;
import com.aeroengines.sim.LinkageRoute;
import com.mojang.logging.LogUtils;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3f;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Dev-only checks of the gearboxes in Create's network, of their lever, and of what wears in them; not in the jar. */
@GameTestHolder("aeroengines_gearbox")
@PrefixGameTestTemplate(false)
public class GearboxTests {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String EMPTY = "empty";
    private static final BlockPos BOX = new BlockPos(5, 3, 7);

    // ------------------------------------------------------------------ helpers

    private static BlockState box(GearboxSpec spec, Direction output, Direction input) {
        BlockState state = ModRegistry.GEARBOXES.get(spec).get().defaultBlockState().setValue(BlockStateProperties.FACING, output);
        if (state.hasProperty(GearboxBlock.TURN)) {
            for (int turn = 0; turn < 4; turn++) {
                if (GearboxBlock.input(state.setValue(GearboxBlock.TURN, turn)) == input) {
                    return state.setValue(GearboxBlock.TURN, turn);
                }
            }
        }
        return state;
    }

    private static GearboxBlockEntity put(GameTestHelper helper, GearboxSpec spec, BlockPos pos, Direction output, Direction input) {
        helper.setBlock(pos, box(spec, output, input));
        return helper.getBlockEntity(pos);
    }

    private static BlockState shaft(Direction.Axis axis) {
        return AllBlocks.SHAFT.getDefaultState().setValue(RotatedPillarBlock.AXIS, axis);
    }

    private static BlockState wheel(Direction.Axis axis) {
        return AllBlocks.CRUSHING_WHEEL.getDefaultState().setValue(RotatedPillarBlock.AXIS, axis);
    }

    /** A creative motor whose shaft points that way. */
    private static KineticBlockEntity motor(GameTestHelper helper, BlockPos pos, Direction shaft, int rpm) {
        helper.setBlock(pos, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(BlockStateProperties.FACING, shaft));
        KineticBlockEntity motor = helper.getBlockEntity(pos);
        turn(motor, rpm);
        return motor;
    }

    private static void turn(KineticBlockEntity motor, int rpm) {
        ScrollValueBehaviour speed = motor.getBehaviour(ScrollValueBehaviour.TYPE);
        speed.setValue(rpm);
    }

    private static float speed(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof KineticBlockEntity be ? be.getSpeed() : Float.NaN;
    }

    private static void signal(GameTestHelper helper, BlockPos at, int signal) {
        if (helper.getBlockState(at.below()).isAir()) {
            helper.setBlock(at.below(), Blocks.STONE);
        }
        helper.setBlock(at, Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState().setValue(BlockStateProperties.POWER, signal));
    }

    private static void near(GameTestHelper helper, String what, double is, double should, double tolerance) {
        helper.assertTrue(Math.abs(is - should) <= Math.abs(should) * tolerance + 1e-3, what + ": " + f(is) + " instead of " + f(should));
    }

    private static String f(double v) {
        return String.format(Locale.ROOT, "%.3f", v);
    }

    private static Player player(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2, 2, 2))));
        return player;
    }

    /** Clicks the gearbox with this in the hand. */
    private static void click(GameTestHelper helper, BlockPos pos, Player player, ItemStack with) {
        player.setItemInHand(InteractionHand.MAIN_HAND, with);
        BlockPos at = helper.absolutePos(pos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
        var result = helper.getLevel().getBlockState(at).useItemOn(with, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        if (result == ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION) {
            helper.getLevel().getBlockState(at).useWithoutItem(helper.getLevel(), player, hit);
        }
    }

    // ------------------------------------------------------------------ every ratio of every box

    @GameTestGenerator
    public static Collection<TestFunction> everyGearGivesItsRatio() {
        List<TestFunction> tests = new ArrayList<>();
        for (GearboxSpec spec : GearboxSpec.ALL) {
            tests.add(new TestFunction("gears", "ratios_" + spec.id, "aeroengines_gearbox:" + EMPTY, Rotation.NONE, 2400, 0, true, helper -> ratios(helper, spec)));
        }
        return tests;
    }

    /** Through all the gears with a load of shafts and wheels, whose blocks all have to stay and to turn alike. */
    private static void ratios(GameTestHelper helper, GearboxSpec spec) {
        Direction out = spec.kind == GearboxSpec.Kind.BEVEL ? Direction.EAST : Direction.NORTH, driven = spec.kind == GearboxSpec.Kind.ROTOR ? Direction.UP : out;
        BlockPos at = spec.kind == GearboxSpec.Kind.BEVEL ? BOX.west(3) : BOX;
        GearboxBlockEntity box = put(helper, spec, at, out, Direction.SOUTH);
        List<BlockPos> train = new ArrayList<>();
        for (int i = 1; i <= 4; i++) {
            train.add(at.relative(driven, i));
            helper.setBlock(train.getLast(), i == 3 ? wheel(driven.getAxis()) : shaft(driven.getAxis()));
        }
        if (driven != out) {
            helper.setBlock(at.relative(out), shaft(out.getAxis()));
        }
        int input = 64;
        KineticBlockEntity motor = motor(helper, at.south(), Direction.NORTH, input);
        List<Runnable> choose = new ArrayList<>();
        List<Double> wanted = new ArrayList<>();
        Player player = player(helper);
        for (int gear = 1; gear <= spec.gears.length; gear++) {
            int now = gear;
            if (spec.kind == GearboxSpec.Kind.CVT) {
                now = gear == 1 ? 1 : 15; // slowest and fastest
            }
            int notch = now;
            choose.add(switch (spec.kind) {
                case MANUAL, SEQUENTIAL -> () -> helper.assertTrue(box.moveTo(notch) == GearboxSim.Answer.DONE, "gear " + notch + " does not go in");
                case AUTOMATIC, CVT -> () -> {
                    box.moveTo(GearboxSim.DRIVE);
                    signal(helper, at.east(), notch);
                };
                default -> () -> {
                    if (notch > 1) {
                        click(helper, at, player, ModRegistry.TOOLS.get(Tool.ENGINE_SPANNER).toStack());
                        helper.assertTrue(box.sim.gear == notch - 1, "the ratio was changed while it turned");
                        turn(motor, 0);
                    }
                };
            });
            wanted.add(1 / spec.gears[gear - 1]);
        }
        int[] stage = {0};
        long[] since = {0, 0};
        StringBuilder log = new StringBuilder();
        helper.onEachTick(() -> {
            if (stage[0] < 0) {
                return;
            }
            long tick = helper.getTick();
            if (since[0] == 0 && tick >= 5) {
                since[0] = tick;
                since[1] = 0;
                choose.get(stage[0]).run();
                return;
            }
            if (since[0] == 0) {
                return;
            }
            if (!spec.kind.shifts() && motor.getSpeed() == 0) {
                if (speed(helper, train.getFirst()) == 0 && tick > since[0] + 3) {
                    click(helper, at, player, ModRegistry.TOOLS.get(Tool.ENGINE_SPANNER).toStack());
                    helper.assertTrue(box.sim.gear == stage[0] + 1, "the spanner changed nothing: " + box.sim.gear);
                    turn(motor, input);
                }
                return;
            }
            float first = speed(helper, train.getFirst());
            for (BlockPos p : train) {
                helper.assertTrue(speed(helper, p) == first, "gear " + (stage[0] + 1) + ": the block at " + p + " turns at " + speed(helper, p) + ", not " + first);
            }
            double share = Math.abs(first) / input;
            if (Math.abs(share / wanted.get(stage[0]) - 1) > 0.004) {
                since[1] = 0;
                helper.assertTrue(tick < since[0] + 300, "gear " + (stage[0] + 1) + " (in: " + box.sim.gear + "): ratio " + f(share) + " instead of " + f(wanted.get(stage[0])) + ", slip " + f(box.sim.slip()));
                return;
            }
            if (since[1] == 0) {
                since[1] = tick;
            }
            if (tick < since[1] + 25) { // and it stays that way
                return;
            }
            helper.assertTrue(speed(helper, at) == motor.getSpeed(), "the box turns at " + speed(helper, at));
            helper.assertTrue(driven == out || speed(helper, at.relative(out)) == motor.getSpeed(), "the tail shaft turns at " + speed(helper, at.relative(out)));
            helper.assertTrue(box.sim.condition > 0.995 && box.sim.trouble() == GearboxSim.Trouble.NONE, "condition " + f(box.sim.condition) + ", " + box.sim.trouble());
            log.append(String.format(Locale.ROOT, " %.3f after %.2f s;", share, (since[1] - since[0]) / 20.0));
            since[0] = 0;
            if (++stage[0] == choose.size()) {
                stage[0] = -1;
                LOG.info("[aeroengines] {}: ratios{} {} °C, loses {} kW", spec.id, log, f(box.sim.temperature), f(box.sim.lossKw()));
                helper.succeed();
            }
        });
    }

    /** Corners are turned the way Create's own gearbox turns them, whichever way the box is put up. */
    @GameTest(template = EMPTY, timeoutTicks = 1500, batch = "gears")
    public static void cornersTurnLikeThoseOfCreate(GameTestHelper helper) {
        BlockPos at = new BlockPos(5, 5, 5);
        record Corner(GearboxSpec spec, Direction out, Direction facing, Direction in) {
        }
        List<Corner> all = new ArrayList<>();
        for (Direction out : Direction.values()) {
            for (Direction in : Direction.values()) {
                if (in.getAxis() != out.getAxis()) {
                    all.add(new Corner(GearboxSpec.BEVEL, out, out, in));
                }
            }
        }
        Direction.Plane.HORIZONTAL.forEach(in -> all.add(new Corner(GearboxSpec.ROTOR, Direction.UP, in.getOpposite(), in)));
        int[] step = {0};
        float[] create = {0};
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            int which = step[0] / 2;
            if (which >= all.size()) {
                return;
            }
            Corner c = all.get(which);
            if (tick % 8 == 1) {
                for (Direction side : Direction.values()) {
                    helper.setBlock(at.relative(side), Blocks.AIR);
                }
                helper.setBlock(at, Blocks.AIR);
                Direction.Axis third = java.util.Arrays.stream(Direction.Axis.values()).filter(a -> a != c.in.getAxis() && a != c.out.getAxis()).findFirst().orElseThrow();
                helper.setBlock(at, step[0] % 2 == 0 ? AllBlocks.GEARBOX.getDefaultState().setValue(RotatedPillarBlock.AXIS, third) : box(c.spec, c.facing, c.in));
                helper.setBlock(at.relative(c.out), shaft(c.out.getAxis()));
                motor(helper, at.relative(c.in), c.in.getOpposite(), 48);
            } else if (tick % 8 == 7) {
                float now = speed(helper, at.relative(c.out));
                if (step[0] % 2 == 0) {
                    create[0] = now;
                    helper.assertTrue(Math.abs(now) == 48, "Create's own: " + now + " at " + c + ", the motor turns at " + speed(helper, at.relative(c.in)) + ", the box at " + speed(helper, at));
                } else {
                    double ratio = 1 / c.spec.gears[0];
                    near(helper, c + ": speed", now, create[0] * ratio, 0.001);
                }
                step[0]++;
                if (step[0] == 2 * all.size()) {
                    helper.succeed();
                }
            }
        });
    }

    /** Turning the block, with a wrench or in a schematic, keeps the corner a corner. */
    @GameTest(template = EMPTY, batch = "gears")
    public static void turnedBoxesStayWhatTheyAre(GameTestHelper helper) {
        for (Direction out : Direction.values()) {
            for (int turn = 0; turn < 4; turn++) {
                BlockState state = ModRegistry.GEARBOXES.get(GearboxSpec.BEVEL).get().defaultBlockState().setValue(BlockStateProperties.FACING, out).setValue(GearboxBlock.TURN, turn);
                Direction in = GearboxBlock.input(state);
                helper.assertTrue(in.getAxis() != out.getAxis(), state + " goes in at " + in);
                for (Rotation rotation : Rotation.values()) {
                    BlockState now = state.rotate(rotation);
                    helper.assertTrue(GearboxBlock.input(now) == rotation.rotate(in) && GearboxBlock.output(now) == rotation.rotate(out), state + " turned by " + rotation + " is " + now);
                }
            }
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------ shifting

    /** Reverse goes in only once the output stands: before that it grinds, which costs teeth. */
    @GameTest(template = EMPTY, timeoutTicks = 400, batch = "gears")
    public static void reverseHasToWait(GameTestHelper helper) {
        GearboxBlockEntity box = put(helper, GearboxSpec.MANUAL, BOX, Direction.NORTH, Direction.SOUTH);
        helper.setBlock(BOX.north(), shaft(Direction.Axis.Z));
        KineticBlockEntity motor = motor(helper, BOX.south(), Direction.NORTH, 128);
        float[] forward = {0};
        helper.startSequence()
            .thenIdle(5)
            .thenExecute(() -> helper.assertTrue(speed(helper, BOX.north()) == 0 && box.moveTo(3) == GearboxSim.Answer.DONE, "not in neutral"))
            .thenWaitUntil(() -> near(helper, "third gear", Math.abs(speed(helper, BOX.north())), 128 / 1.40, 0.005))
            .thenExecute(() -> {
                forward[0] = speed(helper, BOX.north());
                helper.assertTrue(Math.signum(forward[0]) == Math.signum(motor.getSpeed()), "forward is backwards");
                helper.assertTrue(box.moveTo(GearboxSim.REVERSE) == GearboxSim.Answer.GRINDS && box.sim.lever == 3 && box.sim.condition < 0.99, "reverse went in at speed");
                helper.assertTrue(box.moveTo(GearboxSim.NEUTRAL) == GearboxSim.Answer.DONE, "neutral");
            })
            .thenWaitUntil(() -> helper.assertTrue(speed(helper, BOX.north()) == 0, "neutral still turns"))
            .thenWaitUntil(() -> helper.assertTrue(Math.abs(box.sim.coast) < 9, "coasting"))
            .thenExecute(() -> helper.assertTrue(box.moveTo(GearboxSim.REVERSE) == GearboxSim.Answer.DONE, "reverse does not go in"))
            .thenWaitUntil(() -> near(helper, "reverse", speed(helper, BOX.north()), -Math.signum(forward[0]) * 128 / 3.46, 0.005))
            .thenExecute(() -> helper.assertBlockPresent(AllBlocks.SHAFT.get(), BOX.north()))
            .thenSucceed();
    }

    /** The clutch pedal is a redstone signal: down, nothing goes through; let go, it takes hold again. */
    @GameTest(template = EMPTY, timeoutTicks = 400, batch = "gears")
    public static void redstoneIsTheClutchPedal(GameTestHelper helper) {
        GearboxBlockEntity box = put(helper, GearboxSpec.MANUAL, BOX, Direction.NORTH, Direction.SOUTH);
        helper.setBlock(BOX.north(), wheel(Direction.Axis.Z));
        motor(helper, BOX.south(), Direction.NORTH, 128);
        box.moveTo(2);
        helper.startSequence()
            .thenWaitUntil(() -> near(helper, "second gear", Math.abs(speed(helper, BOX.north())), 128 / 2.20, 0.005))
            .thenExecute(() -> signal(helper, BOX.east(), 15))
            .thenWaitUntil(() -> helper.assertTrue(speed(helper, BOX.north()) == 0, "it still turns"))
            .thenExecute(() -> signal(helper, BOX.east(), 0))
            .thenWaitUntil(() -> near(helper, "second gear again", Math.abs(speed(helper, BOX.north())), 128 / 2.20, 0.005))
            .thenExecute(() -> helper.assertTrue(box.sim.lining < 1 && box.sim.lining > 0.9, "lining " + box.sim.lining))
            .thenSucceed();
    }

    /** A pulse on the right is one gear up, on the left one down, however long it lasts. */
    @GameTest(template = EMPTY, timeoutTicks = 400, batch = "gears")
    public static void pulsesShiftTheSequentialOne(GameTestHelper helper) {
        GearboxBlockEntity box = put(helper, GearboxSpec.SEQUENTIAL, BOX, Direction.NORTH, Direction.SOUTH);
        helper.setBlock(BOX.north(), shaft(Direction.Axis.Z));
        motor(helper, BOX.south(), Direction.NORTH, 100);
        BlockPos right = BOX.east(), left = BOX.west();
        var sequence = helper.startSequence().thenIdle(5);
        int[] gears = {1, 2, 3, 2};
        for (int gear : gears) {
            sequence.thenExecute(() -> helper.setBlock(gear > box.sim.lever ? right : left, Blocks.REDSTONE_BLOCK))
                .thenIdle(25)
                .thenExecute(() -> {
                    helper.assertTrue(box.sim.gear == gear, "gear " + box.sim.gear + ", not " + gear);
                    near(helper, "gear " + gear, Math.abs(speed(helper, BOX.north())), 100 / GearboxSpec.SEQUENTIAL.gears[gear - 1], 0.005);
                    helper.setBlock(right, Blocks.AIR);
                    helper.setBlock(left, Blocks.AIR);
                })
                .thenIdle(3);
        }
        sequence.thenExecute(() -> helper.assertTrue(box.moveTo(5) == GearboxSim.Answer.ONE_AT_A_TIME, "skipped a gear")).thenSucceed();
    }

    /** With a real engine: heavy wheels keep it in a low gear, without them it goes up as far as it can. */
    @GameTest(template = EMPTY, timeoutTicks = 1800, batch = "gears")
    public static void theAutomaticFindsTheGearThatTheEngineCanPull(GameTestHelper helper) {
        BlockPos engine = BOX.south();
        helper.setBlock(engine, ModRegistry.ENGINES.get(EngineSpec.BOXER).get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH));
        EngineCore core = ((EngineHost) helper.getBlockEntity(engine)).core();
        IFluidHandler tanks = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(engine), Direction.UP);
        tanks.fill(new FluidStack(ModFluids.AVGAS.source.get(), 1_000_000), IFluidHandler.FluidAction.EXECUTE);
        GearboxBlockEntity box = put(helper, GearboxSpec.AUTOMATIC, BOX, Direction.NORTH, Direction.SOUTH);
        box.moveTo(GearboxSim.DRIVE);
        for (int i = 1; i <= 4; i++) {
            helper.setBlock(BOX.north(i), wheel(Direction.Axis.Z));
        }
        signal(helper, engine.east(), 5);
        int[] stage = {0, 0};
        helper.onEachTick(() -> {
            helper.assertTrue(core.sim.trouble != EngineSim.Trouble.OVERLOADED, "it stalled the engine in gear " + box.sim.gear);
            if (stage[0] == 0 && core.sim.phase == EngineSim.Phase.RUNNING && core.sim.temperature > EngineSim.WARM + 2) {
                signal(helper, engine.east(), 14);
                stage[0] = 1;
            } else if (stage[0] == 1 && core.sim.speed > 0.99) {
                // it must stay in one gear, not hunt between two
                stage[1] = box.sim.gear == 2 || box.sim.gear == 3 ? stage[1] + 1 : 0;
                if (stage[1] == 200) {
                    KineticBlockEntity last = helper.getBlockEntity(BOX.north(4));
                    helper.assertFalse(last.isOverStressed(), "overstressed");
                    LOG.info("[aeroengines] automatic behind the boxer: {} kW in gear {}, ratio {}, slip {}, torque {} kN m, loses {} kW, {} °C, engine {} kW", f(box.conditions.loadKw), box.sim.gear, f(box.sim.ratio),
                        f(box.sim.slip()), f(box.sim.torque()), f(box.sim.lossKw()), f(box.sim.temperature), f(core.sim.powerKw));
                    helper.assertTrue(box.sim.locked && box.sim.slip() < 0.03, "it slips: " + f(box.sim.slip()));
                    for (int i = 2; i <= 4; i++) {
                        helper.setBlock(BOX.north(i), Blocks.AIR);
                    }
                    stage[0] = 2;
                    stage[1] = 0;
                }
            } else if (stage[0] == 2) {
                float now = Math.abs(speed(helper, BOX.north()));
                helper.assertTrue(now <= 256, "too fast: " + now);
                if (box.sim.gear == 5 && now > 250 && ++stage[1] == 60) {
                    helper.succeed();
                }
            }
        });
    }

    /** It goes the other way, too: what turns the output turns the engine's side. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "gears")
    public static void drivenFromTheOtherEnd(GameTestHelper helper) {
        put(helper, GearboxSpec.PLANETARY, BOX, Direction.NORTH, Direction.SOUTH);
        helper.setBlock(BOX.south(), shaft(Direction.Axis.Z));
        motor(helper, BOX.north(), Direction.SOUTH, 32);
        helper.succeedWhen(() -> near(helper, "the engine's side", Math.abs(speed(helper, BOX.south())), 32 * 1.5, 0.001));
    }

    /** Create breaks what turns faster than 256 rpm; an overdrive must not make it do so. */
    @GameTest(template = EMPTY, timeoutTicks = 400, batch = "gears")
    public static void overdriveStopsAtTheSpeedLimit(GameTestHelper helper) {
        GearboxBlockEntity box = put(helper, GearboxSpec.MANUAL, BOX, Direction.NORTH, Direction.SOUTH);
        helper.setBlock(BOX.north(), shaft(Direction.Axis.Z));
        KineticBlockEntity motor = motor(helper, BOX.south(), Direction.NORTH, 230);
        box.moveTo(5);
        helper.startSequence()
            .thenWaitUntil(() -> near(helper, "fifth at 230 rpm", Math.abs(speed(helper, BOX.north())), 256, 0.002))
            .thenExecute(() -> turn(motor, -256))
            .thenIdle(40)
            .thenExecute(() -> {
                near(helper, "fifth at -256 rpm", speed(helper, BOX.north()), Math.signum(motor.getSpeed()) * 256, 0.002);
                turn(motor, 100);
            })
            .thenIdle(40)
            .thenExecute(() -> near(helper, "fifth at 100 rpm", Math.abs(speed(helper, BOX.north())), 100 / 0.81, 0.005))
            .thenSucceed();
    }

    // ------------------------------------------------------------------ wear and care

    /** Too much torque breaks teeth; the drive is gone until it has been repaired, standing still. */
    @GameTest(template = EMPTY, timeoutTicks = 600, batch = "gears")
    public static void tooMuchTorqueBreaksIt(GameTestHelper helper) {
        GearboxBlockEntity box = put(helper, GearboxSpec.PLANETARY, BOX, Direction.NORTH, Direction.SOUTH);
        helper.setBlock(BOX.north(), wheel(Direction.Axis.Z));
        KineticBlockEntity motor = motor(helper, BOX.south(), Direction.NORTH, 256);
        Player player = player(helper);
        ItemStack kit = ModRegistry.REPAIR_KIT.toStack(4);
        double[] torque = {0};
        helper.startSequence()
            .thenWaitUntil(() -> helper.assertTrue(box.sim.torque() > 0.1, "no load"))
            .thenExecute(() -> {
                torque[0] = box.sim.torque();
                near(helper, "torque", torque[0], 8 * 256 / 1.5 / 40 / (256 * Math.PI / 30), 0.02);
                box.conditions.strength = torque[0] / GearboxSpec.PLANETARY.maxTorque / 4; // as if there were many more wheels
            })
            .thenWaitUntil(() -> helper.assertTrue(box.sim.condition == 0, "it stands four times its torque"))
            .thenIdle(5)
            .thenExecute(() -> {
                helper.assertTrue(speed(helper, BOX.north()) == 0 && speed(helper, BOX) == motor.getSpeed(), "broken gears still drive");
                helper.assertTrue(box.sim.trouble() == GearboxSim.Trouble.BROKEN, box.sim.trouble() + "");
                click(helper, BOX, player, kit);
                helper.assertTrue(box.sim.condition == 0 && kit.getCount() == 4, "repaired while it turned");
                turn(motor, 0);
                box.conditions.strength = 1;
            })
            .thenIdle(5)
            .thenExecute(() -> {
                click(helper, BOX, player, kit);
                click(helper, BOX, player, kit);
                click(helper, BOX, player, kit);
                helper.assertTrue(box.sim.condition == 1 && kit.getCount() == 2, "condition " + box.sim.condition + ", kits " + kit.getCount());
                turn(motor, 256);
            })
            .thenWaitUntil(() -> near(helper, "repaired", Math.abs(speed(helper, BOX.north())), 256 / 1.5, 0.001))
            .thenSucceed();
    }

    /** Oil out and in, a new clutch, and all of it kept in the item and in the saved block. */
    @GameTest(template = EMPTY, timeoutTicks = 60, batch = "gears")
    public static void serviceAndWhatIsKept(GameTestHelper helper) {
        GearboxBlockEntity box = put(helper, GearboxSpec.AUTOMATIC, BOX, Direction.NORTH, Direction.SOUTH);
        Player player = player(helper);
        box.sim.oilAge = 0.6;
        ItemStack cans = ModRegistry.EMPTY_CANISTER.toStack(8);
        for (int i = 0; i < 8; i++) {
            click(helper, BOX, player, cans);
        }
        int used = player.getInventory().countItem(ModRegistry.USED_OIL_CANISTER.get());
        helper.assertTrue(box.sim.oil == 0 && used > 0 && used + cans.getCount() == 8, "left " + box.sim.oil + " l, cans of old oil: " + used);
        for (int i = 0; i < used; i++) {
            click(helper, BOX, player, ModRegistry.OIL_CANISTER.toStack());
        }
        helper.assertTrue(box.sim.oil == GearboxSpec.AUTOMATIC.oilLitres && box.sim.oilAge < 1e-6, box.sim.oil + " l of oil, age " + box.sim.oilAge);
        box.sim.lining = 0.3;
        ItemStack belt = ModRegistry.PARTS.get("push_belt").toStack(), disc = ModRegistry.PARTS.get("clutch_disc").toStack(2);
        click(helper, BOX, player, belt);
        helper.assertTrue(box.sim.lining == 0.3 && belt.getCount() == 1, "a belt in an automatic");
        click(helper, BOX, player, disc);
        click(helper, BOX, player, disc);
        helper.assertTrue(box.sim.lining == 1 && disc.getCount() == 1, "lining " + box.sim.lining + ", discs left " + disc.getCount());

        box.sim.lining = 0.5;
        box.sim.condition = 0.75;
        box.sim.oil = 4.5;
        box.sim.hours = 12;
        box.setBuild(new EngineBuild(Map.of("gear_set", "TTT", "gearbox_case", "M"), 0.9f, List.of()));
        double strength = box.conditions.strength;
        helper.assertTrue(Math.abs(strength - 1) > 0.02, "gears of titanium stand as much: " + strength);
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(BOX);
        var saved = box.saveWithoutMetadata(level.registryAccess());
        List<ItemStack> drops = Block.getDrops(level.getBlockState(at), level, at, box);
        helper.assertTrue(drops.size() == 1 && drops.getFirst().is(ModRegistry.GEARBOXES.get(GearboxSpec.AUTOMATIC).get().asItem()), "drops " + drops);
        EngineWear wear = drops.getFirst().get(ModRegistry.WEAR.get());
        helper.assertTrue(wear != null && Math.abs(wear.condition() - 0.75) < 1e-5 && Math.abs(wear.starter() - 0.5) < 1e-5 && Math.abs(wear.oil() - 0.5) < 1e-5 && wear.hours() == 12, "the item remembers " + wear);

        helper.setBlock(BOX, Blocks.AIR);
        ItemStack item = drops.getFirst();
        helper.setBlock(BOX.below(), Blocks.STONE);
        player.setItemInHand(InteractionHand.MAIN_HAND, item);
        BlockPos on = helper.absolutePos(BOX.below());
        item.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(on).add(0, 0.5, 0), Direction.UP, on, false)));
        GearboxBlockEntity again = helper.getBlockEntity(BOX);
        helper.assertTrue(Math.abs(again.sim.condition - 0.75) < 1e-5 && Math.abs(again.sim.lining - 0.5) < 1e-5 && Math.abs(again.sim.oil - 4.5) < 1e-3 && again.conditions.strength == strength && again.build() != null,
            "put down again: " + again.sim.condition + ", " + again.sim.lining + ", " + again.sim.oil + " l");
        helper.assertTrue(level.getBlockState(at).getValue(GearboxBlock.WEIGHT) != com.aeroengines.block.EngineBlock.USUAL_WEIGHT, "titanium and magnesium weigh as much: " + level.getBlockState(at));
        // and as the world saves it
        GearboxBlockEntity fresh = put(helper, GearboxSpec.AUTOMATIC, BOX.above(3), Direction.NORTH, Direction.SOUTH);
        fresh.loadWithComponents(saved, level.registryAccess());
        helper.assertTrue(Math.abs(fresh.sim.condition - 0.75) < 1e-9 && fresh.sim.oil == 4.5 && fresh.sim.lining == 0.5 && fresh.conditions.strength == strength, "loaded: " + fresh.sim.condition + ", " + fresh.sim.oil);
        // the ratio of a box without a lever goes with it
        GearboxBlockEntity planets = put(helper, GearboxSpec.PLANETARY, BOX.above(5), Direction.NORTH, Direction.SOUTH);
        planets.changeRatio();
        planets.changeRatio();
        BlockPos there = helper.absolutePos(BOX.above(5));
        Integer choice = Block.getDrops(level.getBlockState(there), level, there, planets).getFirst().get(ModRegistry.GEAR_CHOICE.get());
        helper.assertTrue(choice != null && choice == 3, "3:1 becomes " + choice);
        helper.succeed();
    }

    // ------------------------------------------------------------------ the lever in the cockpit

    private static BlockHitResult onPlate(GameTestHelper helper, BlockPos pos, double x, double y) {
        Vector3f v = InstrumentPanelBlock.turn(helper.getBlockState(pos)).transform(new Vector3f((float) -x, (float) y, (float) (0.5 - GearLeverBlock.DEPTH)));
        BlockPos at = helper.absolutePos(pos);
        return new BlockHitResult(Vec3.atCenterOf(at).add(v.x, v.y, v.z), Direction.UP, at, false);
    }

    @GameTest(template = EMPTY, timeoutTicks = 60, batch = "gears")
    public static void theLeverShiftsItsOwnGearbox(GameTestHelper helper) {
        GearboxBlockEntity other = put(helper, GearboxSpec.SEQUENTIAL, new BlockPos(7, 1, 7), Direction.NORTH, Direction.SOUTH);
        GearboxBlockEntity box = put(helper, GearboxSpec.MANUAL, new BlockPos(2, 1, 2), Direction.NORTH, Direction.SOUTH);
        GearboxBlockEntity fixed = put(helper, GearboxSpec.BEVEL, new BlockPos(2, 1, 8), Direction.NORTH, Direction.DOWN);
        BlockPos wall = new BlockPos(7, 1, 4), pos = wall.west();
        helper.setBlock(wall, Blocks.STONE);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack stack = ModRegistry.GEAR_LEVER.toStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos on = helper.absolutePos(wall);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(on).add(-0.5, 0, 0), Direction.WEST, on, false)));
        helper.assertBlockPresent(ModRegistry.GEAR_LEVER.get(), pos);
        GearLeverBlockEntity lever = helper.getBlockEntity(pos);
        helper.assertTrue(lever.gearbox() == null, "joined to a gearbox across the air");
        ItemStack rods = ModRegistry.LINKAGES.get(Linkage.ROD).toStack(9);
        lay(helper, player, rods, pos, Direction.UP);
        lay(helper, player, rods, new BlockPos(2, 1, 8), Direction.UP);
        helper.assertTrue(lever.linkage() == null && rods.has(ModRegistry.LAYING.get()), "a rod to a box without gears");
        lay(helper, player, rods, new BlockPos(2, 1, 2), Direction.UP);
        helper.assertTrue(lever.linkage() == Linkage.ROD && lever.gearbox() == box, "no rod to its gearbox");
        helper.assertTrue(rods.getCount() == 4 && !rods.has(ModRegistry.LAYING.get()), "a rod of 4.5 m leaves " + rods);
        // every gear, however it is put up
        for (AttachFace face : AttachFace.values()) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                BlockState state = helper.getBlockState(pos).setValue(GearLeverBlock.FACE, face).setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
                helper.setBlock(pos, state);
                BlockPos at = helper.absolutePos(pos);
                for (GearGate.Spot spot : GearGate.of(GearboxSpec.MANUAL).spots) {
                    BlockHitResult hit = onPlate(helper, pos, spot.x(), spot.y());
                    helper.assertTrue(state.getShape(helper.getLevel(), at).bounds().move(at).inflate(0.01).contains(hit.getLocation()), face + " " + facing + ": " + spot + " is not on the plate");
                    state.useWithoutItem(helper.getLevel(), player, hit);
                    helper.assertTrue(box.sim.lever == spot.lever(), face + " " + facing + ": " + spot + " gives " + box.sim.lever);
                }
            }
        }
        helper.assertTrue(other.sim.lever == 0, "the other gearbox");
        // the spanner takes the rod off again
        ItemStack spanner = ModRegistry.TOOLS.get(Tool.ENGINE_SPANNER).toStack();
        click(helper, pos, player, spanner);
        helper.assertTrue(lever.linkage() == null && lever.gearbox() == null && player.getInventory().countItem(ModRegistry.LINKAGES.get(Linkage.ROD).get()) == 5, "after the spanner: " + player.getInventory().countItem(ModRegistry.LINKAGES.get(Linkage.ROD).get()));
        // a sequential one is pushed and pulled; this time the rod is begun at the gearbox
        rods = ModRegistry.LINKAGES.get(Linkage.ROD).toStack(9);
        lay(helper, player, rods, new BlockPos(7, 1, 7), Direction.UP);
        lay(helper, player, rods, pos, Direction.UP);
        helper.assertTrue(lever.gearbox() == other, "not connected");
        BlockState state = helper.getBlockState(pos);
        state.useWithoutItem(helper.getLevel(), player, onPlate(helper, pos, 0, GearGate.PUSH));
        state.useWithoutItem(helper.getLevel(), player, onPlate(helper, pos, 0, GearGate.PUSH));
        state.useWithoutItem(helper.getLevel(), player, onPlate(helper, pos, 0, -GearGate.PUSH));
        helper.assertTrue(other.sim.lever == 1, "sequential: " + other.sim.lever);
        helper.assertFalse(lever.connect(fixed.getBlockPos()), "connected to a box without gears");
        helper.succeed();
    }

    /** Signals at the sides of the lever shift, too, and it finds a gearbox by itself. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "gears")
    public static void theLeverTakesPulses(GameTestHelper helper) {
        GearboxBlockEntity box = put(helper, GearboxSpec.MANUAL, BOX, Direction.NORTH, Direction.SOUTH);
        BlockPos pos = BOX.offset(0, 1, 1); // it touches the gearbox, if only at an edge
        helper.setBlock(pos.below(), Blocks.STONE);
        helper.setBlock(pos, ModRegistry.GEAR_LEVER.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH)); // the driver looks north
        helper.startSequence()
            .thenIdle(5)
            .thenExecute(() -> helper.setBlock(pos.east(), Blocks.REDSTONE_BLOCK))
            .thenIdle(5)
            .thenExecute(() -> {
                GearLeverBlockEntity lever = helper.getBlockEntity(pos);
                helper.assertTrue(lever.gearbox() == box, "it did not find the gearbox");
                helper.assertTrue(box.sim.lever == 1, "after a pulse on the right: " + box.sim.lever);
                helper.setBlock(pos.west(), Blocks.REDSTONE_BLOCK);
            })
            .thenIdle(5)
            .thenExecute(() -> helper.assertTrue(box.sim.lever == 0, "after a pulse on the left: " + box.sim.lever))
            .thenSucceed();
    }

    // ------------------------------------------------------------------ rods and cables

    /** Clicks the middle of the face of a block with a rod or cable. */
    private static boolean lay(GameTestHelper helper, Player player, ItemStack with, BlockPos on, Direction face) {
        player.setItemInHand(InteractionHand.MAIN_HAND, with);
        BlockPos at = helper.absolutePos(on);
        Vec3 hit = Vec3.atCenterOf(at).add(0.5 * face.getStepX(), 0.5 * face.getStepY(), 0.5 * face.getStepZ());
        return with.onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(hit, face, at, false))).consumesAction();
    }

    private static GearLeverBlockEntity lever(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos.below(), Blocks.STONE);
        helper.setBlock(pos, ModRegistry.GEAR_LEVER.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        return helper.getBlockEntity(pos);
    }

    private static int clips(ItemStack stack) {
        Laying laying = stack.get(ModRegistry.LAYING.get());
        return laying == null ? -1 : laying.clips().size();
    }

    private static int dropped(GameTestHelper helper, Linkage linkage) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2), item -> item.getItem().is(ModRegistry.LINKAGES.get(linkage).get()))
            .stream().mapToInt(item -> item.getItem().getCount()).sum();
    }

    /** Clip by clip round a wall, back again, and to the other end; then the gears go in later than the hand, but all of them, in order. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "gears")
    public static void aCableIsLedRoundAWall(GameTestHelper helper) {
        GearboxBlockEntity box = put(helper, GearboxSpec.MANUAL, new BlockPos(7, 1, 7), Direction.NORTH, Direction.SOUTH);
        BlockPos pos = new BlockPos(1, 1, 1), wall = new BlockPos(4, 1, 1);
        GearLeverBlockEntity lever = lever(helper, pos);
        for (int x = 3; x <= 5; x++) {
            for (int z = 0; z <= 4; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                helper.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
            }
        }
        Player player = player(helper);
        ItemStack cable = ModRegistry.LINKAGES.get(Linkage.CABLE).toStack(14);
        helper.assertFalse(lay(helper, player, cable, wall, Direction.UP), "begun on a stone");
        lay(helper, player, cable, pos, Direction.UP);
        helper.assertTrue(clips(cable) == 0, "not begun");
        lay(helper, player, cable, new BlockPos(5, 1, 1), Direction.EAST);
        helper.assertTrue(clips(cable) == 0, "straight through three blocks of stone");
        lay(helper, player, cable, new BlockPos(3, 2, 1), Direction.WEST);
        lay(helper, player, cable, new BlockPos(4, 2, 1), Direction.UP);
        helper.assertTrue(clips(cable) == 2, "clips: " + clips(cable));
        player.setShiftKeyDown(true);
        cable.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(clips(cable) == 1, "clips after taking one off: " + clips(cable));
        player.setShiftKeyDown(false);
        lay(helper, player, cable, new BlockPos(5, 2, 4), Direction.UP);
        helper.assertTrue(clips(cable) == 1, "aslant through more than a block of stone");
        lay(helper, player, cable, new BlockPos(3, 2, 1), Direction.UP);
        lay(helper, player, cable, new BlockPos(5, 2, 4), Direction.UP);
        helper.assertTrue(clips(cable) == 3 && cable.getCount() == 14, "clips: " + clips(cable) + ", left " + cable.getCount());
        // some of it is in the hand, the rest in the bag
        player.getInventory().setItem(20, cable.copyWithCount(8));
        cable.setCount(6);
        lay(helper, player, cable, new BlockPos(7, 1, 7), Direction.UP);
        LinkageRoute route = lever.route();
        helper.assertTrue(lever.linkage() == Linkage.CABLE && lever.gearbox() == box && route != null, "not joined");
        int left = player.getInventory().countItem(ModRegistry.LINKAGES.get(Linkage.CABLE).get());
        helper.assertTrue(lever.clips().size() == 3 && left == 14 - route.metres(), f(route.length) + " m of cable, " + left + " left");
        helper.assertTrue(route.length > 8 && route.length < 12 && route.delay() >= 5, f(route.length) + " m, " + route.delay() + " ticks");
        LOG.info("[aeroengines] a cable of {} m, bent by {} degrees, is {} ticks late", f(route.length), f(Math.toDegrees(route.bent)), route.delay());
        BlockState state = helper.getBlockState(pos);
        GearGate gate = GearGate.of(GearboxSpec.MANUAL);
        for (int gear : new int[]{1, 0, 3}) {
            GearGate.Spot spot = gate.spots.stream().filter(s -> s.lever() == gear).findFirst().orElseThrow();
            state.useWithoutItem(helper.getLevel(), player, onPlate(helper, pos, spot.x(), spot.y()));
        }
        lever.click(player, GearGate.of(GearboxSpec.MANUAL).stick(3)[0], GearGate.of(GearboxSpec.MANUAL).stick(3)[1]); // where it is already
        helper.assertTrue(box.sim.lever == 0, "at once");
        helper.startSequence()
            .thenIdle(route.delay() - 2)
            .thenExecute(() -> helper.assertTrue(box.sim.lever == 0, "too early"))
            .thenIdle(4)
            .thenExecute(() -> {
                helper.assertTrue(box.sim.lever == 3, "after the delay: " + box.sim.lever);
                // whoever breaks the lever gets it back
                List<ItemStack> drops = Block.getDrops(state, helper.getLevel(), helper.absolutePos(pos), lever, player, ItemStack.EMPTY);
                helper.assertTrue(drops.stream().anyMatch(s -> s.is(ModRegistry.LINKAGES.get(Linkage.CABLE).get()) && s.getCount() == route.metres()), "drops " + drops);
            })
            .thenSucceed();
    }

    /** A rod is held up by whatever is in its way, when it is laid and afterwards; and it falls off when its gearbox goes. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "gears")
    public static void aRodNeedsRoom(GameTestHelper helper) {
        BlockPos at = new BlockPos(4, 3, 6), pos = new BlockPos(4, 3, 2), between = new BlockPos(4, 3, 4);
        GearboxBlockEntity box = put(helper, GearboxSpec.AUTOMATIC, at, Direction.EAST, Direction.WEST);
        GearLeverBlockEntity lever = lever(helper, pos);
        Player player = player(helper);
        ItemStack rods = ModRegistry.LINKAGES.get(Linkage.ROD).toStack(3);
        lay(helper, player, rods, pos, Direction.UP);
        lay(helper, player, rods, pos.below(), Direction.EAST);
        helper.assertTrue(clips(rods) == 0, "a clip on a rod");
        lay(helper, player, rods, at, Direction.NORTH);
        helper.assertTrue(lever.linkage() == null && rods.getCount() == 3, "4 m of rod out of 3 pieces");
        rods.setCount(8);
        helper.setBlock(between, Blocks.STONE);
        lay(helper, player, rods, at, Direction.NORTH);
        helper.assertTrue(lever.linkage() == null, "a rod through a stone");
        helper.setBlock(between, Blocks.AIR);
        lay(helper, player, rods, at, Direction.NORTH);
        helper.assertTrue(lever.linkage() == Linkage.ROD && lever.gearbox() == box, "no rod");
        BlockState state = helper.getBlockState(pos);
        GearGate.Spot drive = GearGate.of(GearboxSpec.AUTOMATIC).spots.stream().filter(s -> s.name().equals("D")).findFirst().orElseThrow();
        int before = box.sim.lever;
        helper.setBlock(between, Blocks.STONE);
        state.useWithoutItem(helper.getLevel(), player, onPlate(helper, pos, drive.x(), drive.y()));
        helper.assertTrue(box.sim.lever == before && before != drive.lever(), "moved with a stone in its way");
        helper.setBlock(between, Blocks.AIR);
        state.useWithoutItem(helper.getLevel(), player, onPlate(helper, pos, drive.x(), drive.y()));
        helper.assertTrue(box.sim.lever == drive.lever(), "not in drive");
        // along its shaft, a rod from the floor would go through the case
        BlockPos front = at.east(3).below();
        GearLeverBlockEntity low = lever(helper, front);
        lay(helper, player, rods, front, Direction.UP);
        lay(helper, player, rods, at, Direction.EAST);
        helper.assertTrue(low.linkage() == null && clips(rods) == 0, "a rod through the gearbox itself");
        int metres = lever.pieces().getCount();
        helper.setBlock(at, Blocks.AIR);
        helper.startSequence()
            .thenIdle(20)
            .thenExecute(() -> helper.assertTrue(lever.linkage() == Linkage.ROD && lever.gearbox() == null, "gone at once"))
            .thenIdle(40)
            .thenExecute(() -> helper.assertTrue(lever.linkage() == null && dropped(helper, Linkage.ROD) == metres, "on the floor: " + dropped(helper, Linkage.ROD) + " of " + metres))
            .thenSucceed();
    }

    /** Where the server does without rods and cables, a lever works the nearest gearbox by itself. Alone in its batch: it changes the server's settings. */
    @GameTest(template = EMPTY, timeoutTicks = 60, batch = "gears_free")
    public static void leversCanDoWithoutLinkages(GameTestHelper helper) {
        GearboxBlockEntity box = put(helper, GearboxSpec.MANUAL, BOX, Direction.NORTH, Direction.SOUTH);
        GearLeverBlockEntity lever = lever(helper, new BlockPos(2, 3, 3));
        helper.assertTrue(!lever.connectNearest() && lever.gearbox() == null, "joined across the air");
        Config.LINKAGES.set(false);
        try {
            helper.assertTrue(lever.connectNearest() && lever.gearbox() == box, "no gearbox");
            GearGate.Spot second = GearGate.of(GearboxSpec.MANUAL).spots.stream().filter(s -> s.lever() == 2).findFirst().orElseThrow();
            lever.click(player(helper), second.x(), second.y());
            helper.assertTrue(box.sim.lever == 2, "second gear");
        } finally {
            Config.LINKAGES.set(true);
        }
        helper.assertTrue(lever.gearbox() == null, "still joined");
        helper.succeed();
    }

    /** Levers that worked their gearbox from afar before there were rods and cables go on doing so. */
    @GameTest(template = EMPTY, timeoutTicks = 60, batch = "gears")
    public static void leversOfOldWorldsKeepWorking(GameTestHelper helper) {
        GearboxBlockEntity box = put(helper, GearboxSpec.MANUAL, BOX, Direction.NORTH, Direction.SOUTH);
        BlockPos pos = new BlockPos(2, 3, 3);
        GearLeverBlockEntity lever = lever(helper, pos);
        CompoundTag old = lever.saveWithoutMetadata(helper.getLevel().registryAccess());
        for (String key : List.of("Linkage", "Metres", "Clips")) {
            old.remove(key);
        }
        BlockPos far = BOX.subtract(pos);
        old.putIntArray("Gearbox", new int[]{far.getX(), far.getY(), far.getZ()});
        old.putString("Kind", GearboxSpec.MANUAL.id);
        lever.loadWithComponents(old, helper.getLevel().registryAccess());
        helper.assertTrue(lever.linkage() == Linkage.CABLE && lever.gearbox() == box && lever.route() != null, "lost its gearbox");
        // and what is saved now says the same when it is loaded again
        CompoundTag saved = lever.saveWithoutMetadata(helper.getLevel().registryAccess());
        lever.loadWithComponents(saved, helper.getLevel().registryAccess());
        helper.assertTrue(lever.linkage() == Linkage.CABLE && lever.pieces().getCount() == 5, "after saving: " + lever.pieces());
        helper.succeed();
    }

    // ------------------------------------------------------------------ on a craft

    private static ServerSubLevel assemble(GameTestHelper helper, BlockPos from, BlockPos to) {
        BlockPos a = helper.absolutePos(from), b = helper.absolutePos(to);
        List<BlockPos> blocks = new ArrayList<>();
        BlockPos.betweenClosed(a, b).forEach(p -> {
            if (!helper.getLevel().getBlockState(p).isAir()) {
                blocks.add(p.immutable());
            }
        });
        return SubLevelAssemblyHelper.assembleBlocks(helper.getLevel(), blocks.getFirst(), blocks, new BoundingBox3i(a.getX(), a.getY(), a.getZ(), b.getX(), b.getY(), b.getZ()));
    }

    private static List<BlockEntity> on(ServerSubLevel craft) {
        List<BlockEntity> all = new ArrayList<>();
        var box = craft.getPlot().getBoundingBox();
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            BlockEntity be = craft.getLevel().getBlockEntity(p);
            if (be != null) {
                all.add(be);
            }
        }
        return all;
    }

    private static <T> T find(List<BlockEntity> all, Class<T> kind) {
        return all.stream().filter(kind::isInstance).map(kind::cast).findFirst().orElseThrow(() -> new IllegalStateException("no " + kind.getSimpleName() + " on the craft"));
    }

    /** A craft that is put together round a running gearbox keeps its gear and its lever, and can be shifted. */
    @GameTest(template = EMPTY, timeoutTicks = 400, batch = "gears_craft", skyAccess = true)
    public static void theGearboxGoesWithTheCraft(GameTestHelper helper) {
        BlockPos at = new BlockPos(5, 3, 5), pos = new BlockPos(5, 4, 7);
        GearboxBlockEntity first = put(helper, GearboxSpec.MANUAL, at, Direction.NORTH, Direction.SOUTH);
        motor(helper, at.south(), Direction.NORTH, 128);
        helper.setBlock(at.north(), wheel(Direction.Axis.Z));
        helper.setBlock(at.south(2), Blocks.STONE);
        helper.setBlock(pos, ModRegistry.GEAR_LEVER.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        GearLeverBlockEntity onGround = helper.getBlockEntity(pos);
        onGround.link(Linkage.CABLE, List.of(new Laying.Clip(new Vec3(1.2, -1, -1.3), Direction.UP)), helper.absolutePos(at), 3);
        helper.assertTrue(onGround.gearbox() == first, "no gearbox");
        double length = onGround.route().length;
        first.moveTo(3);
        first.sim.lining = 0.8;
        ServerSubLevel[] craft = {null};
        helper.startSequence()
            .thenWaitUntil(() -> near(helper, "third on the ground", Math.abs(speed(helper, at.north())), 128 / 1.40, 0.005))
            .thenExecute(() -> craft[0] = assemble(helper, new BlockPos(3, 3, 3), new BlockPos(7, 5, 8)))
            .thenIdle(20)
            .thenExecute(() -> {
                List<BlockEntity> all = on(craft[0]);
                GearboxBlockEntity box = find(all, GearboxBlockEntity.class);
                GearLeverBlockEntity lever = find(all, GearLeverBlockEntity.class);
                helper.assertTrue(lever.gearbox() == box, "the lever lost its gearbox");
                helper.assertTrue(lever.linkage() == Linkage.CABLE && lever.clips().size() == 1 && Math.abs(lever.route().length - length) < 1e-3, "its cable");
                helper.assertTrue(dropped(helper, Linkage.CABLE) == 0, "a second cable on the floor");
                helper.assertTrue(box.sim.gear == 3 && Math.abs(box.sim.lining - 0.8) < 0.01, "gear " + box.sim.gear + ", lining " + box.sim.lining);
                near(helper, "third on the craft", Math.abs(box.speedOf(Direction.NORTH)), 128 / 1.40, 0.005);
                GearGate.Spot fourth = GearGate.of(GearboxSpec.MANUAL).spots.stream().filter(s -> s.lever() == 4).findFirst().orElseThrow();
                lever.click(helper.makeMockPlayer(GameType.SURVIVAL), fourth.x(), fourth.y());
                helper.assertTrue(box.sim.lever == 3, "a cable that takes no time");
            })
            .thenIdle(40)
            .thenExecute(() -> {
                GearboxBlockEntity box = find(on(craft[0]), GearboxBlockEntity.class);
                KineticBlockEntity wheel = (KineticBlockEntity) craft[0].getLevel().getBlockEntity(box.getBlockPos().north());
                double kg = craft[0].getMassTracker().getMass() * 1000;
                LOG.info("[aeroengines] on the craft: fourth gear turns the wheel at {} rpm, all of it weighs {} kg", f(wheel.getSpeed()), f(kg));
                near(helper, "fourth on the craft", Math.abs(wheel.getSpeed()), 128, 0.005);
                SubLevelContainer.getContainer(helper.getLevel()).removeSubLevel(craft[0], SubLevelRemovalReason.REMOVED);
            })
            .thenSucceed();
    }

    /** Sable knows what each of them weighs, however it is turned and whatever it is made of. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "gears_craft", skyAccess = true)
    public static void theyWeighWhatTheySay(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        BlockPos at = new BlockPos(5, 3, 5);
        for (GearboxSpec spec : GearboxSpec.ALL) {
            for (int weight : new int[]{com.aeroengines.block.EngineBlock.USUAL_WEIGHT, 2}) {
                helper.setBlock(at, box(spec, Direction.EAST, Direction.DOWN).setValue(GearboxBlock.WEIGHT, weight));
                ServerSubLevel craft = assemble(helper, at, at);
                double kg = craft.getMassTracker().getMass() * 1000, should = spec.massKg * com.aeroengines.block.EngineBlock.weightFactor(weight);
                if (Math.abs(kg - should) > 0.02 * should) {
                    wrong.add(spec.id + " of weight " + weight + ": " + f(kg) + " instead of " + f(should));
                }
                SubLevelContainer.getContainer(helper.getLevel()).removeSubLevel(craft, SubLevelRemovalReason.REMOVED);
            }
        }
        helper.assertTrue(wrong.isEmpty(), wrong.toString());
        helper.succeed();
    }
}
