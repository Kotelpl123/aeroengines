package com.aeroengines.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Twenty litres of engine oil. What was poured out is counted as wear, a tenth of a litre at a time. */
public class OilCanisterItem extends HintItem {
    public static final double LITRES = 20;
    private static final int STEPS = 200;

    public OilCanisterItem(Properties properties) {
        super(properties.durability(STEPS).setNoRepair());
    }

    public static double litres(ItemStack can) {
        return (can.getMaxDamage() - can.getDamageValue()) * LITRES / STEPS;
    }

    public static void setLitres(ItemStack can, double litres) {
        can.setDamageValue(Mth.clamp((int) Math.round((LITRES - litres) * STEPS / LITRES), 0, STEPS));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0xC9962E;
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.aeroengines.litres", Math.round(litres(stack) * 10) / 10.0).withStyle(ChatFormatting.BLUE));
    }
}
