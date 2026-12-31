package com.aeroengines.test;

import com.aeroengines.ModRegistry;
import com.aeroengines.assembly.AssemblyTableBlockEntity;
import com.aeroengines.assembly.AssemblyTableBlockEntity.Need;
import com.aeroengines.assembly.AssemblyTableBlockEntity.Turned;
import com.aeroengines.assembly.EngineAssembly;
import com.aeroengines.assembly.Fastener;
import com.aeroengines.assembly.Hand;
import com.aeroengines.assembly.Tool;
import com.aeroengines.item.PartItem;
import com.aeroengines.sim.PartMaterial;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/** Puts engines together by the book, for the game tests and the showcase; not in the jar. */
public final class Worker {
    /** A hand of nobody's. */
    public static final class Free implements Hand {
        private ItemStack stack;

        public Free(ItemStack stack) {
            this.stack = stack;
        }

        public Free(Tool tool) {
            this(ModRegistry.TOOLS.get(tool).toStack());
        }

        @Override
        public ItemStack get() {
            return stack;
        }

        @Override
        public void set(ItemStack stack) {
            this.stack = stack;
        }
    }

    /** What the parts of some items are to be made of; the rest is as usual. */
    public final Map<String, PartMaterial> materials = new HashMap<>();
    /** How tight the bolts are made. */
    public float torque = 1;
    /** All that has gone in, by item id, without tools. */
    public final Map<String, Integer> used = new HashMap<>();

    /** Does one thing at this place. False if there is nothing more to do there. */
    public boolean act(AssemblyTableBlockEntity table, int place) {
        EngineAssembly.Step now = table.current();
        Need need = table.need(place);
        if (need == Need.NOTHING) {
            return false;
        }
        ItemStack stack = table.example(place).copyWithCount(1);
        boolean done = true;
        switch (need) {
            case SPIN -> spin(table, place);
            case TIGHTEN -> done = tighten(table, place, now);
            case FASTENER -> {
                for (int hole = 0; hole < now.fasteners(); hole++) {
                    if (table.torque(place, hole) < 0) {
                        note(stack);
                        done &= table.screwIn(place, hole, new Free(stack.copy()), null);
                    }
                }
            }
            case PART -> {
                PartMaterial made = materials.get(id(stack));
                if (made != null) {
                    PartItem.setMaterial(stack, made);
                }
                stack.setCount(now.each());
                note(stack);
                Hand hand = new Free(stack);
                for (int i = now.each(); i > 0; i--) {
                    done &= table.put(place, hand, null);
                }
            }
            default -> {
                if (need != Need.OIL) {
                    note(stack);
                }
                done = table.put(place, new Free(stack), null);
            }
        }
        if (!done) {
            throw new IllegalStateException("stuck at " + now.parts() + ", place " + place + ": " + need);
        }
        return true;
    }

    /** Turns everything in by hand. */
    public static void spin(AssemblyTableBlockEntity table, int place) {
        for (int hole = 0; table.torque(place, hole) >= 0; hole++) {
            table.turn(place, hole, Fastener.HAND, new Free(ItemStack.EMPTY), null);
        }
    }

    /** One of what is held into each empty hole, and all of them turned in by hand. */
    public static boolean screwIn(AssemblyTableBlockEntity table, int place, Hand hand, @Nullable Player player) {
        boolean any = false;
        for (int hole = 0; hole < table.current().fasteners(); hole++) {
            any |= table.screwIn(place, hole, hand, player);
        }
        spin(table, place);
        return any;
    }

    private boolean tighten(AssemblyTableBlockEntity table, int place, EngineAssembly.Step now) {
        int step = table.step();
        Hand tool = new Free(table.example(place));
        for (int hole : Fastener.cross(now.fasteners())) {
            if (table.torque(place, hole) < now.fastener().low && table.turn(place, hole, torque, tool, null) != Turned.TIGHT) {
                return false;
            }
            if (table.step() != step) {
                return true;
            }
        }
        return true;
    }

    /** Undoes everything at a place of the current step, bolt by bolt, and takes it out into the player's pockets. */
    public static void undo(AssemblyTableBlockEntity table, int place, Player player) {
        EngineAssembly.Step now = table.current();
        for (int hole = 0; hole < now.fasteners(); hole++) {
            if (table.torque(place, hole) >= 0) {
                table.turn(place, hole, 0, new Free(now.fastener().tools.getFirst()), player);
                table.turn(place, hole, 0, new Free(ItemStack.EMPTY), player);
                if (now.fastener() != Fastener.THREAD) {
                    out(table, place, hole, player);
                }
            }
        }
        while (!table.partAt(place).isEmpty() || table.done(place) > 0) {
            out(table, place, -1, player);
        }
    }

    private static void out(AssemblyTableBlockEntity table, int place, int hole, Player player) {
        Hand hand = new Free(ItemStack.EMPTY);
        if (!table.takeOut(place, hole, hand, player)) {
            throw new IllegalStateException("cannot be taken out: " + table.current().parts() + ", place " + place + ", hole " + hole);
        }
        ItemHandlerHelper.giveItemToPlayer(player, hand.get());
    }

    /** Takes the step before apart. False if there is none. */
    public static boolean back(AssemblyTableBlockEntity table, Player player) {
        for (int place = 0; place < table.places(); place++) {
            undo(table, place, player);
        }
        if (!table.reopen()) {
            return false;
        }
        for (int place = 0; place < table.places(); place++) {
            undo(table, place, player);
        }
        return true;
    }

    public static String id(ItemStack stack) {
        return stack.getItemHolder().unwrapKey().orElseThrow().location().getPath();
    }

    private void note(ItemStack stack) {
        used.merge(id(stack), stack.getCount(), Integer::sum);
    }

    /** Finishes the steps before this one. */
    public Worker upTo(AssemblyTableBlockEntity table, int step) {
        while (table.isWorkedOn() && table.step() < step) {
            act(table, table.firstOpen());
        }
        return this;
    }
}
