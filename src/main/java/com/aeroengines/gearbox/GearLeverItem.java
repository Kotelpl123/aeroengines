package com.aeroengines.gearbox;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Put right beside a gearbox the lever works it by itself; farther away it needs a {@link LinkageItem}. */
public class GearLeverItem extends BlockItem {
    public GearLeverItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        if (!super.placeBlock(context, state)) {
            return false;
        }
        if (!context.getLevel().isClientSide && context.getLevel().getBlockEntity(context.getClickedPos()) instanceof GearLeverBlockEntity lever) {
            if (!lever.connectNearest() && context.getPlayer() != null) {
                GearboxInteraction.tell(context.getPlayer(), GearLeverBlockEntity.whyNone());
            }
        }
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("item.aeroengines.gear_lever.hint").withStyle(ChatFormatting.GRAY));
    }
}
