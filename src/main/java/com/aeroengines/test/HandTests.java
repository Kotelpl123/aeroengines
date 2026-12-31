package com.aeroengines.test;

import com.aeroengines.AeroEngines;
import com.aeroengines.ModRegistry;
import com.aeroengines.assembly.AssemblyMenu;
import com.aeroengines.assembly.AssemblyTableBlockEntity;
import com.aeroengines.assembly.EngineAssembly;
import com.aeroengines.assembly.TableAction;
import com.aeroengines.assembly.TableAction.Kind;
import com.aeroengines.assembly.Tool;
import com.aeroengines.client.RobotDesk;
import com.aeroengines.client.ui.Layout;
import com.mojang.logging.LogUtils;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Every engine is put together with nothing but the mouse: each part dragged and pushed in, each bolt turned by hand. */
@GameTestHolder(AeroEngines.MODID)
public final class HandTests {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Windows of 1920 x 1080, of 854 x 480 and the smallest that there is. */
    private static final int[][] WINDOWS = {{640, 360}, {427, 240}, {320, 240}};

    private HandTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> everyEngineCanBeBuiltByHand() {
        List<TestFunction> tests = new ArrayList<>();
        String only = System.getenv("AEROENGINES_HANDS"); // while working on it: just these engines
        for (String id : AssemblyTests.products()) {
            int[] window = WINDOWS[AssemblyTests.products().indexOf(id) % WINDOWS.length];
            if (only != null && !List.of(only.split(",")).contains(id)) {
                continue;
            }
            tests.add(new TestFunction("hands", "hands_" + id, "aeroengines:empty", 40, 0, true, helper -> build(helper, id, new Layout(window[0], window[1]), false)));
            if (id.equals("boxer_engine") || id.equals("turbojet_engine")) { // where nothing is used up, the hand always holds more
                tests.add(new TestFunction("hands", "hands_free_" + id, "aeroengines:empty", 40, 0, true, helper -> build(helper, id, new Layout(window[0], window[1]), true)));
            }
        }
        return tests;
    }

    private static void build(GameTestHelper helper, String id, Layout layout, boolean free) {
        try {
            work(helper, id, layout, free);
        } catch (RuntimeException e) {
            LOGGER.error("[hands] {}: {}", id, e.getMessage(), e);
            throw e;
        }
    }

    private static void work(GameTestHelper helper, String id, Layout layout, boolean free) {
        long began = System.nanoTime();
        Player player = AssemblyTests.worker(helper);
        player.getAbilities().instabuild = free;
        AssemblyTableBlockEntity table = AssemblyTests.table(helper, player);
        table.begin(AssemblyTests.recipe(id));
        AssemblyMenu menu = AssemblyTests.open(player, table);
        stock(table, player);
        int steps = table.assembly().steps().size();
        RobotDesk desk = new RobotDesk(menu, player, id, layout, action -> AssemblyTests.send(player, action));
        desk.nervous = free;
        String trouble = desk.work(false, 60_000);
        LOGGER.info("[hands] {} at {}x{}: {} of {} steps, quality {}, {} movements, {} presses, {} ms{}", id, layout.width(), layout.height(), table.step(), steps,
            table.quality(), desk.robot.moves, desk.robot.clicks, (System.nanoTime() - began) / 1_000_000, trouble == null ? "" : ": " + trouble);
        if (trouble != null) {
            LOGGER.info("[trace] {} {}", id, desk.trace());
        }
        helper.assertTrue(trouble == null && table.isFinished(), "stuck: " + trouble);
        helper.assertTrue(table.quality() > 0.9f, "quality " + table.quality());
        helper.assertTrue(desk.warnings.isEmpty(), "warned of " + desk.warnings);
        // and out again: small engines altogether, of the large ones the last steps
        int undo = steps <= 13 && !free ? steps : 3;
        began = System.nanoTime();
        for (int i = 1; i <= undo; i++) {
            AssemblyTests.send(player, new TableAction(Kind.REOPEN));
            desk.frame();
            trouble = desk.work(true, 60_000);
            if (trouble != null) {
                LOGGER.info("[hands] {}: cannot undo step {}: {}", id, table.step(), trouble);
                LOGGER.info("[trace] {} {}", id, desk.trace());
            }
            helper.assertTrue(trouble == null && table.step() == steps - i && table.isClear(), "cannot undo step " + table.step() + ": " + trouble);
        }
        LOGGER.info("[hands] {}: {} steps undone, {} ms", id, undo, (System.nanoTime() - began) / 1_000_000);
        helper.assertTrue(menu.getCarried().isEmpty() && table.isEmpty() == (undo == steps), "something is left");
        if (undo == steps) {
            Map<Item, Integer> needed = needed(table), there = new HashMap<>();
            menu.slots.forEach(s -> there.merge(s.getItem().getItem(), s.getItem().getCount(), Integer::sum));
            needed.keySet().removeIf(item -> item.getDefaultInstance().is(ModRegistry.USED_ONCE));
            needed.forEach((item, count) -> helper.assertTrue(there.getOrDefault(item, 0) >= count, there.get(item) + " of " + count + " " + item + " came back"));
        }
        helper.succeed();
    }

    /** Every part, gasket and bolt of the engine that has been begun. */
    private static Map<Item, Integer> needed(AssemblyTableBlockEntity table) {
        Map<Item, Integer> all = new LinkedHashMap<>();
        for (EngineAssembly.Step step : table.assembly().steps()) {
            step.before().forEach(b -> all.merge(EngineAssembly.Step.example(b).getItem(), step.places(), Integer::sum));
            all.merge(step.example().getItem(), step.places() * step.each(), Integer::sum);
            if (step.fastener().item() != null) {
                all.merge(step.fastener().item(), step.places() * step.fasteners(), Integer::sum);
            }
        }
        return all;
    }

    /** Exactly what the engine needs, and the tools on their hooks. */
    private static void stock(AssemblyTableBlockEntity table, Player player) {
        for (Tool tool : Tool.values()) {
            table.store.setItem(tool.ordinal(), ModRegistry.TOOLS.get(tool).toStack());
        }
        int at = Tool.values().length;
        for (var one : needed(table).entrySet()) {
            int most = one.getKey().getDefaultMaxStackSize();
            for (int left = one.getValue(); left > 0; left -= most) {
                ItemStack stack = new ItemStack(one.getKey(), Math.min(left, most));
                if (at < table.store.getContainerSize()) {
                    table.store.setItem(at++, stack);
                } else {
                    player.getInventory().add(stack);
                }
            }
        }
    }
}
