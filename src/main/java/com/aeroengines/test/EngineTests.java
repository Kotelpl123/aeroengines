package com.aeroengines.test;

import com.aeroengines.block.EngineBlock;
import com.aeroengines.AeroEngines;
import com.aeroengines.Config;
import com.aeroengines.EngineWear;
import com.aeroengines.ModFluids;
import com.aeroengines.ModRegistry;
import com.aeroengines.block.EngineCore;
import com.aeroengines.block.EngineHost;
import com.aeroengines.block.ShaftEngineBlockEntity;
import com.aeroengines.sim.EngineSim;
import com.aeroengines.sim.EngineSpec;
import com.mojang.logging.LogUtils;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.block.propeller.BlockEntityPropeller;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/** Dev-only checks in a real server with Create, Sable and Aeronautics (gradlew runGameTestServer); not in the jar. */
@GameTestHolder(AeroEngines.MODID)
@PrefixGameTestTemplate(false)
public class EngineTests {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String EMPTY = "empty";
    private static final int RECIPES = 233;
    private static final BlockPos MIDDLE = new BlockPos(5, 3, 5);
    private static final Direction.Axis Z = Direction.Axis.Z;

    // ------------------------------------------------------------------ helpers

    private static Block block(EngineSpec spec) {
        return ModRegistry.ENGINES.get(spec).get();
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElseThrow(() -> new IllegalStateException("no block " + id));
    }

    private static EngineCore place(GameTestHelper helper, EngineSpec spec, BlockPos pos, Direction facing) {
        helper.setBlock(pos, block(spec).defaultBlockState().setValue(BlockStateProperties.FACING, facing));
        EngineCore core = ((EngineHost) helper.getBlockEntity(pos)).core();
        fill(helper, pos, spec);
        if (spec.family.usesCharge()) {
            helper.assertTrue(core.sim.charge == 0, "a new one comes empty");
            core.sim.charge = 1; // by hand in the game; that would also keep it from lighting until the lever has been at 0
        }
        return core;
    }

    /** Fills the tanks the way a pipe does. */
    private static void fill(GameTestHelper helper, BlockPos pos, EngineSpec spec) {
        EngineCore core = ((EngineHost) helper.getBlockEntity(pos)).core();
        if (spec.family.usesCurrent()) {
            charge(helper, pos);
        }
        IFluidHandler tanks = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(pos), Direction.UP);
        helper.assertTrue((tanks != null) == (spec.fuelTankMb + spec.secondTankMb > 0), "fluid handler: " + tanks);
        if (tanks == null) {
            return;
        }
        ModFluids.Entry fuel = switch (spec.fuel) {
            case AVGAS -> ModFluids.AVGAS;
            case HYDROGEN -> ModFluids.LIQUID_HYDROGEN;
            case KEROSENE, NONE -> ModFluids.JET_FUEL;
        };
        tanks.fill(new FluidStack(fuel.source.get(), 1_000_000), IFluidHandler.FluidAction.EXECUTE);
        if (spec.usesOxidizer()) {
            tanks.fill(new FluidStack(ModFluids.LIQUID_OXYGEN.source.get(), 1_000_000), IFluidHandler.FluidAction.EXECUTE);
        } else if (spec.usesCoolant()) {
            tanks.fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1_000_000), IFluidHandler.FluidAction.EXECUTE);
        }
        helper.assertTrue(core.fuel.getFluidAmount() == spec.fuelTankMb, "fuel tank not full: " + core.fuel.getFluidAmount());
        helper.assertTrue(core.second == null || core.second.getFluidAmount() == spec.secondTankMb, "second tank not full");
    }

    private static IEnergyStorage energy(GameTestHelper helper, BlockPos pos) {
        IEnergyStorage energy = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(pos), Direction.UP);
        helper.assertTrue(energy != null, "takes no energy");
        return energy;
    }

    /** Fills an engine or a battery with current. */
    private static void charge(GameTestHelper helper, BlockPos pos) {
        IEnergyStorage energy = energy(helper, pos);
        while (energy.receiveEnergy(1_000_000, false) > 0) {
            // a cable takes its time as well
        }
        helper.assertTrue(energy.getEnergyStored() == energy.getMaxEnergyStored(), "not full: " + energy.getEnergyStored());
    }

    /** A weighted pressure plate beside the engine stands in for a lever with 15 notches. */
    private static void lever(GameTestHelper helper, BlockPos engine, int signal) {
        BlockPos at = engine.east();
        if (!helper.getBlockState(at.below()).is(Blocks.STONE)) {
            helper.setBlock(at.below(), Blocks.STONE);
        }
        helper.setBlock(at, Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState().setValue(BlockStateProperties.POWER, signal));
    }

    /** The shaft has reached the speed it should have at full power. */
    private static boolean upToSpeed(KineticBlockEntity be, EngineSpec spec) {
        return Math.abs(be.getSpeed()) == (float) spec.shaftRpm;
    }

    private static String f(double v) {
        return String.format(Locale.ROOT, "%.3f", v);
    }

    private static void near(GameTestHelper helper, String what, double got, double wanted, double tolerance) {
        helper.assertTrue(Math.abs(got - wanted) <= tolerance * Math.abs(wanted), what + ": got " + f(got) + ", wanted " + f(wanted));
    }

    // ------------------------------------------------------------------ every engine starts and settles

    @GameTestGenerator
    public static Collection<TestFunction> everyEngineRuns() {
        List<TestFunction> tests = new ArrayList<>();
        for (EngineSpec spec : EngineSpec.ALL) {
            if (spec == EngineSpec.RAMJET || spec == EngineSpec.ION) {
                continue; // not on the ground; they have tests of their own
            }
            tests.add(new TestFunction("runs", "runs_" + spec.id, AeroEngines.MODID + ":" + EMPTY, Rotation.NONE, 2000, 0, true,
                helper -> runs(helper, spec)));
        }
        return tests;
    }

    private static void runs(GameTestHelper helper, EngineSpec spec) {
        EngineCore core = place(helper, spec, MIDDLE, Direction.NORTH);
        // engines without a boost only give all they have at the last notch
        int full = spec.hasBoost() ? 14 : 15;
        // piston engines are warmed up first, as they should be
        lever(helper, MIDDLE, spec.family == EngineSpec.Family.PISTON ? 5 : full);
        long[] settled = {-1}, warm = {0};
        int hold = spec.usesOxidizer() ? 60 : 160;
        if (spec.usesOxidizer() || spec.family.usesCurrent()) {
            // the biggest ones empty their own tanks in seconds
            helper.onEachTick(() -> fill(helper, MIDDLE, spec));
        }
        helper.succeedWhen(() -> {
            if (core.conditions.throttle == 5 && core.sim.phase == EngineSim.Phase.RUNNING && core.sim.temperature > EngineSim.WARM + 2) {
                warm[0] = helper.getTick();
                lever(helper, MIDDLE, full);
            }
            helper.assertTrue(core.conditions.throttle == full, "signal is " + core.conditions.throttle);
            helper.assertTrue(core.sim.phase == EngineSim.Phase.RUNNING, core.sim.phase + " / " + core.sim.trouble);
            helper.assertTrue(core.sim.speed > 0.985, "speed only " + f(core.sim.speed));
            if (settled[0] < 0) {
                settled[0] = helper.getTick();
            }
            // hold it for a while: it must not overheat or wear at full continuous power
            helper.assertTrue(helper.getTick() > settled[0] + hold, "still holding");
            helper.assertTrue(core.sim.condition > (spec.lifeSeconds > 0 ? 0.99 : 0.999), "worn to " + f(core.sim.condition));
            helper.assertTrue(core.sim.temperature < spec.limitMax, "too hot: " + f(core.sim.temperature));
            if (spec.family.drivesShaft()) {
                KineticBlockEntity be = helper.getBlockEntity(MIDDLE);
                near(helper, "shaft rpm", Math.abs(be.getSpeed()), spec.shaftRpm, 0.001);
            } else {
                // the test world lies at 1.5 atm, which a rocket nozzle pays for
                double wanted = spec.usesOxidizer() || spec.family == EngineSpec.Family.SOLID
                    ? spec.vacuumThrustKn - (spec.vacuumThrustKn - spec.thrustKn) * core.conditions.pressure : spec.thrustKn;
                helper.assertTrue(core.sim.thrustKn > 0.9 * wanted, "thrust only " + f(core.sim.thrustKn) + " of " + f(wanted));
            }
            LOG.info("[aeroengines] {}: warm after {} s, at full power after {} s, {} °C, pressure {}, thrust {} kN, comparator {}", spec.id,
                f(warm[0] / 20.0), f(settled[0] / 20.0),
                f(core.sim.temperature), f(core.conditions.pressure), f(core.sim.thrustKn), core.comparatorSignal());
        });
    }

    // ------------------------------------------------------------------ Create network

    /** Two crushing wheels are within the boxer's power, three are not: it stalls, and starts again with less load. */
    @GameTest(template = EMPTY, timeoutTicks = 1500)
    public static void boxerCarriesItsPowerAndStallsAboveIt(GameTestHelper helper) {
        BlockPos engine = new BlockPos(5, 3, 7);
        EngineCore core = place(helper, EngineSpec.BOXER, engine, Direction.NORTH);
        BlockState wheel = AllBlocks.CRUSHING_WHEEL.getDefaultState().setValue(RotatedPillarBlock.AXIS, Z);
        for (int i = 1; i <= 2; i++) {
            helper.setBlock(engine.north(i), wheel);
        }
        lever(helper, engine, 14);
        KineticBlockEntity be = helper.getBlockEntity(engine);
        int[] stage = {0};
        helper.onEachTick(() -> {
            KineticBlockEntity first = helper.getBlockEntity(engine.north());
            switch (stage[0]) {
                case 0 -> {
                    if (upToSpeed(first, EngineSpec.BOXER) && core.sim.speed > 0.998 && helper.getTick() % 20 == 0) {
                        helper.assertFalse(first.isOverStressed(), "overstressed by two wheels");
                        double capacity = be.calculateAddedStressCapacity() * 256;
                        near(helper, "stress capacity", capacity, 112 * 40, 0.06);
                        near(helper, "power", core.sim.powerKw, 2 * 8 * 256 / 40.0, 0.05);
                        LOG.info("[aeroengines] boxer: capacity {} SU, delivers {} kW, burns {} mB/s", f(capacity), f(core.sim.powerKw),
                            f(EngineCore.millibucketsPerTick(core.sim.fuelKgS, 0.72) * 20));
                        helper.setBlock(engine.north(3), wheel);
                        stage[0] = 1;
                    }
                }
                case 1 -> {
                    if (core.sim.trouble == EngineSim.Trouble.OVERLOADED) {
                        helper.assertFalse(core.sim.isLit(), "still lit");
                        helper.setBlock(engine.north(3), Blocks.AIR);
                        lever(helper, engine, 0);
                        stage[0] = 2;
                    }
                }
                case 2 -> {
                    if (core.sim.trouble == EngineSim.Trouble.NONE && core.sim.speed == 0) {
                        lever(helper, engine, 14);
                        stage[0] = 3;
                    }
                }
                default -> {
                    if (core.sim.speed > 0.985 && Math.abs(first.getSpeed()) == 256 && !first.isOverStressed()) {
                        helper.succeed();
                    }
                }
            }
        });
    }

    /** With the redstone gone the engine stops and lets go of the shaft; the blocks on it stay in place. */
    @GameTest(template = EMPTY, timeoutTicks = 900)
    public static void shaftStopsWithTheEngine(GameTestHelper helper) {
        BlockPos engine = new BlockPos(5, 3, 7);
        EngineCore core = place(helper, EngineSpec.V12, engine, Direction.NORTH);
        BlockState shaft = AllBlocks.SHAFT.getDefaultState().setValue(RotatedPillarBlock.AXIS, Z);
        helper.setBlock(engine.north(), shaft);
        helper.setBlock(engine.north(2), shaft);
        lever(helper, engine, 14);
        boolean[] cut = {false};
        helper.onEachTick(() -> {
            KineticBlockEntity far = helper.getBlockEntity(engine.north(2));
            if (!cut[0] && upToSpeed(far, EngineSpec.V12)) {
                lever(helper, engine, 0);
                cut[0] = true;
            } else if (cut[0] && core.sim.speed == 0 && far.getSpeed() == 0) {
                helper.assertBlockPresent(AllBlocks.SHAFT.get(), engine.north());
                helper.assertBlockPresent(AllBlocks.SHAFT.get(), engine.north(2));
                helper.succeed();
            }
        });
    }

    // ------------------------------------------------------------------ fuel, afterburner

    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void afterburnerCostsFuelAndGivesThrust(GameTestHelper helper) {
        EngineSpec spec = EngineSpec.TURBOJET;
        EngineCore core = place(helper, spec, MIDDLE, Direction.NORTH);
        lever(helper, MIDDLE, 14);
        double[] dry = {0, 0, 0};
        long[] mark = {-1, -1};
        int[] before = {0};
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            if (mark[0] < 0 && core.sim.speed > 0.995) {
                mark[0] = tick;
                before[0] = core.fuel.getFluidAmount();
            } else if (mark[0] >= 0 && mark[1] < 0 && tick == mark[0] + 100) {
                dry[0] = core.sim.thrustKn;
                dry[1] = (before[0] - core.fuel.getFluidAmount()) / 5.0;
                near(helper, "dry fuel flow mB/s", dry[1], EngineCore.millibucketsPerTick(core.sim.fuelKgS, 0.8) * 20, 0.05);
                lever(helper, MIDDLE, 15);
                mark[1] = tick;
            } else if (mark[1] >= 0 && tick == mark[1] + 80) {
                before[0] = core.fuel.getFluidAmount();
            } else if (mark[1] >= 0 && tick == mark[1] + 180) {
                double wet = (before[0] - core.fuel.getFluidAmount()) / 5.0;
                LOG.info("[aeroengines] turbojet: dry {} kN at {} mB/s, afterburner {} kN at {} mB/s, {} °C", f(dry[0]), f(dry[1]),
                    f(core.sim.thrustKn), f(wet), f(core.sim.temperature));
                near(helper, "afterburner thrust gain", core.sim.thrustKn / dry[0], 22.2 / 15.6, 0.03);
                near(helper, "afterburner fuel gain", wet / dry[1], 1.33 / 0.546, 0.06);
                helper.succeed();
            }
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 600)
    public static void stopsWithoutFuel(GameTestHelper helper) {
        EngineCore core = place(helper, EngineSpec.TURBOSHAFT, MIDDLE, Direction.NORTH);
        lever(helper, MIDDLE, 15);
        boolean[] drained = {false};
        helper.onEachTick(() -> {
            if (!drained[0] && core.sim.phase == EngineSim.Phase.RUNNING) {
                core.fuel.drain(1_000_000, IFluidHandler.FluidAction.EXECUTE);
                drained[0] = true;
            } else if (drained[0] && core.sim.trouble == EngineSim.Trouble.NO_FUEL) {
                helper.assertFalse(core.sim.isLit(), "runs on nothing");
                helper.succeed();
            }
        });
    }

    /** A big rocket needs more than pipes can carry: it drinks from a tank that touches it. */
    @GameTest(template = EMPTY, timeoutTicks = 60)
    public static void enginesDrinkFromTheTankBeside(GameTestHelper helper) {
        BlockPos tank = MIDDLE.above();
        helper.setBlock(tank, AllBlocks.FLUID_TANK.getDefaultState());
        helper.runAfterDelay(5, () -> {
            IFluidHandler inside = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(tank), Direction.DOWN);
            helper.assertTrue(inside != null, "the tank has no fluid handler");
            int filled = inside.fill(new FluidStack(ModFluids.LIQUID_HYDROGEN.source.get(), 8000), IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(filled == 8000, "the tank took " + filled);
            helper.setBlock(MIDDLE, block(EngineSpec.LARGE_HYDROGEN_ROCKET).defaultBlockState());
            EngineCore core = ((EngineHost) helper.getBlockEntity(MIDDLE)).core();
            helper.succeedWhen(() -> helper.assertTrue(core.fuel.getFluidAmount() == 8000 && inside.getFluidInTank(0).isEmpty(),
                "engine has " + core.fuel.getFluidAmount() + ", tank " + inside.getFluidInTank(0).getAmount()));
        });
    }

    // ------------------------------------------------------------------ current

    /** One crushing wheel is 51 kW: the battery has to lose exactly what the wheel and the motor's losses take. */
    @GameTest(template = EMPTY, timeoutTicks = 500)
    public static void batteryRunsTheElectricEngine(GameTestHelper helper) {
        EngineSpec spec = EngineSpec.ELECTRIC;
        BlockPos engine = new BlockPos(5, 3, 7), battery = engine.south();
        EngineCore core = place(helper, spec, engine, Direction.NORTH);
        helper.setBlock(battery, ModRegistry.BATTERY.get());
        charge(helper, battery);
        helper.setBlock(engine.north(), AllBlocks.CRUSHING_WHEEL.getDefaultState().setValue(RotatedPillarBlock.AXIS, Z));
        lever(helper, engine, 15);
        long[] from = {-1, 0};
        helper.onEachTick(() -> {
            KineticBlockEntity wheel = helper.getBlockEntity(engine.north());
            if (from[0] < 0 && upToSpeed(wheel, spec) && core.sim.speed > 0.998 && helper.getTick() > 100) {
                from[0] = helper.getTick();
                from[1] = energy(helper, battery).getEnergyStored() + energy(helper, engine).getEnergyStored();
            } else if (from[0] >= 0 && helper.getTick() == from[0] + 100) {
                double perTick = (from[1] - energy(helper, battery).getEnergyStored() - energy(helper, engine).getEnergyStored()) / 100.0;
                double wanted = 8 * spec.shaftRpm / 40 / EngineSpec.MOTOR_EFFICIENCY * 5;
                LOG.info("[aeroengines] electric: {} kW on the shaft, takes {} FE/t, {} °C", f(core.sim.powerKw), f(perTick), f(core.sim.temperature));
                helper.assertFalse(wheel.isOverStressed(), "overstressed");
                near(helper, "FE per tick", perTick, wanted, 0.06);
                helper.succeed();
            }
        });
    }

    /** Switched off and turned by another engine, the electric one charges the battery beside it. */
    @GameTest(template = EMPTY, timeoutTicks = 700)
    public static void electricEngineTurnedByAnotherCharges(GameTestHelper helper) {
        BlockPos engine = new BlockPos(5, 3, 7), generator = engine.north(2), battery = generator.north();
        EngineCore core = place(helper, EngineSpec.BOXER, engine, Direction.NORTH);
        helper.setBlock(engine.north(), AllBlocks.SHAFT.getDefaultState().setValue(RotatedPillarBlock.AXIS, Z));
        helper.setBlock(generator, block(EngineSpec.ELECTRIC).defaultBlockState().setValue(BlockStateProperties.FACING, Direction.SOUTH));
        helper.setBlock(battery, ModRegistry.BATTERY.get());
        EngineCore electric = ((EngineHost) helper.getBlockEntity(generator)).core();
        lever(helper, engine, 14);
        long[] from = {-1, 0};
        helper.onEachTick(() -> {
            if (from[0] < 0 && core.sim.speed > 0.998 && energy(helper, battery).getEnergyStored() > 1000) {
                from[0] = helper.getTick();
                from[1] = energy(helper, battery).getEnergyStored();
            } else if (from[0] >= 0 && helper.getTick() == from[0] + 100) {
                double perTick = (energy(helper, battery).getEnergyStored() - from[1]) / 100.0;
                double kw = EngineSpec.ELECTRIC.powerKw * 256 / EngineSpec.ELECTRIC.shaftRpm;
                LOG.info("[aeroengines] generator: boxer gives {} kW, battery gets {} FE/t", f(core.sim.powerKw), f(perTick));
                near(helper, "FE per tick", perTick, kw * EngineSpec.MOTOR_EFFICIENCY * 5, 0.03);
                near(helper, "load on the boxer", core.sim.powerKw, kw, 0.05);
                helper.assertTrue(electric.sim.phase == EngineSim.Phase.OFF, "the generator is " + electric.sim.phase);
                helper.succeed();
            }
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 60)
    public static void batteriesShareAndKeepTheirCharge(GameTestHelper helper) {
        helper.setBlock(MIDDLE, ModRegistry.BATTERY.get());
        helper.setBlock(MIDDLE.above(), ModRegistry.BATTERY.get());
        IEnergyStorage first = energy(helper, MIDDLE), second = energy(helper, MIDDLE.above());
        for (int i = 0; i < 10; i++) {
            first.receiveEnergy(20_000, false);
        }
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(first.getEnergyStored() == 100_000 && second.getEnergyStored() == 100_000,
                first.getEnergyStored() + " and " + second.getEnergyStored());
            List<ItemStack> drops = Block.getDrops(helper.getBlockState(MIDDLE), helper.getLevel(), helper.absolutePos(MIDDLE), helper.getBlockEntity(MIDDLE),
                null, new ItemStack(Items.IRON_PICKAXE));
            helper.assertTrue(drops.size() == 1 && drops.getFirst().getOrDefault(ModRegistry.STORED_ENERGY.get(), 0) == 100_000, "drops " + drops);
            helper.setBlock(MIDDLE, Blocks.AIR);
            helper.setBlock(MIDDLE.above(), Blocks.AIR);
            helper.setBlock(MIDDLE, ModRegistry.BATTERY.get());
            helper.getBlockEntity(MIDDLE).applyComponentsFromItemStack(drops.getFirst());
            helper.assertTrue(energy(helper, MIDDLE).getEnergyStored() == 100_000, "put back with " + energy(helper, MIDDLE).getEnergyStored());
            helper.succeed();
        });
    }

    // ------------------------------------------------------------------ engines that are loaded by hand

    /** It burns to the end whatever the lever says, and a new grain does not go off in the player's hands. */
    @GameTest(template = EMPTY, timeoutTicks = 600)
    public static void solidRocketBurnsOutAndIsLoadedAgain(GameTestHelper helper) {
        EngineCore core = place(helper, EngineSpec.SOLID, MIDDLE, Direction.NORTH);
        lever(helper, MIDDLE, 1);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        long[] lit = {-1, -1};
        int[] stage = {0};
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            switch (stage[0]) {
                case 0 -> {
                    if (core.sim.isLit()) {
                        lit[0] = tick;
                        lever(helper, MIDDLE, 0); // too late
                        use(helper, player, new ItemStack(ModRegistry.PROPELLANT_GRAIN.get()));
                        helper.assertFalse(player.getMainHandItem().isEmpty(), "loaded while burning");
                        stage[0] = 1;
                    }
                }
                case 1 -> {
                    if (!core.sim.isLit()) {
                        near(helper, "burning time", (tick - lit[0]) / 20.0, 15, 0.06);
                        LOG.info("[aeroengines] JATO burnt {} s", f((tick - lit[0]) / 20.0));
                        lever(helper, MIDDLE, 15);
                        lit[1] = tick;
                        stage[0] = 2;
                    }
                }
                case 2 -> {
                    if (tick == lit[1] + 20) {
                        helper.assertTrue(core.sim.trouble == EngineSim.Trouble.NO_CHARGE, "empty, but " + core.sim.phase + " / " + core.sim.trouble);
                        use(helper, player, new ItemStack(ModRegistry.PROPELLANT_GRAIN.get()));
                        helper.assertTrue(player.getMainHandItem().isEmpty() && core.sim.charge == 1, "not loaded");
                    } else if (tick == lit[1] + 60) {
                        helper.assertFalse(core.sim.isLit(), "went off in the player's hands");
                        lever(helper, MIDDLE, 0);
                    } else if (tick == lit[1] + 80) {
                        lever(helper, MIDDLE, 15);
                        stage[0] = 3;
                    }
                }
                default -> {
                    if (core.sim.isLit() && core.sim.thrustKn > 4) {
                        helper.succeed();
                    }
                }
            }
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void someEnginesDoNotWorkOnTheGround(GameTestHelper helper) {
        BlockPos other = new BlockPos(2, 3, 5);
        EngineCore ramjet = place(helper, EngineSpec.RAMJET, MIDDLE, Direction.NORTH);
        EngineCore ion = place(helper, EngineSpec.ION, other, Direction.NORTH);
        lever(helper, MIDDLE, 15);
        lever(helper, other, 15);
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(ramjet.sim.trouble == EngineSim.Trouble.TOO_SLOW && !ramjet.sim.isLit(), "ramjet: " + ramjet.sim.phase + " / " + ramjet.sim.trouble);
            helper.assertTrue(ion.sim.trouble == EngineSim.Trouble.TOO_DENSE && !ion.sim.isLit(), "ion: " + ion.sim.phase + " / " + ion.sim.trouble);
            helper.succeed();
        });
    }

    // ------------------------------------------------------------------ blocked intake and exhaust

    @GameTest(template = EMPTY, timeoutTicks = 700)
    public static void jetNeedsItsIntakeAndExhaustClear(GameTestHelper helper) {
        EngineCore core = place(helper, EngineSpec.TURBOJET, MIDDLE, Direction.NORTH);
        helper.setBlock(MIDDLE.north(), Blocks.STONE);
        lever(helper, MIDDLE, 14);
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(core.sim.trouble == EngineSim.Trouble.INTAKE_BLOCKED, "intake: " + core.sim.trouble);
            helper.setBlock(MIDDLE.north(), Blocks.AIR);
            helper.setBlock(MIDDLE.south(2), Blocks.STONE);
        });
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(core.sim.trouble == EngineSim.Trouble.EXHAUST_BLOCKED, "exhaust: " + core.sim.trouble);
            helper.setBlock(MIDDLE.south(2), Blocks.AIR);
        });
        helper.runAfterDelay(100, () -> helper.succeedWhen(() ->
            helper.assertTrue(core.sim.phase == EngineSim.Phase.RUNNING, core.sim.phase + " / " + core.sim.trouble)));
    }

    /** A gearbox is a full block and so is a firewall; a piston engine must not take them for a blocked intake and exhaust. */
    @GameTest(template = EMPTY, timeoutTicks = 500)
    public static void pistonEngineRunsBetweenAGearboxAndAFirewall(GameTestHelper helper) {
        EngineCore core = place(helper, EngineSpec.BOXER, MIDDLE, Direction.NORTH);
        helper.setBlock(MIDDLE.south(), Blocks.STONE); // the firewall it is bolted to
        helper.setBlock(MIDDLE.north(), AllBlocks.GEARBOX.getDefaultState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
        lever(helper, MIDDLE, 14);
        helper.succeedWhen(() -> {
            KineticBlockEntity box = helper.getBlockEntity(MIDDLE.north());
            helper.assertTrue(Math.abs(box.getSpeed()) == 256, "gearbox at " + box.getSpeed() + ", " + core.sim.phase + " / " + core.sim.trouble);
        });
    }

    // ------------------------------------------------------------------ wear, starter, items

    @GameTest(template = EMPTY, timeoutTicks = 40)
    public static void wearStaysWithTheBlock(GameTestHelper helper) {
        for (EngineSpec spec : List.of(EngineSpec.BOXER, EngineSpec.LARGE_ROCKET, EngineSpec.ION)) {
            EngineCore core = place(helper, spec, MIDDLE, Direction.NORTH);
            core.sim.condition = 0.42;
            core.sim.starter = 0.30;
            core.sim.charge = 0.25;
            BlockPos pos = helper.absolutePos(MIDDLE);
            List<ItemStack> drops = Block.getDrops(helper.getBlockState(MIDDLE), helper.getLevel(), pos, helper.getBlockEntity(MIDDLE), null,
                new ItemStack(Items.IRON_PICKAXE));
            helper.assertTrue(drops.size() == 1, spec + " drops " + drops);
            EngineWear wear = drops.get(0).get(ModRegistry.WEAR.get());
            helper.assertTrue(wear != null && Math.abs(wear.condition() - 0.42) < 0.001 && Math.abs(wear.starter() - 0.30) < 0.001, "wear is " + wear);

            helper.setBlock(MIDDLE, Blocks.AIR);
            helper.setBlock(MIDDLE, block(spec).defaultBlockState());
            helper.getBlockEntity(MIDDLE).applyComponentsFromItemStack(drops.get(0));
            EngineCore again = ((EngineHost) helper.getBlockEntity(MIDDLE)).core();
            near(helper, "condition", again.sim.condition, 0.42, 0.001);
            near(helper, "starter", again.sim.starter, 0.30, 0.001);
            near(helper, "charge", again.sim.charge, 0.25, 0.001);

            // saved with the world
            var registries = helper.getLevel().registryAccess();
            var tag = helper.getBlockEntity(MIDDLE).saveWithoutMetadata(registries);
            again.sim.condition = 1;
            helper.getBlockEntity(MIDDLE).loadWithComponents(tag, registries);
            near(helper, "condition from the save", again.sim.condition, 0.42, 0.001);
            helper.setBlock(MIDDLE, Blocks.AIR);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 40)
    public static void playerCanFuelChargeAndRepair(GameTestHelper helper) {
        EngineSpec spec = EngineSpec.RADIAL;
        helper.setBlock(MIDDLE, block(spec).defaultBlockState());
        EngineCore core = ((EngineHost) helper.getBlockEntity(MIDDLE)).core();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);

        use(helper, player, new ItemStack(ModFluids.AVGAS.bucket.get()));
        helper.assertTrue(core.fuel.getFluidAmount() == 1000, "a bucket gave " + core.fuel.getFluidAmount());
        helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "left with " + player.getMainHandItem());
        use(helper, player, new ItemStack(ModFluids.JET_FUEL.bucket.get()));
        helper.assertTrue(core.fuel.getFluidAmount() == 1000 && player.getMainHandItem().is(ModFluids.JET_FUEL.bucket.get()), "took jet fuel");

        core.sim.starter = 0;
        use(helper, player, new ItemStack(ModRegistry.STARTER_CARTRIDGE.get(), 2));
        near(helper, "starter", core.sim.starter, 0.5, 0.001);
        helper.assertTrue(player.getMainHandItem().getCount() == 1, "cartridge not used up");
        IEnergyStorage energy = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(MIDDLE), Direction.DOWN);
        helper.assertTrue(energy != null && energy.receiveEnergy(400, false) == 400, "takes no energy");
        near(helper, "starter after 400 FE", core.sim.starter, 0.508, 0.001);

        core.sim.condition = 0;
        core.sim.phase = EngineSim.Phase.FAILED;
        use(helper, player, new ItemStack(ModRegistry.REPAIR_KIT.get()));
        helper.assertTrue(core.sim.phase == EngineSim.Phase.OFF && core.sim.condition == 0.5 && player.getMainHandItem().isEmpty(),
            core.sim.phase + " " + core.sim.condition + " " + player.getMainHandItem());
        helper.succeed();
    }

    private static void use(GameTestHelper helper, Player player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos pos = helper.absolutePos(MIDDLE);
        helper.getBlockState(MIDDLE).useItemOn(player.getMainHandItem(), helper.getLevel(), player, InteractionHand.MAIN_HAND,
            new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    // ------------------------------------------------------------------ creatures

    @GameTest(template = EMPTY, timeoutTicks = 900)
    public static void exhaustBurnsAndIntakeSwallows(GameTestHelper helper) {
        BlockPos engine = new BlockPos(5, 2, 5);
        EngineCore core = place(helper, EngineSpec.TURBOJET, engine, Direction.NORTH);
        for (int x = 3; x <= 7; x++) {
            for (int z = 0; z <= 10; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        lever(helper, engine, 14);
        Pig[] pigs = new Pig[2];
        helper.onEachTick(() -> {
            if (pigs[0] == null && core.sim.speed > 0.95) {
                pigs[0] = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(5.5, 2, 9.2));
                pigs[1] = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(5.5, 2, 3.4));
            } else if (pigs[0] != null && pigs[0].getHealth() < 10 && pigs[1].getHealth() < 10) {
                helper.assertTrue(pigs[0].isOnFire() || pigs[0].isDeadOrDying(), "the pig behind is not on fire");
                helper.succeed();
            }
        });
    }

    // ------------------------------------------------------------------ data files

    @GameTest(template = EMPTY, timeoutTicks = 20)
    public static void recipesAndTagsLoad(GameTestHelper helper) {
        var level = helper.getLevel();
        var recipes = level.getRecipeManager().getRecipes().stream().filter(r -> r.id().getNamespace().equals(AeroEngines.MODID)).toList();
        helper.assertTrue(recipes.size() == RECIPES, "recipes loaded: " + recipes.size());
        for (var item : BuiltInRegistries.ITEM) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            // buckets are filled, and used oil comes out of an engine
            if (id.getNamespace().equals(AeroEngines.MODID) && !id.getPath().endsWith("_bucket") && item != ModRegistry.USED_OIL_CANISTER.get()) {
                helper.assertTrue(recipes.stream().anyMatch(r -> r.value().getResultItem(level.registryAccess()).is(item)), "nothing makes " + id);
            }
        }
        for (var recipe : recipes) {
            helper.assertTrue(recipe.value().getIngredients().stream().noneMatch(i -> !i.isEmpty() && i.getItems().length == 0),
                "unknown ingredient in " + recipe.id());
        }
        helper.assertTrue(ModFluids.AVGAS.source.get().is(ModFluids.PISTON_FUEL) && !ModFluids.JET_FUEL.source.get().is(ModFluids.PISTON_FUEL), "piston fuel tag");
        helper.assertTrue(ModFluids.JET_FUEL.source.get().is(ModFluids.TURBINE_FUEL) && ModFluids.JET_FUEL.source.get().is(ModFluids.ROCKET_FUEL), "jet fuel tags");
        helper.assertTrue(ModFluids.LIQUID_OXYGEN.source.get().is(ModFluids.OXIDIZER), "oxidizer tag");
        helper.assertTrue(ModFluids.LIQUID_HYDROGEN.source.get().is(ModFluids.HYDROGEN) && !ModFluids.JET_FUEL.source.get().is(ModFluids.HYDROGEN), "hydrogen tag");
        for (EngineSpec spec : EngineSpec.ALL) {
            helper.assertTrue(block(spec).defaultBlockState().is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE), spec + " not mineable");
        }
        helper.assertTrue(ModRegistry.BATTERY.get().defaultBlockState().is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE), "battery not mineable");
        helper.succeed();
    }

    /** The ion engine has to have somewhere to work. */
    @GameTest(template = EMPTY, timeoutTicks = 20)
    public static void vacuumCanBeReached(GameTestHelper helper) {
        for (var level : helper.getLevel().getServer().getAllLevels()) {
            int y = level.getMinBuildHeight();
            while (y < 3000 && DimensionPhysicsData.getAirPressure(level, new Vector3d(0, y, 0)) > EngineSim.FLAMEOUT_PRESSURE) {
                y++;
            }
            LOG.info("[aeroengines] {}: pressure at y 64 is {}, jets go out and ion engines work from y {}", level.dimension().location(),
                f(DimensionPhysicsData.getAirPressure(level, new Vector3d(0, 64, 0))), y);
            helper.assertTrue(level.dimension() != net.minecraft.world.level.Level.OVERWORLD || y < 1000, "no vacuum below y " + y);
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------ on a flying craft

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
        return SubLevelAssemblyHelper.assembleBlocks(helper.getLevel(), blocks.get(0), blocks, box);
    }

    private static void remove(GameTestHelper helper, ServerSubLevel craft) {
        SubLevelContainer.getContainer(helper.getLevel()).removeSubLevel(craft, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
    }

    private static EngineCore coreOn(ServerSubLevel craft) {
        var box = craft.getPlot().getBoundingBox();
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (craft.getLevel().getBlockEntity(p) instanceof EngineHost host) {
                return host.core();
            }
        }
        throw new IllegalStateException("the engine did not come along");
    }

    /** Lifts a frame with stones on it with the small rocket: acceleration = thrust / mass - gravity - drag. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "flight1", skyAccess = true)
    public static void smallRocketLiftsWhatItShould(GameTestHelper helper) {
        lift(helper, EngineSpec.SMALL_ROCKET, 1);
    }

    /** The same with the turbojet on its afterburner, standing on its tail. */
    @GameTest(template = EMPTY, timeoutTicks = 700, batch = "flight2", skyAccess = true)
    public static void turbojetLiftsWhatItShould(GameTestHelper helper) {
        lift(helper, EngineSpec.TURBOJET, 1);
    }

    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "flight5", skyAccess = true)
    public static void solidRocketLiftsWhatItShould(GameTestHelper helper) {
        lift(helper, EngineSpec.SOLID, -1); // no legs, those are too heavy for it
    }

    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "flight6", skyAccess = true)
    public static void hydrogenRocketLiftsWhatItShould(GameTestHelper helper) {
        lift(helper, EngineSpec.HYDROGEN_ROCKET, 3);
    }

    /** Thrown upwards at 150 m/s, the ramjet lights and pushes. */
    @GameTest(template = EMPTY, timeoutTicks = 100, batch = "flight7", skyAccess = true)
    public static void ramjetLightsInFlight(GameTestHelper helper) {
        BlockPos engine = new BlockPos(5, 4, 5);
        place(helper, EngineSpec.RAMJET, engine, Direction.UP);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            helper.setBlock(engine.relative(side, 2), Blocks.STONE);
            torch(helper, engine, side);
        }
        ServerSubLevel craft = assemble(helper, new BlockPos(1, 1, 1), new BlockPos(9, 10, 9));
        EngineCore core = coreOn(craft);
        helper.runAfterDelay(2, () -> RigidBodyHandle.of(craft).addLinearAndAngularVelocity(new Vector3d(0, 150, 0), new Vector3d()));
        helper.onEachTick(() -> {
            if (core.sim.phase == EngineSim.Phase.RUNNING && core.sim.speed > 0.95) {
                LOG.info("[aeroengines] ramjet after {} ticks: {} m/s of air, {} kN, pressure {}, {} °C", helper.getTick(), f(core.conditions.airspeed),
                    f(core.sim.thrustKn), f(core.conditions.pressure), f(core.sim.temperature));
                remove(helper, craft);
                near(helper, "ramjet thrust", core.sim.thrustKn, 15.7 * Math.pow(core.conditions.airspeed / 222, 2) * core.conditions.pressure, 0.15);
                helper.succeed();
            }
        });
    }

    /** High above the air, on the current of a battery that came along. */
    @GameTest(template = EMPTY, timeoutTicks = 300, batch = "flight8", skyAccess = true)
    public static void ionEngineWorksInSpace(GameTestHelper helper) {
        EngineSpec spec = EngineSpec.ION;
        BlockPos engine = new BlockPos(5, 4, 5), battery = engine.above();
        helper.setBlock(engine, block(spec).defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        ((EngineHost) helper.getBlockEntity(engine)).core().reload();
        helper.setBlock(battery, ModRegistry.BATTERY.get());
        charge(helper, battery);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            helper.setBlock(engine.relative(side, 2), Blocks.OAK_PLANKS);
            torch(helper, engine, side);
        }
        ServerSubLevel craft = assemble(helper, new BlockPos(1, 1, 1), new BlockPos(9, 10, 9));
        EngineCore core = coreOn(craft);
        helper.runAfterDelay(2, () -> {
            Vector3d up = new Vector3d(craft.logicalPose().position()).add(0, 3000, 0);
            RigidBodyHandle.of(craft).teleport(up, new Quaterniond(craft.logicalPose().orientation()));
        });
        helper.onEachTick(() -> {
            if (helper.getTick() % 50 == 0) {
                LOG.info("[aeroengines] ion: {} / {}, pressure {}, height {}, {} FE", core.sim.phase, core.sim.trouble, f(core.conditions.pressure),
                    f(craft.logicalPose().position().y()), core.storedEnergy());
            }
            if (core.sim.phase == EngineSim.Phase.RUNNING && core.sim.speed > 0.98) {
                LOG.info("[aeroengines] ion after {} ticks: {} N, {} kN in game, {} kW, pressure {}, charge {}", helper.getTick(), f(core.sim.thrustKn * 1000),
                    f(core.scaledThrust()), f(core.sim.electricKw), f(core.conditions.pressure), f(core.sim.charge));
                remove(helper, craft);
                near(helper, "thrust [N]", core.sim.thrustKn * 1000, 5.4, 0.05);
                near(helper, "power [kW]", core.sim.electricKw, 102, 0.05);
                helper.assertTrue(core.storedEnergy() > 0, "the battery gives nothing");
                helper.succeed();
            }
        });
    }

    /** A redstone torch on a block two away from the engine: the lightest way to give it signal 15. */
    private static void torch(GameTestHelper helper, BlockPos engine, Direction side) {
        helper.setBlock(engine.relative(side), Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, side.getOpposite()));
    }

    private static void lift(GameTestHelper helper, EngineSpec spec, int load) {
        Near.run(helper, near -> liftHere(near, spec, load));
    }

    private static void liftHere(GameTestHelper helper, EngineSpec spec, int load) {
        BlockPos engine = new BlockPos(5, 4, 5);
        place(helper, spec, engine, Direction.UP);
        // a light table, the same on every side, with the engine hanging in the middle and perhaps a stone on every leg;
        // the space right above and below the engine stays open
        for (Direction side : Direction.Plane.HORIZONTAL) {
            helper.setBlock(engine.relative(side, 2), Blocks.OAK_PLANKS);
            torch(helper, engine, side);
            for (int y = 1; y <= 4 + load && load >= 0; y++) {
                helper.setBlock(new BlockPos(5, y, 5).relative(side, 3), y > 4 ? Blocks.STONE : Blocks.OAK_FENCE); // not wool: that would be a sail
            }
        }
        ServerSubLevel craft = assemble(helper, new BlockPos(1, 1, 1), new BlockPos(9, 10, 9));
        EngineCore core = coreOn(craft);
        double mass = craft.getMassTracker().getMass();
        double[] start = {Double.NaN, 0};
        long[] tick = {0};
        helper.onEachTick(() -> {
            if (helper.getTick() % 100 == 50) {
                LOG.info("[aeroengines] {} on its craft: {} / {}, speed {}, thrust {}, {} t, height {}, {} m/s", spec.id, core.sim.phase, core.sim.trouble,
                    f(core.sim.speed), f(core.sim.thrustKn), f(mass), f(craft.logicalPose().position().y()), f(craft.latestLinearVelocity.y));
            }
            boolean full = core.sim.speed > 0.99 && (!spec.afterburner || core.sim.boost > 0.99);
            Vector3d here = new Vector3d(craft.logicalPose().position());
            if (Double.isNaN(start[0]) && full && craft.latestLinearVelocity.y > 0.5) {
                start[0] = craft.latestLinearVelocity.y;
                tick[0] = helper.getTick();
            } else if (!Double.isNaN(start[0]) && helper.getTick() == tick[0] + 10) {
                double measured = (craft.latestLinearVelocity.y - start[0]) / 0.5;
                double gravity = -DimensionPhysicsData.getGravity(helper.getLevel(), here).y;
                double up = craft.logicalPose().transformNormal(new Vector3d(0, 1, 0)).y;
                double drag = DimensionPhysicsData.getUniversalDrag(helper.getLevel()) * (start[0] + craft.latestLinearVelocity.y) / 2;
                double expected = core.scaledThrust() * up / mass - gravity - drag;
                LOG.info("[aeroengines] {} lifts {} t: {} m/s2, expected {} m/s2 (thrust {} kN x {}, gravity {}, tilt {})", spec.id, f(mass),
                    f(measured), f(expected), f(core.sim.thrustKn), Config.THRUST_SCALE.get(), f(gravity),
                    f(up));
                remove(helper, craft);
                near(helper, "acceleration", measured, expected, 0.03);
                helper.succeed();
            }
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 60, batch = "mass")
    public static void enginesHaveTheirRealMass(GameTestHelper helper) {
        helper.setBlock(MIDDLE, Blocks.STONE);
        ServerSubLevel stone = assemble(helper, MIDDLE, MIDDLE);
        double stoneMass = stone.getMassTracker().getMass();
        remove(helper, stone);
        for (EngineSpec spec : EngineSpec.ALL) {
            helper.setBlock(MIDDLE, block(spec).defaultBlockState());
            helper.setBlock(MIDDLE.above(), Blocks.STONE);
            ServerSubLevel craft = assemble(helper, MIDDLE, MIDDLE.above());
            double mass = craft.getMassTracker().getMass();
            remove(helper, craft);
            near(helper, spec + " in tonnes", mass - stoneMass, spec.massKg / 1000, 0.002);
        }
        // and the light and heavy ones that can be built, whichever way they face
        for (Direction facing : Direction.values()) {
            for (int weight : new int[]{0, 5, 12}) {
                helper.setBlock(MIDDLE, block(EngineSpec.V12).defaultBlockState().setValue(BlockStateProperties.FACING, facing).setValue(EngineBlock.WEIGHT, weight));
                helper.setBlock(MIDDLE.above(), Blocks.STONE);
                ServerSubLevel craft = assemble(helper, MIDDLE, MIDDLE.above());
                double mass = craft.getMassTracker().getMass();
                remove(helper, craft);
                near(helper, "a V12 of weight " + weight + " facing " + facing, mass - stoneMass, EngineSpec.V12.massKg / 1000 * EngineBlock.weightFactor(weight), 0.002);
            }
        }
        helper.succeed();
    }

    /** A running engine keeps turning Aeronautics' propeller when the craft is assembled round it, and lifts the craft. */
    @GameTest(template = EMPTY, timeoutTicks = 900, batch = "flight3", skyAccess = true)
    public static void radialLiftsACraftWithAPropeller(GameTestHelper helper) {
        propeller(helper, false);
    }

    /** Turning the other way, the propeller pushes the craft down. */
    @GameTest(template = EMPTY, timeoutTicks = 900, batch = "flight4", skyAccess = true)
    public static void reversedRadialPushesDown(GameTestHelper helper) {
        propeller(helper, true);
    }

    private static String propellerOn(ServerSubLevel craft) {
        var box = craft.getPlot().getBoundingBox();
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (craft.getLevel().getBlockEntity(p) instanceof BlockEntityPropeller propeller) {
                return "force " + f(propeller.getScaledThrust()) + ", airflow " + f(propeller.getAirflow()) + ", scaling " + f(propeller.getAirflowScaling())
                    + ", facing " + propeller.getBlockDirection() + ", rpm " + ((KineticBlockEntity) propeller).getSpeed();
            }
        }
        return "no propeller";
    }

    private static void propeller(GameTestHelper helper, boolean reversed) {
        BlockPos engine = new BlockPos(5, 3, 5);
        EngineCore first = place(helper, EngineSpec.RADIAL, engine, Direction.UP);
        ShaftEngineBlockEntity be = helper.getBlockEntity(engine);
        ScrollValueBehaviour turning = be.getBehaviour(ScrollValueBehaviour.TYPE);
        if (reversed) {
            turning.setValue(1 - turning.getValue());
        }
        helper.setBlock(engine.above(), AllBlocks.SHAFT.getDefaultState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
        helper.setBlock(engine.above(2), block("aeronautics:andesite_propeller").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        for (Direction side : Direction.Plane.HORIZONTAL) {
            helper.setBlock(engine.relative(side, 2), Blocks.STONE);
            torch(helper, engine, side);
        }
        ServerSubLevel[] craft = {null};
        double[] ground = {0}, rise = {0};
        long[] tick = {0};
        helper.onEachTick(() -> {
            if (craft[0] == null) {
                if (upToSpeed(helper.getBlockEntity(engine.above(2)), EngineSpec.RADIAL)) {
                    craft[0] = assemble(helper, new BlockPos(3, 3, 3), new BlockPos(7, 5, 7));
                    ground[0] = craft[0].logicalPose().position().y();
                    tick[0] = helper.getTick();
                }
                return;
            }
            if (helper.getTick() == tick[0] + 8) {
                LOG.info("[aeroengines] propeller craft, reversed {}: tick {}, y {}, {} m/s, upright {}, {}", reversed, helper.getTick() - tick[0],
                    f(craft[0].logicalPose().position().y()), f(craft[0].latestLinearVelocity.y),
                    f(craft[0].logicalPose().transformNormal(new Vector3d(0, 1, 0)).y), propellerOn(craft[0]));
            }
            if (helper.getTick() == tick[0] + 8) {
                rise[0] = craft[0].latestLinearVelocity.y;
            }
            if (helper.getTick() == tick[0] + 60) {
                EngineCore core = coreOn(craft[0]);
                double rpm = 0;
                var box = craft[0].getPlot().getBoundingBox();
                for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                    if (craft[0].getLevel().getBlockEntity(p) instanceof KineticBlockEntity k
                        && BuiltInRegistries.BLOCK.getKey(k.getBlockState().getBlock()).getPath().equals("andesite_propeller")) {
                        rpm = Math.abs(k.getSpeed());
                    }
                }
                double moved = craft[0].logicalPose().position().y() - ground[0];
                LOG.info("[aeroengines] radial on a craft, reversed {}: {} {}, propeller {} rpm, {} kW, moved {} m, {} m/s, mass {} t", reversed,
                    core.sim.phase, f(core.sim.speed), f(rpm), f(core.sim.powerKw), f(moved), f(craft[0].latestLinearVelocity.y),
                    f(craft[0].getMassTracker().getMass()));
                remove(helper, craft[0]);
                helper.assertTrue(core.sim.phase == EngineSim.Phase.RUNNING, "engine: " + core.sim.phase + " / " + core.sim.trouble);
                near(helper, "propeller rpm in the air", rpm, EngineSpec.RADIAL.shaftRpm, 0.001);
                // falling freely it would be at -4.4 m/s after 8 ticks
                helper.assertTrue(reversed ? rise[0] < -5 : rise[0] > 1, "after 8 ticks at " + f(rise[0]) + " m/s");
                helper.succeed();
            }
        });
    }
}
