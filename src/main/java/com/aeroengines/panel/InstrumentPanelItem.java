package com.aeroengines.panel;

import com.aeroengines.ModRegistry;
import com.aeroengines.block.EngineHost;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** The panel with its bundle of wires: clicked on an engine first, it belongs to that engine. */
public class InstrumentPanelItem extends BlockItem {
    public InstrumentPanelItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        if (!(level.getBlockEntity(pos) instanceof EngineHost host) || player != null && player.isSecondaryUseActive()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            stack.set(ModRegistry.WIRED_TO.get(), pos);
            level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.BLOCKS, 0.7f, 1.4f);
            if (player != null) {
                player.displayClientMessage(Component.translatable("message.aeroengines.panel_wired", Component.translatable("block.aeroengines." + host.core().spec.id),
                    InstrumentPanelBlockEntity.REACH), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        if (!super.placeBlock(context, state)) {
            return false;
        }
        if (!context.getLevel().isClientSide && context.getLevel().getBlockEntity(context.getClickedPos()) instanceof InstrumentPanelBlockEntity panel) {
            BlockPos engine = context.getItemInHand().get(ModRegistry.WIRED_TO.get());
            boolean connected = engine != null && panel.connect(engine) || panel.connectNearest();
            Player player = context.getPlayer();
            if (!connected && player != null) {
                player.displayClientMessage(Component.translatable("message.aeroengines.panel_no_engine"), true);
            }
        }
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        BlockPos engine = stack.get(ModRegistry.WIRED_TO.get());
        if (engine != null) {
            tooltip.add(Component.translatable("tooltip.aeroengines.wired_to", engine.getX(), engine.getY(), engine.getZ()).withStyle(ChatFormatting.BLUE));
        }
        tooltip.add(Component.translatable("item.aeroengines.instrument_panel.hint").withStyle(ChatFormatting.GRAY));
    }
}
