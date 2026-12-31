package com.aeroengines.assembly;

import com.aeroengines.EngineBuild;
import com.aeroengines.EngineWear;
import com.aeroengines.ModRegistry;
import com.aeroengines.gearbox.GearboxItem;
import com.aeroengines.item.EngineItem;
import com.aeroengines.item.PartItem;
import com.aeroengines.item.UpgradeItem;
import com.aeroengines.mount.EngineCrane;
import com.aeroengines.mount.Lifting;
import com.aeroengines.sim.EngineSpec;
import com.aeroengines.sim.PartMaterial;
import com.aeroengines.sim.PartRole;
import com.aeroengines.sim.Tuning;
import com.aeroengines.sim.Upgrade;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * An engine being put together: which step it is at, what has been done at each place of that step, how tight each bolt
 * is, and all the parts that have gone in. Also what lies in the drawers and hangs on the tool rack.
 *
 * <p>When the last step is done the engine stays on the table, with room for {@link Upgrade upgrades}, until somebody
 * takes it. A finished engine can also be put on the table, to have upgrades added or to be taken apart step by step.</p>
 */
public class AssemblyTableBlockEntity extends SmartBlockEntity implements Clearable, MenuProvider {
    public static final int TOOLS = Tool.values().length, DRAWERS = 21;
    /** No fastener in the hole. */
    private static final float EMPTY = -1;

    /** What a place is waiting for. */
    public enum Need {
        BEFORE, OIL, PART, FASTENER,
        /** All fasteners are in their holes, but not turned in by hand yet. */
        SPIN,
        TIGHTEN, NOTHING
    }

    public enum Turned {
        /** Not with that tool, or there is nothing to turn. */
        NOTHING, LOOSE, TIGHT, STRIPPED
    }

    /** One of the places that a step has. */
    private static final class Place {
        /** How many of the things before the part are done, the oil being the last. */
        int done;
        ItemStack part = ItemStack.EMPTY;
        /** Of each fastener; {@link #EMPTY} where there is none. */
        final float[] torque;
        /** How good each joint is, 0 to 1. */
        final float[] worth;
        /** The part is still the one that was in the engine when it was put on the table. */
        boolean old;
        /** It has been bolted down: what is used only once does not come out whole. */
        boolean squeezed;

        Place(int fasteners) {
            torque = new float[fasteners];
            worth = new float[fasteners];
            Arrays.fill(torque, EMPTY);
        }

        boolean holdsFasteners() {
            for (float t : torque) {
                if (t >= 0) {
                    return true;
                }
            }
            return false;
        }
    }

    /** The {@link EngineAssembly} being followed; null while the table is empty. */
    @Nullable
    private ResourceLocation engine;
    /** The step being done, from 0; as many as there are when the engine is finished. */
    private int step;
    private Place[] places = {};
    /** The parts of the steps that are done, by step and place. On the client only their materials are known. */
    private final List<ItemStack[]> built = new ArrayList<>();
    private final List<String> letters = new ArrayList<>();
    /** How well each finished step was done; negative if it had nothing to tighten. */
    private final List<Float> quality = new ArrayList<>();
    /** The engine as it was put on the table; empty if it was begun here. */
    private ItemStack original = ItemStack.EMPTY;
    /** What it makes, kept in case its recipe goes. */
    private ItemStack result = ItemStack.EMPTY;
    /** How many of the first steps are still as they were in the original, and whether anything was done to it at all. */
    private int kept;
    private boolean touched;

    public final SimpleContainer store = new SimpleContainer(TOOLS + DRAWERS);

    /** On the client: which place a part has just gone into, and when; see {@link #arrivedAt}. */
    private final Map<Integer, Long> arrivals = new HashMap<>();
    /** On the client: how low the engine reaches as it is drawn, and when that was. */
    private float low;
    private double lowAt = Double.NEGATIVE_INFINITY;

    public AssemblyTableBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        store.addListener(c -> setChanged());
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new AssemblyMenu(id, inventory, this);
    }

    // ------------------------------------------------------------------ state

    @Nullable
    public ResourceLocation engine() {
        return engine;
    }

    @Nullable
    public EngineAssembly assembly() {
        return engine == null || level == null ? null : find(engine);
    }

    @Nullable
    private EngineAssembly find(ResourceLocation id) {
        return level.getRecipeManager().byKey(id).map(RecipeHolder::value).orElse(null) instanceof EngineAssembly assembly ? assembly : null;
    }

    /** The mod's own engine that is on the table; null for one of another mod. */
    @Nullable
    public EngineSpec spec() {
        EngineAssembly assembly = assembly();
        return assembly != null && assembly.result().getItem() instanceof EngineItem item ? item.spec() : null;
    }

    public int step() {
        return step;
    }

    /** The step being done, or {@link EngineAssembly.Step#UPGRADES} when all are ({@link EngineAssembly.Step#DONE} if it is no engine); null when there is nothing. */
    @Nullable
    public EngineAssembly.Step current() {
        EngineAssembly assembly = assembly();
        return assembly == null ? null : step < assembly.steps().size() ? assembly.steps().get(step) : spec() == null ? EngineAssembly.Step.DONE : EngineAssembly.Step.UPGRADES;
    }

    /** An engine is being built and is not ready yet. */
    public boolean isWorkedOn() {
        EngineAssembly assembly = assembly();
        return assembly != null && step < assembly.steps().size();
    }

    public boolean isFinished() {
        EngineAssembly assembly = assembly();
        return assembly == null ? !result.isEmpty() : step >= assembly.steps().size();
    }

    public int places() {
        return places.length;
    }

    public Need need(int place) {
        EngineAssembly.Step now = current();
        if (now == null || place < 0 || place >= places.length) {
            return Need.NOTHING;
        }
        Place p = places[place];
        if (p.done < now.before().size()) {
            return Need.BEFORE;
        }
        if (now.oil() && p.done == now.before().size()) {
            return Need.OIL;
        }
        if (p.part.getCount() < now.each()) {
            return Need.PART;
        }
        float least = Float.MAX_VALUE;
        for (float t : p.torque) {
            least = Math.min(least, t);
        }
        return least < 0 ? Need.FASTENER : least < Fastener.HAND ? Need.SPIN : least < now.fastener().low ? Need.TIGHTEN : Need.NOTHING;
    }

    /** The first place where there is something to do; negative if there is none. */
    public int firstOpen() {
        for (int i = 0; i < places.length; i++) {
            if (need(i) != Need.NOTHING) {
                return i;
            }
        }
        return -1;
    }

    /** The part in this place of the current step. */
    public ItemStack partAt(int place) {
        return place >= 0 && place < places.length ? places[place].part : ItemStack.EMPTY;
    }

    /** Whether all parts of this place are in, whatever holds them. */
    public boolean isPartIn(int place) {
        EngineAssembly.Step now = current();
        return now != null && partAt(place).getCount() >= now.each();
    }

    /** How many of the things that go in before the part are there. */
    public int done(int place) {
        return place >= 0 && place < places.length ? places[place].done : 0;
    }

    /** How tight a fastener is; negative if there is none. */
    public float torque(int place, int hole) {
        return place >= 0 && place < places.length && hole >= 0 && hole < places[place].torque.length ? places[place].torque[hole] : EMPTY;
    }

    /** Which fastener of a ring comes next, going crosswise; negative if they are all tight, or the order does not matter. */
    public int nextCrosswise(int place) {
        EngineAssembly.Step now = current();
        if (now == null || !now.fastener().crosswise(now.fasteners()) || place < 0 || place >= places.length) {
            return -1;
        }
        for (int i : Fastener.cross(now.fasteners())) {
            if (places[place].torque[i] < now.fastener().low) {
                return i;
            }
        }
        return -1;
    }

    /** What a part of a step that is done is made of. */
    public PartMaterial material(int step, int place) {
        String row = step < letters.size() ? letters.get(step) : "";
        return PartMaterial.byCode(place < row.length() ? row.charAt(place) : PartMaterial.STEEL.code);
    }

    /** How many places of the current step are done. */
    public int placesDone() {
        int n = 0;
        for (int i = 0; i < places.length; i++) {
            n += need(i) == Need.NOTHING ? 1 : 0;
        }
        return n;
    }

    /** 0 for a new step, 1 for one that is done. */
    public float stepProgress() {
        EngineAssembly.Step now = current();
        if (now == null) {
            return 0;
        }
        float done = 0;
        for (Place p : places) {
            for (float t : p.torque) {
                done += t < 0 ? 0 : t >= now.fastener().low ? 1 : 0.3f + 0.3f * Math.min(1, t / Fastener.HAND);
            }
            done += p.done + p.part.getCount() / (float) now.each();
        }
        return done / (places.length * (now.before().size() + (now.oil() ? 1 : 0) + 1 + now.fasteners()));
    }

    /** Whether this stack goes into some place of the current step now, as a part or under one. */
    public boolean wants(ItemStack stack) {
        for (int i = 0; i < places.length; i++) {
            if (wants(i, stack)) {
                return true;
            }
        }
        return false;
    }

    public boolean wants(int place, ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        EngineAssembly.Step now = current();
        return switch (need(place)) {
            case BEFORE -> now.before().get(places[place].done).test(stack);
            case OIL -> ToolItem.is(stack, Tool.OIL_CAN) && ToolItem.oil(stack) > 0;
            case PART -> fits(stack) && (places[place].part.isEmpty() || ItemStack.isSameItemSameComponents(places[place].part, stack));
            case FASTENER -> now.fastener().item() != null && stack.is(now.fastener().item());
            case TIGHTEN -> now.fastener().isTurnedBy(stack);
            case SPIN, NOTHING -> false;
        };
    }

    /** A part of the current step, or an upgrade that this engine can have and has not got. */
    private boolean fits(ItemStack stack) {
        EngineAssembly.Step now = current();
        if (now != EngineAssembly.Step.UPGRADES) {
            return now.ingredient().test(stack);
        }
        EngineSpec spec = spec();
        return spec != null && stack.getItem() instanceof UpgradeItem item && item.upgrade.fits(spec)
            && Arrays.stream(places).noneMatch(p -> p.part.is(stack.getItem()));
    }

    /** What to look for to go on at this place: a part, a fastener or a tool. */
    public ItemStack example(int place) {
        EngineAssembly.Step now = current();
        return switch (need(place)) {
            case BEFORE -> EngineAssembly.Step.example(now.before().get(places[place].done));
            case OIL -> ModRegistry.TOOLS.get(Tool.OIL_CAN).toStack();
            case PART -> now.example();
            case FASTENER -> new ItemStack(now.fastener().item());
            case SPIN -> now.fastener().item() == null ? now.example() : new ItemStack(now.fastener().item());
            case TIGHTEN -> ModRegistry.TOOLS.get(now.fastener().tools.getFirst()).toStack();
            case NOTHING -> ItemStack.EMPTY;
        };
    }

    public Component whatNext() {
        return whatNext(firstOpen());
    }

    /** One line saying what to do at this place. */
    public Component whatNext(int place) {
        EngineAssembly.Step now = current();
        if (now == null) {
            return Component.empty();
        }
        if (isFinished()) {
            return AssemblyTableBlock.message("take_it");
        }
        Need need = need(place);
        return switch (need) {
            case NOTHING -> Component.empty();
            case BEFORE, OIL, PART, FASTENER, SPIN, TIGHTEN -> AssemblyTableBlock.message("need_" + need.name().toLowerCase(Locale.ROOT), example(place).getHoverName());
        };
    }

    /** How well it has been put together so far, 0 to 1; negative before the first bolt. */
    public float quality() {
        EngineAssembly assembly = assembly();
        float sum = 0;
        int count = 0;
        for (int i = 0; i < quality.size() && assembly != null && i < assembly.steps().size(); i++) {
            int n = assembly.steps().get(i).places() * assembly.steps().get(i).fasteners();
            if (quality.get(i) >= 0) {
                sum += quality.get(i) * n;
                count += n;
            }
        }
        return count == 0 ? -1 : sum / count;
    }

    public int signal() {
        EngineAssembly assembly = assembly();
        return isFinished() ? 15 : assembly == null ? 0 : 1 + 13 * Math.min(step, assembly.steps().size()) / assembly.steps().size();
    }

    /** Whether nothing at all has been put in yet. */
    public boolean isEmpty() {
        return built.isEmpty() && isClear();
    }

    /** Whether there is nothing left to take out of the current step; oil alone is no hindrance. */
    public boolean isClear() {
        EngineAssembly.Step now = current();
        return now != null && Arrays.stream(places).allMatch(p -> p.part.isEmpty() && !p.holdsFasteners() && (p.done == 0 || now.before().isEmpty()));
    }

    /** How many parts of an engine are on the table, without bolts and gaskets. */
    public int partsInside() {
        int n = 0;
        for (ItemStack[] row : built) {
            for (ItemStack part : row) {
                n += part.getCount();
            }
        }
        for (Place p : places) {
            n += p.part.getCount();
        }
        return n;
    }

    // ------------------------------------------------------------------ work, on the server

    /** Begins an engine on an empty table. */
    public boolean begin(ResourceLocation id) {
        if (engine != null || find(id) == null) {
            return false;
        }
        engine = id;
        openStep();
        play(SoundEvents.BOOK_PAGE_TURN, 1);
        changed();
        return true;
    }

    private void openStep() {
        EngineAssembly.Step now = current();
        places = new Place[now == null ? 0 : now.places()];
        for (int i = 0; i < places.length; i++) {
            places[i] = new Place(now.fasteners());
        }
    }

    /** Puts one of what is held into this place: something that goes under the part, oil, the part itself, or an upgrade. */
    public boolean put(int place, Hand hand, @Nullable Player player) {
        Need need = need(place);
        ItemStack held = hand.get();
        if (need.compareTo(Need.PART) > 0 || !wants(place, held)) {
            return false;
        }
        boolean free = player != null && player.hasInfiniteMaterials();
        Place p = places[place];
        EngineAssembly.Step now = current();
        touched = true;
        if (need == Need.OIL) {
            if (!free) {
                held.setDamageValue(held.getDamageValue() + 1);
                hand.set(held);
            }
            p.done++;
            play(SoundEvents.HONEY_BLOCK_PLACE, 1.4f);
        } else {
            if (need == Need.PART) {
                p.part = held.copyWithCount(p.part.getCount() + 1);
                if (now.fastener() == Fastener.THREAD && p.part.getCount() == now.each()) {
                    p.torque[0] = 0;
                }
                play(SoundEvents.NETHERITE_BLOCK_PLACE, 0.9f + 0.4f * place / places.length);
            } else {
                p.done++;
                play(SoundEvents.WOOL_PLACE, 1.3f);
            }
            use(hand, free);
        }
        checkStep();
        changed();
        return true;
    }

    private static void use(Hand hand, boolean free) {
        if (!free) {
            ItemStack held = hand.get();
            held.shrink(1);
            hand.set(held.isEmpty() ? ItemStack.EMPTY : held);
        }
    }

    /** Sticks the held fastener into a hole. It has to be turned in after that. */
    public boolean screwIn(int place, int hole, Hand hand, @Nullable Player player) {
        if (need(place) != Need.FASTENER || !wants(place, hand.get()) || hole < 0 || hole >= places[place].torque.length || places[place].torque[hole] >= 0) {
            return false;
        }
        places[place].torque[hole] = 0;
        use(hand, player != null && player.hasInfiniteMaterials());
        touched = true;
        play(SoundEvents.CHAIN_PLACE, 1.6f);
        changed();
        return true;
    }

    /**
     * Turns a fastener until it is this tight, either way: with the fingers while there is no tool in the hand, which goes
     * as far as {@link Fastener#HAND}, and from there on with a tool.
     */
    public Turned turn(int place, int hole, float to, Hand hand, @Nullable Player player) {
        EngineAssembly.Step step = current();
        float was = torque(place, hole);
        if (step == null || was < 0 || !isPartIn(place) || !Float.isFinite(to) || to == was) {
            return Turned.NOTHING;
        }
        if (hand.get().getItem() instanceof ToolItem) {
            return !step.fastener().isTurnedBy(hand.get()) || was < Fastener.HAND ? Turned.NOTHING : to < was ? loosen(place, hole, to) : tighten(place, hole, to, hand);
        }
        float now = Math.clamp(to, 0, Fastener.HAND);
        if (was > Fastener.HAND || now == was) {
            return Turned.NOTHING;
        }
        touched = true;
        places[place].torque[hole] = now;
        play(SoundEvents.CHAIN_STEP, to > was ? 1.5f : 1.1f);
        changed();
        return Turned.LOOSE;
    }

    private Turned loosen(int place, int hole, float to) {
        Place p = places[place];
        float was = p.torque[hole];
        // once it gives, it gives
        float now = Math.max(Fastener.HAND, Math.min(to, 0.9f * current().fastener().low));
        if (now >= was) {
            return Turned.NOTHING;
        }
        touched = true;
        p.torque[hole] = now;
        p.worth[hole] = 0;
        play(SoundEvents.CHAIN_PLACE, 0.9f);
        changed();
        return Turned.LOOSE;
    }

    private Turned tighten(int place, int hole, float to, Hand hand) {
        Need need = need(place);
        if (need == Need.FASTENER || need == Need.SPIN) {
            return Turned.NOTHING; // all of them go in by hand first, so that the part does not cant
        }
        Place p = places[place];
        Fastener kind = current().fastener();
        float was = p.torque[hole];
        boolean rough = ToolItem.is(hand.get(), Tool.IMPACT_DRIVER);
        if (rough && to >= 0.95f) {
            to = 0.88f + 0.28f * level.random.nextFloat();
        }
        if (to <= was) {
            return Turned.NOTHING;
        }
        touched = true;
        if (to >= kind.breaks) {
            p.torque[hole] = EMPTY;
            p.worth[hole] = 0;
            if (kind == Fastener.THREAD) {
                p.part = ItemStack.EMPTY; // the thread is the part's own
            }
            play(SoundEvents.ITEM_BREAK, 0.8f);
            changed();
            return Turned.STRIPPED;
        }
        // tightened out of turn stays so, however often it is gone over
        int next = nextCrosswise(place);
        float order = was >= kind.low ? p.worth[hole] / kind.worth(was) : (next >= 0 && next != hole ? 0.8f : 1) * (rough ? 0.9f : 1);
        p.torque[hole] = to;
        if (to < kind.low) {
            changed();
            return Turned.LOOSE;
        }
        p.worth[hole] = kind.worth(to) * order;
        p.squeezed = true;
        play(SoundEvents.IRON_TRAPDOOR_CLOSE, 1.7f);
        checkStep();
        changed();
        return Turned.TIGHT;
    }

    /** Takes out a loose fastener, or, with a negative hole, what was put into the place last. */
    public boolean takeOut(int place, int hole, Hand hand, Player player) {
        EngineAssembly.Step now = current();
        if (now == null || place < 0 || place >= places.length) {
            return false;
        }
        Place p = places[place];
        boolean thread = now.fastener() == Fastener.THREAD;
        if (hole >= 0 && !thread) {
            if (torque(place, hole) != 0) {
                return false;
            }
            p.torque[hole] = EMPTY;
            give(new ItemStack(now.fastener().item()), hand, player);
        } else {
            if (thread ? p.torque[0] > 0 : p.holdsFasteners()) {
                return false;
            }
            if (!p.part.isEmpty()) {
                ItemStack part = p.part;
                p.part = ItemStack.EMPTY;
                Arrays.fill(p.torque, EMPTY);
                if (p.squeezed) {
                    p.done = 0; // the gasket is torn, and the oil has run off
                    for (Ingredient before : now.before()) {
                        ItemStack stack = EngineAssembly.Step.example(before);
                        if (!stack.is(ModRegistry.USED_ONCE)) {
                            ItemHandlerHelper.giveItemToPlayer(player, stack.copyWithCount(1));
                        }
                    }
                }
                int good = p.old ? survivors(part.getCount()) : part.getCount();
                p.old = p.squeezed = false;
                if (good == 0) {
                    touched = true;
                    play(SoundEvents.ITEM_BREAK, 0.6f);
                    changed();
                    return true;
                }
                give(part.copyWithCount(good), hand, player);
            } else if (p.done > 0) {
                p.done = Math.min(p.done, now.before().size()); // the oil is wiped off
                if (p.done > 0) {
                    give(EngineAssembly.Step.example(now.before().get(--p.done)).copyWithCount(1), hand, player);
                }
            } else {
                return false;
            }
        }
        touched = true;
        play(SoundEvents.ITEM_PICKUP, 0.8f);
        changed();
        return true;
    }

    private static void give(ItemStack stack, Hand hand, Player player) {
        ItemStack held = hand.get();
        if (held.isEmpty()) {
            hand.set(stack.copy());
        } else if (ItemStack.isSameItemSameComponents(held, stack) && held.getCount() + stack.getCount() <= held.getMaxStackSize()) {
            held.grow(stack.getCount());
            hand.set(held);
        } else {
            ItemHandlerHelper.giveItemToPlayer(player, stack.copy());
        }
    }

    /** Goes on to the next step when everything in this one is done. */
    private void checkStep() {
        if (!isWorkedOn() || firstOpen() >= 0) {
            return;
        }
        EngineAssembly assembly = assembly();
        EngineAssembly.Step now = current();
        float sum = 0;
        boolean old = false;
        ItemStack[] row = new ItemStack[places.length];
        for (int i = 0; i < places.length; i++) {
            row[i] = places[i].part;
            old |= places[i].old;
            for (float worth : places[i].worth) {
                sum += worth;
            }
        }
        built.add(row);
        letters.add(lettersOf(row));
        quality.add(now.fasteners() == 0 ? -1 : sum / (places.length * now.fasteners()));
        kept = Math.min(kept, old ? step + 1 : step);
        step++;
        openStep();
        if (step >= assembly.steps().size()) {
            result = assembly.result().copy();
            play(SoundEvents.ANVIL_USE, 1.2f);
        } else {
            play(SoundEvents.NOTE_BLOCK_BELL.value(), 1.2f);
        }
    }

    private static String lettersOf(ItemStack[] row) {
        StringBuilder out = new StringBuilder();
        for (ItemStack part : row) {
            out.append(PartItem.material(part).code);
        }
        return out.toString();
    }

    // ------------------------------------------------------------------ the finished engine

    /** Puts a finished engine on an empty table. */
    public boolean load(Hand hand) {
        ItemStack held = hand.get();
        if (engine != null || held.isEmpty()) {
            return false;
        }
        for (RecipeHolder<EngineAssembly> holder : level.getRecipeManager().getAllRecipesFor(ModRegistry.ENGINE_ASSEMBLY.get())) {
            if (!holder.value().result().is(held.getItem())) {
                continue;
            }
            engine = holder.id();
            original = held.copyWithCount(1);
            result = holder.value().result().copy();
            use(hand, false);
            EngineBuild build = original.get(ModRegistry.BUILD.get());
            Map<String, Integer> used = new HashMap<>();
            for (EngineAssembly.Step s : holder.value().steps()) {
                ItemStack[] row = new ItemStack[s.places()];
                String item = s.example().getItemHolder().unwrapKey().orElseThrow().location().getPath();
                String made = build == null ? "" : build.materials().getOrDefault(item, "");
                for (int i = 0; i < row.length; i++) {
                    row[i] = s.example().copyWithCount(s.each());
                    int at = used.merge(item, 1, Integer::sum) - 1;
                    if (at < made.length()) {
                        PartItem.setMaterial(row[i], PartMaterial.byCode(made.charAt(at)));
                    }
                }
                built.add(row);
                letters.add(lettersOf(row));
                quality.add(s.fasteners() == 0 ? -1 : build == null ? (float) Tuning.USUAL_QUALITY : build.quality());
            }
            step = kept = holder.value().steps().size();
            openStep();
            int i = 0;
            for (Upgrade upgrade : build == null ? List.<Upgrade>of() : build.known()) {
                if (i < places.length) {
                    places[i].part = ModRegistry.UPGRADES.get(upgrade).toStack();
                    Arrays.fill(places[i].torque, 1);
                    i++;
                }
            }
            play(SoundEvents.NETHERITE_BLOCK_PLACE, 0.7f);
            changed();
            return true;
        }
        return false;
    }

    /** The engine that is ready to be taken; empty while there is none. */
    public ItemStack product() {
        if (!isFinished()) {
            return ItemStack.EMPTY;
        }
        if (level != null && level.isClientSide) {
            return result.copy(); // the server has already worked it out
        }
        if (!touched && !original.isEmpty()) {
            return original.copy();
        }
        ItemStack out = original.isEmpty() ? result.copy() : original.copy();
        List<String> upgrades = new ArrayList<>();
        for (int i = 0; i < places.length; i++) {
            if (places[i].part.getItem() instanceof UpgradeItem item && need(i) == Need.NOTHING) {
                upgrades.add(item.upgrade.id());
            }
        }
        float quality = quality();
        out.set(ModRegistry.BUILD.get(), new EngineBuild(materials(), quality < 0 ? (float) Tuning.USUAL_QUALITY : quality, upgrades));
        EngineWear used = original.get(ModRegistry.WEAR.get());
        if (used != null && !built.isEmpty()) {
            // what was taken apart and put together again is as good as new
            float condition = 1 - (1 - used.condition()) * kept / built.size();
            out.set(ModRegistry.WEAR.get(), EngineWear.of(condition, used.starter(), used.charge()).withHours(used.hours()));
        }
        EngineSpec spec = spec();
        if ((spec != null && spec.usesOil() || out.getItem() instanceof GearboxItem) && !built.isEmpty()) {
            // whoever puts an engine or a gearbox together has to fill it, too
            out.update(ModRegistry.WEAR.get(), EngineWear.NEW, wear -> wear.withOil(0, 0));
        }
        if (EngineWear.NEW.equals(out.get(ModRegistry.WEAR.get()))) {
            out.remove(ModRegistry.WEAR.get());
        }
        return out;
    }

    private Map<String, String> materials() {
        Map<String, StringBuilder> all = new LinkedHashMap<>();
        for (ItemStack[] row : built) {
            for (ItemStack part : row) {
                if (part.getItem() instanceof PartItem item && item.role != null) {
                    all.computeIfAbsent(item.role.item(), k -> new StringBuilder()).append(PartItem.material(part).code);
                }
            }
        }
        Map<String, String> out = new HashMap<>();
        all.forEach((item, row) -> {
            char usual = PartRole.of(item).standard.code;
            if (row.chars().anyMatch(c -> c != usual)) {
                out.put(item, row.toString());
            }
        });
        return out;
    }

    /** Hands over the finished engine and clears the table. Upgrades that are not screwed on come back too. */
    public boolean take(Hand hand, Player player) {
        if (!isFinished()) {
            return false;
        }
        List<ItemStack> back = looseUpgrades();
        ItemStack out = product();
        if (!(hand instanceof EngineCrane.Hook) && Lifting.isTooHeavyFor(player, out)) {
            EngineCrane crane = EngineCrane.freeNear(level, worldPosition);
            if (crane == null) {
                Lifting.tellTooHeavy(player, out);
                return false;
            }
            hand = crane.hook();
        }
        reset();
        changed();
        give(out, hand, player);
        back.forEach(stack -> ItemHandlerHelper.giveItemToPlayer(player, stack));
        play(SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 0.9f);
        return true;
    }

    private List<ItemStack> looseUpgrades() {
        List<ItemStack> back = new ArrayList<>();
        for (int i = 0; i < places.length; i++) {
            if (need(i) != Need.NOTHING) {
                collect(back, EngineAssembly.Step.UPGRADES, places[i]);
            }
        }
        return back;
    }

    // ------------------------------------------------------------------ taking apart

    /**
     * Goes back to the step before, once all of this one has been taken out. All of that step is still there, to be undone
     * bolt by bolt; {@link #proceed} goes on again.
     */
    public boolean reopen() {
        if (engine == null || built.isEmpty() || !isClear()) {
            return false;
        }
        step--;
        EngineAssembly.Step now = current();
        boolean old = step < kept && !original.isEmpty();
        kept = Math.min(kept, step + 1);
        ItemStack[] row = built.removeLast();
        letters.removeLast();
        float worth = Math.max(0, quality.removeLast());
        result = ItemStack.EMPTY;
        openStep();
        for (int i = 0; i < Math.min(places.length, row.length); i++) {
            Place p = places[i];
            p.done = now.before().size() + (now.oil() ? 1 : 0);
            p.part = row[i];
            p.old = old;
            p.squeezed = true;
            Arrays.fill(p.torque, 1);
            Arrays.fill(p.worth, worth);
        }
        play(SoundEvents.BOOK_PAGE_TURN, 0.8f);
        changed();
        return true;
    }

    /** On to the next step, if nothing is missing from this one: after {@link #reopen}. */
    public boolean proceed() {
        if (!isWorkedOn() || firstOpen() >= 0) {
            return false;
        }
        checkStep();
        changed();
        return true;
    }

    /** How likely a part of a worn engine is still good; nobody gets new parts by taking old engines apart. */
    private float survives() {
        EngineWear used = original.get(ModRegistry.WEAR.get());
        return used == null || used.condition() >= 0.995f ? 1 : 0.3f + 0.7f * used.condition();
    }

    private int survivors(int count) {
        float chance = survives();
        int good = 0;
        for (int i = 0; i < count; i++) {
            good += chance >= 1 || level.random.nextFloat() < chance ? 1 : 0;
        }
        return good;
    }

    /** All that a finished place gives back: the gasket is done for once it has been squeezed. */
    private void collect(List<ItemStack> to, @Nullable EngineAssembly.Step from, ItemStack part, boolean old) {
        if (from == null) {
            add(to, part, part.getCount());
            return;
        }
        for (Ingredient before : from.before()) {
            ItemStack stack = EngineAssembly.Step.example(before);
            if (!stack.is(ModRegistry.USED_ONCE)) {
                add(to, stack, 1);
            }
        }
        add(to, part, old ? survivors(part.getCount()) : part.getCount());
        if (from.fastener().item() != null) {
            add(to, new ItemStack(from.fastener().item()), from.fasteners());
        }
    }

    private void collect(List<ItemStack> to, @Nullable EngineAssembly.Step from, Place place) {
        if (from == null) {
            add(to, place.part, place.part.getCount());
            return;
        }
        for (int i = 0; i < Math.min(place.done, from.before().size()); i++) {
            ItemStack stack = EngineAssembly.Step.example(from.before().get(i));
            if (!place.squeezed && place.part.isEmpty() || !stack.is(ModRegistry.USED_ONCE)) {
                add(to, stack, 1);
            }
        }
        add(to, place.part, place.old ? survivors(place.part.getCount()) : place.part.getCount());
        if (from.fastener().item() != null) {
            for (float t : place.torque) {
                add(to, new ItemStack(from.fastener().item()), t >= 0 ? 1 : 0);
            }
        }
    }

    private static void add(List<ItemStack> to, ItemStack what, int count) {
        if (what.isEmpty()) {
            return;
        }
        for (ItemStack there : to) {
            if (count > 0 && ItemStack.isSameItemSameComponents(there, what)) {
                int more = Math.min(count, there.getMaxStackSize() - there.getCount());
                there.grow(more);
                count -= more;
            }
        }
        for (; count > 0; count -= what.getMaxStackSize()) {
            to.add(what.copyWithCount(Math.min(count, what.getMaxStackSize())));
        }
    }

    /** Takes everything apart. */
    public void dismantle(Player player) {
        if (engine == null) {
            return;
        }
        List<ItemStack> back = contents(true);
        reset();
        changed();
        back.forEach(stack -> ItemHandlerHelper.giveItemToPlayer(player, stack));
        play(SoundEvents.NETHERITE_BLOCK_BREAK, 1);
    }

    /** Everything of the engine on the table, in pieces. */
    private List<ItemStack> contents(boolean inPieces) {
        List<ItemStack> all = new ArrayList<>();
        if (isFinished() && (!inPieces || assembly() == null)) {
            all.add(product());
            all.addAll(looseUpgrades());
            return all;
        }
        EngineAssembly assembly = assembly();
        for (Place p : places) {
            collect(all, current(), p);
        }
        for (int i = 0; i < built.size(); i++) {
            for (ItemStack part : built.get(i)) {
                collect(all, assembly == null || i >= assembly.steps().size() ? null : assembly.steps().get(i), part, i < kept);
            }
        }
        return all;
    }

    // ------------------------------------------------------------------ the usual

    private void changed() {
        notifyUpdate();
        for (BlockPos half : new BlockPos[]{worldPosition, worldPosition.relative(AssemblyTableBlock.towardsOther(getBlockState()))}) {
            level.updateNeighbourForOutputSignal(half, getBlockState().getBlock());
        }
    }

    private void play(SoundEvent sound, float pitch) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 0.7f, pitch);
    }

    private void reset() {
        engine = null;
        step = kept = 0;
        touched = false;
        places = new Place[0];
        built.clear();
        letters.clear();
        quality.clear();
        original = ItemStack.EMPTY;
        result = ItemStack.EMPTY;
    }

    /** The table was broken: whatever lies on it and in it falls out. */
    @Override
    public void destroy() {
        super.destroy();
        if (level.isClientSide) {
            return;
        }
        if (engine != null) {
            contents(false).forEach(this::drop);
        }
        store.removeAllItems().forEach(this::drop);
        clearContent();
    }

    /** Also called when the table has been copied elsewhere, as when Sable makes it part of a craft: nothing may fall out then. */
    @Override
    public void clearContent() {
        reset();
        store.clearContent();
    }

    private void drop(ItemStack stack) {
        Vec3 at = Vec3.atCenterOf(worldPosition);
        ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, stack.copy());
        item.setDefaultPickUpDelay();
        level.addFreshEntity(item);
    }

    // ------------------------------------------------------------------ on the client

    /** When the part in this place of the step arrived; long ago for the most. */
    public long arrivedAt(int step, int place) {
        return arrivals.getOrDefault(step << 10 | place, Long.MIN_VALUE / 2);
    }

    /** Brings the drawn height closer to where it should be; at once if it has not been drawn for a while. */
    public float settle(float target, double now) {
        double since = now - lowAt;
        low = since < 0 || since > 20 ? target : target + (low - target) * (float) Math.exp(-since / 3);
        lowAt = now;
        return low;
    }

    // ------------------------------------------------------------------ saving

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (!clientPacket && !store.isEmpty()) {
            ListTag drawers = new ListTag();
            for (int i = 0; i < store.getContainerSize(); i++) {
                drawers.add(store.getItem(i).saveOptional(registries));
            }
            tag.put("Drawers", drawers);
        }
        if (engine == null) {
            return;
        }
        tag.putString("Engine", engine.toString());
        tag.putInt("Step", step);
        ListTag now = new ListTag();
        for (Place p : places) {
            CompoundTag place = new CompoundTag();
            place.putInt("Done", p.done);
            if (!p.part.isEmpty()) {
                place.put("Part", p.part.save(registries));
            }
            place.put("Torque", floats(p.torque));
            place.putBoolean("Old", p.old);
            place.putBoolean("Squeezed", p.squeezed);
            if (!clientPacket) {
                place.put("Worth", floats(p.worth));
            }
            now.add(place);
        }
        tag.put("Places", now);
        ListTag good = new ListTag();
        quality.forEach(q -> good.add(FloatTag.valueOf(q)));
        tag.put("Quality", good);
        if (clientPacket) {
            ListTag rows = new ListTag();
            letters.forEach(row -> rows.add(StringTag.valueOf(row)));
            tag.put("Materials", rows);
            tag.put("Result", product().saveOptional(registries));
            return;
        }
        ListTag rows = new ListTag();
        for (ItemStack[] row : built) {
            ListTag parts = new ListTag();
            for (ItemStack part : row) {
                parts.add(part.saveOptional(registries));
            }
            rows.add(parts);
        }
        tag.put("Built", rows);
        tag.put("Result", result.saveOptional(registries));
        tag.put("Original", original.saveOptional(registries));
        tag.putInt("Kept", kept);
        tag.putBoolean("Touched", touched);
    }

    private static ListTag floats(float[] values) {
        ListTag out = new ListTag();
        for (float v : values) {
            out.add(FloatTag.valueOf(v));
        }
        return out;
    }

    private static void floats(ListTag from, float[] to) {
        for (int i = 0; i < Math.min(to.length, from.size()); i++) {
            to[i] = from.getFloat(i);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        ResourceLocation engineWas = engine;
        int stepWas = step;
        Place[] placesWere = places;
        reset();
        if (!clientPacket) {
            store.clearContent();
            ListTag drawers = tag.getList("Drawers", Tag.TAG_COMPOUND);
            for (int i = 0; i < Math.min(drawers.size(), store.getContainerSize()); i++) {
                store.setItem(i, ItemStack.parseOptional(registries, drawers.getCompound(i)));
            }
        }
        engine = tag.contains("Engine") ? ResourceLocation.tryParse(tag.getString("Engine")) : null;
        if (engine == null) {
            arrivals.clear();
            return;
        }
        step = Math.max(0, tag.getInt("Step"));
        ListTag now = tag.getList("Places", Tag.TAG_COMPOUND);
        places = new Place[now.size()];
        for (int i = 0; i < places.length; i++) {
            CompoundTag place = now.getCompound(i);
            ListTag torque = place.getList("Torque", Tag.TAG_FLOAT);
            places[i] = new Place(torque.size());
            places[i].done = place.getInt("Done");
            places[i].part = ItemStack.parseOptional(registries, place.getCompound("Part"));
            floats(torque, places[i].torque);
            places[i].old = place.getBoolean("Old");
            places[i].squeezed = place.getBoolean("Squeezed");
            floats(place.getList("Worth", Tag.TAG_FLOAT), places[i].worth);
        }
        for (Tag q : tag.getList("Quality", Tag.TAG_FLOAT)) {
            quality.add(((FloatTag) q).getAsFloat());
        }
        result = ItemStack.parseOptional(registries, tag.getCompound("Result"));
        if (clientPacket) {
            for (Tag row : tag.getList("Materials", Tag.TAG_STRING)) {
                letters.add(row.getAsString());
            }
            noteArrivals(engine.equals(engineWas), stepWas, placesWere);
            return;
        }
        for (Tag row : tag.getList("Built", Tag.TAG_LIST)) {
            ListTag parts = (ListTag) row;
            ItemStack[] stacks = new ItemStack[parts.size()];
            for (int i = 0; i < stacks.length; i++) {
                stacks[i] = ItemStack.parseOptional(registries, parts.getCompound(i));
            }
            built.add(stacks);
            letters.add(lettersOf(stacks));
        }
        original = ItemStack.parseOptional(registries, tag.getCompound("Original"));
        kept = tag.getInt("Kept");
        touched = tag.getBoolean("Touched");
        EngineAssembly.Step current = level == null ? null : current();
        if (current != null && (places.length != current.places() || places.length > 0 && places[0].torque.length != current.fasteners())) {
            // the data pack says something else about this step now
            List<ItemStack> parts = new ArrayList<>();
            for (Place p : places) {
                add(parts, p.part, p.part.getCount());
            }
            openStep();
            parts.forEach(store::addItem);
        }
    }

    private void noteArrivals(boolean same, int stepWas, Place[] placesWere) {
        if (level == null || !same) {
            arrivals.clear();
            return;
        }
        for (int i = 0; i < placesWere.length; i++) {
            boolean there = placesWere[i].part.isEmpty();
            if (there && (step == stepWas && !partAt(i).isEmpty() || step == stepWas + 1)) {
                arrivals.put(stepWas << 10 | i, level.getGameTime());
            }
        }
    }
}
