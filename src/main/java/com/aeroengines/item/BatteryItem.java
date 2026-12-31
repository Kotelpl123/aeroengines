package com.aeroengines.item;

import com.aeroengines.ModRegistry;
import com.aeroengines.block.BatteryBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** The aircraft battery as an item; shows how much is left in it. */
public class BatteryItem extends BlockItem {
    public BatteryItem(Block block, Properties properties) {
        super(block, properties);
    }

    private static int stored(ItemStack stack) {
        return stack.getOrDefault(ModRegistry.STORED_ENERGY.get(), 0);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.aeroengines.model", "Pipistrel PB345V124E-L").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("goggles.aeroengines.battery", String.format("%,d", stored(stack)),
            String.format("%,d", BatteryBlockEntity.CAPACITY), Math.round(stored(stack) * 100.0 / BatteryBlockEntity.CAPACITY)).withStyle(ChatFormatting.BLUE));
        tooltip.add(Component.translatable("tooltip.aeroengines.battery").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return stored(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Mth.ceil(13.0 * stored(stack) / BatteryBlockEntity.CAPACITY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x4FC3F7;
    }
}
