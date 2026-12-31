package com.aeroengines.item;

import com.aeroengines.EngineBuild;
import com.aeroengines.EngineWear;
import com.aeroengines.ModRegistry;
import com.aeroengines.block.EngineBlock;
import com.aeroengines.block.EngineHost;
import com.aeroengines.mount.Lifting;
import com.aeroengines.sim.EngineSpec;
import com.aeroengines.sim.PartMaterial;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** An engine; the tooltip has the real engine's data. */
public class EngineItem extends BlockItem {
    private static final String KEY = "tooltip.aeroengines.";
    private final EngineSpec spec;
    /** On the server, while a crane is letting an engine down: which way it is to point. */
    @Nullable
    private static Direction byCrane;

    public <B extends Block & EngineBlock> EngineItem(B block, Properties properties) {
        super(block, properties);
        spec = block.spec();
    }

    public EngineSpec spec() {
        return spec;
    }

    // ------------------------------------------------------------------ putting it down

    /** Hands do it only if it is light enough. */
    @Override
    public InteractionResult place(BlockPlaceContext context) {
        Player player = context.getPlayer();
        boolean crane = byCrane != null && !context.getLevel().isClientSide;
        if (!crane && player != null && Lifting.isTooHeavyFor(player, context.getItemInHand())) {
            if (!context.getLevel().isClientSide) {
                Lifting.tellTooHeavy(player, context.getItemInHand());
            }
            return InteractionResult.FAIL;
        }
        return super.place(context);
    }

    /** Which way it would point if it were put down now. */
    public Direction facing(BlockPlaceContext context) {
        BlockState state = getBlock().getStateForPlacement(context);
        return state == null ? Direction.NORTH : state.getValue(BlockStateProperties.FACING);
    }

    /** For the crane, on the server: puts it down as this player would. Returns where it is; null if there is no room. */
    @Nullable
    public BlockPos lower(UseOnContext context, Direction facing) {
        BlockPos pos = new BlockPlaceContext(context).getClickedPos();
        byCrane = facing;
        try {
            return context.getItemInHand().useOn(context).consumesAction() && context.getLevel().getBlockState(pos).is(getBlock()) ? pos : null;
        } finally {
            byCrane = null;
        }
    }

    @Nullable
    @Override
    protected BlockState getPlacementState(BlockPlaceContext context) {
        BlockState state = getBlock().getStateForPlacement(context);
        if (state != null && byCrane != null && !context.getLevel().isClientSide) {
            state = state.setValue(BlockStateProperties.FACING, byCrane);
        }
        return state != null && canPlace(context, state) ? state : null;
    }

    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        if (!super.placeBlock(context, state)) {
            return false;
        }
        if (!context.getLevel().isClientSide && context.getLevel().getBlockEntity(context.getClickedPos()) instanceof EngineHost host) {
            host.core().mount.placed(context.getClickedFace().getOpposite());
        }
        return true;
    }

    /** It does not vanish while somebody fetches the crane. */
    @Override
    public int getEntityLifespan(ItemStack stack, Level level) {
        return Integer.MAX_VALUE;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        EngineBuild build = stack.get(ModRegistry.BUILD.get());
        EngineSpec spec = EngineBuild.tune(this.spec, build);
        tooltip.add(Component.translatable(KEY + "model", spec.model).withStyle(ChatFormatting.GRAY));
        switch (spec.family) {
            case PISTON, TURBOSHAFT, ELECTRIC -> {
                add(tooltip, "power", number(spec.powerKw), number(spec.maxPowerKw), Math.round(spec.maxPowerKw * EngineSpec.HP_PER_KW),
                    Math.round(spec.maxPowerKw * EngineSpec.METRIC_HP_PER_KW));
                add(tooltip, "shaft", Math.round(spec.shaftRpm));
            }
            case JET -> add(tooltip, spec.afterburner ? "afterburner_thrust" : "thrust", number(spec.thrustKn), number(spec.maxThrustKn));
            case ROCKET -> add(tooltip, "rocket_thrust", number(spec.thrustKn), number(spec.vacuumThrustKn));
            case PULSEJET -> add(tooltip, "pulsejet_thrust", number(spec.thrustKn), number(spec.maxThrustKn), Math.round(spec.designSpeed));
            case RAMJET -> add(tooltip, "ramjet_thrust", number(spec.thrustKn), Math.round(spec.designSpeed), Math.round(spec.minSpeed));
            case SOLID -> add(tooltip, "solid_thrust", number(spec.thrustKn), Math.round(spec.chargeSeconds));
            case ION -> add(tooltip, "ion_thrust", number(spec.thrustKn * 1000), number(spec.powerKw));
        }
        boolean heavy = Lifting.needsCrane(stack);
        tooltip.add(Component.translatable(KEY + "mass", spec.massKg < 100 ? number(spec.massKg) : String.valueOf(Math.round(spec.massKg))).withStyle(ChatFormatting.BLUE)
            .append(" ").append(Component.translatable(KEY + (heavy ? "by_crane" : "by_hand")).withStyle(heavy ? ChatFormatting.GOLD : ChatFormatting.GREEN)));
        tooltip.add(Component.translatable(KEY + "fuel." + switch (spec.family) {
            case ELECTRIC, SOLID, ION -> spec.family.name().toLowerCase(Locale.ROOT);
            case ROCKET -> spec.fuel == EngineSpec.Fuel.HYDROGEN ? "hydrogen_rocket" : "rocket";
            default -> spec.fuel == EngineSpec.Fuel.AVGAS ? "avgas" : "kerosene";
        }).withStyle(ChatFormatting.DARK_AQUA));
        if (build != null) {
            built(tooltip, spec, build, flag);
        }
        EngineWear wear = stack.get(ModRegistry.WEAR.get());
        if (wear != null) {
            if (spec.family.usesStarter()) {
                add(tooltip, "wear", Math.round(wear.condition() * 100), Math.round(wear.starter() * 100));
            } else {
                add(tooltip, "condition", Math.round(wear.condition() * 100));
            }
            if (spec.family.usesCharge()) {
                add(tooltip, "charge", Math.round(wear.charge() * 100));
            }
            if (wear.hours() >= 0.05f) {
                add(tooltip, "hours", number(wear.hours()));
            }
            if (spec.usesOil() && wear.oil() < 0.02f) {
                tooltip.add(Component.translatable(KEY + "no_oil", number(spec.oilLitres)).withStyle(ChatFormatting.RED));
            } else if (spec.usesOil()) {
                add(tooltip, "engine_oil", Math.round(wear.oil() * 100));
            }
        }
        tooltip.add(Component.translatable(KEY + (spec.family == EngineSpec.Family.SOLID ? "lever_solid" : "lever")).withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable(KEY + "assembly").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** How well it was put together, what is special about it, and how long it will last. */
    private static void built(List<Component> tooltip, EngineSpec spec, EngineBuild build, TooltipFlag flag) {
        add(tooltip, "quality", Math.round(build.quality() * 100));
        if (spec.lifeSeconds > 0) {
            add(tooltip, "life", number(Math.round(spec.lifeSeconds / spec.wearFactor / 360) / 10.0));
        }
        build.materials().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e -> {
            Map<PartMaterial, Integer> made = new EnumMap<>(PartMaterial.class);
            e.getValue().chars().forEach(c -> made.merge(PartMaterial.byCode((char) c), 1, Integer::sum));
            MutableComponent names = Component.empty();
            made.forEach((material, n) -> names.append(names.getSiblings().isEmpty() ? "" : ", ").append(PartItem.name(material)).append(made.size() > 1 ? " ×" + n : ""));
            tooltip.add(Component.literal(" ").append(Component.translatable("item.aeroengines." + e.getKey())).append(": ").append(names).withStyle(ChatFormatting.GRAY));
        });
        build.known().forEach(u -> tooltip.add(Component.literal(" + ").append(Component.translatable("item.aeroengines." + u.id())).withStyle(ChatFormatting.GOLD)));
        if (flag.hasShiftDown()) {
            PartItem.effects(tooltip, build.tuning(spec.base));
        } else if (!build.materials().isEmpty() || !build.upgrades().isEmpty()) {
            tooltip.add(Component.translatable(KEY + "more").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static void add(List<Component> tooltip, String key, Object... values) {
        MutableComponent line = Component.translatable(KEY + key, values);
        tooltip.add(line.withStyle(ChatFormatting.BLUE));
    }

    private static String number(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.1f", v);
    }
}
