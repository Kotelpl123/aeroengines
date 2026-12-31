package com.aeroengines.test;

import com.aeroengines.AeroEngines;
import com.aeroengines.ModRegistry;
import com.aeroengines.assembly.AssemblyTableBlock;
import com.aeroengines.assembly.AssemblyTableBlockEntity;
import com.aeroengines.assembly.EngineAssembly;
import com.aeroengines.assembly.AssemblyMenu;
import com.aeroengines.assembly.AssemblyTableBlockEntity.Need;
import com.aeroengines.assembly.AssemblyTableBlockEntity.Turned;
import com.aeroengines.assembly.Fastener;
import com.aeroengines.assembly.Hand;
import com.aeroengines.assembly.TableAction;
import com.aeroengines.assembly.TableAction.Kind;
import com.aeroengines.assembly.Tool;
import com.aeroengines.assembly.ToolItem;
import com.aeroengines.block.EngineBlock;
import com.aeroengines.block.EngineHost;
import com.aeroengines.item.PartItem;
import com.aeroengines.sim.PartMaterial;
import com.aeroengines.sim.PartRole;
import com.aeroengines.sim.Upgrade;
import com.aeroengines.EngineBuild;
import com.aeroengines.EngineWear;
import com.aeroengines.mount.EngineCrane;
import com.aeroengines.sim.EngineSpec;
import com.aeroengines.sim.GearboxSpec;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Building engines on the assembly table, in a real server; not in the jar. */
@GameTestHolder(AeroEngines.MODID)
@PrefixGameTestTemplate(false)
public class AssemblyTests {
    private static final String EMPTY = "empty";
    private static final BlockPos MIDDLE = new BlockPos(5, 3, 5);

    // ------------------------------------------------------------------ helpers

    static ResourceLocation recipe(EngineSpec spec) {
        return recipe(spec.id);
    }

    static ResourceLocation recipe(String id) {
        return AeroEngines.id("engine_assembly/" + id);
    }

    /** Everything that is put together on the table. */
    static List<String> products() {
        return java.util.stream.Stream.concat(EngineSpec.ALL.stream().map(spec -> spec.id), GearboxSpec.ALL.stream().map(spec -> spec.id)).toList();
    }

    private static Item product(String id) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.get(AeroEngines.id(id));
    }

    /** Puts down both halves the way a player does. */
    static AssemblyTableBlockEntity table(GameTestHelper helper, Player player) {
        helper.setBlock(MIDDLE.below(), Blocks.STONE);
        BlockPos floor = helper.absolutePos(MIDDLE.below());
        ItemStack item = ModRegistry.ASSEMBLY_TABLE.toStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, item);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false);
        item.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.assertTrue(helper.getBlockEntity(MIDDLE) instanceof AssemblyTableBlockEntity, "no table was placed");
        return helper.getBlockEntity(MIDDLE);
    }

    private static BlockPos other(GameTestHelper helper) {
        return MIDDLE.relative(AssemblyTableBlock.towardsOther(helper.getBlockState(MIDDLE)));
    }

    private static int count(Player player, Item item) {
        return player.getInventory().countItem(item);
    }

    private static int dropped(GameTestHelper helper, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(MIDDLE)).inflate(6)).stream()
            .map(ItemEntity::getItem).filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    private static int droppedInAll(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(MIDDLE)).inflate(6)).stream()
            .mapToInt(e -> e.getItem().getCount()).sum();
    }

    static Player worker(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(MIDDLE.offset(0, -1, -2))));
        player.getInventory().clearContent();
        return player;
    }

    /** Takes the engine off the table, with a crane that comes and goes: most are too heavy for hands. */
    private static boolean take(GameTestHelper helper, AssemblyTableBlockEntity table, Hand hand, Player player) {
        EngineCrane crane = new EngineCrane(ModRegistry.ENGINE_CRANE.get(), helper.getLevel());
        crane.moveTo(player.position());
        boolean taken = table.take(crane.hook(), player);
        if (taken) {
            hand.set(crane.engine());
        }
        return taken;
    }

    private static ItemStack part(String name, int count) {
        return ModRegistry.PARTS.get(name).toStack(count);
    }

    private static Hand hand(ItemStack stack) {
        return new Worker.Free(stack);
    }

    private static Hand hand(Tool tool) {
        return hand(ModRegistry.TOOLS.get(tool).toStack());
    }

    /** Everything the player carries, by item id. */
    private static Map<String, Integer> carried(Player player) {
        Map<String, Integer> all = new TreeMap<>();
        for (ItemStack stack : player.getInventory().items) {
            if (!stack.isEmpty()) {
                all.merge(Worker.id(stack), stack.getCount(), Integer::sum);
            }
        }
        return all;
    }

    /** Without what is used only once. */
    private static Map<String, Integer> comesBack(Map<String, Integer> used) {
        Map<String, Integer> back = new TreeMap<>(used);
        back.keySet().removeAll(List.of("gasket", "piston_ring"));
        return back;
    }

    /** What the screen sends arrives at the server. */
    static void send(Player player, TableAction action) {
        action.handle((IPayloadContext) Proxy.newProxyInstance(AssemblyTests.class.getClassLoader(), new Class<?>[]{IPayloadContext.class},
            (proxy, method, values) -> method.getName().equals("player") ? player : null));
    }

    private static boolean spun(AssemblyTableBlockEntity table, int place) {
        Worker.spin(table, place);
        return table.need(place) == Need.TIGHTEN;
    }

    static AssemblyMenu open(Player player, AssemblyTableBlockEntity table) {
        AssemblyMenu menu = new AssemblyMenu(1, player.getInventory(), table);
        player.containerMenu = menu;
        return menu;
    }

    private static EngineBuild build(ItemStack engine) {
        return engine.get(ModRegistry.BUILD.get());
    }

    // ------------------------------------------------------------------ every engine from its parts

    @GameTestGenerator
    public static Collection<TestFunction> everyEngineCanBeBuilt() {
        List<TestFunction> tests = new ArrayList<>();
        for (String id : products()) {
            tests.add(new TestFunction("assembly", "build_" + id, "aeroengines:" + EMPTY, 40, 0, true, helper -> build(helper, id)));
        }
        return tests;
    }

    /** By the book: every place asks for what its recipe lists and for nothing else, and the engine is as good as it gets. */
    private static void build(GameTestHelper helper, String id) {
        Player player = worker(helper);
        AssemblyTableBlockEntity table = table(helper, player);
        helper.assertTrue(table.begin(recipe(id)), "no assembly for " + id);
        EngineAssembly assembly = table.assembly();
        Item engine = product(id);
        helper.assertTrue(assembly.result().is(engine) && assembly.result().getCount() == 1, "makes " + assembly.result());
        Map<String, Integer> wanted = new TreeMap<>();
        Worker worker = new Worker();
        int step = 0, parts = 0;
        for (EngineAssembly.Step now : assembly.steps()) {
            helper.assertTrue(table.step() == step++ && table.current() == now && table.places() == now.places() && table.stepProgress() == 0, "at step " + table.step());
            helper.assertFalse(take(helper, table, hand(ItemStack.EMPTY), player), "taken unfinished");
            for (int place = now.places() - 1; place >= 0; place--) { // the places can be done in any order
                while (table.step() < step && worker.act(table, place)) {
                    helper.assertTrue(table.step() == step || table.stepProgress() > 0 && table.stepProgress() < 1, "progress " + table.stepProgress());
                }
            }
            now.before().forEach(b -> wanted.merge(Worker.id(EngineAssembly.Step.example(b)), now.places(), Integer::sum));
            wanted.merge(Worker.id(now.example()), now.places() * now.each(), Integer::sum);
            if (now.fastener().item() != null) {
                wanted.merge(Worker.id(new ItemStack(now.fastener().item())), now.places() * now.fasteners(), Integer::sum);
            }
            parts += now.places() * now.each();
            helper.assertTrue(table.partsInside() == parts, now.name().getString() + ": " + table.partsInside() + " parts, not " + parts);
        }
        helper.assertTrue(table.places() == (table.spec() == null ? 0 : Upgrade.MOST), "places for upgrades: " + table.places());
        helper.assertTrue(table.isFinished() && !table.isWorkedOn() && wanted.equals(new TreeMap<>(worker.used)), "used " + worker.used + ", the recipe has " + wanted);
        Hand hand = hand(ItemStack.EMPTY);
        helper.assertTrue(take(helper, table, hand, player) && hand.get().is(engine) && table.engine() == null && table.partsInside() == 0, "the engine was not handed over");
        helper.assertTrue(build(hand.get()).quality() > 0.99f && build(hand.get()).materials().isEmpty() && build(hand.get()).upgrades().isEmpty(), "built: " + build(hand.get()));
        helper.assertFalse(take(helper, table, hand(ItemStack.EMPTY), player), "handed over twice");
        helper.succeed();
    }

    // ------------------------------------------------------------------ the rules

    /** Rings, oil, piston, nuts, torque: nothing goes in before its turn, and nothing that belongs elsewhere. */
    @GameTest(template = EMPTY, timeoutTicks = 20, batch = "assembly")
    public static void everythingInItsTurn(GameTestHelper helper) {
        Player player = worker(helper);
        AssemblyTableBlockEntity table = table(helper, player);
        helper.assertFalse(table.put(0, hand(part("crankcase", 2)), player), "an empty table took something");
        helper.assertTrue(!table.begin(AeroEngines.id("nonsense")) && !table.begin(ResourceLocation.withDefaultNamespace("stick")), "began nonsense");
        helper.assertTrue(table.begin(recipe(EngineSpec.BOXER)) && !table.begin(recipe(EngineSpec.RADIAL)), "begin");
        new Worker().upTo(table, 3);
        EngineAssembly.Step now = table.current();
        helper.assertTrue(now.example().is(ModRegistry.PARTS.get("engine_piston").get()) && now.places() == 4 && now.fasteners() == 2 && now.oil(), "not the pistons");
        Hand rings = hand(ModRegistry.PISTON_RING.toStack(3)), oil = hand(Tool.OIL_CAN), pistons = hand(part("engine_piston", 4)), nuts = hand(ModRegistry.ENGINE_STUD.toStack(9)),
            wrench = hand(Tool.TORQUE_WRENCH);
        List<Hand> all = List.of(rings, oil, pistons, nuts, wrench, hand(part("cylinder", 4)), hand(new ItemStack(Items.DIRT)), hand(ItemStack.EMPTY), hand(ModRegistry.GASKET.toStack()));
        Hand fingers = all.get(7);
        int place = 2, turn = 0;
        for (Hand right : List.of(rings, oil, pistons, nuts, fingers, wrench)) {
            helper.assertTrue(table.need(place) == Need.values()[turn++], "needs " + table.need(place));
            for (Hand other : all) {
                boolean bare = table.need(place) == Need.SPIN && !(other.get().getItem() instanceof ToolItem); // whatever else is held, there are fingers
                if (other != right && !bare) {
                    int had = other.get().getCount();
                    boolean taken = table.put(place, other, player) || table.screwIn(place, 0, other, player) || table.turn(place, 0, 1, other, player) != Turned.NOTHING;
                    helper.assertTrue(!taken && other.get().getCount() == had, table.need(place) + ": took " + other.get());
                }
            }
            if (right == nuts) {
                helper.assertTrue(table.screwIn(place, 1, right, player) && table.need(place) == Need.FASTENER && !table.screwIn(place, 1, right, player), "one hole twice");
                helper.assertTrue(table.turn(place, 0, 1, wrench, player) == Turned.NOTHING, "tightened an empty hole");
                helper.assertTrue(table.screwIn(place, 0, right, player), "the other hole");
            } else if (right == fingers) {
                helper.assertTrue(table.turn(place, 0, 5, right, player) == Turned.LOOSE && table.torque(place, 0) == Fastener.HAND && table.turn(place, 0, 5, right, player) == Turned.NOTHING, "fingers are not that strong");
                helper.assertTrue(table.turn(place, 0, 1, wrench, player) == Turned.NOTHING, "the wrench before the other nut is in");
                helper.assertTrue(table.turn(place, 1, 0.1f, right, player) == Turned.LOOSE && table.need(place) == Need.SPIN && table.turn(place, 1, Fastener.HAND, right, player) == Turned.LOOSE, "turned in");
            } else if (right == wrench) {
                helper.assertTrue(table.turn(place, 0, 1, right, player) == Turned.TIGHT && table.turn(place, 1, 1, right, player) == Turned.TIGHT, "tighten");
            } else {
                helper.assertTrue(table.put(place, right, player), "refused " + right.get());
            }
        }
        helper.assertTrue(table.need(place) == Need.NOTHING && table.placesDone() == 1 && table.step() == 3 && table.firstOpen() == 0, "one place of four");
        helper.assertTrue(rings.get().getCount() == 2 && pistons.get().getCount() == 3 && nuts.get().getCount() == 7 && oil.get().getDamageValue() == 1, "used up too much or too little");
        // an empty can is no use
        table.put(0, rings, player);
        oil.get().setDamageValue(oil.get().getMaxDamage());
        helper.assertTrue(ToolItem.oil(oil.get()) == 0 && !table.put(0, oil, player) && table.need(0) == Need.OIL, "oiled with an empty can");
        // and what lies outside the engine is nothing
        helper.assertTrue(table.need(-1) == Need.NOTHING && table.need(4) == Need.NOTHING && table.torque(9, 9) < 0 && !table.put(7, pistons, player)
            && !table.takeOut(-1, 0, rings, player) && table.turn(2, 5, 1, wrench, player) == Turned.NOTHING, "places that do not exist");
        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 20, batch = "assembly")
    public static void torqueCounts(GameTestHelper helper) {
        Player player = worker(helper);
        AssemblyTableBlockEntity table = table(helper, player);
        table.begin(recipe(EngineSpec.BOXER));
        Worker worker = new Worker();
        worker.upTo(table, 2);
        while (table.need(0) != Need.TIGHTEN) {
            worker.act(table, 0);
        }
        EngineAssembly.Step now = table.current();
        helper.assertTrue(now.fastener() == Fastener.BOLT && now.fasteners() == 8, "not the crankcase");
        Hand spanner = hand(Tool.ENGINE_SPANNER);
        helper.assertTrue(table.turn(0, 0, 1, hand(Tool.SCREWDRIVER), player) == Turned.NOTHING, "a bolt with a screwdriver");
        helper.assertTrue(table.turn(0, 0, 0.5f, spanner, player) == Turned.LOOSE && table.torque(0, 0) == 0.5f, "half tight");
        helper.assertTrue(table.turn(0, 0, 0.5f, spanner, player) == Turned.NOTHING && table.turn(0, 0, Float.NaN, spanner, player) == Turned.NOTHING, "nothing to turn");
        helper.assertTrue(table.turn(0, 0, 1, spanner, player) == Turned.TIGHT && table.torque(0, 0) == 1, "tight");
        // too much: the bolt is gone, and there has to be a new one
        helper.assertTrue(table.turn(0, 4, 1.6f, spanner, player) == Turned.STRIPPED && table.torque(0, 4) < 0 && table.need(0) == Need.FASTENER, "not stripped");
        helper.assertTrue(Worker.screwIn(table, 0, hand(ModRegistry.ENGINE_BOLT.toStack()), player) && table.torque(0, 4) == Fastener.HAND, "a new bolt");
        // undone, taken out, put in again
        helper.assertFalse(table.takeOut(0, 0, hand(ItemStack.EMPTY), player), "pulled out a tight bolt");
        Hand empty = hand(ItemStack.EMPTY);
        helper.assertTrue(table.turn(0, 0, 0, empty, player) == Turned.NOTHING, "undid a tight bolt with the fingers");
        helper.assertTrue(table.turn(0, 0, 0, spanner, player) == Turned.LOOSE && table.torque(0, 0) == Fastener.HAND && !table.takeOut(0, 0, empty, player), "the spanner only loosens it");
        helper.assertTrue(table.turn(0, 0, 0, empty, player) == Turned.LOOSE && table.takeOut(0, 0, empty, player) && empty.get().is(ModRegistry.ENGINE_BOLT.get()), "undo a bolt");
        helper.assertTrue(table.turn(0, 1, 1, spanner, player) == Turned.NOTHING && Worker.screwIn(table, 0, empty, player) && empty.get().isEmpty(), "in again");
        helper.assertFalse(table.takeOut(0, -1, hand(ItemStack.EMPTY), player), "pulled the crankcase from under its bolts");
        List<Integer> order = Fastener.cross(8);
        helper.assertTrue(order.size() == 8 && order.stream().distinct().count() == 8 && order.get(1) == 4, "crosswise: " + order);
        for (int hole : order) {
            helper.assertTrue(table.nextCrosswise(0) == hole && table.turn(0, hole, 1, spanner, player) == Turned.TIGHT, "bolt " + hole);
        }
        helper.assertTrue(table.step() == 3 && Math.abs(table.quality() - 1) < 1e-4, "quality " + table.quality());
        helper.succeed();
    }

    /** The same engine by a careful, a hasty and a careless mechanic. */
    @GameTest(template = EMPTY, timeoutTicks = 20, batch = "assembly")
    public static void careShowsInTheEngine(GameTestHelper helper) {
        Player player = worker(helper);
        AssemblyTableBlockEntity table = table(helper, player);
        float[] quality = new float[4];
        for (int way = 0; way < 4; way++) {
            table.begin(recipe(EngineSpec.SOLID));
            Worker worker = new Worker();
            worker.torque = way == 1 ? 1.12f : 1;
            while (table.isWorkedOn()) {
                EngineAssembly.Step now = table.current();
                if (way >= 2 && table.need(0) == Need.TIGHTEN && now.places() == 1) {
                    boolean power = way == 3 && now.fastener().isTurnedBy(Tool.IMPACT_DRIVER);
                    int step = table.step();
                    for (int hole = 0; hole < now.fasteners() && table.step() == step; hole++) { // round the ring instead of across it
                        Turned turned = table.turn(0, hole, 1, power ? hand(Tool.IMPACT_DRIVER) : hand(now.fastener().tools.getFirst()), player);
                        helper.assertTrue(turned == Turned.TIGHT, "way " + way + ", hole " + hole + ": " + turned);
                    }
                } else {
                    worker.act(table, table.firstOpen());
                }
            }
            quality[way] = table.quality();
            Hand engine = hand(ItemStack.EMPTY);
            take(helper, table, engine, player);
            helper.assertTrue(Math.abs(build(engine.get()).quality() - quality[way]) < 0.011f, "the engine says " + build(engine.get()).quality() + ", the table " + quality[way]);
        }
        helper.assertTrue(quality[0] > 0.999f && quality[1] < 0.9f && quality[1] > 0.3f && quality[2] < 0.99f && quality[2] > 0.75f && quality[3] < quality[0] && quality[3] > 0.35f,
            "by the book " + quality[0] + ", too tight " + quality[1] + ", not crosswise " + quality[2] + ", with the impact driver " + quality[3]);
        helper.succeed();
    }

    /** A plug is its own bolt: a stripped one is scrap. */
    @GameTest(template = EMPTY, timeoutTicks = 20, batch = "assembly")
    public static void plugsScrewThemselvesIn(GameTestHelper helper) {
        Player player = worker(helper);
        AssemblyTableBlockEntity table = table(helper, player);
        table.begin(recipe(EngineSpec.BOXER));
        Worker worker = new Worker();
        while (table.current().fastener() != Fastener.THREAD) {
            worker.act(table, table.firstOpen());
        }
        Hand plugs = hand(part("spark_plug", 3)), spanner = hand(Tool.ENGINE_SPANNER);
        helper.assertTrue(table.places() == 8 && table.put(5, plugs, player) && table.need(5) == Need.SPIN && table.torque(5, 0) == 0, "a plug");
        helper.assertTrue(table.turn(5, 0, 5, spanner, player) == Turned.NOTHING, "a spanner on a plug that only just sits there");
        Worker.spin(table, 5);
        helper.assertTrue(table.turn(5, 0, 5, spanner, player) == Turned.STRIPPED && table.need(5) == Need.PART && table.partAt(5).isEmpty(), "the plug survived");
        helper.assertTrue(table.put(5, plugs, player) && table.takeOut(5, 0, plugs, player) && plugs.get().getCount() == 2 && table.need(5) == Need.PART, "taken out by hand");
        helper.assertTrue(table.put(5, plugs, player) && spun(table, 5) && table.turn(5, 0, 1, spanner, player) == Turned.TIGHT && !table.takeOut(5, -1, plugs, player), "a tight plug came out");
        helper.assertTrue(table.turn(5, 0, 0, spanner, player) == Turned.LOOSE && !table.takeOut(5, -1, plugs, player) && table.turn(5, 0, 0, plugs, player) == Turned.LOOSE && table.takeOut(5, -1, plugs, player), "undone");
        helper.succeed();
    }

    // ------------------------------------------------------------------ taking apart

    @GameTest(template = EMPTY, timeoutTicks = 20, batch = "assembly")
    public static void everythingComesBack(GameTestHelper helper) {
        Player player = worker(helper);
        AssemblyTableBlockEntity table = table(helper, player);
        table.begin(recipe(EngineSpec.RADIAL));
        Worker worker = new Worker();
        worker.materials.put("crankcase", PartMaterial.MAGNESIUM);
        worker.upTo(table, 8);
        worker.act(table, table.firstOpen());
        worker.act(table, table.firstOpen());
        Map<String, Integer> used = comesBack(worker.used);
        // back through the steps, one at a time
        helper.assertFalse(table.reopen(), "back to the step before with parts of this one in");
        for (int step = 7; step >= 5; step--) {
            helper.assertTrue(Worker.back(table, player) && table.step() == step && table.stepProgress() == 0, "back at step " + table.step() + ", not " + step);
        }
        // changed one's mind: nothing has been undone, so it goes on
        float quality = table.quality();
        helper.assertTrue(table.reopen() && table.step() == 4 && table.stepProgress() == 1 && table.firstOpen() < 0 && table.proceed() && table.step() == 5 && table.quality() == quality, "there and back");
        helper.assertFalse(table.proceed(), "went on from a step that is not done");
        table.dismantle(player);
        Map<String, Integer> back = comesBack(carried(player));
        helper.assertTrue(back.equals(used), "came back " + back + ", went in " + used);
        helper.assertTrue(player.getInventory().items.stream().anyMatch(s -> PartItem.material(s) == PartMaterial.MAGNESIUM), "the magnesium has turned to steel");
        helper.assertTrue(table.engine() == null && table.partsInside() == 0 && table.step() == 0 && !table.reopen() && !table.proceed(), "the table is not empty");
        table.dismantle(player);
        helper.assertTrue(comesBack(carried(player)).equals(used), "came back twice");
        helper.succeed();
    }

    /** A worn engine on the table: what is taken apart and put together again is new, but some of its parts are scrap. */
    @GameTest(template = EMPTY, timeoutTicks = 20, batch = "assembly")
    public static void wornEnginesAreOverhauled(GameTestHelper helper) {
        Player player = worker(helper);
        AssemblyTableBlockEntity table = table(helper, player);
        ItemStack worn = ModRegistry.ENGINES.get(EngineSpec.V12).toStack();
        worn.set(ModRegistry.WEAR.get(), EngineWear.of(0.2, 0.5, 0));
        Hand hand = hand(worn.copy());
        helper.assertTrue(!table.load(hand(new ItemStack(Items.STICK))) && table.load(hand) && hand.get().isEmpty() && table.isFinished(), "not put on");
        // nothing done: exactly the same engine comes back
        helper.assertTrue(take(helper, table, hand, player) && ItemStack.matches(hand.get(), worn), "came back as " + hand.get().getComponentsPatch());
        table.load(hand);
        int all = table.step();
        for (int i = 0; i < 11; i++) {
            helper.assertTrue(Worker.back(table, player), "undo " + i);
        }
        helper.assertTrue(table.step() == all - 11, "at " + table.step());
        new Worker().upTo(table, 99);
        take(helper, table, hand, player);
        EngineWear wear = hand.get().get(ModRegistry.WEAR.get());
        float expected = 1 - 0.8f * (all - 11) / all;
        helper.assertTrue(wear != null && Math.abs(wear.condition() - expected) < 0.011f && wear.starter() == 0.5f, "after half an overhaul " + wear + ", not " + expected);
        // all of it
        table.load(hand);
        player.getInventory().clearContent();
        table.dismantle(player);
        Map<String, Integer> back = carried(player);
        table.begin(recipe(EngineSpec.V12));
        Worker worker = new Worker();
        worker.upTo(table, 99);
        Map<String, Integer> fresh = comesBack(worker.used);
        int parts = 0, good = 0;
        for (String item : fresh.keySet()) {
            boolean bolt = item.startsWith("engine_screw") || item.startsWith("engine_bolt") || item.startsWith("engine_stud");
            helper.assertTrue(back.getOrDefault(item, 0) <= fresh.get(item) && (!bolt || back.get(item).equals(fresh.get(item))), item + ": " + back.get(item) + " of " + fresh.get(item));
            parts += bolt ? 0 : fresh.get(item);
            good += bolt ? 0 : back.getOrDefault(item, 0);
        }
        helper.assertTrue(good < parts && good > 0.3 * parts, good + " of " + parts + " parts were still good");
        helper.succeed();
    }

    // ------------------------------------------------------------------ materials and upgrades

    /** From the table into the world and back: materials, upgrades and care stay with the engine, and weigh something. */
    @GameTest(template = EMPTY, timeoutTicks = 60, batch = "assembly")
    public static void materialsStayWithTheEngine(GameTestHelper helper) {
        Player player = worker(helper);
        AssemblyTableBlockEntity table = table(helper, player);
        table.begin(recipe(EngineSpec.BOXER));
        Worker worker = new Worker();
        worker.materials.put("engine_piston", PartMaterial.CERAMIC);
        worker.materials.put("cylinder", PartMaterial.ALUMINIUM);
        worker.materials.put("crankcase", PartMaterial.MAGNESIUM);
        worker.upTo(table, 99);
        Hand hand = hand(ItemStack.EMPTY);
        take(helper, table, hand, player);
        EngineBuild build = build(hand.get());
        helper.assertTrue(build.materials().equals(Map.of("engine_piston", "KKKK", "cylinder", "AAAA", "crankcase", "M")), "materials " + build.materials());
        EngineSpec tuned = EngineBuild.tune(EngineSpec.BOXER, build);
        helper.assertTrue(tuned.massKg < 0.8 * EngineSpec.BOXER.massKg && tuned.brittle && tuned.burns && tuned.powerKw > EngineSpec.BOXER.powerKw, tuned.massKg + " kg, " + tuned.powerKw + " kW");
        // into the world
        BlockPos at = MIDDLE.offset(-3, 0, -3);
        helper.setBlock(at.below(), Blocks.STONE);
        BlockPos floor = helper.absolutePos(at.below());
        ItemStack item = hand.get().copy();
        player.setItemInHand(InteractionHand.MAIN_HAND, item);
        item.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false)));
        helper.assertTrue(helper.getBlockEntity(at) instanceof EngineHost, "not placed");
        int weight = helper.getBlockState(at).getValue(EngineBlock.WEIGHT);
        helper.assertTrue(Math.abs(EngineBlock.weightFactor(weight) - tuned.massKg / EngineSpec.BOXER.massKg) <= 0.026, "weight class " + weight + " for " + tuned.massKg + " kg");
        EngineHost host = (EngineHost) helper.getBlockEntity(at);
        helper.assertTrue(Math.abs(host.core().sim.spec.powerKw - tuned.powerKw) < 1e-6 && host.core().sim.spec.base == EngineSpec.BOXER, "it runs on " + host.core().sim.spec.powerKw + " kW");
        // saved and loaded
        var registries = helper.getLevel().registryAccess();
        CompoundTag saved = helper.getBlockEntity(at).saveWithoutMetadata(registries);
        host.core().setBuild(null);
        helper.assertTrue(host.core().sim.spec.powerKw == EngineSpec.BOXER.powerKw, "cannot be reset");
        helper.getBlockEntity(at).loadWithComponents(saved, registries);
        helper.assertTrue(build.equals(host.core().build()) && Math.abs(host.core().sim.spec.powerKw - tuned.powerKw) < 1e-6, "lost in saving");
        // and mined
        var drops = net.minecraft.world.level.block.Block.getDrops(helper.getBlockState(at), helper.getLevel(), helper.absolutePos(at), helper.getBlockEntity(at), player, new ItemStack(Items.IRON_PICKAXE));
        helper.assertTrue(drops.size() == 1 && build.equals(build(drops.getFirst())), "mined: " + drops);
        // the same parts are still in it when it comes to the table again
        table.load(hand(drops.getFirst().copy()));
        table.dismantle(player);
        long ceramic = player.getInventory().items.stream().filter(s -> s.is(ModRegistry.PARTS.get("engine_piston").get()) && PartItem.material(s) == PartMaterial.CERAMIC).mapToInt(ItemStack::getCount).sum();
        helper.assertTrue(ceramic == 4, ceramic + " ceramic pistons came back");
        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 20, batch = "assembly")
    public static void upgradesAreScrewedOn(GameTestHelper helper) {
        Player player = worker(helper);
        AssemblyTableBlockEntity table = table(helper, player);
        table.begin(recipe(EngineSpec.BOXER));
        new Worker().upTo(table, 99);
        Hand turbo = hand(ModRegistry.UPGRADES.get(Upgrade.TURBOCHARGER).toStack(2)), screws = hand(ModRegistry.ENGINE_SCREW.toStack(12)), driver = hand(Tool.SCREWDRIVER);
        helper.assertFalse(table.put(0, hand(ModRegistry.UPGRADES.get(Upgrade.TURBOPUMP_BOOST).toStack()), player), "a rocket pump on a boxer");
        helper.assertTrue(table.put(1, turbo, player) && turbo.get().getCount() == 1 && !table.put(0, turbo, player), "one turbocharger, not two");
        helper.assertTrue(table.isFinished() && build(table.product()).upgrades().isEmpty(), "counts before it is screwed on");
        helper.assertTrue(Worker.screwIn(table, 1, screws, player) && screws.get().getCount() == 8, "screws");
        for (int hole = 0; hole < 4; hole++) {
            helper.assertTrue(table.turn(1, hole, 1, driver, player) == Turned.TIGHT, "screw " + hole);
        }
        helper.assertTrue(build(table.product()).upgrades().equals(List.of("turbocharger")), "screwed on: " + build(table.product()));
        // one that is only half on comes back on its own
        table.put(0, hand(ModRegistry.UPGRADES.get(Upgrade.INTERCOOLER).toStack()), player);
        table.screwIn(0, 2, screws, player);
        Hand hand = hand(ItemStack.EMPTY);
        take(helper, table, hand, player);
        helper.assertTrue(build(hand.get()).upgrades().equals(List.of("turbocharger")) && carried(player).equals(Map.of("intercooler", 1, "engine_screw", 1)), "got " + build(hand.get()) + " and " + carried(player));
        EngineSpec tuned = EngineBuild.tune(EngineSpec.BOXER, build(hand.get()));
        helper.assertTrue(tuned.powerKw > 1.14 * EngineSpec.BOXER.powerKw && tuned.wearFactor > 0.9, tuned.powerKw + " kW");
        // on the table again it can be taken off, or get another one
        table.load(hand);
        helper.assertTrue(table.partAt(0).is(ModRegistry.UPGRADES.get(Upgrade.TURBOCHARGER).get()) && table.need(0) == Need.NOTHING, "the turbocharger is not where it was");
        table.turn(0, 0, 0, driver, player);
        helper.assertTrue(build(table.product()).upgrades().isEmpty(), "holds on three screws");
        table.turn(0, 0, 1, driver, player);
        table.put(2, hand(ModRegistry.UPGRADES.get(Upgrade.AIR_FILTER).toStack()), player);
        Worker.screwIn(table, 2, screws, player);
        for (int hole = 0; hole < 4; hole++) {
            table.turn(2, hole, 1, driver, player);
        }
        take(helper, table, hand, player);
        helper.assertTrue(build(hand.get()).upgrades().equals(List.of("turbocharger", "air_filter")), "now " + build(hand.get()));
        helper.succeed();
    }

    // ------------------------------------------------------------------ the screen's side of it

    /** What the screen sends: only counts from someone who has the table open and stands at it. */
    @GameTest(template = EMPTY, timeoutTicks = 20, batch = "assembly")
    public static void theScreenIsObeyedOnlyNearby(GameTestHelper helper) {
        Player player = worker(helper);
        AssemblyTableBlockEntity table = table(helper, player);
        BlockPos at = helper.absolutePos(MIDDLE);
        var boxer = new TableAction(Kind.BEGIN, -1, -1, 0, recipe(EngineSpec.BOXER));
        send(player, boxer);
        helper.assertTrue(table.engine() == null, "begun without the screen");
        AssemblyMenu menu = open(player, table);
        player.moveTo(Vec3.atCenterOf(at.offset(20, 0, 0)));
        send(player, boxer);
        helper.assertTrue(table.engine() == null, "begun from 20 blocks away");
        player.moveTo(Vec3.atCenterOf(at.offset(0, 0, -2)));
        send(player, new TableAction(Kind.BEGIN, -1, -1, 0, AeroEngines.id("crankshaft")));
        send(player, new TableAction(Kind.BEGIN));
        helper.assertTrue(table.engine() == null, "began something that is no engine");
        send(player, boxer);
        send(player, new TableAction(Kind.BEGIN, -1, -1, 0, recipe(EngineSpec.V12)));
        helper.assertTrue(recipe(EngineSpec.BOXER).equals(table.engine()), "not begun, or another engine on top of the first");
        // a whole step with what is on the pointer
        menu.setCarried(ModRegistry.TOOLS.get(Tool.OIL_CAN).toStack());
        send(player, new TableAction(Kind.PUT, 0, -1));
        menu.setCarried(part("crankshaft", 2));
        send(player, new TableAction(Kind.PUT, 0, -1));
        helper.assertTrue(table.step() == 1 && menu.getCarried().getCount() == 1, "the crankshaft is not in: step " + table.step());
        // nonsense must not do anything, least of all throw
        for (Kind kind : Kind.values()) {
            if (kind != Kind.REOPEN && kind != Kind.DISMANTLE) {
                for (int i : new int[]{-1, 3, 1000}) {
                    send(player, new TableAction(kind, i, i, Float.NaN, null));
                }
            }
        }
        helper.assertTrue(table.step() == 1 && table.stepProgress() == 0, "nonsense did something");
        // another engine only once this one has been taken out again by hand
        send(player, new TableAction(Kind.DISMANTLE));
        helper.assertTrue(table.engine() != null && table.step() == 1, "taken apart at one blow");
        send(player, new TableAction(Kind.REOPEN));
        send(player, new TableAction(Kind.DISMANTLE));
        helper.assertTrue(table.engine() != null && table.step() == 0 && !table.isClear(), "gone with the crankshaft in it");
        send(player, new TableAction(Kind.TAKE_OUT, 0, -1));
        helper.assertTrue(table.isEmpty() && menu.getCarried().getCount() == 2, "the crankshaft is not in the hand");
        menu.setCarried(ModRegistry.TOOLS.get(Tool.OIL_CAN).toStack());
        send(player, new TableAction(Kind.PUT, 0, -1));
        helper.assertTrue(table.done(0) == 1 && table.isEmpty(), "a drop of oil is in the way");
        send(player, new TableAction(Kind.DISMANTLE));
        helper.assertTrue(table.engine() == null, "the table is not free again");
        table.clearRemoved();
        helper.getLevel().destroyBlock(at, false);
        helper.assertFalse(menu.stillValid(player), "still open on a table that is gone");
        helper.succeed();
    }

    /** Every tool has a hook of its own, and shift-click finds it. */
    @GameTest(template = EMPTY, timeoutTicks = 20, batch = "assembly")
    public static void toolsHaveTheirHooks(GameTestHelper helper) {
        Player player = worker(helper);
        AssemblyTableBlockEntity table = table(helper, player);
        AssemblyMenu menu = open(player, table);
        for (Tool tool : Tool.values()) {
            for (Tool other : Tool.values()) {
                helper.assertTrue(menu.slots.get(tool.ordinal()).mayPlace(ModRegistry.TOOLS.get(other).toStack()) == (tool == other), other + " on the hook of " + tool);
            }
        }
        player.getInventory().add(ModRegistry.TOOLS.get(Tool.TORQUE_WRENCH).toStack());
        player.getInventory().add(part("engine_piston", 4));
        helper.assertTrue(!menu.quickMoveStack(player, AssemblyMenu.OWN + 27).isEmpty() && ToolItem.is(table.store.getItem(Tool.TORQUE_WRENCH.ordinal()), Tool.TORQUE_WRENCH), "the wrench is not on its hook");
        helper.assertTrue(!menu.quickMoveStack(player, AssemblyMenu.OWN + 28).isEmpty() && table.store.countItem(ModRegistry.PARTS.get("engine_piston").get()) == 4, "the pistons are not in a drawer");
        helper.succeed();
    }

    /** One piston by hand, message by message, as the screen sends them; and in creative nothing is used up. */
    @GameTest(template = EMPTY, timeoutTicks = 20, batch = "assembly")
    public static void everyMoveOfTheHand(GameTestHelper helper) {
        Player player = worker(helper);
        AssemblyTableBlockEntity table = table(helper, player);
        AssemblyMenu menu = open(player, table);
        table.begin(recipe(EngineSpec.BOXER));
        new Worker().upTo(table, 3);
        menu.setCarried(ModRegistry.PISTON_RING.toStack(4));
        send(player, new TableAction(Kind.PUT, 1, -1));
        helper.assertTrue(menu.getCarried().getCount() == 3, "one set of rings, not " + (4 - menu.getCarried().getCount()));
        menu.setCarried(ModRegistry.TOOLS.get(Tool.OIL_CAN).toStack());
        send(player, new TableAction(Kind.PUT, 1, -1));
        menu.setCarried(part("engine_piston", 4));
        send(player, new TableAction(Kind.PUT, 1, -1));
        menu.setCarried(ModRegistry.ENGINE_STUD.toStack(8));
        for (int hole = 0; hole < 2; hole++) {
            send(player, new TableAction(Kind.SCREW_IN, 1, hole));
            send(player, new TableAction(Kind.TURN, 1, hole, Fastener.HAND, null)); // with the other nuts still in the hand
        }
        helper.assertTrue(menu.getCarried().getCount() == 6 && table.need(1) == Need.TIGHTEN, "at " + table.need(1));
        menu.setCarried(ModRegistry.TOOLS.get(Tool.TORQUE_WRENCH).toStack());
        send(player, new TableAction(Kind.TURN, 1, 0, 1, null));
        send(player, new TableAction(Kind.TURN, 1, 1, 1, null));
        helper.assertTrue(table.need(1) == Need.NOTHING && table.placesDone() == 1, "at " + table.need(1));
        Player creative = helper.makeMockPlayer(GameType.CREATIVE);
        creative.getAbilities().instabuild = true; // the mock leaves that out
        creative.moveTo(player.position());
        AssemblyMenu other = open(creative, table);
        other.setCarried(ModRegistry.PISTON_RING.toStack());
        send(creative, new TableAction(Kind.PUT, 0, -1));
        helper.assertTrue(table.done(0) == 1 && other.getCarried().getCount() == 1, "used up in creative");
        helper.succeed();
    }

    // ------------------------------------------------------------------ the block

    @GameTestGenerator
    public static Collection<TestFunction> breakingEitherHalf() {
        List<TestFunction> tests = new ArrayList<>();
        for (boolean main : new boolean[]{true, false}) {
            for (boolean finished : new boolean[]{true, false}) {
                for (GameType mode : new GameType[]{GameType.SURVIVAL, GameType.CREATIVE}) {
                    tests.add(new TestFunction("assembly", "break_" + (main ? "main" : "other") + (finished ? "_finished_" : "_started_") + mode.getName(), "aeroengines:" + EMPTY,
                        40, 0, true, helper -> breakIt(helper, main, finished, mode)));
                }
            }
        }
        return tests;
    }

    /** What lies on it falls out once, and the table itself once, though not in creative. */
    private static void breakIt(GameTestHelper helper, boolean main, boolean finished, GameType mode) {
        Player player = helper.makeMockPlayer(mode);
        player.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(MIDDLE.offset(0, -1, -2))));
        AssemblyTableBlockEntity table = table(helper, player);
        table.begin(recipe(EngineSpec.PULSEJET));
        Worker worker = new Worker();
        worker.upTo(table, finished ? 99 : 4);
        table.store.setItem(9, new ItemStack(Items.DIAMOND, 7));
        int inside = finished ? 1 : comesBack(worker.used).values().stream().mapToInt(i -> i).sum();
        BlockPos hit = helper.absolutePos(main ? MIDDLE : other(helper)), otherHalf = other(helper);
        // as ServerPlayerGameMode.destroyBlock does it
        BlockState state = helper.getLevel().getBlockState(hit);
        BlockState left = state.getBlock().playerWillDestroy(helper.getLevel(), hit, state, player);
        helper.getLevel().removeBlock(hit, false);
        if (mode == GameType.SURVIVAL) {
            left.getBlock().playerDestroy(helper.getLevel(), player, hit, left, null, new ItemStack(Items.IRON_PICKAXE));
        }
        helper.runAfterDelay(2, () -> {
            helper.assertBlockPresent(Blocks.AIR, MIDDLE);
            helper.assertBlockPresent(Blocks.AIR, otherHalf);
            int tables = mode == GameType.SURVIVAL ? 1 : 0;
            helper.assertTrue(dropped(helper, ModRegistry.ASSEMBLY_TABLE.asItem()) == tables, "tables dropped: " + dropped(helper, ModRegistry.ASSEMBLY_TABLE.asItem()));
            helper.assertTrue(droppedInAll(helper) == inside + tables + 7, "dropped " + droppedInAll(helper) + ", inside were " + inside);
            helper.assertTrue(!finished || dropped(helper, ModRegistry.ENGINES.get(EngineSpec.PULSEJET).get().asItem()) == 1, "no engine");
            helper.succeed();
        });
    }

    /** Both halves have to fit, on whichever side the player stands. */
    @GameTest(template = EMPTY, timeoutTicks = 20, batch = "assembly")
    public static void needsRoomForBothHalves(GameTestHelper helper) {
        helper.setBlock(MIDDLE.below(), Blocks.STONE);
        BlockPos floor = helper.absolutePos(MIDDLE.below());
        for (Direction looking : Direction.Plane.HORIZONTAL) {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            player.setYRot(looking.toYRot());
            // the other half is to the right of whoever places it
            BlockPos right = MIDDLE.relative(looking.getClockWise());
            for (boolean free : new boolean[]{false, true}) {
                helper.setBlock(right, free ? Blocks.AIR : Blocks.STONE);
                ItemStack item = ModRegistry.ASSEMBLY_TABLE.toStack();
                player.setItemInHand(InteractionHand.MAIN_HAND, item);
                item.useOn(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, item, new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false)));
                helper.assertTrue(helper.getBlockState(MIDDLE).is(ModRegistry.ASSEMBLY_TABLE.get()) == free && item.isEmpty() == free, looking + ", room: " + free);
            }
            helper.assertTrue(helper.getBlockState(right).is(ModRegistry.ASSEMBLY_TABLE.get()), looking + ": the other half is not on the right");
            helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(right)) == null, "two tables in one");
            helper.setBlock(MIDDLE, Blocks.AIR);
            helper.assertBlockPresent(Blocks.AIR, right);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 20, batch = "assembly")
    public static void workIsSaved(GameTestHelper helper) {
        Player player = worker(helper);
        AssemblyTableBlockEntity table = table(helper, player);
        var registries = helper.getLevel().registryAccess();
        table.begin(recipe(EngineSpec.V12));
        Worker worker = new Worker();
        worker.materials.put("engine_piston", PartMaterial.TITANIUM);
        worker.torque = 1.05f;
        worker.upTo(table, 5);
        for (int i = 0; i < 6; i++) {
            worker.act(table, table.firstOpen());
        }
        table.store.setItem(2, ModRegistry.TOOLS.get(Tool.TORQUE_WRENCH).toStack());
        table.store.setItem(20, new ItemStack(Items.DIAMOND, 7));
        helper.assertTrue(table.signal() > 1 && table.signal() < 15, "comparator: " + table.signal());
        for (int round = 0; round < 2; round++) {
            CompoundTag saved = table.saveWithoutMetadata(registries);
            AssemblyTableBlockEntity loaded = new AssemblyTableBlockEntity(ModRegistry.ASSEMBLY_TABLE_BE.get(), table.getBlockPos(), table.getBlockState());
            loaded.setLevel(helper.getLevel());
            loaded.loadWithComponents(saved, registries);
            helper.assertTrue(loaded.saveWithoutMetadata(registries).equals(saved), "changed by saving: " + saved);
            helper.assertTrue(table.engine().equals(loaded.engine()) && loaded.step() == table.step() && loaded.stepProgress() == table.stepProgress() && loaded.quality() == table.quality()
                && loaded.partsInside() == table.partsInside() && loaded.isFinished() == table.isFinished() && loaded.store.getItem(20).getCount() == 7, "lost in saving: " + saved);
            helper.assertTrue(table.isFinished() == (round == 1) && ItemStack.matches(table.product(), loaded.product()), "round " + round);
            // what the players' games are told
            AssemblyTableBlockEntity seen = new AssemblyTableBlockEntity(ModRegistry.ASSEMBLY_TABLE_BE.get(), table.getBlockPos(), table.getBlockState());
            seen.setLevel(helper.getLevel());
            CompoundTag update = table.getUpdateTag(registries);
            seen.handleUpdateTag(update, registries);
            helper.assertTrue(seen.step() == table.step() && seen.stepProgress() == table.stepProgress() && seen.quality() == table.quality() && seen.need(0) == table.need(0)
                && !update.contains("Drawers") && !update.contains("Built"), "the players see something else: " + update);
            int pistons = -1;
            for (int i = 0; i < table.assembly().steps().size(); i++) {
                pistons = table.assembly().steps().get(i).example().is(ModRegistry.PARTS.get("engine_piston").get()) ? i : pistons;
            }
            helper.assertTrue(table.step() <= pistons || seen.material(pistons, 3) == PartMaterial.TITANIUM, "the pistons look like " + seen.material(pistons, 3));
            worker.upTo(table, 99);
        }
        helper.assertTrue(table.signal() == 15, "comparator: " + table.signal());
        // and an engine that a data pack has taken away must not take the parts with it
        CompoundTag gone = table.saveWithoutMetadata(registries);
        gone.putString("Engine", "aeroengines:gone");
        table.loadWithComponents(gone, registries);
        Hand hand = hand(ItemStack.EMPTY);
        take(helper, table, hand, player);
        helper.assertTrue(hand.get().is(ModRegistry.ENGINES.get(EngineSpec.V12).get().asItem()), "the engine went with its recipe");
        table.begin(recipe(EngineSpec.V12));
        new Worker().upTo(table, 3);
        gone = table.saveWithoutMetadata(registries);
        gone.putString("Engine", "aeroengines:gone");
        int inside = table.partsInside();
        table.loadWithComponents(gone, registries);
        helper.assertTrue(!table.isWorkedOn() && !table.wants(new ItemStack(Items.DIRT)) && table.signal() == 0 && table.firstOpen() < 0 && !table.reopen(), "works on nothing");
        table.dismantle(player);
        helper.assertTrue(carried(player).values().stream().mapToInt(i -> i).sum() == inside, "the parts went with the recipe: " + carried(player));
        // a table saved by 1.2 knows nothing of places: its engine begins the step again
        table.clearContent();
        table.begin(recipe(EngineSpec.BOXER));
        CompoundTag old = table.saveWithoutMetadata(registries);
        old.remove("Places");
        old.putInt("Placed", 1);
        table.loadWithComponents(old, registries);
        helper.assertTrue(table.places() == table.current().places() && table.firstOpen() == 0, "an old table is stuck");
        helper.succeed();
    }

    /** A table with a half-built engine becomes part of a craft: it has to arrive whole, and leave nothing behind. */
    @GameTest(template = EMPTY, timeoutTicks = 60, batch = "assembly_craft", skyAccess = true)
    public static void movesOntoACraft(GameTestHelper helper) {
        AssemblyTableBlockEntity table = table(helper, worker(helper));
        table.begin(recipe(EngineSpec.TURBOJET));
        new Worker().upTo(table, 6);
        table.store.setItem(11, new ItemStack(Items.DIAMOND, 7));
        int inside = table.partsInside();
        BlockPos otherHalf = other(helper);
        helper.setBlock(otherHalf.below(), Blocks.STONE);
        List<BlockPos> blocks = List.of(helper.absolutePos(MIDDLE), helper.absolutePos(otherHalf), helper.absolutePos(MIDDLE.below()), helper.absolutePos(otherHalf.below()));
        BoundingBox3i box = new BoundingBox3i(blocks.stream().mapToInt(BlockPos::getX).min().getAsInt(), blocks.stream().mapToInt(BlockPos::getY).min().getAsInt(),
            blocks.stream().mapToInt(BlockPos::getZ).min().getAsInt(), blocks.stream().mapToInt(BlockPos::getX).max().getAsInt(),
            blocks.stream().mapToInt(BlockPos::getY).max().getAsInt(), blocks.stream().mapToInt(BlockPos::getZ).max().getAsInt());
        ServerSubLevel craft = SubLevelAssemblyHelper.assembleBlocks(helper.getLevel(), blocks.get(0), blocks, box);
        helper.runAfterDelay(5, () -> {
            var plot = craft.getPlot().getBoundingBox();
            AssemblyTableBlockEntity moved = null;
            int halves = 0;
            for (BlockPos p : BlockPos.betweenClosed(plot.minX(), plot.minY(), plot.minZ(), plot.maxX(), plot.maxY(), plot.maxZ())) {
                halves += craft.getLevel().getBlockState(p).getBlock() instanceof AssemblyTableBlock ? 1 : 0;
                moved = craft.getLevel().getBlockEntity(p) instanceof AssemblyTableBlockEntity t ? t : moved;
            }
            int now = moved == null ? -1 : moved.partsInside(), step = moved == null ? -1 : moved.step(), dropped = droppedInAll(helper);
            boolean goesOn = moved != null && moved.store.getItem(11).getCount() == 7 && new Worker().act(moved, 0);
            SubLevelContainer.getContainer(helper.getLevel()).removeSubLevel(craft, SubLevelRemovalReason.REMOVED);
            helper.assertTrue(halves == 2 && now == inside && step == 6 && dropped == 0 && goesOn,
                halves + " halves, step " + step + ", " + now + " parts of " + inside + ", dropped " + dropped + ", goes on: " + goesOn);
            helper.assertBlockPresent(Blocks.AIR, MIDDLE);
            helper.assertBlockPresent(Blocks.AIR, otherHalf);
            helper.succeed();
        });
    }

    // ------------------------------------------------------------------ recipes

    @GameTest(template = EMPTY, timeoutTicks = 20, batch = "assembly")
    public static void enginesAreMadeOnTheTableOnly(GameTestHelper helper) {
        var level = helper.getLevel();
        for (String id : products()) {
            Item engine = product(id);
            for (var recipe : level.getRecipeManager().getRecipes()) {
                helper.assertTrue(recipe.value() instanceof EngineAssembly || !recipe.value().getResultItem(level.registryAccess()).is(engine), recipe.id() + " makes " + id);
            }
        }
        // the way they reach the players
        for (var holder : level.getRecipeManager().getAllRecipesFor(ModRegistry.ENGINE_ASSEMBLY.get())) {
            var buffer = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
            var codec = ModRegistry.ENGINE_ASSEMBLY_SERIALIZER.get().streamCodec();
            codec.encode(buffer, holder.value());
            EngineAssembly there = codec.decode(buffer);
            helper.assertTrue(buffer.readableBytes() == 0 && ItemStack.matches(there.result(), holder.value().result()) && there.steps().size() == holder.value().steps().size(), holder.id() + " in transit");
            for (int i = 0; i < there.steps().size(); i++) {
                EngineAssembly.Step a = there.steps().get(i), b = holder.value().steps().get(i);
                helper.assertTrue(a.parts().equals(b.parts()) && a.places() == b.places() && a.each() == b.each() && a.oil() == b.oil() && a.before().size() == b.before().size()
                    && a.fastener() == b.fastener() && a.fasteners() == b.fasteners() && ItemStack.matches(a.example(), b.example()), holder.id() + " step " + i);
            }
        }
        helper.succeed();
    }

    /** Each crafting recipe of the mod, laid out as in its file, must make its own thing and nothing of vanilla's or Create's. */
    @GameTest(template = EMPTY, timeoutTicks = 40, batch = "assembly")
    public static void craftingRecipesDoNotClash(GameTestHelper helper) {
        var level = helper.getLevel();
        int tried = 0, variants = 0;
        for (var holder : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            if (!holder.id().getNamespace().equals(AeroEngines.MODID) || !(holder.value() instanceof ShapedRecipe shaped)) {
                continue;
            }
            NonNullList<Ingredient> wanted = shaped.getIngredients();
            List<ItemStack> grid = wanted.stream().map(i -> i.isEmpty() ? ItemStack.EMPTY : i.getItems()[0].copyWithCount(1)).toList();
            var input = CraftingInput.of(shaped.getWidth(), shaped.getHeight(), grid);
            var found = level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, input, level);
            helper.assertTrue(found.size() == 1 && found.getFirst().id().equals(holder.id()), holder.id() + " is found as " + found.stream().map(r -> r.id().toString()).toList());
            tried++;
            variants += holder.value().getResultItem(level.registryAccess()).has(ModRegistry.MATERIAL.get()) ? 1 : 0;
        }
        int materials = java.util.Arrays.stream(PartRole.values()).mapToInt(r -> r.others.size()).sum();
        helper.assertTrue(tried >= ModRegistry.PARTS.size() + materials + Upgrade.values().length && variants == materials, "only " + tried + " recipes, " + variants + " of other materials");
        // an empty can and four seeds make a full one
        ItemStack can = ModRegistry.TOOLS.get(Tool.OIL_CAN).toStack(), seeds = new ItemStack(Items.WHEAT_SEEDS);
        can.setDamageValue(can.getMaxDamage());
        var refill = CraftingInput.of(3, 2, List.of(can, seeds, seeds, seeds, seeds, ItemStack.EMPTY));
        ItemStack full = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, refill, level).map(r -> r.value().assemble(refill, level.registryAccess())).orElse(ItemStack.EMPTY);
        helper.assertTrue(ToolItem.is(full, Tool.OIL_CAN) && ToolItem.oil(full) == 128, "refilled: " + full);
        for (var part : ModRegistry.PARTS.values()) {
            helper.assertTrue(level.getRecipeManager().getAllRecipesFor(ModRegistry.ENGINE_ASSEMBLY.get()).stream()
                .anyMatch(r -> r.value().steps().stream().anyMatch(s -> s.ingredient().test(part.toStack()))), part.getId() + " is good for nothing");
        }
        helper.succeed();
    }
}
