package com.aeroengines.assembly;

import com.aeroengines.item.HintItem;
import com.aeroengines.mount.Bolting;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;

import java.util.List;

/** One of the {@link Tool tools}. The oil can counts what is left in it as wear. */
public class ToolItem extends HintItem {
    public final Tool tool;

    public ToolItem(Tool tool, Properties properties) {
        super(properties);
        this.tool = tool;
    }

    public static boolean is(ItemStack stack, Tool tool) {
        return stack.getItem() instanceof ToolItem item && item.tool == tool;
    }

    /** How many drops are left in an oil can. */
    public static int oil(ItemStack can) {
        return can.getMaxDamage() - can.getDamageValue();
    }

    /** While sneaking the block is not asked, but the tool is: that takes bolts out again. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        return player != null && player.isSecondaryUseActive()
            ? Bolting.use(context.getItemInHand(), context.getLevel(), context.getClickedPos(), player, context.getHand()).result() : super.useOn(context);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        if (tool == Tool.OIL_CAN) {
            tooltip.add(Component.translatable("tooltip.aeroengines.oil", oil(stack), stack.getMaxDamage())
                .withStyle(oil(stack) == 0 ? ChatFormatting.RED : ChatFormatting.BLUE));
        }
    }
}
