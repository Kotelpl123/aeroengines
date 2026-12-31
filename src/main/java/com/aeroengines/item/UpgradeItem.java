package com.aeroengines.item;

import com.aeroengines.sim.EngineSpec;
import com.aeroengines.sim.Tuning;
import com.aeroengines.sim.Upgrade;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;
import java.util.Map;

/** Something that is screwed onto a finished engine on the assembly table. */
public class UpgradeItem extends HintItem {
    public final Upgrade upgrade;

    public UpgradeItem(Upgrade upgrade, Properties properties) {
        super(properties);
        this.upgrade = upgrade;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        PartItem.effects(tooltip, Tuning.of(EngineSpec.BOXER, Map.of(), Tuning.USUAL_QUALITY, List.of(upgrade)));
        long fits = EngineSpec.ALL.stream().filter(upgrade::fits).count();
        tooltip.add(Component.translatable("tooltip.aeroengines.fits", fits).withStyle(ChatFormatting.DARK_GRAY));
        if (flag.hasShiftDown()) {
            EngineSpec.ALL.stream().filter(upgrade::fits).forEach(s -> tooltip.add(Component.literal(" ").append(Component.translatable("block.aeroengines." + s.id)).withStyle(ChatFormatting.DARK_GRAY)));
        }
    }
}
