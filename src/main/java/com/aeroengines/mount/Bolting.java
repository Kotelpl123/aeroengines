package com.aeroengines.mount;

import com.aeroengines.Config;
import com.aeroengines.ModRegistry;
import com.aeroengines.assembly.Tool;
import com.aeroengines.assembly.ToolItem;
import com.aeroengines.block.EngineHost;
import com.simibubi.create.AllSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

/** Bolting engines and their stands down, with bolts and a spanner, and taking the bolts out again. */
public final class Bolting {
    private Bolting() {
    }

    /** What is bolted down here; null if nothing is, or if bolts are switched off. */
    @Nullable
    public static Bolted at(Level level, BlockPos pos) {
        if (!Config.BOLTS.get()) {
            return null;
        }
        if (level.getBlockEntity(pos) instanceof EngineHost host) {
            return host.core().mount;
        }
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof EngineStandBlock ? new EngineStandBlock.Work(level, pos) : null;
    }

    /** Whether bolts are tightened with this. */
    public static boolean isSpanner(ItemStack stack) {
        return stack.getItem() instanceof ToolItem item && isSpanner(item.tool);
    }

    private static boolean isSpanner(Tool tool) {
        return tool == Tool.ENGINE_SPANNER || tool == Tool.TORQUE_WRENCH || tool == Tool.IMPACT_DRIVER;
    }

    public static boolean isBolt(ItemStack stack) {
        return stack.is(ModRegistry.ENGINE_BOLT.get());
    }

    public static ItemInteractionResult use(ItemStack stack, Level level, BlockPos pos, Player player, InteractionHand hand) {
        boolean bolt = isBolt(stack), spanner = isSpanner(stack), loosening = spanner && player.isSecondaryUseActive();
        Bolted what = bolt || spanner ? at(level, pos) : null;
        if (what == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        boolean free = player.hasInfiniteMaterials();
        if (spanner && !loosening && !free && what.work() < what.bolts() && hand == InteractionHand.MAIN_HAND && isBolt(player.getOffhandItem())) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION; // the other hand puts one in
        }
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        Component obstacle = what.obstacle(loosening);
        if (obstacle != null) {
            player.displayClientMessage(obstacle, true);
        } else if (bolt) {
            putIn(stack, level, pos, player, what);
        } else if (loosening) {
            loosen(stack, level, pos, player, what, free);
        } else {
            tighten(stack, level, pos, player, what, free);
        }
        return ItemInteractionResult.CONSUME;
    }

    private static void putIn(ItemStack stack, Level level, BlockPos pos, Player player, Bolted what) {
        if (what.work() >= what.bolts()) {
            tell(player, what.isBolted() ? "bolted" : "tighten_now", what.boltsTight(), what.bolts());
            return;
        }
        what.setWork(what.work() + 1);
        stack.consume(1, player);
        level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8f, 1.1f + 0.05f * what.work());
        tell(player, what.work() == what.bolts() ? "bolts_in" : "bolt_in", what.work(), what.bolts());
    }

    private static void tighten(ItemStack tool, Level level, BlockPos pos, Player player, Bolted what, boolean free) {
        if (what.isBolted()) {
            tell(player, "bolted");
            return;
        }
        if (what.work() < what.bolts() && !free) {
            tell(player, "bolts_missing", what.work(), what.bolts());
            return;
        }
        // in creative everything at once, and nobody counts the bolts
        what.setWork(free ? 2 * what.bolts() : Math.min(2 * what.bolts(), what.work() + turns(tool)));
        sound(tool, level, pos, 1);
        tell(player, what.isBolted() ? "bolted" : "bolt_tight", what.boltsTight(), what.bolts());
    }

    private static void loosen(ItemStack tool, Level level, BlockPos pos, Player player, Bolted what, boolean free) {
        if (what.work() == 0) {
            tell(player, "no_bolts");
            return;
        }
        int before = what.boltsIn();
        what.setWork(free ? 0 : Math.max(0, what.work() - turns(tool)));
        int out = before - what.boltsIn();
        if (out > 0 && !free) {
            ItemHandlerHelper.giveItemToPlayer(player, ModRegistry.ENGINE_BOLT.toStack(out));
        }
        sound(tool, level, pos, 0.8f);
        tell(player, what.work() == 0 ? "bolts_out" : what.work() < what.bolts() ? "bolt_out" : "bolt_loose", what.work() < what.bolts() ? what.boltsIn() : what.boltsTight(), what.bolts());
    }

    /** The impact driver does two bolts while a hand does one. */
    private static int turns(ItemStack tool) {
        return ToolItem.is(tool, Tool.IMPACT_DRIVER) ? 2 : 1;
    }

    private static void sound(ItemStack tool, Level level, BlockPos pos, float pitch) {
        AllSoundEvents.WRENCH_ROTATE.playOnServer(level, pos, 0.9f, pitch * (ToolItem.is(tool, Tool.IMPACT_DRIVER) ? 1.5f : 1));
        if (ToolItem.is(tool, Tool.TORQUE_WRENCH)) {
            level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.5f, 1.6f);
        }
    }

    static void tell(Player player, String key, Object... values) {
        player.displayClientMessage(text(key, values), true);
    }

    static Component text(String key, Object... values) {
        return Component.translatable("message.aeroengines." + key, values);
    }
}
