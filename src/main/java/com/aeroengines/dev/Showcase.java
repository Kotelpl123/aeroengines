package com.aeroengines.dev;

import com.aeroengines.AeroEngines;
import com.aeroengines.ModFluids;
import com.aeroengines.ModRegistry;
import com.aeroengines.assembly.AssemblyTableBlock;
import com.aeroengines.assembly.AssemblyTableBlockEntity;
import com.aeroengines.assembly.Tool;
import com.aeroengines.block.BatteryBlockEntity;
import com.aeroengines.block.EngineCore;
import com.aeroengines.block.EngineGeometry;
import com.aeroengines.block.EngineHost;
import com.aeroengines.sim.EngineSim;
import com.aeroengines.client.AssemblyScreen;
import com.aeroengines.client.RobotHand;
import com.aeroengines.mount.EngineCrane;
import com.aeroengines.mount.EngineStandBlock;
import com.aeroengines.sim.EngineSpec;
import com.aeroengines.sim.GearboxSpec;
import com.aeroengines.sim.PartMaterial;
import com.aeroengines.sim.Upgrade;
import com.aeroengines.test.Worker;
import com.mojang.logging.LogUtils;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * DEV ONLY (left out of the jar): {@code gradlew runShowcase}.
 * Makes a flat world, sets up every engine, starts them, takes pictures into run/screenshots and closes the game.
 */
@EventBusSubscriber(modid = AeroEngines.MODID, value = Dist.CLIENT)
public final class Showcase {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Which parts to show: "all", or some of still, run, goggles, flames, broken, speed, facings, fluids, screens, hands, table, crane, exhaust, shaft, gearbox, sound, realism, flight. */
    private static final String PARTS = System.getProperty("aeroengines.showcase", "");
    private static final List<Step> STEPS = new ArrayList<>();
    private static final int Y = -56, SPACING = 14;
    private static int index, wait;
    private static boolean worldRequested, started;
    /** The craft being filmed, and where the camera is from it. */
    private static ServerSubLevel craft;
    private static boolean follow;
    /** Where the camera has been sent; the tour stands still until it is there and sees the ground. */
    private static Vec3 camera;
    private static int late;

    /**
     * Nobody wants to hear 24 engines each time the pictures are taken. The game goes on playing all sounds, so that they can
     * be looked into, but nothing reaches the loudspeakers.
     */
    private static void hush() {
        if (Boolean.getBoolean("aeroengines.showcase.sound")) {
            return;
        }
        try {
            org.lwjgl.openal.AL.getCapabilities();
        } catch (IllegalStateException e) {
            return; // no sound yet
        }
        org.lwjgl.openal.AL10.alListenerf(org.lwjgl.openal.AL10.AL_GAIN, 0);
    }

    private record Step(int waitAfter, Runnable action) {
    }

    /** Called every tick, until it says that it is over. */
    @Nullable
    private static BooleanSupplier going;

    private Showcase() {
    }

    private static boolean part(String name) {
        return PARTS.equals("all") || List.of(PARTS.split(",")).contains(name);
    }

    private static void add(int waitAfter, Runnable action) {
        STEPS.add(new Step(waitAfter, action));
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (PARTS.isEmpty()) {
            return;
        }
        hush();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            if (!worldRequested && mc.screen instanceof TitleScreen) {
                worldRequested = true;
                build();
                createFlatWorld(mc);
            }
            return;
        }
        if (mc.player == null || mc.getSingleplayerServer() == null) {
            return;
        }
        if (!started) {
            started = true;
            wait = 100;
            mc.options.pauseOnLostFocus = false;
            mc.options.fov().set(50);
            mc.getToasts().clear();
            return;
        }
        if (mc.screen != null && mc.screen.isPauseScreen()) {
            mc.setScreen(null);
        }
        if (mc.mouseHandler.isMouseGrabbed()) {
            mc.mouseHandler.releaseMouse();
        }
        listen(mc);
        if (follow && craft != null) {
            var p = craft.logicalPose().position();
            look(p.x() - 7, p.y() + 1, p.z() - 9, p.x(), p.y() - 1.5, p.z());
        }
        if (camera != null && !follow && late < 400
            && (mc.player.position().distanceTo(camera) > 0.5 || !mc.level.getChunkSource().hasChunk(mc.player.chunkPosition().x, mc.player.chunkPosition().z)
                || !mc.levelRenderer.hasRenderedAllSections())) {
            late++;
            return;
        }
        if (late > 40) {
            LOGGER.info("[showcase] waited {} ticks for the world", late);
        }
        late = 0;
        if (going != null) {
            if (going.getAsBoolean()) {
                return;
            }
            going = null;
        }
        if (wait > 0) {
            wait--;
            return;
        }
        if (index < STEPS.size()) {
            Step step = STEPS.get(index++);
            try {
                step.action().run();
            } catch (Throwable t) {
                LOGGER.error("[showcase] step {} failed", index, t);
            }
            wait = step.waitAfter();
        }
    }

    private static void createFlatWorld(Minecraft mc) {
        String name = "aeroengines_showcase_" + System.currentTimeMillis();
        LevelSettings settings = new LevelSettings(name, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(),
            WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(name, settings, new WorldOptions(1L, false, false),
            registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
            mc.screen);
    }

    // ------------------------------------------------------------------ helpers

    private static void cmd(String command) {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command));
    }

    private static void onServer(Consumer<ServerLevel> action) {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> {
            try {
                action.accept(server.overworld());
            } catch (Throwable t) {
                LOGGER.error("[showcase] on the server", t);
            }
        });
    }

    private static void look(double ex, double ey, double ez, double tx, double ty, double tz) {
        double dx = tx - ex, dy = ty - ey, dz = tz - ez;
        double yaw = Math.toDegrees(Math.atan2(dz, dx)) - 90.0;
        double pitch = -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        camera = new Vec3(ex, ey - 1.62, ez);
        cmd(String.format(Locale.ROOT, "tp @a %.3f %.3f %.3f %.2f %.2f", ex, ey - 1.62, ez, yaw, pitch));
    }

    private static void shot(String name) {
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, "aero_" + name + ".png", mc.getMainRenderTarget(), msg -> {
        });
        LOGGER.info("[showcase] screenshot {} at {} fps, {}", name, mc.getFps(), mc.getSoundManager().getDebugString());
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElseThrow();
    }

    private static BlockPos at(EngineSpec spec) {
        return new BlockPos(EngineSpec.ALL.indexOf(spec) * SPACING, Y, 0);
    }

    private static EngineCore core(ServerLevel level, BlockPos pos) {
        return ((EngineHost) level.getBlockEntity(pos)).core();
    }

    private static void place(ServerLevel level, EngineSpec spec, BlockPos pos, Direction facing) {
        level.setBlockAndUpdate(pos, ModRegistry.ENGINES.get(spec).get().defaultBlockState().setValue(BlockStateProperties.FACING, facing));
        EngineCore core = core(level, pos);
        fill(core);
        core.sim.charge = spec.family.usesCharge() ? 1 : 0;
        if (spec == EngineSpec.ELECTRIC || spec == EngineSpec.ION) {
            for (int i = 0; i < 2; i++) {
                BlockPos at = pos.above(i + 1);
                level.setBlockAndUpdate(at, ModRegistry.BATTERY.get().defaultBlockState());
                if (level.getBlockEntity(at) instanceof BatteryBlockEntity battery) {
                    while (battery.energy.receiveEnergy(1_000_000, false) > 0) {
                        // it takes a little at a time
                    }
                }
            }
        }
    }

    private static void fill(EngineCore core) {
        EngineSpec spec = core.spec;
        ModFluids.Entry fuel = spec.fuel == EngineSpec.Fuel.AVGAS ? ModFluids.AVGAS
            : spec.fuel == EngineSpec.Fuel.HYDROGEN ? ModFluids.LIQUID_HYDROGEN : ModFluids.JET_FUEL;
        core.fuel.fill(new FluidStack(fuel.source.get(), 1_000_000), IFluidHandler.FluidAction.EXECUTE);
        if (core.energy != null) {
            core.energy.receiveEnergy(1_000_000, false);
        }
        if (core.second != null) {
            core.second.fill(new FluidStack(spec.usesOxidizer() ? ModFluids.LIQUID_OXYGEN.source.get() : Fluids.WATER, 1_000_000), IFluidHandler.FluidAction.EXECUTE);
        }
    }

    private static void lever(ServerLevel level, BlockPos engine, int signal) {
        BlockPos at = engine.east();
        level.setBlockAndUpdate(at.below(), Blocks.SMOOTH_STONE.defaultBlockState());
        level.setBlockAndUpdate(at, Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState().setValue(BlockStateProperties.POWER, signal));
    }

    private static void allLevers(int signal) {
        onServer(level -> {
            for (EngineSpec spec : EngineSpec.ALL) {
                lever(level, at(spec), signal);
            }
        });
    }

    private static double size(EngineSpec spec) {
        return Math.max(0.95, 0.35 + 0.5 * EngineGeometry.of(spec).blocksBehind());
    }

    /** Looks at an engine from in front of it or from behind. */
    private static void see(EngineSpec spec, boolean front, double farther) {
        BlockPos p = at(spec);
        double d = size(spec) * farther, middle = front ? 0.2 : 1.0;
        look(p.getX() + 0.5 - 2.6 * d, p.getY() + 0.5 + 1.3 * d, p.getZ() + 0.5 + (front ? -3.2 : 4.2) * d,
            p.getX() + 0.5, p.getY() + 0.4, p.getZ() + 0.5 + middle);
    }

    private static void round(String tag, boolean front, double farther) {
        for (EngineSpec spec : EngineSpec.ALL) {
            add(7, () -> see(spec, front, farther));
            add(1, () -> shot(tag + "_" + (EngineSpec.ALL.indexOf(spec) + 1) + "_" + spec.id));
        }
    }

    private static void report(String when) {
        onServer(level -> {
            for (EngineSpec spec : EngineSpec.ALL) {
                EngineSim sim = core(level, at(spec)).sim;
                LOGGER.info("[showcase] {}: {} {} / {}, speed {}, {} C, condition {}", when, spec.id, sim.phase, sim.trouble, sim.speed, sim.temperature, sim.condition);
            }
        });
    }

    private static BlockPos bench(int i) {
        return new BlockPos(20 + 6 * i, -60, 90);
    }

    /** Engines on assembly tables at several stages, the hint under the crosshair, and the screen at every kind of work. */
    private static void tables(Minecraft mc) {
        EngineSpec[] shown = {EngineSpec.BOXER, EngineSpec.RADIAL, EngineSpec.V12, EngineSpec.TURBOJET, EngineSpec.LARGE_TURBOFAN, EngineSpec.SMALL_ROCKET, EngineSpec.HEAVY_ROCKET, EngineSpec.ELECTRIC};
        add(10, () -> onServer(level -> {
            for (int i = 0; i < shown.length; i++) {
                BlockState state = ModRegistry.ASSEMBLY_TABLE.get().defaultBlockState();
                level.setBlockAndUpdate(bench(i), state);
                state.getBlock().setPlacedBy(level, bench(i), state, null, ItemStack.EMPTY);
                AssemblyTableBlock.table(level, bench(i)).begin(AeroEngines.id("engine_assembly/" + shown[i].id));
            }
        }));
        float[] stages = {0.3f, 0.6f, 1};
        for (int stage = 0; stage < stages.length; stage++) {
            int now = stage;
            add(20, () -> {
                onServer(level -> {
                    for (int i = 0; i < shown.length; i++) {
                        AssemblyTableBlockEntity table = AssemblyTableBlock.table(level, bench(i));
                        new Worker().upTo(table, Math.round(table.assembly().steps().size() * stages[now]));
                    }
                });
                seeTable(0);
            });
            for (int i = 0; i < shown.length; i++) {
                int which = i;
                add(8, () -> seeTable(which));
                add(1, () -> shot("t_table_" + (now + 1) + "_" + shown[which].id));
            }
        }
        add(10, () -> {
            cmd("gamemode creative @a");
            mc.options.hideGui = false;
            closeToTable(1);
        });
        add(1, () -> shot("t_hint"));
    }

    private static void openTable(Minecraft mc) {
        add(20, () -> {
            cmd("gamemode creative @a");
            mc.options.hideGui = false;
            onServer(level -> {
                BlockState state = ModRegistry.ASSEMBLY_TABLE.get().defaultBlockState();
                level.setBlockAndUpdate(bench(0), state);
                state.getBlock().setPlacedBy(level, bench(0), state, null, ItemStack.EMPTY);
            });
            closeToTable(0);
        });
    }

    private static void screens(Minecraft mc) {
        openTable(mc);
        screen(mc, "choose", 0, EngineSpec.BOXER, -1, false, table -> {
        }, null);
        screen(mc, "rings", 0, EngineSpec.BOXER, 3, true, table -> {
        }, null);
        screen(mc, "pistons", 0, EngineSpec.BOXER, 3, true, table -> {
            Worker metal = new Worker();
            metal.materials.put("engine_piston", PartMaterial.ALUMINIUM);
            while (metal.act(table, 0)) {
                LOGGER.debug("one piston");
            }
            metal.act(table, 1);
            metal.act(table, 1);
        }, () -> ModRegistry.PARTS.get("engine_piston").toStack(3));
        screen(mc, "holes", 0, EngineSpec.BOXER, 2, true, table -> {
            Worker worker = new Worker();
            while (table.need(0) != AssemblyTableBlockEntity.Need.FASTENER) {
                worker.act(table, 0);
            }
            table.screwIn(0, 1, new Worker.Free(new ItemStack(ModRegistry.ENGINE_BOLT.get())), null);
            table.screwIn(0, 2, new Worker.Free(new ItemStack(ModRegistry.ENGINE_BOLT.get())), null);
        }, () -> new ItemStack(ModRegistry.ENGINE_BOLT.get(), 40));
        screen(mc, "tighten", 0, EngineSpec.RADIAL, 4, true, table -> {
            Worker worker = new Worker();
            while (table.need(0) != AssemblyTableBlockEntity.Need.TIGHTEN) {
                worker.act(table, 0);
            }
        }, () -> table(level(mc), 0).example(0));
        screen(mc, "turbofan", 0, EngineSpec.LARGE_TURBOFAN, 8, true, table -> {
        }, null);
        screen(mc, "upgrades", 0, EngineSpec.V12, 99, false, table -> {
            table.put(0, new Worker.Free(ModRegistry.UPGRADES.get(Upgrade.INTERCOOLER).toStack()), null);
            Worker.screwIn(table, 0, new Worker.Free(new ItemStack(ModRegistry.ENGINE_SCREW.get(), 4)), null);
            table.turn(0, 0, 1, new Worker.Free(Tool.SCREWDRIVER), null);
            table.put(1, new Worker.Free(ModRegistry.UPGRADES.get(Upgrade.RACING_CAMSHAFT).toStack()), null);
        }, () -> ModRegistry.TOOLS.get(Tool.SCREWDRIVER).toStack());
        screen(mc, "list", 0, EngineSpec.V12, 5, false, table -> {
        }, null);
        // where the key shows the work: at a part that is still missing, and to the holes of one that is in
        Object[][] looks = {{EngineSpec.BOXER, 4}, {EngineSpec.BOXER, 12}, {EngineSpec.V12, 2}, {EngineSpec.V12, 3}, {EngineSpec.V12, 16}, {EngineSpec.HEAVY_ROCKET, 2},
            {EngineSpec.HEAVY_ROCKET, 12}, {EngineSpec.TURBOJET, 2}, {EngineSpec.TURBOJET, 9}, {EngineSpec.LARGE_TURBOFAN, 8}, {EngineSpec.LARGE_TURBOFAN, 16}, {EngineSpec.ION, 1}};
        for (Object[] look : looks) {
            EngineSpec spec = (EngineSpec) look[0];
            int step = (int) look[1];
            screen(mc, "look_" + spec.id + "_" + step + "a", 0, spec, step, true, table -> {
            }, null, 2);
            screen(mc, "look_" + spec.id + "_" + step + "b", 0, spec, step, true, table -> {
                Worker worker = new Worker();
                while (table.need(0) != AssemblyTableBlockEntity.Need.FASTENER && table.need(0) != AssemblyTableBlockEntity.Need.TIGHTEN) {
                    worker.act(table, 0);
                }
            }, null, 2);
        }
        add(20, () -> onServer(level -> {
            AssemblyTableBlockEntity table = table(level, 0);
            table.clearContent();
            table.begin(AeroEngines.id("engine_assembly/" + EngineSpec.V12.id));
            Worker worker = new Worker();
            worker.materials.put("engine_piston", PartMaterial.CERAMIC);
            worker.materials.put("cylinder_block", PartMaterial.MAGNESIUM);
            worker.torque = 1.04f;
            worker.upTo(table, 99);
            engine = table.product();
            table.clearContent();
        }));
        add(20, () -> mc.setScreen(new Tooltips(things())));
        add(1, () -> shot("t_tooltips"));
        add(4, () -> mc.setScreen(null));
        add(10, () -> {
            cmd("gamemode spectator @a");
            mc.options.hideGui = true;
        });
    }

    private static ItemStack engine = ItemStack.EMPTY;

    /** What some of the things say about themselves. */
    private static List<ItemStack> things() {
        ItemStack piston = ModRegistry.PARTS.get("engine_piston").toStack();
        com.aeroengines.item.PartItem.setMaterial(piston, PartMaterial.TITANIUM);
        return List.of(engine, piston, ModRegistry.PARTS.get("engine_piston").toStack(), ModRegistry.UPGRADES.get(Upgrade.TURBOCHARGER).toStack(), ModRegistry.TOOLS.get(Tool.OIL_CAN).toStack());
    }

    private static ServerLevel level(Minecraft mc) {
        return mc.getSingleplayerServer().overworld();
    }

    private static AssemblyTableBlockEntity table(ServerLevel level, int i) {
        return AssemblyTableBlock.table(level, bench(i));
    }

    /**
     * A picture of the table's screen, small and large.
     *
     * @param step   how far the engine is; negative for an empty table
     * @param show   whether to go to where the next thing is done
     * @param rest   what is done after the last whole step
     * @param carry  what is on the pointer
     */
    private static void screen(Minecraft mc, String name, int i, EngineSpec spec, int step, boolean show, Consumer<AssemblyTableBlockEntity> rest, @Nullable Supplier<ItemStack> carry) {
        screen(mc, name, i, spec, step, show, rest, carry, 2, 3);
    }

    private static void screen(Minecraft mc, String name, int i, EngineSpec spec, int step, boolean show, Consumer<AssemblyTableBlockEntity> rest, @Nullable Supplier<ItemStack> carry, int... scales) {
        screen(mc, name, i, spec.id, step, show, rest, carry, scales);
    }

    private static void screen(Minecraft mc, String name, int i, String id, int step, boolean show, Consumer<AssemblyTableBlockEntity> rest, @Nullable Supplier<ItemStack> carry, int... scales) {
        add(8, () -> {
            closeToTable(i);
            onServer(level -> {
                AssemblyTableBlockEntity table = table(level, i);
                table.clearContent();
                if (step >= 0) {
                    table.begin(AeroEngines.id("engine_assembly/" + id));
                    new Worker().upTo(table, step);
                    rest.accept(table);
                }
                table.store.setItem(0, ModRegistry.TOOLS.get(Tool.SCREWDRIVER).toStack());
                table.store.setItem(1, ModRegistry.TOOLS.get(Tool.ENGINE_SPANNER).toStack());
                table.store.setItem(Tool.values().length, new ItemStack(ModRegistry.ENGINE_BOLT.get(), 48));
                table.store.setItem(Tool.values().length + 1, ModRegistry.PARTS.get("cylinder").toStack(4));
                table.notifyUpdate();
                level.players().getFirst().openMenu(table, table.getBlockPos());
                if (carry != null) {
                    level.players().getFirst().containerMenu.setCarried(carry.get());
                }
            });
        });
        for (int scale : scales) {
            add(24, () -> {
                mc.options.guiScale().set(scale);
                mc.resizeDisplay();
            });
            if (show) {
                add(24, () -> {
                    if (mc.screen != null) {
                        mc.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_F, 0, 0);
                    }
                });
            }
            if (name.equals("gearboxes")) {
                add(4, () -> {
                    if (mc.screen instanceof AssemblyScreen screen) {
                        new RobotHand(screen).openGearboxes();
                    }
                });
            }
            if (name.equals("list")) {
                add(4, () -> {
                    if (mc.screen instanceof AssemblyScreen screen) {
                        new RobotHand(screen).openList();
                    }
                });
            }
            add(1, () -> shot("t_screen_" + name + "_" + scale));
        }
        add(4, () -> {
            if (mc.screen != null) {
                mc.screen.onClose();
            }
        });
    }

    /** Builds engines with nothing but the mouse, and takes the last step of them apart again. */
    private static void hands(Minecraft mc) {
        openTable(mc);
        for (EngineSpec spec : new EngineSpec[]{EngineSpec.BOXER, EngineSpec.TURBOJET}) {
            RobotHand[] robot = {null};
            add(20, () -> onServer(level -> {
                AssemblyTableBlockEntity table = table(level, 0);
                table.clearContent();
                for (Tool tool : Tool.values()) {
                    table.store.setItem(tool.ordinal(), ModRegistry.TOOLS.get(tool).toStack());
                }
                table.begin(AeroEngines.id("engine_assembly/" + spec.id));
                int at = Tool.values().length;
                Map<Item, Integer> all = new LinkedHashMap<>();
                for (var step : table.assembly().steps()) {
                    step.before().forEach(b -> all.merge(b.getItems()[0].getItem(), step.places(), Integer::sum));
                    all.merge(step.example().getItem(), step.places() * step.each(), Integer::sum);
                    if (step.fastener().item() != null) {
                        all.merge(step.fastener().item(), step.places() * step.fasteners(), Integer::sum);
                    }
                }
                var player = level.players().getFirst();
                player.getInventory().clearContent();
                for (var one : all.entrySet()) {
                    for (int left = one.getValue(); left > 0; left -= one.getKey().getDefaultMaxStackSize()) {
                        ItemStack stack = new ItemStack(one.getKey(), Math.min(left, one.getKey().getDefaultMaxStackSize()));
                        if (at < table.store.getContainerSize()) {
                            table.store.setItem(at++, stack);
                        } else {
                            player.getInventory().add(stack);
                        }
                    }
                }
                table.notifyUpdate();
                player.openMenu(table, table.getBlockPos());
            }));
            add(4, () -> {
                robot[0] = mc.screen instanceof AssemblyScreen screen ? new RobotHand(screen) : null;
                works(robot, spec, false);
            });
            add(2, () -> shot("h_" + spec.id + "_built"));
            add(10, () -> {
                if (robot[0] != null && robot[0].trouble == null) {
                    robot[0].pressButton(1);
                    int[] left = {30};
                    going = () -> robot[0].work(1, true) && left[0]-- > 0;
                }
            });
            add(2, () -> shot("h_" + spec.id + "_open"));
            add(2, () -> works(robot, spec, true));
            add(6, () -> shot("h_" + spec.id + "_apart"));
            add(6, () -> {
                if (mc.screen != null) {
                    mc.screen.onClose();
                }
            });
        }
    }

    private static void works(RobotHand[] robot, EngineSpec spec, boolean apart) {
        int[] ticks = {0}, pause = {0};
        String name = spec.id + (apart ? " apart" : "");
        going = () -> {
            RobotHand hand = robot[0];
            if (hand == null) {
                LOGGER.error("[robot] {}: no screen", name);
                return false;
            }
            if (hand.moment != null) {
                // two ticks for the picture to be drawn
                if (++pause[0] >= 3) {
                    shot("h_" + spec.id + (apart ? "_apart_" : "_") + hand.moment);
                    hand.moment = null;
                    pause[0] = 0;
                }
                return true;
            }
            ticks[0]++;
            if (hand.work(16, apart)) {
                return true;
            }
            if (hand.trouble != null) {
                LOGGER.error("[robot] {}: stuck after {} ticks: {}", name, ticks[0], hand.trouble);
                shot("h_" + spec.id + "_stuck");
            } else {
                LOGGER.info("[robot] {}: done after {} ticks, {} movements, {} presses, quality {}", name, ticks[0], hand.moves, hand.clicks,
                    Minecraft.getInstance().screen instanceof AssemblyScreen screen && screen.getMenu().table != null ? screen.getMenu().table.quality() : -1);
            }
            return false;
        };
    }

    private static void seeTable(int i) {
        BlockPos p = bench(i);
        look(p.getX() - 1.6, p.getY() + 2.6, p.getZ() - 2.6, p.getX(), p.getY() + 1.2, p.getZ() + 0.5);
    }

    private static void closeToTable(int i) {
        BlockPos p = bench(i);
        look(p.getX() + 0.3, p.getY() + 1.62, p.getZ() - 1.6, p.getX() + 0.3, p.getY() + 0.7, p.getZ() + 0.4);
    }

    // ------------------------------------------------------------------ the tour

    private static void build() {
        Minecraft mc = Minecraft.getInstance();
        add(60, () -> {
            for (String rule : new String[]{"doDaylightCycle", "doWeatherCycle", "doMobSpawning"}) {
                cmd("gamerule " + rule + " false");
            }
            cmd("time set 5000");
            cmd("weather clear");
            cmd("gamemode spectator @a");
            onServer(level -> {
                for (EngineSpec spec : EngineSpec.ALL) {
                    BlockPos p = at(spec);
                    for (int y = 1; y <= 4 && !spec.isBig(); y++) {
                        level.setBlockAndUpdate(p.below(y), Blocks.SMOOTH_STONE.defaultBlockState());
                    }
                    place(level, spec, p, Direction.NORTH);
                }
            });
            mc.options.hideGui = true;
        });
        if (part("still")) {
            round("a_front", true, 1);
            round("b_back", false, 1);
        }

        // shafts and propellers on the engines that turn one, then start them all
        add(10, () -> onServer(level -> {
            for (EngineSpec spec : EngineSpec.ALL) {
                if (spec.family.drivesShaft()) {
                    BlockPos p = at(spec).north();
                    level.setBlockAndUpdate(p, AllBlocks.SHAFT.getDefaultState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
                    level.setBlockAndUpdate(p.north(), block(spec == EngineSpec.BOXER ? "aeronautics:wooden_propeller" : "aeronautics:andesite_propeller")
                        .defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH));
                }
            }
        }));
        if (part("run")) {
            add(4, () -> see(EngineSpec.RADIAL, false, 1.4));
            add(62, () -> allLevers(5));
            add(5, () -> shot("c_start_smoke"));
            add(560, () -> see(EngineSpec.TURBOJET, false, 1.4));
            add(40, () -> onServer(level -> {
                for (EngineSpec spec : EngineSpec.ALL) {
                    if (spec.usesOxidizer()) {
                        place(level, spec, at(spec), Direction.NORTH);
                    }
                    lever(level, at(spec), 14);
                }
            }));
            add(60, () -> report("full power"));
            for (EngineSpec spec : EngineSpec.ALL) {
                if (!spec.usesOxidizer() && spec != EngineSpec.RAMJET && spec != EngineSpec.ION) {
                    add(7, () -> see(spec, true, 1.5));
                    add(1, () -> shot("d_running_" + (EngineSpec.ALL.indexOf(spec) + 1) + "_" + spec.id));
                }
            }
        }
        // the goggles, with the GUI on
        if (!part("run") && (part("goggles") || part("flames"))) {
            add(330, () -> onServer(level -> {
                lever(level, at(EngineSpec.V12), 5);
                lever(level, at(EngineSpec.TURBOJET), 14);
            }));
        }
        if (part("goggles")) {
            add(10, () -> {
                cmd("gamemode creative @a");
                cmd("item replace entity @a armor.head with create:goggles");
            });
            for (EngineSpec spec : List.of(EngineSpec.V12, EngineSpec.ELECTRIC, EngineSpec.TURBOJET, EngineSpec.LARGE_ROCKET, EngineSpec.ION)) {
                add(25, () -> {
                    mc.player.getAbilities().flying = true;
                    mc.player.onUpdateAbilities();
                    mc.options.hideGui = false;
                    BlockPos p = at(spec);
                    look(p.getX() - 2.3, p.getY() + 1.3, p.getZ() + 0.5, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.2);
                });
                add(2, () -> {
                    LOGGER.info("[showcase] looking at {}", mc.hitResult);
                    shot("e_goggles_" + spec.id);
                });
            }
            add(10, () -> {
                cmd("gamemode spectator @a");
                mc.options.hideGui = true;
            });
        }

        // flames: afterburner and rockets, by day and by night
        if (part("flames")) {
            for (EngineSpec spec : List.of(EngineSpec.TURBOJET, EngineSpec.FIGHTER, EngineSpec.PULSEJET, EngineSpec.SOLID, EngineSpec.SMALL_ROCKET,
                EngineSpec.LARGE_ROCKET, EngineSpec.HYDROGEN_ROCKET, EngineSpec.LARGE_HYDROGEN_ROCKET, EngineSpec.HEAVY_ROCKET)) {
                add(80, () -> {
                    see(spec, false, spec.isBig() ? 2.8 : 2.2);
                    onServer(level -> {
                        if (spec.usesOxidizer() || spec.family == EngineSpec.Family.SOLID) {
                            place(level, spec, at(spec), Direction.NORTH);
                        }
                        lever(level, at(spec), 15);
                    });
                });
                add(3, () -> shot("f_flame_day_" + spec.id));
                add(25, () -> cmd("time set 18000"));
                add(3, () -> shot("f_flame_night_" + spec.id));
                add(15, () -> cmd("time set 5000"));
            }
        }
        if (part("flames")) {
            BlockPos stand = new BlockPos(40, Y + 6, 30);
            add(90, () -> {
                onServer(level -> {
                    place(level, EngineSpec.LARGE_ROCKET, stand, Direction.UP);
                    lever(level, stand, 15);
                });
                look(stand.getX() - 14, Y + 4, stand.getZ() - 14, stand.getX() + 0.5, Y + 3, stand.getZ() + 0.5);
            });
            add(20, () -> shot("f_test_stand"));
            add(20, () -> shot("f_test_stand2"));
        }
        // broken down
        if (part("broken")) {
            add(60, () -> {
                see(EngineSpec.V12, true, 1.3);
                onServer(level -> {
                    EngineSim sim = core(level, at(EngineSpec.V12)).sim;
                    sim.condition = 0.0001;
                    sim.temperature = 200;
                });
            });
            add(5, () -> shot("g_broken"));
            add(40, () -> allLevers(0));
        }

        // how fast the biggest engines are drawn, with no limit on the frame rate
        if (part("speed")) {
            add(20, () -> {
                mc.options.enableVsync().set(false);
                mc.options.framerateLimit().set(260);
                BlockPos p = at(EngineSpec.FIGHTER);
                look(p.getX() - 12, p.getY() + 5, p.getZ() - 14, p.getX() + 60, p.getY(), p.getZ() + 2);
            });
            for (int i = 0; i < 5; i++) {
                int n = i;
                add(20, () -> LOGGER.info("[showcase] speed {}: {} fps", n, mc.getFps()));
            }
            add(5, () -> {
                shot("p_speed");
                mc.options.framerateLimit().set(60);
            });
        }

        // every facing, for the block models and the turning parts
        if (part("facings")) {
            add(30, () -> {
                onServer(level -> {
                    int i = 0;
                    for (Direction d : Direction.values()) {
                        level.setBlockAndUpdate(new BlockPos(i * 5, Y + 3, 40), ModRegistry.ENGINES.get(EngineSpec.TURBOJET).get().defaultBlockState().setValue(BlockStateProperties.FACING, d));
                        level.setBlockAndUpdate(new BlockPos(i * 5, Y + 9, 40), ModRegistry.ENGINES.get(EngineSpec.RADIAL).get().defaultBlockState().setValue(BlockStateProperties.FACING, d));
                        i++;
                    }
                });
                look(12.5, Y + 7, 20, 12.5, Y + 6, 40);
            });
            add(5, () -> shot("h_facings"));
        }

        // fluids
        if (part("fluids")) {
            add(60, () -> {
                onServer(level -> {
                    int i = 0;
                    for (ModFluids.Entry fluid : ModFluids.ALL) {
                        for (int x = 0; x < 3; x++) {
                            for (int z = 0; z < 3; z++) {
                                level.setBlockAndUpdate(new BlockPos(i * 4 + x, Y - 3, 60 + z), fluid.source.get().defaultFluidState().createLegacyBlock());
                            }
                        }
                        i++;
                    }
                });
                look(5.5, Y + 3, 53, 5.5, Y - 2.5, 61.5);
            });
            add(5, () -> shot("i_fluids"));
        }

        // screens: the creative tab, and every tooltip
        if (part("screens")) {
            add(20, () -> {
                cmd("gamemode creative @a");
                mc.options.hideGui = false;
            });
            add(15, () -> {
                try {
                    var screen = new CreativeModeInventoryScreen(mc.player, mc.level.enabledFeatures(), false);
                    mc.setScreen(screen);
                    CreativeModeTab tab = BuiltInRegistries.CREATIVE_MODE_TAB.stream()
                        .filter(t -> t.getDisplayName().getString().contains("Aero Engines") || BuiltInRegistries.CREATIVE_MODE_TAB.getKey(t).getNamespace().equals(AeroEngines.MODID))
                        .findFirst().orElseThrow();
                    var select = CreativeModeInventoryScreen.class.getDeclaredMethod("selectTab", CreativeModeTab.class);
                    select.setAccessible(true);
                    select.invoke(screen, tab);
                } catch (ReflectiveOperationException e) {
                    LOGGER.error("[showcase] creative tab", e);
                }
            });
            add(5, () -> shot("j_creative_tab"));
            add(15, () -> mc.setScreen(new Tooltips(EngineSpec.ALL.stream().map(s -> new ItemStack(ModRegistry.ENGINES.get(s).get())).toList())));
            add(5, () -> shot("k_tooltips"));
            add(15, () -> mc.setScreen(new Tooltips(BuiltInRegistries.ITEM.stream()
                .filter(i -> BuiltInRegistries.ITEM.getKey(i).getNamespace().equals(AeroEngines.MODID) && !(i instanceof net.minecraft.world.item.BlockItem))
                .map(ItemStack::new).toList())));
            add(5, () -> shot("l_tooltips_parts"));
            add(10, () -> {
                mc.setScreen(null);
                cmd("gamemode spectator @a");
                mc.options.hideGui = true;
            });
        }

        if (part("table")) {
            tables(mc);
        }
        if (part("table") || part("screens")) {
            screens(mc);
        }
        if (part("hands")) {
            hands(mc);
        }
        if (part("whole")) {
            openTable(mc);
            for (EngineSpec spec : new EngineSpec[]{EngineSpec.BOXER, EngineSpec.V12, EngineSpec.LARGE_TURBOFAN, EngineSpec.HEAVY_ROCKET, EngineSpec.RADIAL}) {
                screen(mc, "whole_" + spec.id, 0, spec, 99, false, table -> {
                }, null);
            }
        }

        if (part("crane")) {
            cranes(mc);
        }
        if (part("exhaust")) {
            exhausts(mc);
        }

        if (part("shaft")) {
            shafts();
        }
        if (part("gearbox")) {
            gearboxes(mc);
        }
        if (part("linkage")) {
            linkages(mc);
        }
        if (part("gearbox") || part("boxtable")) {
            gearboxesOnTheTable(mc);
        }
        if (part("sound")) {
            sounds(mc);
        }

        if (part("steam")) {
            steam();
        }
        if (part("glow")) {
            glow(mc);
        }
        if (part("realism") || part("looks")) {
            realism(mc, !part("realism"));
        }

        if (part("flight")) {
            flight("m_rocket_craft", 410, EngineSpec.SMALL_ROCKET);
            flight("n_jet_craft", 460, EngineSpec.TURBOJET);
            flight("o_radial_craft", 510, EngineSpec.RADIAL);
        }

        // the game never finishes saving a world that it is told to close while it is still making new land
        add(160, () -> look(0.5, Y + 3, -6, 0.5, Y, 0.5));
        add(20, () -> {
            LOGGER.info("[showcase] done");
            mc.stop();
        });
    }

    /** Puts pieces one after another, starting at a side of an engine: "P" a pipe, "W" one with tape, "M" "C" "K" "D" "H" "T" "F" the rest. */
    private static void pipes(ServerLevel level, BlockPos engine, String way, String pieces) {
        BlockPos at = engine;
        for (int i = 0; i < pieces.length(); i++) {
            Direction to = switch (way.charAt(Math.min(i, way.length() - 1))) {
                case 'u' -> Direction.UP;
                case 'n' -> Direction.NORTH;
                case 's' -> Direction.SOUTH;
                case 'e' -> Direction.EAST;
                default -> Direction.WEST;
            };
            com.aeroengines.sim.ExhaustPiece piece = switch (pieces.charAt(i)) {
                case 'M' -> com.aeroengines.sim.ExhaustPiece.STRAIGHT_MUFFLER;
                case 'C' -> com.aeroengines.sim.ExhaustPiece.CHAMBER_MUFFLER;
                case 'K' -> com.aeroengines.sim.ExhaustPiece.CATALYTIC_CONVERTER;
                case 'D' -> com.aeroengines.sim.ExhaustPiece.FLAME_DAMPER;
                case 'H' -> com.aeroengines.sim.ExhaustPiece.EXHAUST_HEATER;
                case 'T' -> com.aeroengines.sim.ExhaustPiece.EXHAUST_TIP;
                case 'F' -> com.aeroengines.sim.ExhaustPiece.RAIN_FLAP;
                default -> com.aeroengines.sim.ExhaustPiece.EXHAUST_TUBE;
            };
            ItemStack stack = new ItemStack(ModRegistry.EXHAUST.get(piece).get());
            stack.useOn(new net.minecraft.world.item.context.UseOnContext(level, null, net.minecraft.world.InteractionHand.MAIN_HAND, stack,
                new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(at).add(Vec3.atLowerCornerOf(to.getNormal()).scale(0.5)), to, at, false)));
            BlockPos next = at.relative(to);
            for (int k = 1; k < 4 && !(level.getBlockState(next).getBlock() instanceof com.aeroengines.exhaust.ExhaustPart); k++) {
                next = next.relative(to); // behind a long engine
            }
            at = next;
            if (pieces.charAt(i) == 'W') {
                level.setBlockAndUpdate(at, level.getBlockState(at).setValue(com.aeroengines.exhaust.ExhaustTubeBlock.WRAPPED, true));
            }
        }
    }

    /** Every engine that has pipes, with a line that shows other pieces each time; standing still, then at work, by day and by night. */
    private static void exhausts(Minecraft mc) {
        int x = 700, z = 0;
        List<EngineSpec> engines = EngineSpec.ALL.stream().filter(EngineSpec::hasExhaustPipes).toList();
        // which way each piece goes from the one before, and what it is
        String[][] lines = {{"wuu", "PCT"}, {"wwwu", "PMPF"}, {"suu", "PMT"}, {"uu", "PT"}, {"wwwu", "WHPT"}, {"suu", "PKF"}, {"uuu", "WWT"}, {"suu", "PDT"}, {"wuu", "PMT"}, {"sss", "PMT"}};
        add(80, () -> look(x + 20, Y + 6, -12, x + 20, Y + 2, 2));
        add(80, () -> onServer(level -> {
            for (int i = 0; i < engines.size(); i++) {
                BlockPos at = new BlockPos(x + 8 * i, Y + 2, z);
                for (int dx = -1; dx <= 1; dx++) {
                    level.setBlockAndUpdate(at.offset(dx, -3, 0), Blocks.SMOOTH_STONE.defaultBlockState());
                }
                level.setBlockAndUpdate(at.below(2), Blocks.SMOOTH_STONE.defaultBlockState());
                level.setBlockAndUpdate(at.below(), ModRegistry.ENGINE_STAND.get().defaultBlockState().setValue(EngineStandBlock.BOLTS, 8));
                mounted(level, engines.get(i), at, Direction.NORTH, Direction.DOWN, 2 * com.aeroengines.mount.EngineMount.bolts(engines.get(i)));
                pipes(level, at, lines[i][0], lines[i][1]);
            }
        }));
        add(4, () -> shot("s_exhausts"));
        for (int i = 0; i < engines.size(); i++) {
            double cx = x + 8 * i + 0.5;
            String name = engines.get(i).id;
            add(25, () -> look(cx - 3.4, Y + 4.4, -2.6, cx, Y + 2.9, 1));
            add(4, () -> shot("s_front_" + name));
            add(25, () -> look(cx + 3.2, Y + 4.2, 4.6, cx, Y + 2.9, 0.8));
            add(4, () -> shot("s_back_" + name));
        }
        add(260, () -> onServer(level -> {
            for (int i = 0; i < engines.size(); i++) {
                lever(level, new BlockPos(x + 8 * i, Y + 2, z), 9);
            }
        }));
        for (int i : new int[]{0, 1, 4, 5, 7, 9}) {
            double cx = x + 8 * i + 0.5;
            add(25, () -> look(cx - 4.4, Y + 4.8, -3.4, cx, Y + 3.4, 1));
            add(4, () -> shot("t_run_" + engines.get(i).id));
        }
        add(40, () -> cmd("time set midnight"));
        for (int i : new int[]{2, 3, 7}) {
            double cx = x + 8 * i + 0.5;
            add(25, () -> look(cx - 3.6, Y + 5.2, -2.6, cx, Y + 3.8, 1));
            add(4, () -> shot("t_night_" + engines.get(i).id));
        }
        add(20, () -> cmd("time set noon"));
    }

    private static EngineCrane crane(ServerLevel level, double x, double z, float yaw, ItemStack engine) {
        EngineCrane crane = new EngineCrane(ModRegistry.ENGINE_CRANE.get(), level);
        crane.moveTo(x, Y, z, yaw, 0);
        crane.setEngine(engine);
        level.addFreshEntity(crane);
        return crane;
    }

    private static void mounted(ServerLevel level, EngineSpec spec, BlockPos at, Direction facing, Direction against, int bolts) {
        place(level, spec, at, facing);
        core(level, at).mount.placed(against);
        core(level, at).mount.setWork(bolts);
    }

    /** Cranes with engines of all sizes, engines bolted to walls and stands, and what the screen says about it. */
    private static void cranes(Minecraft mc) {
        int x = 600;
        BlockPos wall = new BlockPos(x + 40, Y, 4);
        EngineCrane[] own = {null};
        add(80, () -> look(x + 5, Y + 4, -9, x + 5, Y + 2, 2));
        add(80, () -> onServer(level -> {
            for (int fx = -8; fx < 76; fx++) {
                for (int fz = -14; fz < 12; fz++) {
                    level.setBlock(new BlockPos(x + fx, Y - 1, fz), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                }
            }
            crane(level, x, 0, 180, ItemStack.EMPTY);
            crane(level, x + 4, 0, 180, ModRegistry.ENGINES.get(EngineSpec.V12).toStack());
            crane(level, x + 9, 0, 180, ModRegistry.ENGINES.get(EngineSpec.RADIAL).toStack());
            crane(level, x + 18, 0, 180, ModRegistry.ENGINES.get(EngineSpec.LARGE_TURBOFAN).toStack());
            for (int dx = 0; dx < 14; dx++) {
                for (int y = 0; y < 6; y++) {
                    level.setBlockAndUpdate(wall.offset(dx, y, 0), Blocks.SMOOTH_STONE.defaultBlockState());
                }
                for (int z = 1; z < 5; z++) {
                    level.setBlockAndUpdate(wall.offset(dx, 5, -z), Blocks.SMOOTH_STONE.defaultBlockState());
                }
            }
            BlockState stand = ModRegistry.ENGINE_STAND.get().defaultBlockState();
            // on the wall with loose bolts, on the wall bolted, on a stand, on a stand on the wall and under the ceiling
            mounted(level, EngineSpec.ELECTRIC, wall.offset(1, 1, -1), Direction.EAST, Direction.SOUTH, 3);
            mounted(level, EngineSpec.WANKEL, wall.offset(4, 1, -1), Direction.NORTH, Direction.SOUTH, 8);
            level.setBlockAndUpdate(wall.offset(7, 0, -3), stand.setValue(EngineStandBlock.BOLTS, 8));
            mounted(level, EngineSpec.BOXER, wall.offset(7, 1, -3), Direction.NORTH, Direction.DOWN, 12);
            level.setBlockAndUpdate(wall.offset(10, 2, -1), stand.setValue(EngineStandBlock.FACING, Direction.NORTH).setValue(EngineStandBlock.BOLTS, 2));
            level.setBlockAndUpdate(wall.offset(12, 4, -3), stand.setValue(EngineStandBlock.FACING, Direction.DOWN).setValue(EngineStandBlock.BOLTS, 8));
            mounted(level, EngineSpec.PULSEJET, wall.offset(12, 3, -3), Direction.NORTH, Direction.UP, 12);
            // one that hangs on the chain
            level.setBlockAndUpdate(wall.offset(20, 0, 0), stand);
            mounted(level, EngineSpec.V12, wall.offset(20, 1, 0), Direction.WEST, Direction.DOWN, 4);
            own[0] = crane(level, x + 60.5, 1.6, 0, ItemStack.EMPTY);
            own[0].start(EngineCrane.Job.HOOK_ON, mc.getSingleplayerServer().getPlayerList().getPlayers().getFirst(),
                new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(wall.offset(20, 1, 0)), Direction.UP, wall.offset(20, 1, 0), false));
        }));
        add(4, () -> shot("p_cranes"));
        add(30, () -> look(x + 4, Y + 1.8, -4.5, x + 4.3, Y + 1.2, 0.5));
        add(4, () -> shot("p_crane_v12"));
        add(30, () -> look(x + 0.5, Y + 2.0, 4, x + 0, Y + 1.0, 0));
        add(4, () -> shot("p_crane_empty"));
        add(40, () -> look(x + 26, Y + 5, -10, x + 18, Y + 3, 0));
        add(4, () -> shot("p_crane_turbofan"));
        add(80, () -> look(wall.getX() + 6.5, Y + 2.4, -6, wall.getX() + 6.5, Y + 2, 4));
        add(4, () -> shot("q_mounts"));
        for (int[] at : new int[][]{{1, 1, -1}, {4, 1, -1}, {7, 1, -3}, {10, 2, -1}, {12, 3, -3}}) {
            BlockPos p = wall.offset(at[0], at[1], at[2]);
            add(20, () -> look(p.getX() + 1.9, p.getY() + 0.9, p.getZ() - 1.4, p.getX() + 0.5, p.getY() + 0.3, p.getZ() + 0.6));
            add(4, () -> shot("q_mount_" + at[0]));
        }
        BlockPos hung = wall.offset(20, 1, 0);
        add(40, () -> look(hung.getX() + 5, Y + 3, -3, hung.getX() + 0.5, Y + 2, 2.5));
        add(4, () -> shot("q_chain"));
        // what the screen says, for somebody who stands there
        add(20, () -> {
            cmd("gamemode creative @a");
            mc.options.hideGui = false;
        });
        add(20, () -> onServer(level -> {
            for (var one : level.getEntitiesOfClass(EngineCrane.class, new net.minecraft.world.phys.AABB(wall.offset(-60, -5, -20).getCenter(), wall.offset(30, 20, 20).getCenter()))) {
                if (one != own[0]) {
                    one.discard();
                }
            }
        }));
        String[] names = {"loose_wall", "bolt_hole", "stand_loose", "chain", "crane"};
        double[][] looks = {{1.5, 1.5, -0.5}, {1.86, 1.83, 0}, {10.5, 2.5, -0.4}, {20.5, 1.7, 0.4}, {20.5, 1.3, -2.2}};
        for (int i = 0; i < names.length; i++) {
            double[] to = looks[i];
            String name = names[i];
            add(25, () -> look(wall.getX() + to[0] + 1.2, Y + 1.62, wall.getZ() + to[2] - 2.6, wall.getX() + to[0], Y + to[1], wall.getZ() + to[2]));
            add(4, () -> shot("r_hint_" + name));
        }
        add(20, () -> look(wall.getX() + 27, Y + 1.62, -4, wall.getX() + 27, Y + 1.2, 0));
        add(70, () -> onServer(level -> {
            Player player = mc.getSingleplayerServer().getPlayerList().getPlayers().getFirst();
            EngineCrane mine = crane(level, player.getX() - 1.5, player.getZ() - 1, 0, ModRegistry.ENGINES.get(EngineSpec.RADIAL).toStack());
            mine.pull(player);
        }));
        add(4, () -> shot("r_hint_pulled"));
        add(20, () -> look(wall.getX() + 27, Y + 1.62, -4, wall.getX() + 27, Y, -1.5));
        add(4, () -> shot("r_hint_pulled_down"));
        add(20, () -> {
            cmd("gamemode spectator @a");
            mc.options.hideGui = true;
        });
    }

    /** The loops that the game has started, to read how loud it plays them. */
    private static final List<net.minecraft.client.resources.sounds.SoundInstance> LOOPS = new ArrayList<>();

    @SubscribeEvent
    public static void onSound(net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent event) {
        if (!PARTS.isEmpty() && event.getSound() instanceof net.minecraft.client.resources.sounds.TickableSoundInstance
            && event.getSound().getLocation().getNamespace().equals(AeroEngines.MODID)) {
            LOOPS.add(event.getSound());
        } else if (listened != null && event.getSound().getLocation().getNamespace().equals(AeroEngines.MODID)) {
            LOGGER.info("[once] {} {} at {} s: {}", listened.id, listenedSignal, String.format(Locale.ROOT, "%.2f", ticksListened / 20.0), event.getSound().getLocation().getPath());
        }
    }

    /** The end of a Create shaft on every engine that has one: alone, joined, turning, every way round, on a craft; then the same engines with and without a muffler. */
    private static void shafts() {
        int x = 900;
        List<EngineSpec> engines = EngineSpec.ALL.stream().filter(e -> e.family.drivesShaft()).toList();
        BlockPos[] turned = new BlockPos[6];
        add(80, () -> look(x + 20, Y + 6, -12, x + 20, Y + 2, 2));
        add(60, () -> onServer(level -> {
            for (int i = 0; i < engines.size(); i++) {
                BlockPos at = new BlockPos(x + 8 * i, Y + 2, 0);
                for (int dx = -1; dx <= 1; dx++) {
                    level.setBlockAndUpdate(at.offset(dx, -3, 0), Blocks.SMOOTH_STONE.defaultBlockState());
                }
                level.setBlockAndUpdate(at.below(2), Blocks.SMOOTH_STONE.defaultBlockState());
                level.setBlockAndUpdate(at.below(), ModRegistry.ENGINE_STAND.get().defaultBlockState().setValue(EngineStandBlock.BOLTS, 8));
                mounted(level, engines.get(i), at, Direction.NORTH, Direction.DOWN, 2 * com.aeroengines.mount.EngineMount.bolts(engines.get(i)));
            }
            for (Direction facing : Direction.values()) {
                BlockPos at = new BlockPos(x + 5 * facing.ordinal(), Y + 3, 24);
                turned[facing.ordinal()] = at;
                Direction against = facing.getAxis().isVertical() ? Direction.SOUTH : Direction.DOWN;
                level.setBlockAndUpdate(at.relative(against), Blocks.SMOOTH_STONE.defaultBlockState());
                mounted(level, EngineSpec.BOXER, at, facing, against, 2 * com.aeroengines.mount.EngineMount.bolts(EngineSpec.BOXER));
                level.setBlockAndUpdate(at.relative(facing), AllBlocks.SHAFT.getDefaultState().setValue(RotatedPillarBlock.AXIS, facing.getAxis()));
                level.setBlockAndUpdate(at.relative(facing, 2), AllBlocks.COGWHEEL.getDefaultState().setValue(RotatedPillarBlock.AXIS, facing.getAxis()));
            }
        }));
        for (int i = 0; i < engines.size(); i++) {
            double cx = x + 8 * i + 0.5, d = size(engines.get(i));
            String name = engines.get(i).id;
            add(12, () -> look(cx - 1.5 * d, Y + 2.5 + 0.9 * d, -1.7 * d, cx, Y + 2.4, 0.35));
            add(2, () -> shot("u_front_" + name));
            add(12, () -> look(cx + 2.0 * d, Y + 2.5 + 1.1 * d, 0.6 + 2.2 * d, cx, Y + 2.4, 0.7 * d));
            add(2, () -> shot("u_back_" + name));
        }
        add(20, () -> onServer(level -> {
            for (int i = 0; i < engines.size(); i++) {
                BlockPos at = new BlockPos(x + 8 * i, Y + 2, -1);
                level.setBlockAndUpdate(at, AllBlocks.SHAFT.getDefaultState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
                level.setBlockAndUpdate(at.north(), i % 2 == 0 ? AllBlocks.COGWHEEL.getDefaultState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z)
                    : block("aeronautics:andesite_propeller").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH));
            }
        }));
        for (int i : new int[]{0, 3, 6}) {
            double cx = x + 8 * i + 0.5;
            add(12, () -> look(cx - 1.7, Y + 3.7, -1.0, cx, Y + 2.5, -0.1));
            add(2, () -> shot("v_joined_" + engines.get(i).id));
        }
        add(280, () -> onServer(level -> {
            for (int i = 0; i < engines.size(); i++) {
                lever(level, new BlockPos(x + 8 * i, Y + 2, 0), 9);
            }
            for (Direction facing : Direction.values()) {
                level.setBlockAndUpdate(turned[facing.ordinal()].relative(facing.getAxis() == Direction.Axis.Z ? Direction.EAST : Direction.NORTH), Blocks.REDSTONE_BLOCK.defaultBlockState());
            }
        }));
        for (int i = 0; i < engines.size(); i++) {
            double cx = x + 8 * i + 0.5;
            String name = engines.get(i).id;
            add(10, () -> look(cx - 1.7, Y + 3.7, -1.0, cx, Y + 2.5, -0.1));
            add(3, () -> shot("w_turning_" + name));
            add(1, () -> shot("w_turning_" + name + "_2"));
        }
        for (Direction facing : Direction.values()) {
            add(12, () -> {
                Vec3 to = Vec3.atCenterOf(turned[facing.ordinal()]).add(Vec3.atLowerCornerOf(facing.getNormal()).scale(0.6));
                double side = facing.getAxis() == Direction.Axis.X ? 0.4 : 1.9;
                look(to.x - side, to.y + (facing == Direction.DOWN ? 0.3 : 1.2), to.z + (facing == Direction.SOUTH ? 1.6 : -2.0), to.x, to.y, to.z);
            });
            add(2, () -> shot("x_facing_" + facing.getName()));
        }
        add(10, () -> onServer(level -> {
            for (int i = 0; i < engines.size(); i++) {
                lever(level, new BlockPos(x + 8 * i, Y + 2, 0), 0);
            }
            for (Direction facing : Direction.values()) {
                level.setBlockAndUpdate(turned[facing.ordinal()], Blocks.AIR.defaultBlockState());
            }
        }));
        flight("y_shaft_craft", 1100, EngineSpec.RADIAL);
        loudness(1200);
    }

    /** One after another: open, then with the straight and with the chambered muffler; at idle and at power. */
    private static void loudness(int x) {
        List<EngineSpec> engines = List.of(EngineSpec.BOXER, EngineSpec.V12, EngineSpec.DIESEL, EngineSpec.TURBOSHAFT);
        String[] lines = {"", "PMT", "PCT"};
        for (int i = 0; i < engines.size(); i++) {
            EngineSpec spec = engines.get(i);
            for (int k = 0; k < lines.length; k++) {
                BlockPos at = new BlockPos(x + 60 * i, Y + 2, 40 * k);
                String line = lines[k];
                add(10, () -> look(at.getX() - 3.5, at.getY() + 2.4, at.getZ() - 2.5, at.getX() + 0.5, at.getY() + 0.8, at.getZ() + 1));
                add(150, () -> {
                    LOOPS.clear();
                    onServer(level -> {
                        level.setBlockAndUpdate(at.below(), Blocks.SMOOTH_STONE.defaultBlockState());
                        mounted(level, spec, at, Direction.NORTH, Direction.DOWN, 2 * com.aeroengines.mount.EngineMount.bolts(spec));
                        pipes(level, at, "suu", line);
                        lever(level, at, 1);
                    });
                });
                add(130, () -> {
                    heard(spec, line, "idle", at);
                    onServer(level -> lever(level, at, 14));
                });
                add(2, () -> {
                    heard(spec, line, "power", at);
                    shot("z_loud_" + spec.id + "_" + line);
                });
                add(8, () -> onServer(level -> level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState())));
            }
        }
    }

    @Nullable
    private static EngineSpec listened;
    private static BlockPos listenedAt = BlockPos.ZERO;
    private static int listenedSignal, ticksListened, quietTicks;
    private static double quietest, greatestJump, lastSum;

    /** Every tick: is there a hole or a jump in what is played? */
    private static void listen(Minecraft mc) {
        if (listened == null) {
            return;
        }
        ticksListened++;
        double sum = 0;
        for (var loop : LOOPS) {
            if (mc.getSoundManager().isActive(loop) && listenedAt.distToCenterSqr(loop.getX(), loop.getY(), loop.getZ()) < 4) {
                sum += loop.getVolume() * loop.getVolume();
            }
        }
        sum = Math.sqrt(sum);
        if (listenedSignal > 1) {
            quietest = Math.min(quietest, sum);
            greatestJump = Math.max(greatestJump, Math.abs(sum - lastSum));
            quietTicks += sum < 0.25 ? 1 : 0;
        }
        lastSum = sum;
    }

    /** Engines taken up through every signal, let go and shut down, loud enough to listen to; writes down what the game plays. */
    private static void sounds(Minecraft mc) {
        EngineSpec[] engines = {EngineSpec.V12, EngineSpec.RADIAL, EngineSpec.BOXER, EngineSpec.DIESEL, EngineSpec.WANKEL, EngineSpec.TURBOJET, EngineSpec.ELECTRIC,
            EngineSpec.SMALL_ROCKET, EngineSpec.V12};
        var master = mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER);
        double before = master.get();
        add(5, () -> {
            master.set(0.5);
            mc.options.hideGui = false;
        });
        for (int i = 0; i < engines.length; i++) {
            EngineSpec spec = engines[i];
            boolean muffled = i == engines.length - 1;
            String line = muffled ? "PCT" : "";
            BlockPos at = new BlockPos(1600 + 100 * i, Y + 2, 0);
            double d = size(spec);
            add(10, () -> look(at.getX() - 2.6 * d, at.getY() + 1.8 + 0.6 * d, at.getZ() - 1.4 * d, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.6 * d));
            add(20, () -> onServer(level -> {
                level.setBlockAndUpdate(at.below(), Blocks.SMOOTH_STONE.defaultBlockState());
                mounted(level, spec, at, Direction.NORTH, Direction.DOWN, 2 * com.aeroengines.mount.EngineMount.bolts(spec));
                if (muffled) {
                    pipes(level, at, "suu", line);
                }
                if (spec == EngineSpec.ELECTRIC) {
                    level.setBlockAndUpdate(at.above(), ModRegistry.BATTERY.get().defaultBlockState());
                    if (level.getBlockEntity(at.above()) instanceof BatteryBlockEntity battery) {
                        while (battery.energy.receiveEnergy(1_000_000, false) > 0) {
                            // it takes a little at a time
                        }
                    }
                }
            }));
            add(1, () -> {
                LOOPS.clear();
                listened = spec;
                listenedAt = at;
                ticksListened = quietTicks = 0;
                quietest = 9;
                greatestJump = lastSum = 0;
            });
            boolean jet = spec.family == EngineSpec.Family.JET;
            signal(spec, line, at, 1, jet ? 220 : spec.family == EngineSpec.Family.PISTON ? 120 : 60);
            for (int signal = 2; signal <= 15; signal++) {
                signal(spec, line, at, signal, signal == 15 ? 60 : 30);
            }
            add(1, () -> shot("s_sound_" + spec.id + line));
            add(1, () -> LOGGER.info("[heard] {} [{}] signals 2-15: quietest {}, greatest jump in a tick {}, ticks below 0.25: {}", spec.id, line,
                String.format(Locale.ROOT, "%.3f", quietest), String.format(Locale.ROOT, "%.3f", greatestJump), quietTicks));
            signal(spec, line, at, 1, 60);
            signal(spec, line, at, 0, 50);
            add(8, () -> {
                listened = null;
                onServer(level -> level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState()));
            });
        }
        add(2, () -> {
            master.set(before);
            mc.options.hideGui = true;
        });
    }

    private static void signal(EngineSpec spec, String line, BlockPos at, int signal, int ticks) {
        add(ticks, () -> {
            listenedSignal = signal;
            cmd("title @a actionbar {\"text\":\"" + spec.model + (line.isEmpty() ? "" : " + muffler") + ": " + signal + "\"}");
            onServer(level -> {
                fill(core(level, at));
                lever(level, at, signal);
            });
        });
        add(0, () -> {
            heard(spec, line, "signal " + signal, at);
            onServer(level -> {
                EngineSim sim = core(level, at).sim;
                LOGGER.info("[sim] {} [{}] signal {}: {} speed {} boost {}", spec.id, line, signal, sim.phase, String.format(Locale.ROOT, "%.3f", sim.speed), String.format(Locale.ROOT, "%.2f", sim.boost));
            });
        });
    }

    private static void heard(EngineSpec spec, String line, String when, BlockPos at) {
        StringBuilder all = new StringBuilder();
        for (var loop : LOOPS) {
            if (loop.getVolume() > 0.005f && Minecraft.getInstance().getSoundManager().isActive(loop) && at.distToCenterSqr(loop.getX(), loop.getY(), loop.getZ()) < 4) {
                all.append(' ').append(loop.getLocation().getPath()).append('=').append(String.format(Locale.ROOT, "%.3f@%.3f", loop.getVolume(), loop.getPitch()));
            }
        }
        LOGGER.info("[heard] {} [{}] {}:{}", spec.id, line, when, all);
    }

    /** A light frame with the engine in the middle, pointing up; assembled with Sable, it takes off. */
    private static void flight(String name, int x, EngineSpec spec) {
        boolean shaft = spec.family.drivesShaft();
        BlockPos engine = new BlockPos(x, Y + 3, 0);
        // a craft made where nothing is loaded would stand still
        add(60, () -> look(x - 7, Y + 4, -9, x, Y + 1.5, 0));
        add(20, () -> {
            onServer(level -> {
                place(level, spec, engine, Direction.UP);
                if (shaft) {
                    level.setBlockAndUpdate(engine.above(), AllBlocks.SHAFT.getDefaultState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
                    level.setBlockAndUpdate(engine.above(2), block("aeronautics:andesite_propeller").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
                }
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    level.setBlockAndUpdate(engine.relative(side, 2), Blocks.SPRUCE_PLANKS.defaultBlockState());
                    for (int y = -3; y <= 0; y++) {
                        level.setBlockAndUpdate(engine.relative(side, 3).above(y), (y == 0 ? Blocks.SPRUCE_PLANKS : Blocks.SPRUCE_FENCE).defaultBlockState());
                    }
                    level.setBlockAndUpdate(engine.relative(side), Blocks.REDSTONE_WALL_TORCH.defaultBlockState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, side.getOpposite()));
                }
                List<BlockPos> blocks = new ArrayList<>();
                BlockPos a = engine.offset(-3, -3, -3), b = engine.offset(3, 3, 3);
                BlockPos.betweenClosed(a, b).forEach(p -> {
                    if (!level.getBlockState(p).isAir()) {
                        blocks.add(p.immutable());
                    }
                });
                craft = SubLevelAssemblyHelper.assembleBlocks(level, blocks.get(0), blocks, new BoundingBox3i(a.getX(), a.getY(), a.getZ(), b.getX(), b.getY(), b.getZ()));
                follow = true;
            });
        });
        add(2, () -> shot(name + "_ground"));
        // the picture is taken once it is well clear of the ground
        int[] waited = {0};
        STEPS.add(new Step(0, new Runnable() {
            @Override
            public void run() {
                double height = craft.logicalPose().position().y() - Y;
                if (height < 9 && waited[0]++ < 600) {
                    index--; // once more next tick
                    return;
                }
                LOGGER.info("[showcase] {}: height {}, {} m/s after {} ticks", name, height, craft.latestLinearVelocity.y, waited[0]);
                shot(name + "_air");
            }
        }));
        add(15, () -> shot(name + "_air2"));
        add(5, () -> {
            follow = false;
            ServerSubLevel old = craft;
            craft = null;
            onServer(level -> dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level)
                .removeSubLevel(old, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED));
        });
    }

    private static final int GX = 1250;

    private static BlockPos gearboxAt(GearboxSpec spec) {
        return new BlockPos(GX + 4 * GearboxSpec.ALL.indexOf(spec), Y - 1, 0);
    }

    /** All gearboxes at work, and their levers in every way of being put up and joined to them. */
    private static void gearboxStands() {
        int y = Y - 1, half = GX + 2 * (GearboxSpec.ALL.size() - 1);
        add(80, () -> look(half + 0.5, y + 3, -11, half + 0.5, y, 0.5));
        add(80, () -> onServer(level -> {
            for (GearboxSpec spec : GearboxSpec.ALL) {
                BlockPos at = gearboxAt(spec);
                Direction in = spec.kind == GearboxSpec.Kind.BEVEL ? Direction.DOWN : Direction.SOUTH;
                BlockState box = ModRegistry.GEARBOXES.get(spec).get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH);
                set(level, at, box);
                set(level, at.north(), AllBlocks.SHAFT.getDefaultState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
                if (spec.kind == GearboxSpec.Kind.ROTOR) {
                    set(level, at.above(), AllBlocks.SHAFT.getDefaultState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
                }
                set(level, at.relative(in), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(BlockStateProperties.FACING, in.getOpposite()));
                var motor = (com.simibubi.create.content.kinetics.base.KineticBlockEntity) level.getBlockEntity(at.relative(in));
                motor.getBehaviour(com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour.TYPE).setValue(48);
                if (spec.kind.shifts()) {
                    // a console with its lever, and the same lever on a wall behind it
                    BlockPos console = at.offset(0, -1, -5);
                    set(level, console.below(), Blocks.SPRUCE_PLANKS.defaultBlockState());
                    set(level, console, ModRegistry.GEAR_LEVER.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
                    set(level, console.offset(1, 2, 1), Blocks.SPRUCE_PLANKS.defaultBlockState());
                    set(level, console.offset(1, 2, 0), ModRegistry.GEAR_LEVER.get().defaultBlockState()
                        .setValue(com.aeroengines.gearbox.GearLeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.WALL).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
                    for (int i = 0; i < 10; i++) { // for the cable to lie on
                        set(level, console.offset(-(i % 2), -1, i / 2), Blocks.SPRUCE_PLANKS.defaultBlockState());
                    }
                    // a cable that is clipped to the ground on its way from one, and a rod straight from the other
                    var clips = new ArrayList<com.aeroengines.gearbox.Laying.Clip>();
                    for (double[] clip : new double[][]{{-0.45, 1.0}, {-0.62, 2.4}, {-0.30, 3.8}}) {
                        clips.add(new com.aeroengines.gearbox.Laying.Clip(new net.minecraft.world.phys.Vec3(0.5 + clip[0], 0, 0.5 + clip[1]), Direction.UP));
                    }
                    ((com.aeroengines.gearbox.GearLeverBlockEntity) level.getBlockEntity(console)).link(com.aeroengines.sim.Linkage.CABLE, clips, at, 6);
                    ((com.aeroengines.gearbox.GearLeverBlockEntity) level.getBlockEntity(console.offset(1, 2, 0))).link(com.aeroengines.sim.Linkage.ROD, List.of(), at, 5);
                }
            }
        }));
    }

    /** What there is to see of them, their readouts, and how they are put together. */
    private static void gearboxes(Minecraft mc) {
        int y = Y - 1;
        gearboxStands();
        add(4, () -> shot("g_all_neutral"));
        add(60, () -> onServer(level -> {
            for (GearboxSpec spec : GearboxSpec.ALL) {
                var box = (com.aeroengines.gearbox.GearboxBlockEntity) level.getBlockEntity(gearboxAt(spec));
                for (int i = 0; i < (spec.kind == GearboxSpec.Kind.MANUAL ? 3 : 1) && spec.kind.shifts(); i++) {
                    box.shift(1);
                }
            }
        }));
        for (GearboxSpec spec : GearboxSpec.ALL) {
            BlockPos at = gearboxAt(spec);
            double x = at.getX() + 0.5, z = 0.5;
            add(8, () -> look(x - 1.5, y + 1.6, -1.6, x, y + 0.45, z));
            add(2, () -> shot("g_front_" + spec.id));
            add(1, () -> shot("g_front_" + spec.id + "_2"));
            add(8, () -> look(x + 1.6, y + 1.5, 2.1, x, y + 0.45, z));
            add(2, () -> shot("g_back_" + spec.id));
            if (spec.kind.shifts()) {
                add(8, () -> look(x, y + 0.85, -5.35, x, y - 0.75, -4.45));
                add(2, () -> shot("g_lever_" + spec.id));
                add(8, () -> look(x + 1, y + 1.5, -5.6, x + 1, y + 1.5, -4.3));
                add(2, () -> shot("g_wall_lever_" + spec.id));
            }
        }
        // goggles
        add(20, () -> {
            cmd("gamemode creative @a");
            cmd("item replace entity @a armor.head with create:goggles");
            mc.options.hideGui = false;
        });
        for (GearboxSpec spec : List.of(GearboxSpec.MANUAL, GearboxSpec.AUTOMATIC, GearboxSpec.ROTOR)) {
            double x = gearboxAt(spec).getX() + 0.5;
            add(12, () -> look(x - 1.2, y + 1.7, -1.4, x, y + 0.5, 0.5));
            add(2, () -> shot("g_goggles_" + spec.id));
        }
    }

    /** The rods and cables from the levers; then it lays a cable with real clicks, from a lever that stands alone to the manual gearbox, and watches the arm on it move. */
    private static void linkages(Minecraft mc) {
        BlockPos at = gearboxAt(GearboxSpec.MANUAL), lone = at.offset(-2, -1, -5);
        double x = at.getX() + 0.5, y = at.getY();
        gearboxStands();
        for (GearboxSpec spec : GearboxSpec.ALL) {
            double of = gearboxAt(spec).getX() + 0.5;
            if (spec.kind.shifts()) {
                add(8, () -> look(of - 3.2, y + 1.4, -3.6, of, y - 0.4, -1.8));
                add(2, () -> shot("k_whole_" + spec.id));
                add(8, () -> look(of - 0.9, y + 1.25, -0.5, of, y + 0.65, 0.5));
                add(2, () -> shot("k_selector_" + spec.id));
            }
        }
        add(12, () -> {
            cmd("gamemode creative @a");
            cmd("item replace entity @a armor.head with create:goggles");
            mc.options.hideGui = false;
        });
        add(4, () -> onServer(level -> {
            for (BlockPos other : List.of(at.offset(0, -1, -5), at.offset(1, 1, -5))) { // so that only the one laid here is on that box
                ((com.aeroengines.gearbox.GearLeverBlockEntity) level.getBlockEntity(other)).unlink();
            }
            ((com.aeroengines.gearbox.GearboxBlockEntity) level.getBlockEntity(at)).moveTo(3);
            for (int i = 0; i < 12; i++) {
                set(level, lone.offset(-(i % 2), -1, i / 2), Blocks.SPRUCE_PLANKS.defaultBlockState());
            }
            set(level, lone, ModRegistry.GEAR_LEVER.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        }));
        add(4, () -> cmd("item replace entity @a weapon.mainhand with minecraft:air"));
        Runnable atLever = () -> look(x - 2.6, y + 1.1, -6.2, x - 2, y - 0.8, -4.5), atFloor = () -> look(x - 2.4, y + 1.3, -4.6, x - 2.3, y - 1, -2.6),
            atBox = () -> look(x - 2.6, y + 1.5, -1.9, x, y + 0.5, 0.5);
        add(12, atLever);
        add(4, () -> shot("k_lay_1_lone"));
        add(1, () -> cmd("item replace entity @a weapon.mainhand with aeroengines:shift_rod 32"));
        add(8, () -> click(mc));
        add(12, atFloor);
        add(4, () -> shot("k_lay_2_rod_to_the_floor"));
        add(1, () -> cmd("item replace entity @a weapon.mainhand with aeroengines:shift_cable 32"));
        add(12, atLever);
        add(8, () -> click(mc));
        add(12, atFloor);
        add(6, () -> shot("k_lay_3_clip"));
        add(1, () -> click(mc));
        add(12, atBox);
        add(6, () -> shot("k_lay_4_end"));
        add(1, () -> click(mc));
        add(8, () -> shot("k_lay_5_done"));
        add(1, () -> cmd("item replace entity @a weapon.mainhand with minecraft:air"));
        add(12, () -> look(x - 4.2, y + 1.7, -6.0, x - 1.2, y - 0.6, -2.4));
        add(4, () -> shot("k_lay_6_whole"));
        add(12, () -> look(x - 2.6, y + 1.1, -6.2, x - 2, y - 0.8, -4.5));
        add(4, () -> shot("k_lay_7_goggles"));
        add(4, () -> {
            mc.options.hideGui = true;
            cmd("gamemode spectator @a"); // the others are pushed out of the block of the gearbox
        });
        add(12, () -> look(x + 0.50, y + 1.10, 0.20, x - 0.02, y + 0.67, 0.46));
        add(2, () -> shot("k_arm_0"));
        add(1, () -> onServer(level -> {
            double[] fourth = com.aeroengines.sim.GearGate.of(GearboxSpec.MANUAL).stick(4);
            ((com.aeroengines.gearbox.GearLeverBlockEntity) level.getBlockEntity(lone)).click(level.players().getFirst(), fourth[0], fourth[1]);
        }));
        for (int i = 1; i <= 10; i++) {
            int n = i;
            add(1, () -> shot("k_arm_" + n));
        }
    }

    /** The right mouse button, wherever the player looks. */
    private static void click(Minecraft mc) {
        if (mc.hitResult instanceof BlockHitResult hit) {
            LOGGER.info("[showcase] a click on {} of {}: {}", hit.getDirection(), mc.level.getBlockState(hit.getBlockPos()).getBlock(),
                mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit));
        }
    }

    /** The tab with the gearboxes, and each of them half built and ready. */
    private static void gearboxesOnTheTable(Minecraft mc) {
        openTable(mc);
        for (int scale = 2; scale <= 3; scale++) { // to choose from: the tab with the gearboxes
            int size = scale;
            screen(mc, "gearboxes", 0, GearboxSpec.MANUAL.id, -1, false, table -> {
            }, null, size);
        }
        for (GearboxSpec spec : GearboxSpec.ALL) {
            screen(mc, "gearbox_" + spec.id, 0, spec.id, 4, true, table -> {
            }, null, 2);
            screen(mc, "gearbox_ready_" + spec.id, 0, spec.id, 99, false, table -> {
            }, null, 2);
        }
        add(10, () -> {
            cmd("gamemode spectator @a");
            mc.options.hideGui = true;
        });
    }

    private static final int RX = 1100;

    private static void set(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlockAndUpdate(pos, state);
    }

    /** An engine on a stand, bolted down, at work. */
    private static EngineCore stands(ServerLevel level, EngineSpec spec, BlockPos at, int signal) {
        for (int y = 2; at.getY() - y >= -60; y++) {
            set(level, at.below(y), Blocks.SMOOTH_STONE.defaultBlockState());
        }
        set(level, at.below(), ModRegistry.ENGINE_STAND.get().defaultBlockState().setValue(EngineStandBlock.BOLTS, 8));
        mounted(level, spec, at, Direction.NORTH, Direction.DOWN, 2 * com.aeroengines.mount.EngineMount.bolts(spec));
        fill(core(level, at));
        if (signal > 0) {
            lever(level, at, signal);
        }
        return core(level, at);
    }

    /** What came with 2.0: instruments, fire, smoke, hot pipes, shaking, dust and spray, frost, trails, stalls, and sound through walls. Quickly: only how it looks. */
    private static void realism(Minecraft mc, boolean quick) {
        List<EngineSpec> watched = List.of(EngineSpec.RADIAL, EngineSpec.V12, EngineSpec.TURBOPROP, EngineSpec.TURBOFAN, EngineSpec.ELECTRIC, EngineSpec.SMALL_ROCKET);
        int y = Y - 1;
        add(120, () -> look(RX + 5, y + 2, -9, RX + 5, y + 1, 1));
        add(200, () -> onServer(level -> {
            for (int i = 0; i < watched.size(); i++) {
                BlockPos engine = new BlockPos(RX - 12 + 7 * i, y, 14), panel = new BlockPos(RX + 2 * i, y + 1, 0);
                stands(level, watched.get(i), engine, watched.get(i) == EngineSpec.SMALL_ROCKET ? 0 : 5);
                for (int k = -1; k <= 1; k++) {
                    for (int h = -4; h <= 2; h++) {
                        set(level, panel.offset(k, h, 1), Blocks.SPRUCE_PLANKS.defaultBlockState());
                    }
                }
                set(level, panel, ModRegistry.INSTRUMENT_PANEL.get().defaultBlockState());
                ((com.aeroengines.panel.InstrumentPanelBlockEntity) level.getBlockEntity(panel)).connect(engine);
            }
            // one on a console and one overhead, for the boxer that shakes
            BlockPos boxer = new BlockPos(RX - 10, y, -6);
            stands(level, EngineSpec.BOXER, boxer, 2);
            var state = ModRegistry.INSTRUMENT_PANEL.get().defaultBlockState();
            BlockPos console = new BlockPos(RX - 6, y, -4);
            set(level, console.below(), Blocks.SPRUCE_PLANKS.defaultBlockState());
            set(level, console, state.setValue(BlockStateProperties.ATTACH_FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
            set(level, console.above(3), Blocks.SPRUCE_PLANKS.defaultBlockState());
            set(level, console.above(2), state.setValue(BlockStateProperties.ATTACH_FACE, net.minecraft.world.level.block.state.properties.AttachFace.CEILING));
            for (BlockPos at : List.of(console, console.above(2))) {
                ((com.aeroengines.panel.InstrumentPanelBlockEntity) level.getBlockEntity(at)).connect(boxer);
            }
        }));
        add(4, () -> shot("r_panels_idle"));
        add(160, () -> onServer(level -> {
            for (int i = 0; i < watched.size(); i++) {
                lever(level, new BlockPos(RX - 12 + 7 * i, y, 14), watched.get(i) == EngineSpec.ELECTRIC ? 11 : 14);
            }
        }));
        for (int i = 0; i < watched.size(); i++) {
            double cx = RX + 2 * i + 0.5;
            add(12, () -> look(cx, y + 1.5, -0.75, cx, y + 1.5, 0.8));
            add(3, () -> shot("r_panel_" + watched.get(watchedAt(cx)).id));
        }
        add(15, () -> look(RX - 5.5, y + 1.9, -5.2, RX - 5.5, y + 0.4, -3.4));
        add(3, () -> shot("r_panel_console"));
        add(15, () -> look(RX - 5.5, y + 1.3, -5.0, RX - 5.5, y + 2.7, -3.4));
        add(3, () -> shot("r_panel_overhead"));
        for (double far : new double[]{2.2, 3.5, 6}) {
            add(12, () -> look(RX + 2.5, y + 1.5, 1 - far, RX + 2.5, y + 1.5, 0.8));
            add(3, () -> shot("r_panel_from_" + (int) (far * 10)));
        }
        // warnings: no oil in the V12 and fire, switches down
        add(50, () -> {
            cmd("time set midnight");
            look(RX + 2.5, y + 1.5, -0.75, RX + 2.5, y + 1.5, 0.8);
            onServer(level -> {
                EngineCore core = core(level, new BlockPos(RX - 5, y, 14));
                core.sim.oil.level = 0.02;
                core.sim.ignite();
                core(level, new BlockPos(RX - 12, y, 14)).setCarbHeat(true);
            });
        });
        for (int i = 0; i < 3; i++) {
            add(5, () -> shot("r_panel_warning_" + mc.level.getGameTime() % 100));
        }
        add(12, () -> look(RX + 0.5, y + 1.5, -0.75, RX + 0.5, y + 1.5, 0.8));
        add(3, () -> shot("r_panel_night"));
        add(20, () -> look(RX - 9.5, y + 2.6, 9, RX - 4.5, y + 0.6, 15.5));
        add(3, () -> shot("r_fire_night"));
        add(20, () -> cmd("time set 5000"));
        add(3, () -> shot("r_fire_day"));
        // the extinguisher, from where the camera is
        add(1, () -> look(RX - 7.8, y + 1.9, 11, RX - 4.5, y + 0.4, 15));
        add(20, () -> {
        });
        int[] puffs = {0};
        add(0, () -> going = () -> {
            if (puffs[0]++ % 5 == 0) {
                onServer(level -> {
                    try {
                        var spray = com.aeroengines.item.FireExtinguisherItem.class.getDeclaredMethod("spray", ServerLevel.class, Player.class);
                        spray.setAccessible(true);
                        spray.invoke(null, level, level.players().getFirst());
                    } catch (ReflectiveOperationException e) {
                        LOGGER.error("[showcase] extinguisher", e);
                    }
                });
            }
            if (puffs[0] == 12) {
                shot("r_extinguisher");
            }
            return puffs[0] < 40;
        });
        add(1, () -> LOGGER.info("[showcase] loudness {}", org.lwjgl.openal.AL10.alGetListenerf(org.lwjgl.openal.AL10.AL_GAIN)));
        add(5, () -> onServer(level -> LOGGER.info("[showcase] fire after the extinguisher: {}", core(level, new BlockPos(RX - 5, y, 14)).sim.fire)));

        if (!quick) {
            shaking(y);
        }

        // hot pipes, smoke of a worn engine
        BlockPos hot = new BlockPos(RX + 41, y, 0), ring = new BlockPos(RX + 48, y, 0);
        add(0, () -> {
            look(RX + 38, y + 3, -5, RX + 44, y + 1, 2);
            onServer(level -> {
                BlockPos worn = new BlockPos(RX + 56, y, 0);
                stands(level, EngineSpec.V12, hot, 15);
                pipes(level, hot, "wuu", "PMT");
                stands(level, EngineSpec.RADIAL, ring, 15);
                pipes(level, ring, "suu", "PPT");
                stands(level, EngineSpec.RADIAL, worn, 14).sim.condition = 0.22;
                for (BlockPos at : List.of(hot, ring, worn)) {
                    set(level, at.north(), AllBlocks.SHAFT.getDefaultState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
                }
            });
        });
        // the moment they catch
        int[] caught = {0, 0};
        add(0, () -> going = () -> {
            if (caught[0]++ > 10 && mc.level.getBlockEntity(ring) instanceof EngineHost host && host.core().sim.isLit()) {
                caught[1]++;
            }
            if (caught[1] == 6 || caught[1] == 20) {
                shot("r_start_" + caught[1]);
            }
            return caught[1] < 21 && caught[0] < 500;
        });
        for (int i = 0; i < 20; i++) {
            add(20, () -> onServer(level -> List.of(hot, ring).forEach(at -> loaded(level, at, 0.9f))));
        }
        add(1, () -> LOGGER.info("[showcase] pipes: V12 {} C at load {}, radial {} C at load {}", host(mc, hot).core().sim.exhaustTemperature(), host(mc, hot).load(), host(mc, ring).core().sim.exhaustTemperature(), host(mc, ring).load()));
        add(3, () -> shot("r_hot_day"));
        add(30, () -> cmd("time set midnight"));
        add(3, () -> shot("r_hot_night"));
        add(20, () -> look(RX + 38.6, y + 2.6, -2.2, RX + 41, y + 1.2, 1));
        add(3, () -> shot("r_hot_night_v12"));
        add(20, () -> look(RX + 50.8, y + 2.6, 3.8, RX + 48.4, y + 1.2, 1));
        add(3, () -> shot("r_hot_night_radial"));
        add(30, () -> {
            cmd("time set 5000");
            look(RX + 51.5, y + 2.4, -4.5, RX + 56.5, y + 0.6, 1.5);
        });
        add(3, () -> shot("r_worn_smoke"));
        add(20, () -> look(RX + 45.5, y + 2.8, -3.5, RX + 48.5, y + 2.6, 0.5));
        add(3, () -> shot("r_haze"));
        add(90, () -> {
            cmd("weather rain");
            look(RX + 38.6, y + 2.6, -2.2, RX + 41, y + 1.2, 1);
        });
        add(3, () -> shot("r_rain_steam"));
        add(20, () -> cmd("weather clear"));

        // dust off sand, spray off water, a stall, frost on a rocket
        add(330, () -> {
            look(RX + 90, -55, -8, RX + 92, -59, 8);
            onServer(level -> {
                for (int k = 0; k < 2; k++) {
                    for (int dx = -5; dx <= 5; dx++) {
                        for (int dz = -3; dz <= 30; dz++) {
                            set(level, new BlockPos(RX + 86 + 16 * k + dx, -61, dz), (k == 0 ? Blocks.SAND : Blocks.WATER).defaultBlockState());
                        }
                    }
                    place(level, EngineSpec.TURBOJET, new BlockPos(RX + 86 + 16 * k, -59, 0), Direction.NORTH);
                    lever(level, new BlockPos(RX + 86 + 16 * k, -59, 0), 15);
                }
                stands(level, EngineSpec.LARGE_ROCKET, new BlockPos(RX + 72, y, 0), 0);
            });
        });
        add(3, () -> shot("r_blast"));
        add(20, () -> look(RX + 80, -56.5, 4, RX + 86.5, -60, 12));
        add(3, () -> shot("r_dust"));
        add(20, () -> look(RX + 96, -56.5, 4, RX + 102.5, -60, 12));
        add(3, () -> shot("r_spray"));
        add(20, () -> {
            cmd("time set midnight");
            look(RX + 82.5, -57, 5.5, RX + 86.5, -58.5, 1);
        });
        int[] bang = {0};
        add(0, () -> going = () -> {
            if (bang[0] == 0) {
                onServer(level -> {
                    try {
                        var surge = EngineSim.class.getDeclaredMethod("surge", boolean.class);
                        surge.setAccessible(true);
                        surge.invoke(core(level, new BlockPos(RX + 86, -59, 0)).sim, true);
                    } catch (ReflectiveOperationException e) {
                        LOGGER.error("[showcase] stall", e);
                    }
                });
            }
            if (bang[0] >= 1 && bang[0] <= 6) {
                shot("r_stall_" + bang[0]);
            }
            return ++bang[0] < 10;
        });
        add(30, () -> {
            cmd("time set 5000");
            look(RX + 68.5, y + 1.6, -3, RX + 72.5, y, 1.5);
        });
        add(3, () -> shot("r_frost"));
        // what a rocket leaves behind on the ground
        BlockPos pad = new BlockPos(RX + 72, y, 0);
        add(70, () -> {
            look(RX + 60, y + 1.5, -4, RX + 72.5, y - 1, 12);
            onServer(level -> lever(level, pad, 15));
        });
        add(3, () -> shot("r_rocket_smoke"));
        add(1, () -> onServer(level -> lever(level, pad, 0)));
        // a turbojet with nothing round it, in the dark
        add(20, () -> {
            cmd("time set midnight");
            look(RX + 89.5, -57.6, 2.6, RX + 86.5, -58.6, 0.6);
        });
        add(3, () -> shot("r_hot_night_jet"));
        add(1, () -> {
            LOGGER.info("[showcase] pipes: turbojet {} C", host(mc, new BlockPos(RX + 86, -59, 0)).core().sim.exhaustTemperature());
            cmd("time set 5000");
        });
        if (quick) {
            trail();
            return;
        }

        // what the goggles say
        add(20, () -> {
            cmd("gamemode creative @a");
            cmd("item replace entity @a armor.head with create:goggles");
            onServer(level -> {
                EngineCore v12 = core(level, new BlockPos(RX + 41, y, 0)), boxer = stands(level, EngineSpec.BOXER, new BlockPos(RX - 10, y, -6), 3);
                v12.sim.oil.level = 0.05;
                boxer.sim.running.ice = 0.45;
                boxer.sim.running.fouling = 0.6;
                boxer.sim.oil.age = 0.95;
                boxer.setCarbHeat(false);
            });
        });
        add(70, () -> {
            mc.player.getAbilities().flying = true;
            mc.player.onUpdateAbilities();
            mc.options.hideGui = false;
            look(RX + 41.5, y + 0.9, -3.4, RX + 41.5, y + 0.5, 0.5);
        });
        add(2, () -> shot("r_goggles_v12"));
        add(150, () -> look(RX - 9.5, y + 0.9, -8.6, RX - 9.5, y + 0.5, -5.5));
        add(2, () -> shot("r_goggles_boxer"));
        add(30, () -> look(RX + 2.5, y + 1.6, -1.8, RX + 2.5, y + 1.6, 0.8));
        add(2, () -> shot("r_goggles_panel"));
        add(15, () -> mc.setScreen(new Tooltips(List.of(ModRegistry.OIL_CANISTER.toStack(), ModRegistry.EMPTY_CANISTER.toStack(), ModRegistry.USED_OIL_CANISTER.toStack(), ModRegistry.FIRE_EXTINGUISHER.toStack(),
            ModRegistry.INSTRUMENT_PANEL.toStack()))));
        add(5, () -> shot("r_items"));
        add(10, () -> {
            mc.setScreen(null);
            cmd("gamemode spectator @a");
            mc.options.hideGui = true;
        });

        // the same engine near by, far away, and behind a wall
        double[][] ears = {{RX + 48.5, y + 1, -4}, {RX + 48.5, y + 1, -45}, {RX + 48.5, y + 1, -4}};
        for (int i = 0; i < ears.length; i++) {
            int n = i;
            add(50, () -> {
                if (n == 2) {
                    onServer(level -> BlockPos.betweenClosed(RX + 38, -60, -3, RX + 60, y + 6, -2).forEach(p -> set(level, p, Blocks.STONE.defaultBlockState())));
                }
                look(ears[n][0], ears[n][1], ears[n][2], RX + 48.5, y + 0.5, 0.5);
            });
            add(2, () -> {
                BlockPos at = new BlockPos(RX + 48, y, 0);
                StringBuilder text = new StringBuilder();
                for (var loop : LOOPS) {
                    if (mc.getSoundManager().isActive(loop) && at.distToCenterSqr(loop.getX(), loop.getY(), loop.getZ()) < 9) {
                        text.append(String.format(Locale.ROOT, " %s %.3f x%.3f", loop.getLocation().getPath(), loop.getVolume(), loop.getPitch()));
                    }
                }
                LOGGER.info("[ears] {}: {}; filter {}", new String[]{"near", "far", "behind a wall"}[n], text, filter());
            });
        }

        trail();
    }

    /** Hot metal by day, at dusk, at night and by lamplight. */
    private static void glow(Minecraft mc) {
        BlockPos hot = new BlockPos(RX + 41, Y - 1, 0), ring = new BlockPos(RX + 48, Y - 1, 0), jet = new BlockPos(RX + 54, Y - 1, 0);
        add(120, () -> look(RX + 38.6, Y + 1.6, -2.2, RX + 41, Y + 0.2, 1));
        add(120, () -> onServer(level -> {
            stands(level, EngineSpec.V12, hot, 15);
            pipes(level, hot, "wuu", "PMT");
            stands(level, EngineSpec.RADIAL, ring, 15);
            pipes(level, ring, "suu", "PPT");
            stands(level, EngineSpec.TURBOJET, jet, 15);
            for (BlockPos at : List.of(hot, ring)) {
                set(level, at.north(), AllBlocks.SHAFT.getDefaultState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
            }
        }));
        for (int i = 0; i < 24; i++) {
            add(20, () -> onServer(level -> List.of(hot, ring).forEach(at -> loaded(level, at, 0.9f))));
        }
        for (String when : List.of("day 5000", "dusk 12900", "night 18000", "lamp 18000")) {
            String name = when.substring(0, when.indexOf(' '));
            add(30, () -> {
                cmd("time set " + when.substring(name.length() + 1));
                look(RX + 38.6, Y + 1.6, -2.2, RX + 41, Y + 0.2, 1);
                if (name.equals("lamp")) {
                    onServer(level -> List.of(hot, ring, jet).forEach(at -> set(level, at.offset(-2, 0, 1), Blocks.GLOWSTONE.defaultBlockState())));
                }
            });
            add(3, () -> shot("g_v12_" + name));
            add(10, () -> look(RX + 50.8, Y + 1.6, 3.8, RX + 48.4, Y + 0.2, 1));
            add(3, () -> shot("g_radial_" + name));
            add(10, () -> look(RX + 57.4, Y + 1, 2.8, RX + 54.5, Y - 0.4, 0.8));
            add(3, () -> shot("g_jet_" + name));
        }
        add(1, () -> LOGGER.info("[showcase] glow: V12 {} C, radial {} C, turbojet {} C", host(mc, hot).core().sim.exhaustTemperature(),
            host(mc, ring).core().sim.exhaustTemperature(), host(mc, jet).core().sim.exhaustTemperature()));
    }

    /** Rain on hot pipes. */
    private static void steam() {
        BlockPos hot = new BlockPos(RX + 41, Y - 1, 0);
        add(120, () -> look(RX + 38.6, Y + 1.6, -2.2, RX + 41, Y + 0.2, 1));
        add(420, () -> onServer(level -> {
            stands(level, EngineSpec.V12, hot, 15);
            pipes(level, hot, "wuu", "PMT");
        }));
        add(3, () -> shot("s_dry"));
        add(140, () -> cmd("weather rain"));
        for (int i = 0; i < 3; i++) {
            int n = i;
            add(10, () -> shot("s_rain_" + n));
        }
        add(60, () -> onServer(level -> lever(level, hot, 0)));
        add(3, () -> shot("s_rain_off"));
        add(5, () -> cmd("weather clear"));
    }

    /** Four pictures, a tick apart. */
    private static void shaking(int y) {
        add(20, () -> look(RX - 12.2, y + 1.3, -8.2, RX - 9.5, y + 0.4, -5.4));
        for (int i = 0; i < 4; i++) {
            int n = i;
            add(1, () -> shot("r_shake_" + n));
        }
        // it stops: it has to go back into the chunk without a gap
        add(0, () -> onServer(level -> lever(level, new BlockPos(RX - 10, y, -6), 0)));
        int[] frame = {0};
        add(0, () -> going = () -> {
            if (frame[0] % 12 == 0) {
                shot("r_stop_" + frame[0] / 12);
            }
            return ++frame[0] < 96;
        });
    }

    private static EngineHost host(Minecraft mc, BlockPos at) {
        return (EngineHost) mc.level.getBlockEntity(at);
    }

    /** Behind a jet high up in the cold. */
    private static void trail() {
        add(100, () -> look(RX + 200, 200, 0, RX + 200, 200, 40));
        int[] flown = {0};
        BlockPos[] high = {null};
        add(20, () -> onServer(level -> {
            int h = 100;
            while (h < 310 && com.aeroengines.block.Surroundings.airTemperature(level, new Vec3(RX + 200, h, 0), com.aeroengines.block.Surroundings.pressure(level, new Vec3(RX + 200, h, 0))) > -46) {
                h++;
            }
            LOGGER.info("[showcase] -46 degrees at height {}, {} atm", h, com.aeroengines.block.Surroundings.pressure(level, new Vec3(RX + 200, h, 0)));
            high[0] = new BlockPos(RX + 200, h, 60);
            place(level, EngineSpec.TURBOJET, high[0], Direction.NORTH);
            core(level, high[0]).sim.condition = 1;
            List<BlockPos> blocks = new ArrayList<>(List.of(high[0]));
            for (Direction side : new Direction[]{Direction.EAST, Direction.WEST, Direction.UP}) {
                set(level, high[0].relative(side), Blocks.REDSTONE_BLOCK.defaultBlockState());
                blocks.add(high[0].relative(side));
                if (side != Direction.UP) {
                    for (int k = 2; k <= 5; k++) {
                        set(level, high[0].relative(side, k), Blocks.SPRUCE_PLANKS.defaultBlockState());
                        blocks.add(high[0].relative(side, k));
                    }
                }
            }
            craft = SubLevelAssemblyHelper.assembleBlocks(level, high[0], blocks, new BoundingBox3i(high[0].getX() - 5, h, 60, high[0].getX() + 5, h + 1, 60));
        }));
        add(0, () -> going = () -> {
            if (craft == null) {
                return true;
            }
            int t = flown[0]++;
            // it is held still while it starts, and then flown past the camera
            onServer(level -> {
                var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(craft);
                double speed = Math.max(0, Math.min(45, (t - 380) * 0.5));
                body.addLinearAndAngularVelocity(new org.joml.Vector3d(0, 0.55, -speed).sub(body.getLinearVelocity(new org.joml.Vector3d())), body.getAngularVelocity(new org.joml.Vector3d()).negate());
            });
            var p = craft.logicalPose().position();
            if (t % 10 == 0 || t > 380) {
                look(RX + 214, high[0].getY() - 6, 20, p.x(), p.y(), p.z());
                camera = null;
            }
            if (t == 370 || t >= 440 && t % 20 == 0) {
                shot("r_trail_" + t);
                onServer(level -> LOGGER.info("[showcase] trail: {} {}, {} C, {} atm, {}", coreOnCraft().sim.phase, coreOnCraft().sim.trouble, coreOnCraft().conditions.airTemp, coreOnCraft().conditions.pressure, craft.latestLinearVelocity));
            }
            return t < 505;
        });
        add(5, () -> {
            ServerSubLevel old = craft;
            craft = null;
            onServer(level -> dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level)
                .removeSubLevel(old, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED));
        });
    }

    /** As if a machine that takes this share of its power hung on its shaft. */
    private static void loaded(ServerLevel level, BlockPos engine, float share) {
        if (level.getBlockEntity(engine.north()) instanceof com.simibubi.create.content.kinetics.base.KineticBlockEntity shaft && shaft.getTheoreticalSpeed() != 0) {
            var network = shaft.getOrCreateNetwork();
            network.updateStressFor(shaft, share * network.calculateCapacity() / Math.abs(shaft.getTheoreticalSpeed()));
        }
    }

    private static int watchedAt(double cx) {
        return (int) Math.floor((cx - RX) / 2);
    }

    private static EngineCore coreOnCraft() {
        var box = craft.getPlot().getBoundingBox();
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (craft.getLevel().getBlockEntity(p) instanceof EngineHost host) {
                return host.core();
            }
        }
        throw new IllegalStateException("no engine");
    }

    private static String filter() {
        try {
            var type = Class.forName("com.aeroengines.client.SoundFilter");
            var works = type.getDeclaredField("works");
            var filter = type.getDeclaredField("filter");
            works.setAccessible(true);
            filter.setAccessible(true);
            return "works " + works.get(null) + ", number " + filter.get(null);
        } catch (ReflectiveOperationException e) {
            return e.toString();
        }
    }

    /** Draws items with their tooltips side by side. */
    private static final class Tooltips extends Screen {
        private final List<ItemStack> stacks;

        Tooltips(List<ItemStack> stacks) {
            super(Component.empty());
            this.stacks = stacks;
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            graphics.fill(0, 0, width, height, 0xFF606468);
            int cell = width / 3;
            for (int i = 0; i < stacks.size(); i++) {
                int x = (i % 3) * cell + 4, y = (i / 3) * (height / ((stacks.size() + 2) / 3)) + 6;
                graphics.pose().pushPose();
                graphics.pose().translate(x, y, 0);
                graphics.pose().scale(3, 3, 3);
                graphics.renderItem(stacks.get(i), 0, 0);
                graphics.pose().popPose();
                graphics.pose().pushPose();
                graphics.pose().translate(x + 44, y + 12, 0);
                graphics.pose().scale(0.75f, 0.75f, 1);
                graphics.renderTooltip(font, stacks.get(i), 0, 6);
                graphics.pose().popPose();
            }
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }
}
