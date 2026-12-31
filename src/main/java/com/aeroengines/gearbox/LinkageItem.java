package com.aeroengines.gearbox;

import com.aeroengines.ModRegistry;
import com.aeroengines.sim.Linkage;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.List;

/**
 * A metre of a rod or a cable that joins a gear lever to its gearbox. It is begun at one of them and ends at the other; on
 * the way a cable is clipped to whatever blocks are clicked.
 */
public class LinkageItem extends Item {
    public final Linkage linkage;

    public LinkageItem(Linkage linkage, Properties properties) {
        super(properties);
        this.linkage = linkage;
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        BlockEntity be = level.getBlockEntity(pos);
        Laying laying = stack.get(ModRegistry.LAYING.get());
        boolean isEnd = be instanceof GearLeverBlockEntity || be instanceof GearboxBlockEntity;
        if (player == null || laying == null && (!isEnd || player.isSecondaryUseActive())) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            if (player.isSecondaryUseActive()) {
                back(stack, laying, level, player);
            } else if (be instanceof GearboxBlockEntity box && !box.spec.kind.shifts()) {
                GearboxInteraction.tell(player, "lever_no_gears", Component.translatable("block.aeroengines." + box.spec.id));
            } else if (laying == null || laying.isFromLever(level) == null || isEnd && laying.isFromLever(level) == be instanceof GearLeverBlockEntity) {
                if (isEnd) {
                    begin(stack, level, pos, player);
                } else {
                    stack.remove(ModRegistry.LAYING.get()); // where it began is gone
                }
            } else {
                goOn(stack, laying, context, player);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Sneaking takes the last clip off again, wherever one looks. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Laying laying = stack.get(ModRegistry.LAYING.get());
        if (laying == null || !player.isSecondaryUseActive()) {
            return InteractionResultHolder.pass(stack);
        }
        if (!level.isClientSide) {
            back(stack, laying, level, player);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private void begin(ItemStack stack, Level level, BlockPos pos, Player player) {
        stack.set(ModRegistry.LAYING.get(), new Laying(pos.immutable(), List.of()));
        sound(level, pos, SoundEvents.ARMOR_EQUIP_CHAIN.value(), 1.2f);
        boolean lever = level.getBlockEntity(pos) instanceof GearLeverBlockEntity;
        GearboxInteraction.tell(player, linkage == Linkage.ROD ? lever ? "linkage_rod_at_lever" : "linkage_rod_at_gearbox"
            : lever ? "linkage_cable_at_lever" : "linkage_cable_at_gearbox");
    }

    private static void back(ItemStack stack, Laying laying, Level level, Player player) {
        if (laying.clips().isEmpty()) {
            stack.remove(ModRegistry.LAYING.get());
            GearboxInteraction.tell(player, "linkage_dropped");
        } else {
            stack.set(ModRegistry.LAYING.get(), laying.withoutLast());
        }
        sound(level, player.blockPosition(), SoundEvents.ARMOR_EQUIP_CHAIN.value(), 0.9f);
    }

    private void goOn(ItemStack stack, Laying laying, UseOnContext context, Player player) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Laying.Plan plan = laying.plan(level, linkage, pos, context.getClickedFace(), context.getClickLocation(), pieces(player));
        if (plan.problem() != null) {
            player.displayClientMessage(plan.problem(), true);
        } else if (!plan.finishes()) {
            stack.set(ModRegistry.LAYING.get(), laying.with(laying.clip(level, pos, context.getClickedFace(), context.getClickLocation())));
            sound(level, pos, SoundEvents.CHAIN_PLACE, 1.6f);
        } else {
            finish(stack, laying, level, pos, player, plan.route().metres());
        }
    }

    private void finish(ItemStack stack, Laying laying, Level level, BlockPos pos, Player player, int metres) {
        boolean fromLever = level.getBlockEntity(laying.from()) instanceof GearLeverBlockEntity;
        BlockPos leverAt = fromLever ? laying.from() : pos, boxAt = fromLever ? pos : laying.from();
        GearLeverBlockEntity lever = (GearLeverBlockEntity) level.getBlockEntity(leverAt);
        List<Laying.Clip> clips = laying.clips().stream().map(clip -> clip.from(laying.from(), leverAt)).toList();
        stack.remove(ModRegistry.LAYING.get());
        ItemStack old = lever.unlink();
        pay(stack, player, metres);
        lever.link(linkage, fromLever ? clips : clips.reversed(), boxAt, metres);
        if (!old.isEmpty()) {
            player.getInventory().placeItemBackInInventory(old);
        }
        sound(level, pos, SoundEvents.CHAIN_PLACE, 1.1f);
        GearboxInteraction.tell(player, "linkage_done", Component.translatable(getDescriptionId()), metres);
    }

    /** All that the player has of it; negative for as much as it takes. */
    public int pieces(Player player) {
        return player.hasInfiniteMaterials() ? -1 : player.getInventory().countItem(this);
    }

    private void pay(ItemStack held, Player player, int metres) {
        if (player.hasInfiniteMaterials()) {
            return;
        }
        int left = metres - Math.min(metres, held.getCount());
        held.shrink(metres - left);
        for (int i = 0; i < player.getInventory().getContainerSize() && left > 0; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(this) && stack != held) {
                int n = Math.min(left, stack.getCount());
                stack.shrink(n);
                left -= n;
            }
        }
    }

    private static void sound(Level level, BlockPos pos, SoundEvent sound, float pitch) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 0.6f, pitch);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".hint", linkage.reach).withStyle(ChatFormatting.GRAY));
        if (stack.has(ModRegistry.LAYING.get())) {
            tooltip.add(Component.translatable("tooltip.aeroengines.linkage_begun").withStyle(ChatFormatting.BLUE));
        }
    }
}
