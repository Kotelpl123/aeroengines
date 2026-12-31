package com.aeroengines.exhaust;

import com.aeroengines.sim.ExhaustPiece;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Puts a piece where the pipe of a long engine ends, and says what it does. */
public class ExhaustItem extends BlockItem {
    public ExhaustItem(Block block, Properties properties) {
        super(block, properties);
    }

    /** The back of a long engine is some blocks away from the engine's own block. */
    @Nullable
    @Override
    public BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        BlockPos clicked = context.replacingClickedOnBlock() ? context.getClickedPos() : context.getClickedPos().relative(face.getOpposite());
        BlockPos behind = ExhaustTubeBlock.behindEngine(context.getLevel(), clicked, face);
        return behind == null ? context : BlockPlaceContext.at(context, behind, face);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".hint").withStyle(ChatFormatting.GRAY));
        ExhaustPiece piece = ((ExhaustPart) getBlock()).piece();
        if (piece.noise < 0.9 || piece.noise > 1) {
            tooltip.add(effect("noise", piece.noise - 1));
        }
        if (piece.smoke < 0.8) {
            tooltip.add(effect("smoke", piece.smoke - 1));
        }
    }

    private static Component effect(String what, double change) {
        return Component.literal(" ").append(Component.translatable("exhaust.aeroengines." + what, (change > 0 ? "+" : "−") + Math.round(Math.abs(change) * 100) + "%"))
            .withStyle(change > 0 ? ChatFormatting.RED : ChatFormatting.GREEN);
    }
}
