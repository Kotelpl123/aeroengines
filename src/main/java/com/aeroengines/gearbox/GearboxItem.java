package com.aeroengines.gearbox;

import com.aeroengines.EngineBuild;
import com.aeroengines.EngineWear;
import com.aeroengines.ModRegistry;
import com.aeroengines.item.PartItem;
import com.aeroengines.sim.Effect;
import com.aeroengines.sim.GearboxSpec;
import com.aeroengines.sim.PartMaterial;
import com.aeroengines.sim.Tuning;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** A gearbox; the tooltip has the real one's data. */
public class GearboxItem extends BlockItem {
    private static final String KEY = "tooltip.aeroengines.gearbox.";
    private final GearboxSpec spec;

    public GearboxItem(GearboxBlock block, Properties properties) {
        super(block, properties);
        spec = block.spec;
    }

    public GearboxSpec spec() {
        return spec;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        EngineBuild build = stack.get(ModRegistry.BUILD.get());
        Tuning tuning = build == null ? null : GearboxBlock.tuning(build);
        tooltip.add(Component.translatable("tooltip.aeroengines.model", spec.model).withStyle(ChatFormatting.GRAY));
        Integer choice = stack.get(ModRegistry.GEAR_CHOICE.get());
        if (spec.kind == GearboxSpec.Kind.CVT) {
            add(tooltip, "range", number(spec.gears[0]), number(spec.gears[1]));
        } else if (spec.kind.shifts()) {
            add(tooltip, "gears", spec.gears.length, list(spec.gears));
        } else {
            add(tooltip, "ratio", number(spec.gears[choice == null ? 0 : Math.floorMod(choice - 1, spec.gears.length)]), list(spec.gears));
        }
        add(tooltip, "torque", Math.round(spec.maxTorque * (tuning == null ? 1 : tuning.factor(Effect.TORQUE))));
        tooltip.add(Component.translatable("tooltip.aeroengines.mass", Math.round(spec.massKg * (tuning == null ? 1 : tuning.factor(Effect.MASS)))).withStyle(ChatFormatting.BLUE));
        if (build != null) {
            tooltip.add(Component.translatable("tooltip.aeroengines.quality", Math.round(build.quality() * 100)).withStyle(ChatFormatting.BLUE));
            build.materials().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e -> {
                MutableComponent names = Component.empty();
                e.getValue().chars().distinct().forEach(c -> names.append(names.getSiblings().isEmpty() ? "" : ", ").append(PartItem.name(PartMaterial.byCode((char) c))));
                tooltip.add(Component.literal(" ").append(Component.translatable("item.aeroengines." + e.getKey())).append(": ").append(names).withStyle(ChatFormatting.GRAY));
            });
            if (flag.hasShiftDown()) {
                PartItem.effects(tooltip, tuning);
            }
        }
        EngineWear wear = stack.get(ModRegistry.WEAR.get());
        if (wear != null) {
            tooltip.add(Component.translatable("tooltip.aeroengines.condition", Math.round(wear.condition() * 100)).withStyle(ChatFormatting.BLUE));
            if (spec.kind.hasLining() && wear.starter() < 0.995f) {
                add(tooltip, spec.kind == GearboxSpec.Kind.CVT ? "belt" : "lining", Math.round(wear.starter() * 100));
            }
            if (wear.oil() < 0.02f) {
                tooltip.add(Component.translatable("tooltip.aeroengines.no_oil", number(spec.oilLitres)).withStyle(ChatFormatting.RED));
            }
        }
        tooltip.add(Component.translatable("block.aeroengines." + spec.id + ".hint").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.aeroengines.assembly").withStyle(ChatFormatting.DARK_GRAY));
    }

    private static String list(double[] gears) {
        return Arrays.stream(gears).mapToObj(GearboxItem::number).collect(Collectors.joining(" / "));
    }

    private static void add(List<Component> tooltip, String key, Object... values) {
        tooltip.add(Component.translatable(KEY + key, values).withStyle(ChatFormatting.BLUE));
    }

    private static String number(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.2f", v).replaceAll("0$", "");
    }
}
