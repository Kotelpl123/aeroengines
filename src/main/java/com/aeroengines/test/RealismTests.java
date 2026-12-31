package com.aeroengines.test;

import com.aeroengines.Config;
import com.aeroengines.ModFluids;
import com.aeroengines.ModRegistry;
import com.aeroengines.block.EngineCore;
import com.aeroengines.block.EngineGeometry;
import com.aeroengines.block.EngineHost;
import com.aeroengines.block.ShaftEngineBlockEntity;
import com.aeroengines.item.OilCanisterItem;
import com.aeroengines.panel.InstrumentPanelBlock;
import com.aeroengines.panel.InstrumentPanelBlockEntity;
import com.aeroengines.sim.EngineSim;
import com.aeroengines.sim.EngineSpec;
import com.aeroengines.sim.PanelFace;
import com.mojang.logging.LogUtils;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.slf4j.Logger;

/** Dev-only checks of oil, dirt, fire, birds, the moments on a craft and the instrument panel; not in the jar. */
@GameTestHolder("aeroengines_realism")
@PrefixGameTestTemplate(false)
public class RealismTests {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String EMPTY = "empty";
    private static final BlockPos MIDDLE = new BlockPos(5, 3, 5);

    // ------------------------------------------------------------------ helpers

    private static Block block(EngineSpec spec) {
        return ModRegistry.ENGINES.get(spec).get();
    }

    private static EngineCore place(GameTestHelper helper, EngineSpec spec, BlockPos pos, Direction facing) {
        helper.setBlock(pos, block(spec).defaultBlockState().setValue(BlockStateProperties.FACING, facing));
        IFluidHandler tanks = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(pos), Direction.UP);
        if (tanks != null) {
            tanks.fill(new FluidStack((spec.fuel == EngineSpec.Fuel.AVGAS ? ModFluids.AVGAS : ModFluids.JET_FUEL).source.get(), 1_000_000), IFluidHandler.FluidAction.EXECUTE);
            if (spec.usesCoolant()) {
                tanks.fill(new FluidStack(Fluids.WATER, 1_000_000), IFluidHandler.FluidAction.EXECUTE);
            }
        }
        return ((EngineHost) helper.getBlockEntity(pos)).core();
    }

    private static void lever(GameTestHelper helper, BlockPos engine, int signal) {
        BlockPos at = engine.east();
        if (helper.getBlockState(at.below()).isAir()) {
            helper.setBlock(at.below(), Blocks.STONE);
        }
        helper.setBlock(at, Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState().setValue(BlockStateProperties.POWER, signal));
    }

    private static void torch(GameTestHelper helper, BlockPos engine, Direction side) {
        helper.setBlock(engine.relative(side), Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, side.getOpposite()));
    }

    /** Clicks the engine with this in the hand. */
    private static void click(GameTestHelper helper, BlockPos pos, Player player, ItemStack with) {
        player.setItemInHand(InteractionHand.MAIN_HAND, with);
        BlockPos at = helper.absolutePos(pos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
        var result = helper.getLevel().getBlockState(at).useItemOn(with, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        if (result == net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION) {
            helper.getLevel().getBlockState(at).useWithoutItem(helper.getLevel(), player, hit);
        }
    }

    private static void near(GameTestHelper helper, String what, double is, double should, double tolerance) {
        helper.assertTrue(Math.abs(is - should) <= Math.abs(should) * tolerance, what + ": " + f(is) + " instead of " + f(should));
    }

    private static String f(double v) {
        return String.format(Locale.ROOT, "%.3f", v);
    }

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

    private static void remove(GameTestHelper helper, ServerSubLevel craft) {
        SubLevelContainer.getContainer(helper.getLevel()).removeSubLevel(craft, SubLevelRemovalReason.REMOVED);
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

    // ------------------------------------------------------------------ moments on a craft

    @GameTest(template = EMPTY, timeoutTicks = 900, batch = "twist1", skyAccess = true)
    public static void aCraftTurnsAgainstItsPropeller(GameTestHelper helper) {
        twist(helper, false);
    }

    @GameTest(template = EMPTY, timeoutTicks = 900, batch = "twist2", skyAccess = true)
    public static void theOtherWayRoundItTurnsTheOtherWay(GameTestHelper helper) {
        twist(helper, true);
    }

    /** About the vertical axis. The craft's own {@code latestAngularVelocity} is worked out from its poses, and trembles. */
    private static double turning(ServerSubLevel craft) {
        return RigidBodyHandle.of(craft).getAngularVelocity(new Vector3d()).y;
    }

    private static void twist(GameTestHelper helper, boolean reversed) {
        BlockPos engine = new BlockPos(5, 3, 5);
        place(helper, EngineSpec.RADIAL, engine, Direction.UP);
        ShaftEngineBlockEntity be = helper.getBlockEntity(engine);
        ScrollValueBehaviour turning = be.getBehaviour(ScrollValueBehaviour.TYPE);
        if (reversed) {
            turning.setValue(1 - turning.getValue());
        }
        helper.setBlock(engine.above(), AllBlocks.SHAFT.getDefaultState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
        helper.setBlock(engine.above(2), BuiltInRegistries.BLOCK.get(ResourceLocation.parse("aeronautics:andesite_propeller")).defaultBlockState()
            .setValue(BlockStateProperties.FACING, Direction.UP));
        for (Direction side : Direction.Plane.HORIZONTAL) {
            helper.setBlock(engine.relative(side, 2), Blocks.STONE);
            torch(helper, engine, side);
        }
        ServerSubLevel[] craft = {null};
        long[] tick = {0};
        double[] before = {0, 0};
        helper.onEachTick(() -> {
            if (craft[0] == null) {
                if (Math.abs(((KineticBlockEntity) helper.getBlockEntity(engine.above(2))).getSpeed()) == (float) EngineSpec.RADIAL.shaftRpm) {
                    craft[0] = assemble(helper, new BlockPos(3, 3, 3), new BlockPos(7, 5, 7));
                    RigidBodyHandle.of(craft[0]).teleport(new Vector3d(craft[0].logicalPose().position()).add(0, 60, 0), new Quaterniond());
                    tick[0] = helper.getTick();
                }
                return;
            }
            // its own network has to come back to life first
            if (helper.getTick() == tick[0] + 20) {
                before[0] = turning(craft[0]);
                before[1] = coreOn(craft[0]).sim.speed;
            } else if (helper.getTick() == tick[0] + 40) {
                EngineCore core = coreOn(craft[0]);
                double speed = ((ShaftEngineBlockEntity) craft[0].getLevel().getBlockEntity(core.pos())).getSpeed();
                double torque = core.sim.powerKw / (Math.abs(speed) * 10 * Math.PI / 30) * Config.THRUST_SCALE.get();
                double inertia = craft[0].getMassTracker().getInertiaTensor().m11();
                double measured = turning(craft[0]) - before[0], expected = -Math.signum(speed) * torque / inertia;
                // the engine itself still speeds up a little, and the air holds the craft back
                expected -= Math.signum(speed) * EngineSpec.RADIAL.inertia * (core.sim.speed - before[1]) * EngineSpec.RADIAL.realRpm * Math.PI / 30 / 1000 * Config.THRUST_SCALE.get() / inertia;
                expected -= DimensionPhysicsData.getUniversalDrag(helper.getLevel()) * (before[0] + turning(craft[0])) / 2;
                LOG.info("[aeroengines] twist, reversed {}: shaft {} rpm, {} kW, torque {} t m2/s2, inertia {} t m2: {} rad/s2, expected {}, turning at {}", reversed, f(speed),
                    f(core.sim.powerKw), f(torque), f(inertia), f(measured), f(expected), craft[0].latestAngularVelocity);
                remove(helper, craft[0]);
                near(helper, "angular acceleration", measured, expected, 0.15);
                helper.assertTrue(speed > 0 == reversed || speed < 0 != reversed, "turning");
                helper.succeed();
            }
        });
    }

    /** A rotary engine that is yawed pitches instead: the angular momentum of its cylinders sees to that. */
    @GameTest(template = EMPTY, timeoutTicks = 400, batch = "twist3", skyAccess = true)
    public static void theRotaryPitchesWhenItIsYawed(GameTestHelper helper) {
        BlockPos engine = new BlockPos(5, 3, 5);
        EngineCore first = place(helper, EngineSpec.ROTARY, engine, Direction.NORTH);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (side != Direction.NORTH) { // nothing in front of the shaft
                helper.setBlock(engine.relative(side, 3), Blocks.STONE);
                helper.setBlock(engine.relative(side, 2), Blocks.STONE);
                torch(helper, engine, side);
            }
        }
        ServerSubLevel[] craft = {null};
        long[] tick = {0};
        Vector3d[] start = {null};
        helper.onEachTick(() -> {
            if (craft[0] == null) {
                if (first.sim.phase == EngineSim.Phase.RUNNING && first.sim.speed > 0.98) {
                    craft[0] = assemble(helper, new BlockPos(2, 3, 2), new BlockPos(8, 4, 8));
                    // heading east, so that world axes and the craft's own are not the same
                    RigidBodyHandle.of(craft[0]).teleport(new Vector3d(craft[0].logicalPose().position()).add(0, 80, 0), new Quaterniond().rotateY(-Math.PI / 2));
                    tick[0] = helper.getTick();
                }
                return;
            }
            if (helper.getTick() == tick[0] + 5) {
                RigidBodyHandle body = RigidBodyHandle.of(craft[0]);
                body.addLinearAndAngularVelocity(new Vector3d(), new Vector3d(0, 0.6, 0).sub(body.getAngularVelocity(new Vector3d())));
                start[0] = null;
            } else if (helper.getTick() == tick[0] + 6) {
                start[0] = new Vector3d(craft[0].latestAngularVelocity); // in the craft's own axes
            } else if (helper.getTick() == tick[0] + 11) {
                EngineCore core = coreOn(craft[0]);
                Vector3d now = new Vector3d(craft[0].latestAngularVelocity);
                ShaftEngineBlockEntity be = (ShaftEngineBlockEntity) craft[0].getLevel().getBlockEntity(core.pos());
                double momentum = EngineSpec.ROTARY.inertia * core.sim.speed * EngineSpec.ROTARY.realRpm * Math.PI / 30 / 1000 * Config.THRUST_SCALE.get();
                // the shaft turns about +z by Create's sign, whichever way the engine looks
                Vector3d spin = new Vector3d(0, 0, Math.signum(be.getTheoreticalSpeed()) * momentum);
                // the frame alone would tumble a little, too
                Vector3d tumble = start[0].cross(craft[0].getMassTracker().getInertiaTensor().transform(new Vector3d(start[0])), new Vector3d());
                Vector3d expected = craft[0].getMassTracker().getInverseInertiaTensor().transform(spin.cross(start[0], new Vector3d()).sub(tumble));
                double measured = (now.x - start[0].x) / 0.25;
                LOG.info("[aeroengines] rotary: momentum {}, turning {} then {}, pitch {} rad/s2, expected {}", f(momentum), start[0], now, f(measured), f(expected.x));
                remove(helper, craft[0]);
                helper.assertTrue(Math.abs(expected.x) > 0.05, "nothing to measure: " + expected);
                near(helper, "pitching", measured, expected.x, 0.25);
                helper.succeed();
            }
        });
    }

    /** Whatever spins in it only passes a wobble round: a light craft with a big rotor must not shake itself up. */
    @GameTest(template = EMPTY, timeoutTicks = 600, batch = "twist4", skyAccess = true)
    public static void aWobbleDoesNotGrow(GameTestHelper helper) {
        BlockPos engine = new BlockPos(5, 3, 5);
        EngineCore first = place(helper, EngineSpec.ROTARY, engine, Direction.NORTH);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (side != Direction.NORTH) {
                helper.setBlock(engine.relative(side, 2), Blocks.OAK_PLANKS);
                torch(helper, engine, side);
            }
        }
        ServerSubLevel[] craft = {null};
        long[] tick = {0};
        double[] energy = {0, 0};
        StringBuilder course = new StringBuilder();
        helper.onEachTick(() -> {
            if (craft[0] == null) {
                if (first.sim.phase == EngineSim.Phase.RUNNING && first.sim.speed > 0.98) {
                    craft[0] = assemble(helper, new BlockPos(2, 3, 2), new BlockPos(8, 4, 8));
                    // at an angle, so that no axis of the craft is one of the world's
                    RigidBodyHandle.of(craft[0]).teleport(new Vector3d(craft[0].logicalPose().position()).add(0, 150, 0), new Quaterniond().rotateXYZ(0.5, 0.8, 0.3));
                    tick[0] = helper.getTick();
                }
                return;
            }
            long since = helper.getTick() - tick[0];
            RigidBodyHandle body = RigidBodyHandle.of(craft[0]);
            if (since == 5) {
                Vector3d push = craft[0].logicalPose().transformNormal(new Vector3d(0.25, 0.1, 0));
                body.addLinearAndAngularVelocity(new Vector3d(body.getLinearVelocity(new Vector3d())).negate(), push.sub(body.getAngularVelocity(new Vector3d())));
            } else if (since >= 7) {
                // held up there, or it would be on the ground before the end
                body.addLinearAndAngularVelocity(new Vector3d(body.getLinearVelocity(new Vector3d())).negate(), new Vector3d());
                Vector3d turning = craft[0].logicalPose().transformNormalInverse(body.getAngularVelocity(new Vector3d()));
                double now = turning.dot(craft[0].getMassTracker().getInertiaTensor().transform(new Vector3d(turning))) / 2;
                if (since == 7) {
                    energy[0] = now;
                }
                energy[1] = Math.max(energy[1], now);
                course.append(since % 20 == 7 ? " " + f(now) : "");
                if (since == 127) {
                    var i = craft[0].getMassTracker().getInertiaTensor();
                    LOG.info("[aeroengines] wobble: {} t, inertia {} {} {} t m2, energy each second{} kJ, at most {}", f(craft[0].getMassTracker().getMass()), f(i.m00()), f(i.m11()), f(i.m22()),
                        course, f(energy[1]));
                    remove(helper, craft[0]);
                    helper.assertTrue(energy[1] < 1.1 * energy[0], "the wobble grew from " + f(energy[0]) + " to " + f(energy[1]));
                    helper.assertTrue(now > 0.05 * energy[0], "it stopped at once: " + f(now));
                    helper.succeed();
                }
            }
        });
    }

    // ------------------------------------------------------------------ oil

    @GameTest(template = EMPTY, timeoutTicks = 60)
    public static void oilGoesInAndComesOut(GameTestHelper helper) {
        EngineCore core = place(helper, EngineSpec.V12, MIDDLE, Direction.NORTH);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(core.sim.oil.level == 1, "a new one from the creative tab is full");
        core.sim.oil.level = 0;
        for (int i = 0; i < 2; i++) {
            click(helper, MIDDLE, player, ModRegistry.OIL_CANISTER.toStack());
            helper.assertTrue(player.getMainHandItem().is(ModRegistry.EMPTY_CANISTER.get()), "an empty canister stays: " + player.getMainHandItem());
        }
        near(helper, "two canisters of twenty litres", core.sim.oil.level, 40 / 45.0, 0.001);
        click(helper, MIDDLE, player, ModRegistry.OIL_CANISTER.toStack());
        near(helper, "the third is not needed whole", OilCanisterItem.litres(player.getMainHandItem()), 15, 0.01);
        helper.assertTrue(core.sim.oil.level > 0.999, "full: " + core.sim.oil.level);

        core.sim.oil.age = 0.6;
        player.getInventory().clearContent();
        click(helper, MIDDLE, player, new ItemStack(ModRegistry.EMPTY_CANISTER.get(), 2));
        helper.assertTrue(player.getInventory().countItem(ModRegistry.USED_OIL_CANISTER.get()) == 1 && player.getInventory().countItem(ModRegistry.EMPTY_CANISTER.get()) == 1,
            "black oil in one of the two: " + player.getInventory().items);
        near(helper, "what is left", core.sim.oil.level, 25 / 45.0, 0.001);

        // a jet has no carburettor, a rocket no oil
        EngineCore rocket = place(helper, EngineSpec.SMALL_ROCKET, MIDDLE.above(2), Direction.UP);
        click(helper, MIDDLE.above(2), player, ModRegistry.OIL_CANISTER.toStack());
        helper.assertTrue(player.getMainHandItem().getDamageValue() == 0 && !rocket.spec.usesOil(), "nowhere to pour it");
        // the state goes with the engine as an item
        ItemStack stack = core.asItem();
        near(helper, "oil on the item", stack.get(ModRegistry.WEAR.get()).oil(), 0.56, 0.02);
        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void withoutOilTheEngineSeizes(GameTestHelper helper) {
        EngineCore core = place(helper, EngineSpec.BOXER, MIDDLE, Direction.NORTH);
        core.sim.oil.level = 0;
        lever(helper, MIDDLE, 14);
        helper.succeedWhen(() -> helper.assertTrue(core.sim.phase == EngineSim.Phase.FAILED, "still " + core.sim.phase + ", " + core.sim.condition));
    }

    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void theKnobOnTheEngineSwitchesCarburettorHeat(GameTestHelper helper) {
        EngineCore core = place(helper, EngineSpec.BOXER, MIDDLE, Direction.NORTH);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        click(helper, MIDDLE, player, ItemStack.EMPTY);
        helper.assertTrue(!core.conditions.carbHeat, "only the dipstick");
        player.setShiftKeyDown(true);
        click(helper, MIDDLE, player, ItemStack.EMPTY);
        helper.assertTrue(core.conditions.carbHeat, "on");
        click(helper, MIDDLE, player, ItemStack.EMPTY);
        helper.assertTrue(!core.conditions.carbHeat, "off");
        helper.succeed();
    }

    // ------------------------------------------------------------------ dirt, birds and fire

    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void sandUnderTheEngineIsDust(GameTestHelper helper) {
        EngineCore clean = place(helper, EngineSpec.TURBOSHAFT, new BlockPos(2, 3, 5), Direction.UP), dusty = place(helper, EngineSpec.TURBOSHAFT, new BlockPos(8, 3, 5), Direction.UP);
        helper.setBlock(new BlockPos(2, 1, 5), Blocks.STONE);
        helper.setBlock(new BlockPos(8, 1, 5), Blocks.SAND);
        helper.setBlock(new BlockPos(8, 0, 5), Blocks.STONE);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(clean.conditions.dust == 0, "over stone " + clean.conditions.dust);
            near(helper, "over sand", dusty.conditions.dust, 5 / 6.0, 0.01);
            LOG.info("[aeroengines] air: humidity {}, {} °C", f(clean.conditions.humidity), f(clean.conditions.airTemp));
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 1200, batch = "birds")
    public static void aJetSwallowsWhatFliesIntoIt(GameTestHelper helper) {
        EngineCore core = place(helper, EngineSpec.TURBOJET, MIDDLE, Direction.NORTH);
        lever(helper, MIDDLE, 14);
        Vec3 mouth = Vec3.atCenterOf(MIDDLE).add(0, -0.3, -1.3);
        Chicken[] bird = {null};
        ItemEntity[] bolt = {null};
        double[] before = {0};
        helper.startSequence()
            .thenWaitUntil(() -> helper.assertTrue(core.sim.phase == EngineSim.Phase.RUNNING && core.sim.speed > 0.95, "running up"))
            .thenExecute(() -> {
                before[0] = core.sim.condition;
                bolt[0] = helper.spawnItem(ModRegistry.REPAIR_KIT.get(), mouth);
            })
            .thenWaitUntil(() -> helper.assertTrue(bolt[0].isRemoved(), "the thing is still there"))
            .thenExecute(() -> {
                helper.assertTrue(core.sim.condition < before[0] - 0.015 && core.sim.condition > before[0] - 0.05, "it cost " + (before[0] - core.sim.condition));
            })
            .thenIdle(40) // its compressor has to catch itself before it pulls again
            .thenExecute(() -> {
                before[0] = core.sim.condition;
                bird[0] = helper.spawnWithNoFreeWill(EntityType.CHICKEN, mouth.add(0, 0, 0.1));
            })
            .thenWaitUntil(() -> helper.assertTrue(!bird[0].isAlive(), "the bird is still there, health " + bird[0].getHealth() + " at " + bird[0].position().subtract(Vec3.atCenterOf(core.pos()))
                + ", engine " + core.sim.phase + " / " + core.sim.trouble + " " + f(core.sim.speed) + ", thrust " + f(core.sim.thrustKn)))
            .thenIdle(2)
            .thenExecute(() -> {
                LOG.info("[aeroengines] a chicken cost the turbojet {}, bangs {}", f(before[0] - core.sim.condition), core.bangs);
                helper.assertTrue(core.sim.condition < before[0] - 0.12, "it cost " + (before[0] - core.sim.condition));
                helper.assertTrue(core.bangs >= 1, "no bang");
            })
            .thenSucceed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 600)
    public static void waterAndTheExtinguisherPutOutAnEngine(GameTestHelper helper) {
        EngineCore core = place(helper, EngineSpec.BOXER, MIDDLE, Direction.NORTH);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        lever(helper, MIDDLE, 10);
        helper.setBlock(MIDDLE.west().below(), Blocks.STONE);
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, MIDDLE.west());
        helper.startSequence()
            .thenWaitUntil(() -> helper.assertTrue(core.sim.phase == EngineSim.Phase.RUNNING, "starting"))
            .thenExecute(() -> core.sim.ignite())
            .thenWaitUntil(() -> helper.assertTrue(core.sim.fire > 0.5 && pig.isOnFire(), "fire " + core.sim.fire))
            .thenExecute(() -> {
                click(helper, MIDDLE, player, new ItemStack(Items.WATER_BUCKET));
                helper.assertTrue(core.sim.fire == 0 && player.getMainHandItem().is(Items.BUCKET), "fire " + core.sim.fire + ", " + player.getMainHandItem());
                core.sim.ignite();
                Vec3 at = Vec3.atCenterOf(helper.absolutePos(MIDDLE));
                player.setPos(at.x - 2.5, at.y - 1.5, at.z);
                player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, at);
                ItemStack extinguisher = ModRegistry.FIRE_EXTINGUISHER.toStack();
                player.setItemInHand(InteractionHand.MAIN_HAND, extinguisher);
                pig.setPos(at.x + 3, at.y, at.z);
                for (int i = 0; i < 2; i++) {
                    extinguisher.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
                }
                helper.assertTrue(core.sim.fire == 0 && extinguisher.getDamageValue() == 2, "fire " + core.sim.fire + ", " + extinguisher.getDamageValue());
            })
            .thenSucceed();
    }

    /** The fuel cock stops the engine and starves a fire. */
    @GameTest(template = EMPTY, timeoutTicks = 900)
    public static void withoutFuelAFireDies(GameTestHelper helper) {
        EngineCore core = place(helper, EngineSpec.TURBOPROP, MIDDLE, Direction.NORTH);
        lever(helper, MIDDLE, 8);
        helper.startSequence()
            .thenWaitUntil(() -> helper.assertTrue(core.sim.phase == EngineSim.Phase.RUNNING, "starting"))
            .thenExecute(() -> core.sim.ignite())
            .thenIdle(60)
            .thenExecute(() -> {
                helper.assertTrue(core.sim.fire > 0.5, "fire " + core.sim.fire);
                core.cutFuel(true);
            })
            .thenWaitUntil(() -> helper.assertTrue(core.sim.fire == 0 && core.sim.trouble == EngineSim.Trouble.FUEL_CUT, "fire " + core.sim.fire + ", " + core.sim.trouble))
            .thenSucceed();
    }

    // ------------------------------------------------------------------ the instrument panel

    /** The place on the panel, x to the right and y up from its middle, as a click in the world. */
    private static BlockHitResult onPanel(GameTestHelper helper, BlockPos pos, double x, double y) {
        BlockState state = helper.getBlockState(pos);
        Vector3f v = InstrumentPanelBlock.turn(state).transform(new Vector3f((float) -x, (float) y, (float) (0.5 - InstrumentPanelBlock.DEPTH)));
        BlockPos at = helper.absolutePos(pos);
        return new BlockHitResult(Vec3.atCenterOf(at).add(v.x, v.y, v.z), Direction.UP, at, false);
    }

    @GameTest(template = EMPTY)
    public static void aPanelIsWiredToItsEngineAndWorksItsSwitches(GameTestHelper helper) {
        EngineCore other = place(helper, EngineSpec.V12, new BlockPos(7, 1, 7), Direction.NORTH);
        EngineCore core = place(helper, EngineSpec.BOXER, new BlockPos(2, 1, 2), Direction.NORTH);
        BlockPos wall = new BlockPos(7, 1, 4), pos = wall.west();
        helper.setBlock(wall, Blocks.STONE);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack stack = ModRegistry.INSTRUMENT_PANEL.toStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos engine = core.pos(), on = helper.absolutePos(wall);
        helper.assertTrue(stack.onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(engine), Direction.UP, engine, false))).consumesAction(), "wiring");
        helper.assertTrue(engine.equals(stack.get(ModRegistry.WIRED_TO.get())), "wired to " + stack.get(ModRegistry.WIRED_TO.get()));
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(on).add(-0.5, 0, 0), Direction.WEST, on, false)));
        helper.assertBlockPresent(ModRegistry.INSTRUMENT_PANEL.get(), pos);
        helper.assertTrue(helper.getBlockState(pos).getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.WEST, "it faces " + helper.getBlockState(pos));
        InstrumentPanelBlockEntity panel = helper.getBlockEntity(pos);
        helper.assertTrue(panel.engine() == core, "not its engine, though the other one is nearer");

        // both switches, however it is put up
        for (AttachFace face : AttachFace.values()) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                BlockState state = helper.getBlockState(pos).setValue(InstrumentPanelBlock.FACE, face).setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
                helper.setBlock(pos, state);
                BlockPos at = helper.absolutePos(pos);
                String how = face + " " + facing;
                for (int i = 0; i < 2; i++) {
                    boolean cut = core.conditions.fuelCut, heat = core.conditions.carbHeat;
                    BlockHitResult hit = onPanel(helper, pos, PanelFace.COCK_X, PanelFace.SWITCH_Y);
                    helper.assertTrue(state.getShape(helper.getLevel(), at).bounds().move(at).inflate(0.01).contains(hit.getLocation()), how + ": the switch is not on the panel");
                    helper.assertTrue(state.useWithoutItem(helper.getLevel(), player, hit).consumesAction(), how + ": no switch there");
                    helper.assertTrue(core.conditions.fuelCut != cut && core.conditions.carbHeat == heat, how + ": fuel cock");
                    state.useWithoutItem(helper.getLevel(), player, onPanel(helper, pos, PanelFace.HEAT_X, PanelFace.SWITCH_Y));
                    helper.assertTrue(core.conditions.carbHeat != heat && core.conditions.fuelCut != cut, how + ": carburettor heat");
                }
                helper.assertTrue(!state.useWithoutItem(helper.getLevel(), player, onPanel(helper, pos, 0, 0.2)).consumesAction(), how + ": a dial is no switch");
            }
        }
        helper.assertTrue(!other.conditions.fuelCut && !other.conditions.carbHeat, "the other engine");
        // a light gives a full signal
        helper.assertTrue(helper.getBlockState(pos).getAnalogOutputSignal(helper.getLevel(), helper.absolutePos(pos)) == 0, "signal without a reason");
        core.sim.oil.level = 0.05;
        helper.assertTrue(helper.getBlockState(pos).getAnalogOutputSignal(helper.getLevel(), helper.absolutePos(pos)) == 15, "no signal without oil");
        helper.succeed();
    }

    /** The cock really shuts off the fuel: the engine runs dry and stops. */
    @GameTest(template = EMPTY, timeoutTicks = 500)
    public static void theFuelCockStopsTheEngine(GameTestHelper helper) {
        EngineCore core = place(helper, EngineSpec.BOXER, MIDDLE, Direction.NORTH);
        BlockPos pos = MIDDLE.west(3);
        helper.setBlock(pos, ModRegistry.INSTRUMENT_PANEL.get());
        lever(helper, MIDDLE, 5);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.startSequence()
            .thenWaitUntil(() -> helper.assertTrue(core.sim.phase == EngineSim.Phase.RUNNING, "not running"))
            .thenExecute(() -> {
                InstrumentPanelBlockEntity panel = helper.getBlockEntity(pos);
                helper.assertTrue(panel.engine() == core, "it did not find the engine on its own");
                panel.flip(player, true);
            })
            .thenWaitUntil(() -> helper.assertTrue(!core.sim.isLit() && core.sim.trouble == EngineSim.Trouble.FUEL_CUT, "still " + core.sim.phase + " " + core.sim.trouble))
            .thenExecute(() -> ((InstrumentPanelBlockEntity) helper.getBlockEntity(pos)).flip(player, true))
            .thenWaitUntil(() -> helper.assertTrue(core.sim.phase == EngineSim.Phase.RUNNING, "it does not start again"))
            .thenSucceed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "panel", skyAccess = true)
    public static void thePanelGoesWithTheCraft(GameTestHelper helper) {
        place(helper, EngineSpec.BOXER, MIDDLE, Direction.NORTH);
        helper.setBlock(MIDDLE.south(), Blocks.STONE);
        helper.setBlock(MIDDLE.south(2), Blocks.STONE);
        BlockPos pos = MIDDLE.south(2).above();
        helper.setBlock(pos, ModRegistry.INSTRUMENT_PANEL.get().defaultBlockState().setValue(InstrumentPanelBlock.FACE, AttachFace.FLOOR));
        InstrumentPanelBlockEntity first = helper.getBlockEntity(pos);
        helper.assertTrue(first.connectNearest(), "no engine");
        ServerSubLevel craft = assemble(helper, new BlockPos(3, 3, 3), new BlockPos(7, 5, 8));
        helper.runAfterDelay(10, () -> {
            EngineCore core = coreOn(craft);
            var box = craft.getPlot().getBoundingBox();
            InstrumentPanelBlockEntity panel = null;
            for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                if (craft.getLevel().getBlockEntity(p) instanceof InstrumentPanelBlockEntity found) {
                    panel = found;
                }
            }
            boolean right = panel != null && panel.engine() == core;
            remove(helper, craft);
            helper.assertTrue(right, panel == null ? "no panel on the craft" : "the panel lost its engine");
            helper.succeed();
        });
    }

    /** Its engine is gone: it takes another one of the same kind, and no other. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void thePanelFindsAnEngineOfTheSameKind(GameTestHelper helper) {
        EngineCore gone = place(helper, EngineSpec.BOXER, new BlockPos(3, 1, 3), Direction.NORTH);
        place(helper, EngineSpec.V12, new BlockPos(3, 1, 7), Direction.NORTH);
        EngineCore same = place(helper, EngineSpec.BOXER, new BlockPos(8, 1, 8), Direction.NORTH);
        BlockPos pos = new BlockPos(3, 1, 5);
        helper.setBlock(pos, ModRegistry.INSTRUMENT_PANEL.get());
        InstrumentPanelBlockEntity panel = helper.getBlockEntity(pos);
        helper.assertTrue(panel.connect(gone.pos()) && panel.engine() == gone, "not connected");
        helper.setBlock(new BlockPos(3, 1, 3), Blocks.AIR);
        helper.succeedWhen(() -> helper.assertTrue(panel.engine() == same, "connected to " + (panel.engine() == null ? "nothing" : panel.engine().spec.id)));
    }

    @GameTest(template = EMPTY)
    public static void usedOilBurns(GameTestHelper helper) {
        ItemStack used = ModRegistry.USED_OIL_CANISTER.toStack();
        helper.assertTrue(used.getBurnTime(null) == 6400, "it burns for " + used.getBurnTime(null));
        helper.assertTrue(used.getCraftingRemainingItem().is(ModRegistry.EMPTY_CANISTER.get()), "the canister is gone");
        helper.succeed();
    }

    // ------------------------------------------------------------------ the power lever and the buckets

    /** Something that gives this signal, on a stone of its own. */
    private static void signal(GameTestHelper helper, BlockPos at, int signal) {
        helper.setBlock(at.below(), Blocks.STONE);
        helper.setBlock(at, Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState().setValue(BlockStateProperties.POWER, signal));
    }

    /** As a player built it: a V12 that points east, with the lever beside its rear half. It would not start before 2.2.2. */
    @GameTest(template = EMPTY, timeoutTicks = 400)
    public static void aLeverBesideTheFarEndStartsAV12(GameTestHelper helper) {
        EngineCore core = place(helper, EngineSpec.V12, MIDDLE, Direction.EAST);
        BlockPos beside = MIDDLE.west().south();
        helper.startSequence()
            .thenIdle(6)
            .thenExecute(() -> {
                helper.assertTrue(core.sim.lacksSignal(), "it does not say what is missing");
                signal(helper, beside, 4);
            })
            .thenWaitUntil(() -> helper.assertTrue(core.conditions.throttle == 4 && core.sim.isLit(), core.conditions.throttle + " " + core.sim.phase + " " + core.sim.trouble))
            .thenExecute(() -> {
                helper.assertTrue(!core.sim.lacksSignal(), "still asks for a signal");
                helper.setBlock(beside, Blocks.AIR);
            })
            .thenIdle(6)
            .thenExecute(() -> helper.assertTrue(core.conditions.throttle == 0 && core.sim.phase == EngineSim.Phase.OFF, core.conditions.throttle + " " + core.sim.phase))
            .thenSucceed();
    }

    /** The very lever and place of that player: Aeronautics' throttle lever on the floor, diagonal to the engine's own block. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void theThrottleLeverOfAeronauticsWorksThereToo(GameTestHelper helper) {
        EngineCore core = place(helper, EngineSpec.V12, MIDDLE, Direction.EAST);
        BlockPos beside = MIDDLE.west().south();
        helper.setBlock(beside.below(), Blocks.STONE);
        helper.setBlock(beside, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("simulated:throttle_lever")).defaultBlockState()
            .setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        var lever = helper.getBlockEntity(beside);
        var tag = lever.saveWithoutMetadata(helper.getLevel().registryAccess());
        tag.putInt("State", 4);
        lever.loadWithComponents(tag, helper.getLevel().registryAccess());
        helper.succeedWhen(() -> helper.assertTrue(core.conditions.throttle == 4 && core.sim.phase == EngineSim.Phase.RUNNING,
            "signal " + core.conditions.throttle + ", " + core.sim.phase + " / " + core.sim.trouble));
    }

    /** The body of every engine, whichever way it points: a lever at its far end works, one with a block between does not. */
    @GameTest(template = EMPTY, timeoutTicks = 60)
    public static void everyEngineFeelsALeverAlongItsWholeLength(GameTestHelper helper) {
        for (EngineSpec spec : EngineSpec.ALL) {
            for (Direction facing : Direction.values()) {
                BlockPos[] body = EngineGeometry.body(spec, facing);
                double rear = EngineGeometry.of(spec).rear();
                int far = 0;
                for (BlockPos p : body) {
                    helper.assertTrue(!p.equals(BlockPos.ZERO), spec + " counts its own block twice");
                    far = Math.max(far, -p.get(facing.getAxis()) * facing.getAxisDirection().getStep());
                }
                helper.assertTrue(far == Math.max(0, (int) Math.ceil(rear - 0.15) - 1), spec + " " + facing + " is " + rear + " m long and reaches " + far + " blocks back");
                helper.assertTrue(body.length == EngineGeometry.body(spec, Direction.NORTH).length, spec + " " + facing + " fills " + body.length);
            }
        }
        helper.assertTrue(EngineGeometry.body(EngineSpec.BOXER, Direction.WEST).length == 0, "the boxer fits in its block");
        BlockPos[] v12 = EngineGeometry.body(EngineSpec.V12, Direction.EAST);
        helper.assertTrue(v12.length == 2 && List.of(v12).contains(new BlockPos(-1, 0, 0)) && List.of(v12).contains(new BlockPos(-2, 0, 0)), "V12: " + List.of(v12));

        // beside the last block of a turboprop, and one further
        EngineCore core = place(helper, EngineSpec.TURBOPROP, MIDDLE, Direction.NORTH);
        signal(helper, MIDDLE.south(2).east(), 3);
        helper.startSequence()
            .thenIdle(6)
            .thenExecute(() -> {
                helper.assertTrue(core.conditions.throttle == 0, "it feels a lever that does not touch it: " + core.conditions.throttle);
                signal(helper, MIDDLE.south().east(), 3);
            })
            .thenIdle(6)
            .thenExecute(() -> {
                helper.assertTrue(core.conditions.throttle == 3, "signal " + core.conditions.throttle);
                // the stronger one counts, wherever it is
                signal(helper, MIDDLE.west(), 9);
            })
            .thenIdle(2)
            .thenExecute(() -> helper.assertTrue(core.conditions.throttle == 9, "signal " + core.conditions.throttle))
            .thenSucceed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "farlever", skyAccess = true)
    public static void theFarEndFeelsALeverOnACraftToo(GameTestHelper helper) {
        place(helper, EngineSpec.V12, MIDDLE, Direction.EAST);
        helper.setBlock(MIDDLE.below(), Blocks.STONE);
        helper.setBlock(MIDDLE.below().south(), Blocks.STONE);
        signal(helper, MIDDLE.west().south(), 7);
        helper.runAfterDelay(2, () -> {
            ServerSubLevel craft = assemble(helper, new BlockPos(3, 2, 4), new BlockPos(6, 3, 6));
            EngineCore core = coreOn(craft);
            core.conditions.throttle = 0;
            helper.runAfterDelay(8, () -> {
                int throttle = core.conditions.throttle;
                remove(helper, craft);
                helper.assertTrue(throttle == 7, "signal on the craft: " + throttle);
                helper.succeed();
            });
        });
    }

    /** Some water tanks are smaller than a bucket. */
    @GameTest(template = EMPTY, timeoutTicks = 40)
    public static void aBucketOfWaterFillsASmallTank(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (EngineSpec spec : new EngineSpec[]{EngineSpec.WANKEL, EngineSpec.ELECTRIC, EngineSpec.V12, EngineSpec.DIESEL}) {
            helper.setBlock(MIDDLE, block(spec).defaultBlockState());
            EngineCore core = ((EngineHost) helper.getBlockEntity(MIDDLE)).core();
            click(helper, MIDDLE, player, new ItemStack(Items.WATER_BUCKET));
            helper.assertTrue(core.second.getFluidAmount() == spec.secondTankMb && core.fuel.isEmpty(), spec + " has " + core.second.getFluidAmount() + " mB of water");
            helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), spec + " left " + player.getMainHandItem());
            // full: the bucket stays as it is
            click(helper, MIDDLE, player, new ItemStack(Items.WATER_BUCKET));
            helper.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET), spec + " swallowed a bucket it had no room for");
            // a little has boiled away
            core.second.drain(200, IFluidHandler.FluidAction.EXECUTE);
            click(helper, MIDDLE, player, new ItemStack(Items.WATER_BUCKET));
            helper.assertTrue(core.second.getFluidAmount() == spec.secondTankMb && player.getMainHandItem().is(Items.BUCKET),
                spec + " topped up: " + core.second.getFluidAmount() + ", " + player.getMainHandItem());
            helper.setBlock(MIDDLE, Blocks.AIR);
        }
        // fuel is too dear to spill
        EngineCore boxer = place(helper, EngineSpec.BOXER, MIDDLE, Direction.NORTH);
        boxer.fuel.drain(300, IFluidHandler.FluidAction.EXECUTE);
        click(helper, MIDDLE, player, new ItemStack(ModFluids.AVGAS.bucket.get()));
        helper.assertTrue(boxer.fuel.getFluidAmount() == 700 && player.getMainHandItem().is(ModFluids.AVGAS.bucket.get()),
            "petrol: " + boxer.fuel.getFluidAmount() + ", " + player.getMainHandItem());
        helper.succeed();
    }
}
