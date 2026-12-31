package com.aeroengines.gearbox;

import com.aeroengines.ModRegistry;
import com.aeroengines.assembly.Tool;
import com.aeroengines.assembly.ToolItem;
import com.aeroengines.item.OilCanisterItem;
import com.aeroengines.sim.GearboxSim;
import com.aeroengines.sim.GearboxSpec;
import com.simibubi.create.AllSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.Locale;

/** What hands do to a gearbox: shift it, fill it, repair it, and put other gears or a new clutch into it. */
final class GearboxInteraction {
    private static final double REPAIR = 0.5;

    private GearboxInteraction() {
    }

    static ItemInteractionResult use(ItemStack stack, Level level, BlockPos pos, Player player, InteractionHand hand) {
        boolean oil = stack.is(ModRegistry.OIL_CANISTER.get()), empty = stack.is(ModRegistry.EMPTY_CANISTER.get()), kit = stack.is(ModRegistry.REPAIR_KIT.get());
        boolean spanner = ToolItem.is(stack, Tool.ENGINE_SPANNER);
        if (!(level.getBlockEntity(pos) instanceof GearboxBlockEntity box)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        boolean lining = isLining(stack) && box.spec.kind.hasLining();
        if (!oil && !empty && !kit && !lining && !(spanner && !box.spec.kind.shifts())) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        if (box.getSpeed() != 0) {
            tell(player, "gearbox_turning");
        } else if (oil) {
            pourOil(box, stack, level, pos, player, hand);
        } else if (empty) {
            drainOil(box, stack, level, pos, player);
        } else if (kit) {
            if (box.repair(REPAIR)) {
                stack.consume(1, player);
                AllSoundEvents.WRENCH_ROTATE.playOnServer(level, pos, 1, 0.8f);
            } else {
                tell(player, "gearbox_whole");
            }
        } else if (lining) {
            reline(box, stack, level, pos, player);
        } else if (box.changeRatio()) {
            AllSoundEvents.WRENCH_ROTATE.playOnServer(level, pos, 0.8f, 1.1f);
            tell(player, "gear_ratio", GearboxReadout.ratio(box.spec.gears[box.sim.lever - 1]));
        }
        return ItemInteractionResult.CONSUME;
    }

    private static boolean isLining(ItemStack stack) {
        return stack.is(lining(GearboxSpec.Kind.MANUAL)) || stack.is(lining(GearboxSpec.Kind.CVT));
    }

    /** What wears out in it and can be renewed. */
    static Item lining(GearboxSpec.Kind kind) {
        return ModRegistry.PARTS.get(kind == GearboxSpec.Kind.CVT ? "push_belt" : "clutch_disc").get();
    }

    private static void reline(GearboxBlockEntity box, ItemStack stack, Level level, BlockPos pos, Player player) {
        Item right = lining(box.spec.kind);
        if (!stack.is(right)) {
            tell(player, "gearbox_other_lining", Component.translatable(right.getDescriptionId()));
        } else if (box.reline()) {
            stack.consume(1, player);
            AllSoundEvents.WRENCH_ROTATE.playOnServer(level, pos, 1, 0.9f);
            tell(player, "gearbox_relined", Component.translatable(right.getDescriptionId()));
        } else {
            tell(player, "gearbox_lining_new");
        }
    }

    private static void pourOil(GearboxBlockEntity box, ItemStack can, Level level, BlockPos pos, Player player, InteractionHand hand) {
        double litres = OilCanisterItem.litres(can), in = box.pourOil(litres);
        if (in < 0.05) {
            tell(player, "oil_full");
            return;
        }
        if (!player.hasInfiniteMaterials()) {
            if (litres - in < 0.05) {
                player.setItemInHand(hand, ModRegistry.EMPTY_CANISTER.toStack());
            } else {
                OilCanisterItem.setLitres(can, litres - in);
            }
        }
        level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.7f, 0.7f);
        tell(player, "gearbox_oil_in", number(in), number(box.sim.oil), number(box.spec.oilLitres));
    }

    private static void drainOil(GearboxBlockEntity box, ItemStack empty, Level level, BlockPos pos, Player player) {
        double age = box.sim.oilAge, out = box.drainOil(OilCanisterItem.LITRES);
        if (out < 0.05) {
            tell(player, "oil_empty");
            return;
        }
        ItemStack full = (age > 0.15 ? ModRegistry.USED_OIL_CANISTER : ModRegistry.OIL_CANISTER).toStack();
        if (age <= 0.15) {
            OilCanisterItem.setLitres(full, out);
        }
        empty.consume(1, player);
        player.getInventory().placeItemBackInInventory(full);
        level.playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.7f, 0.7f);
        tell(player, "gearbox_oil_out", number(out));
    }

    /** An empty hand moves the lever, one gear up or, while sneaking, down; boxes without one show their oil level. */
    static InteractionResult useEmpty(Level level, BlockPos pos, Player player) {
        if (!(level.getBlockEntity(pos) instanceof GearboxBlockEntity box) || !player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            if (box.spec.kind.shifts()) {
                shift(box, box.sim.lever + (player.isSecondaryUseActive() ? -1 : 1), player);
            } else if (box.getSpeed() != 0) {
                tell(player, "gearbox_turning");
            } else {
                tell(player, "gearbox_dipstick", number(box.sim.oil), number(box.spec.oilLitres));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Somebody moves the lever, here or in the cockpit, and is told what came of it. */
    static GearboxSim.Answer shift(GearboxBlockEntity box, int to, Player player) {
        GearboxSim.Answer answer = box.moveTo(to);
        switch (answer) {
            case DONE -> tell(player, "gear_in", box.spec.leverName(box.sim.lever), Component.translatable("gear.aeroengines." + word(box.spec, box.sim.lever)));
            case ALREADY_THERE, NO_SUCH_GEAR -> {
            }
            default -> tell(player, "gear_" + answer.name().toLowerCase(Locale.ROOT));
        }
        return answer;
    }

    private static String word(GearboxSpec spec, int lever) {
        return switch (lever) {
            case GearboxSim.PARK -> "park";
            case GearboxSim.REVERSE -> "reverse";
            case GearboxSim.NEUTRAL -> "neutral";
            default -> !spec.kind.shiftsItself() ? "forward" : lever == GearboxSim.DRIVE ? "drive" : "low";
        };
    }

    static String number(double litres) {
        return String.format(Locale.ROOT, "%.1f", litres);
    }

    static void tell(Player player, String key, Object... with) {
        player.displayClientMessage(Component.translatable("message.aeroengines." + key, with), true);
    }
}
