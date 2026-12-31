package com.aeroengines.assembly;

import com.aeroengines.ModRegistry;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** What holds a part in its place. A torque of 1 is what the book says; up to {@link #HAND} it is turned in with the fingers. */
public enum Fastener implements StringRepresentable {
    NONE(0, 0, 0, 1, 0),
    SCREW(0.80f, 1.25f, 1.55f, 1.2f, 4, Tool.SCREWDRIVER, Tool.IMPACT_DRIVER),
    BOLT(0.85f, 1.20f, 1.45f, 0.8f, 25, Tool.ENGINE_SPANNER, Tool.TORQUE_WRENCH, Tool.IMPACT_DRIVER),
    /** Holds a hot or a moving part: a nut that has to be tightened to a set torque. */
    STUD(0.92f, 1.10f, 1.35f, 1.0f, 60, Tool.TORQUE_WRENCH),
    /** Nothing extra: the part itself is screwed in, as a spark plug is. */
    THREAD(0.85f, 1.20f, 1.45f, 0.7f, 28, Tool.ENGINE_SPANNER, Tool.TORQUE_WRENCH);

    public static final StringRepresentable.EnumCodec<Fastener> CODEC = StringRepresentable.fromEnum(Fastener::values);

    /** As tight as fingers make it: all of the thread is in, and a tool can take over. */
    public static final float HAND = 0.15f;
    /** How many times round that takes. */
    public static final float HAND_TURNS = 2;

    /** Below this it is loose, above the second it is stretched, at the third it breaks. */
    public final float low, high, breaks;
    /** How many turns with a tool there are from there to the right torque. */
    public final float turns;
    /** What a torque of 1 is in newton metres. */
    public final int newtonMetres;
    public final List<Tool> tools;

    Fastener(float low, float high, float breaks, float turns, int newtonMetres, Tool... tools) {
        this.low = low;
        this.high = high;
        this.breaks = breaks;
        this.turns = turns;
        this.newtonMetres = newtonMetres;
        this.tools = List.of(tools);
    }

    /** Null for those that are not an item of their own. */
    @Nullable
    public Item item() {
        return switch (this) {
            case SCREW -> ModRegistry.ENGINE_SCREW.get();
            case BOLT -> ModRegistry.ENGINE_BOLT.get();
            case STUD -> ModRegistry.ENGINE_STUD.get();
            case NONE, THREAD -> null;
        };
    }

    public boolean isTurnedBy(@Nullable Tool tool) {
        return tool != null && tools.contains(tool);
    }

    public boolean isTurnedBy(ItemStack stack) {
        return stack.getItem() instanceof ToolItem item && isTurnedBy(item.tool);
    }

    /** How good a joint this torque makes, 0 to 1. */
    public float worth(float torque) {
        if (torque < low || torque >= breaks) {
            return 0;
        }
        if (torque > high) {
            return 0.2f;
        }
        return 1 - 0.6f * Mth.clamp(Math.abs(torque - 1) / (torque < 1 ? 1 - low : high - 1), 0, 1);
    }

    /** Whether a ring of these has to be tightened crosswise, so that the joint comes down evenly. */
    public boolean crosswise(int count) {
        return count >= 4 && (this == BOLT || this == STUD);
    }

    /** The order in which a ring of bolts is tightened: each as far as can be from those already tight. */
    public static List<Integer> cross(int count) {
        List<Integer> order = new ArrayList<>(List.of(0));
        while (order.size() < count) {
            int best = -1, most = -1;
            for (int i = 0; i < count; i++) {
                int gap = count, sum = 0;
                for (int j : order) {
                    int d = Math.min(Math.floorMod(i - j, count), Math.floorMod(j - i, count));
                    gap = Math.min(gap, d);
                    sum = d;
                }
                if (gap > 0 && gap * 100 + sum > most) {
                    most = gap * 100 + sum;
                    best = i;
                }
            }
            order.add(best);
        }
        return order;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
