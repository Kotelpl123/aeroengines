package com.aeroengines.mount;

import com.aeroengines.AeroEngines;
import com.aeroengines.Config;
import com.aeroengines.EngineBuild;
import com.aeroengines.ModRegistry;
import com.aeroengines.item.EngineItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** What engines weigh, and what hands can do with that. */
public final class Lifting {
    private static final ResourceLocation LOAD = AeroEngines.id("load");
    /** How much slower an engine of the greatest weight for hands makes a walk; and the most that anything does. */
    private static final double SLOWS = 0.4, MOST = 0.9;

    private Lifting() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(Lifting::onPickup);
        bus.addListener(Lifting::onPlayerTick);
        bus.addListener(EngineCrane::onUseBlock);
    }

    /** Mass of one of these [kg], with the materials it is made of; 0 for all that is not an engine. */
    public static double massKg(ItemStack stack) {
        return stack.getItem() instanceof EngineItem item ? EngineBuild.tune(item.spec(), stack.get(ModRegistry.BUILD.get())).massKg : 0;
    }

    /** Whether it is too heavy to be lifted by hand. */
    public static boolean needsCrane(ItemStack stack) {
        return massKg(stack) > limit();
    }

    /** Also asked for tooltips before any world, and its config, is loaded. */
    private static double limit() {
        return Config.SPEC.isLoaded() ? Config.HAND_LIMIT.get() : Config.HAND_LIMIT.getDefault();
    }

    public static boolean isTooHeavyFor(Player player, ItemStack stack) {
        return needsCrane(stack) && (!player.isCreative() || Config.CREATIVE_CRANE.get());
    }

    public static void tellTooHeavy(Player player, ItemStack stack) {
        Bolting.tell(player, "too_heavy", stack.getHoverName(), Math.round(massKg(stack)));
    }

    /** Heavy engines stay on the ground until a crane takes them. */
    private static void onPickup(ItemEntityPickupEvent.Pre event) {
        Player player = event.getPlayer();
        ItemStack stack = event.getItemEntity().getItem();
        if (stack.getItem() instanceof EngineItem && isTooHeavyFor(player, stack)) {
            event.setCanPickup(TriState.FALSE);
            if (player.tickCount % 40 == 0) {
                tellTooHeavy(player, stack);
            }
        }
    }

    // ------------------------------------------------------------------ carrying

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!player.level().isClientSide && player.tickCount % 5 == 0) {
            slowDown(player);
        }
    }

    public static void slowDown(Player player) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        double wanted = -slowness(player);
        AttributeModifier now = speed.getModifier(LOAD);
        if ((now == null ? 0 : now.amount()) != wanted) {
            speed.removeModifier(LOAD);
            if (wanted != 0) {
                speed.addTransientModifier(new AttributeModifier(LOAD, wanted, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }

    /** By how much of its speed a load slows this player down, in whole percent. */
    private static double slowness(Player player) {
        EngineCrane crane = EngineCrane.pulledBy(player);
        double slow = crane == null ? 0 : crane.drag();
        if (Config.WEIGHT_SLOWS.get() && !player.isCreative()) {
            double kg = 0;
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                ItemStack stack = player.getInventory().getItem(i);
                kg += massKg(stack) * stack.getCount();
            }
            slow += SLOWS * kg / Math.max(1, Math.min(1000, limit()));
        }
        return Math.round(Math.min(MOST, slow) * 100) / 100.0;
    }
}
