package com.aeroengines.gearbox;

import com.aeroengines.sim.GearboxSim;
import com.aeroengines.sim.GearboxSpec;
import com.aeroengines.sim.LinkageRoute;
import com.simibubi.create.foundation.utility.CreateLang;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.List;
import java.util.Locale;

/** What goggles show of a gearbox. */
public final class GearboxReadout {
    private static final String KEY = "goggles.aeroengines.gearbox.";

    private GearboxReadout() {
    }

    public static void add(GearboxBlockEntity box, List<Component> out, boolean detailed) {
        GearboxSpec spec = box.spec;
        GearboxSim sim = box.sim;
        line(out, 0, Component.translatable("block.aeroengines." + spec.id));
        if (sim.trouble() != GearboxSim.Trouble.NONE) {
            boolean mild = sim.trouble().ordinal() >= GearboxSim.Trouble.LINING_WORN.ordinal();
            line(out, 1, Component.translatable(KEY + "trouble." + sim.trouble().name().toLowerCase(Locale.ROOT)).withStyle(mild ? ChatFormatting.GOLD : ChatFormatting.RED));
        }
        if (spec.kind.shifts()) {
            line(out, 1, text("gear").append(value(sim.display(), ChatFormatting.GREEN)));
        }
        if (sim.gear != GearboxSim.NEUTRAL && sim.ratio != 0) {
            line(out, 1, text("ratio").append(value(ratio(1 / Math.abs(sim.ratio)), ChatFormatting.AQUA)));
        }
        float in = Math.abs(box.speedOf(GearboxBlock.input(box.getBlockState())));
        net.minecraft.core.Direction mast = ((GearboxBlock) box.getBlockState().getBlock()).mast(box.getBlockState());
        float turned = Math.abs(box.speedOf(mast != null ? mast : GearboxBlock.output(box.getBlockState())));
        line(out, 1, text("speed").append(value(Math.round(in) + "", ChatFormatting.AQUA)).append(dim(" → ")).append(value(Math.round(turned) + "", ChatFormatting.AQUA)).append(dim(" rpm")));
        if (in > 0) {
            double most = spec.maxTorque * box.conditions.strength;
            line(out, 1, text("torque").append(value(number(sim.torque()), sim.torque() > most * 1.02 ? ChatFormatting.RED : sim.torque() > 0.85 * most ? ChatFormatting.GOLD : ChatFormatting.AQUA))
                .append(dim(" / " + number(most) + " kN·m")));
            if (sim.slip() > 0.02) {
                line(out, 1, text("slip").append(value(Math.round(sim.slip() * 100) + "%", sim.slip() > 0.12 ? ChatFormatting.RED : ChatFormatting.GOLD)));
            } else if (sim.locked && spec.kind.shiftsItself()) {
                line(out, 1, Component.translatable(KEY + "locked").withStyle(ChatFormatting.GREEN));
            }
            line(out, 1, text("loss").append(value(number(sim.lossKw()) + " kW", ChatFormatting.AQUA)));
        }
        if (detailed || sim.temperature > 40) {
            line(out, 1, text("temperature").append(value(Math.round(sim.temperature) + " °C",
                sim.temperature > GearboxSim.TOO_HOT ? ChatFormatting.RED : sim.temperature > GearboxSim.HOT ? ChatFormatting.GOLD : ChatFormatting.AQUA)));
        }
        double level = sim.oil / spec.oilLitres;
        if (detailed || level < 0.95) {
            line(out, 1, text("oil").append(value(number(sim.oil), level < 0.1 ? ChatFormatting.RED : level < 0.5 ? ChatFormatting.GOLD : ChatFormatting.AQUA))
                .append(dim(" / " + number(spec.oilLitres) + " l")));
        }
        if (detailed || sim.condition < 0.995) {
            line(out, 1, text("condition").append(percent(sim.condition)));
        }
        if (spec.kind.hasLining() && (detailed || sim.lining < 0.9)) {
            line(out, 1, text(spec.kind == GearboxSpec.Kind.CVT ? "belt" : "lining").append(percent(sim.lining)));
        }
        if (detailed) {
            line(out, 1, text("hours").append(value(number(sim.hours) + " h", ChatFormatting.AQUA)));
        }
    }

    /** What joins the box to the lever that somebody looks at. */
    static void linkage(LinkageRoute route, List<Component> out) {
        MutableComponent text = Component.translatable("item.aeroengines." + route.kind.id).append(": ").withStyle(ChatFormatting.GRAY).append(value(number(route.length) + " m", ChatFormatting.AQUA));
        if (route.delay() > 0) {
            text.append(dim(", ")).append(value(number(route.delay() / 20.0) + " s", route.delay() > 12 ? ChatFormatting.GOLD : ChatFormatting.AQUA));
        }
        line(out, 1, text);
    }

    /** 3.83:1, as on a data sheet. */
    public static String ratio(double turns) {
        return String.format(Locale.ROOT, "%.2f:1", turns);
    }

    private static Component percent(double v) {
        return value(Math.round(v * 100) + "%", v < 0.25 ? ChatFormatting.RED : v < 0.5 ? ChatFormatting.GOLD : ChatFormatting.AQUA);
    }

    private static String number(double v) {
        return v >= 100 ? String.valueOf(Math.round(v)) : String.format(Locale.ROOT, "%.1f", v);
    }

    private static MutableComponent text(String key) {
        return Component.translatable(KEY + key).append(" ").withStyle(ChatFormatting.GRAY);
    }

    private static MutableComponent value(String s, ChatFormatting colour) {
        return Component.literal(s).withStyle(colour);
    }

    private static MutableComponent dim(String s) {
        return Component.literal(s).withStyle(ChatFormatting.DARK_GRAY);
    }

    private static void line(List<Component> out, int indent, MutableComponent text) {
        CreateLang.builder().add(text).forGoggles(out, indent);
    }
}
