package com.aeroengines.block;

import com.aeroengines.ModRegistry;
import com.aeroengines.item.OilCanisterItem;
import com.aeroengines.mount.Bolted;
import com.aeroengines.mount.Bolting;
import com.aeroengines.mount.EngineMount;
import com.aeroengines.mount.Lifting;
import com.aeroengines.sim.EngineSpec;
import com.aeroengines.sim.Oil;
import com.simibubi.create.AllSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import java.util.ArrayList;
import java.util.List;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** Right-clicking an engine with a bucket, a repair kit or a starter cartridge, and placing one. */
final class EngineInteraction {
    static final double REPAIR = 0.5, CARTRIDGE = 0.5;

    private EngineInteraction() {
    }

    static ItemInteractionResult use(ItemStack stack, Level level, BlockPos pos, Player player, InteractionHand hand, Direction side) {
        if (!(level.getBlockEntity(pos) instanceof EngineHost host)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        ItemInteractionResult bolts = Bolting.use(stack, level, pos, player, hand);
        if (bolts != ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION) {
            return bolts;
        }
        EngineCore core = host.core();
        if (core.sim.fire > 0 && stack.is(Items.WATER_BUCKET)) {
            if (!level.isClientSide) {
                core.extinguish(1);
                if (!player.hasInfiniteMaterials()) {
                    player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.BUCKET)));
                }
                level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1, 1);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (stack.is(ModRegistry.OIL_CANISTER.get()) || stack.is(ModRegistry.EMPTY_CANISTER.get())) {
            if (!level.isClientSide) {
                if (!core.spec.usesOil()) {
                    tell(player, "message.aeroengines.needs_no_oil");
                } else if (core.sim.isLit()) {
                    tell(player, "message.aeroengines.oil_running");
                } else if (stack.is(ModRegistry.OIL_CANISTER.get())) {
                    pourOil(core, stack, level, pos, player, hand);
                } else {
                    drainOil(core, stack, level, pos, player);
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (stack.is(ModRegistry.REPAIR_KIT.get())) {
            if (!level.isClientSide) {
                if (core.sim.isLit()) {
                    tell(player, "message.aeroengines.repair_running");
                } else if (core.repair(REPAIR)) {
                    stack.consume(1, player);
                    AllSoundEvents.WRENCH_ROTATE.playOnServer(level, pos, 1, 0.8f);
                } else {
                    tell(player, "message.aeroengines.nothing_to_repair");
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (stack.is(ModRegistry.STARTER_CARTRIDGE.get())) {
            if (!level.isClientSide) {
                if (!core.spec.family.usesStarter()) {
                    tell(player, "message.aeroengines.no_starter");
                } else if (core.chargeStarter(CARTRIDGE)) {
                    stack.consume(1, player);
                    level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.BLOCKS, 1, 1.2f);
                } else {
                    tell(player, "message.aeroengines.starter_full");
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        boolean grain = stack.is(ModRegistry.PROPELLANT_GRAIN.get()), xenon = stack.is(ModRegistry.XENON_BOTTLE.get());
        if (grain && core.spec.family == EngineSpec.Family.SOLID || xenon && core.spec.family == EngineSpec.Family.ION) {
            if (!level.isClientSide) {
                if (core.reload()) {
                    stack.consume(1, player);
                    level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.BLOCKS, 1, 0.8f);
                } else {
                    tell(player, core.sim.isLit() ? "message.aeroengines.reload_running" : "message.aeroengines.still_loaded");
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (core.fluids != null && FluidUtil.getFluidHandler(stack.copyWithCount(1)).isPresent()) {
            if (level.isClientSide) {
                return ItemInteractionResult.SUCCESS;
            }
            return FluidUtil.interactWithFluidHandler(player, hand, core.fluids) || pourPart(core, stack, level, pos, player, hand)
                ? ItemInteractionResult.CONSUME : ItemInteractionResult.CONSUME_PARTIAL;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    /**
     * A bucket can only be emptied whole, and some water tanks hold half of one. Water is cheap: the rest runs off. Anything
     * else stays in the bucket, and the player is told why.
     */
    private static boolean pourPart(EngineCore core, ItemStack stack, Level level, BlockPos pos, Player player, InteractionHand hand) {
        IFluidHandlerItem full = FluidUtil.getFluidHandler(stack.copyWithCount(1)).orElse(null);
        FluidStack inside = full == null ? FluidStack.EMPTY : full.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.SIMULATE);
        FluidTank tank = inside.isEmpty() ? null : core.fuel.isFluidValid(inside) ? core.fuel
            : core.second != null && core.second.isFluidValid(inside) ? core.second : null;
        if (tank == null || tank.getCapacity() == 0) {
            return false;
        }
        if (tank.getSpace() == 0 || !core.spec.usesCoolant() || tank != core.second) {
            tell(player, tank.getSpace() == 0 ? "message.aeroengines.tank_full" : "message.aeroengines.tank_room", tank.getSpace(), tank.getCapacity());
            return false;
        }
        full.drain(inside, IFluidHandler.FluidAction.EXECUTE);
        tank.fill(inside, IFluidHandler.FluidAction.EXECUTE);
        if (!player.hasInfiniteMaterials()) {
            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, full.getContainer()));
        }
        level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1, 1);
        return true;
    }

    private static void pourOil(EngineCore core, ItemStack can, Level level, BlockPos pos, Player player, InteractionHand hand) {
        double litres = OilCanisterItem.litres(can), in = core.pourOil(litres);
        if (in < 0.05) {
            tell(player, "message.aeroengines.oil_full");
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
        tell(player, "message.aeroengines.oil_in", number(in), percent(core.sim.oil.level));
    }

    /** Old oil comes out black and is only good for burning or cleaning; fresh oil can be used again. */
    private static void drainOil(EngineCore core, ItemStack empty, Level level, BlockPos pos, Player player) {
        double age = core.sim.oil.age, out = core.drainOil(OilCanisterItem.LITRES);
        if (out < 0.05) {
            tell(player, "message.aeroengines.oil_empty");
            return;
        }
        ItemStack full = (age > 0.15 ? ModRegistry.USED_OIL_CANISTER : ModRegistry.OIL_CANISTER).toStack();
        if (age <= 0.15) {
            OilCanisterItem.setLitres(full, out);
        }
        empty.consume(1, player);
        player.getInventory().placeItemBackInInventory(full);
        level.playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.7f, 0.7f);
        tell(player, "message.aeroengines.oil_out", number(out), percent(core.sim.oil.level));
    }

    /** With nothing in hand: the dipstick, or while sneaking the knob for carburettor heat. */
    static InteractionResult useEmpty(Level level, BlockPos pos, Player player) {
        if (!(level.getBlockEntity(pos) instanceof EngineHost host) || !player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        EngineCore core = host.core();
        if (player.isSecondaryUseActive()) {
            if (!core.spec.carburettor) {
                return InteractionResult.PASS;
            }
            if (!level.isClientSide) {
                core.setCarbHeat(!core.conditions.carbHeat);
                level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.4f, core.conditions.carbHeat ? 0.7f : 0.6f);
                tell(player, core.conditions.carbHeat ? "message.aeroengines.carb_heat_on" : "message.aeroengines.carb_heat_off");
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!core.spec.usesOil()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            Oil oil = core.sim.oil;
            if (core.sim.isLit()) {
                tell(player, "message.aeroengines.dipstick_running");
            } else {
                String look = oil.age > 0.8 ? "message.aeroengines.oil_black" : oil.age > 0.4 ? "message.aeroengines.oil_brown" : "message.aeroengines.oil_clear";
                tell(player, "message.aeroengines.dipstick", percent(oil.level), number(oil.level * core.spec.oilLitres), number(core.spec.oilLitres),
                    Component.translatable(look));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static String percent(double share) {
        return Math.round(share * 100) + "%";
    }

    private static String number(double litres) {
        return EngineReadout.number(litres);
    }

    /** Create's wrench does not turn an engine that is bolted, nor put a heavy one into anybody's pocket. */
    static boolean refusesWrench(UseOnContext context, boolean pickUp) {
        Player player = context.getPlayer();
        if (player == null || !(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof EngineHost host)) {
            return false;
        }
        Bolted mount = Bolting.at(context.getLevel(), context.getClickedPos());
        if (mount != null && mount.work() > 0) {
            if (!context.getLevel().isClientSide) {
                tell(player, "message.aeroengines.unbolt_first");
            }
            return true;
        }
        ItemStack stack = pickUp ? host.core().asItem() : ItemStack.EMPTY;
        if (pickUp && Lifting.isTooHeavyFor(player, stack)) {
            if (!context.getLevel().isClientSide) {
                Lifting.tellTooHeavy(player, stack);
            }
            return true;
        }
        return false;
    }

    /** The bolts that were in come off with it. */
    static List<ItemStack> withBolts(List<ItemStack> drops, LootParams.Builder params) {
        BlockEntity be = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        if (drops.isEmpty() || !(be instanceof EngineHost host) || host.core().mount.side() == null || host.core().mount.work() == 0) {
            return drops;
        }
        List<ItemStack> all = new ArrayList<>(drops);
        all.add(ModRegistry.ENGINE_BOLT.toStack(host.core().mount.boltsIn()));
        return all;
    }

    private static void tell(Player player, String key, Object... with) {
        player.displayClientMessage(Component.translatable(key, with), true);
    }

    /**
     * Engines point where the player looks, so a rocket put on the tail pushes the craft ahead; sneaking turns it round.
     * Rockets put down on the floor point up. The others are never put with the shaft or the intake against what they are
     * put on, where they could not be bolted: shafts point away from it, and jets lie along it.
     */
    static Direction facing(BlockPlaceContext context, EngineSpec spec) {
        Direction look = context.getNearestLookingDirection();
        boolean sneaking = context.getPlayer() != null && context.getPlayer().isShiftKeyDown();
        boolean rocket = spec.usesOxidizer() || spec.family == EngineSpec.Family.SOLID;
        if (rocket && look == Direction.DOWN) {
            look = Direction.UP;
        }
        if (sneaking) {
            return look.getOpposite();
        }
        Direction against = context.getClickedFace().getOpposite();
        if (rocket || EngineMount.canBoltOn(spec, look, against)) {
            return look;
        }
        if (spec.family.drivesShaft()) {
            return look.getOpposite();
        }
        for (Direction next : context.getNearestLookingDirections()) {
            if (next.getAxis().isHorizontal() && EngineMount.canBoltOn(spec, next, against)) {
                return next;
            }
        }
        return look;
    }
}
