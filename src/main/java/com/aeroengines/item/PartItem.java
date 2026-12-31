package com.aeroengines.item;

import com.aeroengines.ModRegistry;
import com.aeroengines.sim.PartMaterial;
import com.aeroengines.sim.PartRole;
import com.aeroengines.sim.Tuning;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/** A part of an engine. Many can be made of different materials, which the stack remembers. */
public class PartItem extends Item {
    /** Null for parts that always come in the same material. */
    @Nullable
    public final PartRole role;

    public PartItem(String name, Properties properties) {
        super(properties);
        role = PartRole.of(name);
    }

    /** Steel for anything that is not a part. */
    public static PartMaterial material(ItemStack stack) {
        PartMaterial made = stack.get(ModRegistry.MATERIAL.get());
        return made != null ? made : stack.getItem() instanceof PartItem item && item.role != null ? item.role.standard : PartMaterial.STEEL;
    }

    /** Parts of the usual material carry no mark, so that they stack with those from the crafting table. */
    public static void setMaterial(ItemStack stack, PartMaterial material) {
        if (stack.getItem() instanceof PartItem item && item.role != null && material != item.role.standard) {
            stack.set(ModRegistry.MATERIAL.get(), material);
        } else {
            stack.remove(ModRegistry.MATERIAL.get());
        }
    }

    public static Component name(PartMaterial material) {
        return Component.translatable("material.aeroengines." + material.id());
    }

    @Override
    public Component getName(ItemStack stack) {
        PartMaterial made = stack.get(ModRegistry.MATERIAL.get());
        return made == null ? super.getName(stack) : Component.translatable("item.aeroengines.part_of", super.getName(stack), name(made));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (role == null) {
            return;
        }
        PartMaterial made = material(stack);
        tooltip.add(Component.translatable("tooltip.aeroengines.material", name(made)).withStyle(ChatFormatting.GRAY));
        if (made == role.standard) {
            tooltip.add(Component.translatable("tooltip.aeroengines.material.usual").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        tooltip.add(Component.translatable("tooltip.aeroengines.material.all").withStyle(ChatFormatting.DARK_GRAY));
        effects(tooltip, Tuning.of(role, made, role == PartRole.ROCKET_NOZZLE));
    }

    /** One line for each thing it changes, green or red. */
    public static void effects(List<Component> tooltip, Tuning tuning) {
        tuning.worthTelling().forEach(e -> tooltip.add(Component.literal(" ").append(Component.translatable(
                "effect.aeroengines." + e.getKey().name().toLowerCase(Locale.ROOT), percent(e.getValue())))
            .withStyle(e.getKey().isGood(e.getValue()) ? ChatFormatting.GREEN : ChatFormatting.RED)));
        if (tuning.brittle) {
            tooltip.add(Component.literal(" ").append(Component.translatable("effect.aeroengines.brittle")).withStyle(ChatFormatting.RED));
        }
        if (tuning.burns) {
            tooltip.add(Component.literal(" ").append(Component.translatable("effect.aeroengines.burns")).withStyle(ChatFormatting.RED));
        }
        if (tuning.unbalanced) {
            tooltip.add(Component.literal(" ").append(Component.translatable("effect.aeroengines.unbalanced")).withStyle(ChatFormatting.RED));
        }
    }

    public static String percent(double share) {
        double v = share * 100;
        return (v > 0 ? "+" : "−") + (Math.abs(v) < 9.95 ? String.format(Locale.ROOT, "%.1f", Math.abs(v)).replaceAll("\\.0$", "") : String.valueOf(Math.round(Math.abs(v)))) + "%";
    }
}
