package com.aeroengines.client;

import com.aeroengines.AeroEngines;
import com.aeroengines.Config;
import com.aeroengines.ModRegistry;
import com.aeroengines.assembly.Tool;
import com.aeroengines.block.EngineCore;
import com.aeroengines.block.EngineHost;
import com.aeroengines.gearbox.GearLeverBlockEntity;
import com.aeroengines.gearbox.Laying;
import com.aeroengines.gearbox.LinkageItem;
import com.aeroengines.mount.Bolted;
import com.aeroengines.mount.Bolting;
import com.aeroengines.mount.EngineCrane;
import com.aeroengines.mount.EngineMount;
import com.aeroengines.sim.Linkage;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.equipment.goggles.GogglesItem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/** Under the crosshair: what the crane would do with what is there, and which bolts are still missing. */
final class WorkHint {
    private WorkHint() {
    }

    static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, AeroEngines.id("work_hint"), WorkHint::render);
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.screen != null || mc.level == null || mc.player == null || mc.player.isSpectator()) {
            return;
        }
        BlockHitResult block = mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK ? hit : null;
        EngineCrane pulled = EngineCrane.pulledBy(mc.player);
        if (pulled != null) {
            EngineCrane.Job job = block == null ? EngineCrane.Job.NOTHING : pulled.jobAt(block);
            Component text = job == EngineCrane.Job.NOTHING ? text(pulled.engine().isEmpty() ? "crane_empty" : "crane_loaded") : text("crane_" + job.name().toLowerCase(Locale.ROOT));
            draw(g, mc, pulled.engine().isEmpty() ? ModRegistry.ENGINE_CRANE_ITEM.toStack().getHoverName() : pulled.engine().getHoverName(), pulled.engine(),
                text.copy().append("  ").append(text("crane_let_go").withStyle(ChatFormatting.GRAY)), -1);
        } else if (mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof EngineCrane crane) {
            draw(g, mc, crane.getName(), crane.engine(), crane(mc, crane), -1);
        } else if (mc.player.getMainHandItem().getItem() instanceof LinkageItem item && mc.player.getMainHandItem().has(ModRegistry.LAYING.get())) {
            laying(g, mc, item);
        } else if (block != null) {
            if (mc.level.getBlockEntity(block.getBlockPos()) instanceof GearLeverBlockEntity lever) {
                lever(g, mc, lever);
            }
            bolts(g, mc, block.getBlockPos());
        }
    }

    /** How long the rod or cable in the hand would be, or why it does not go there. */
    private static void laying(GuiGraphics g, Minecraft mc, LinkageItem item) {
        Laying.Plan plan = LinkagePreview.plan(mc);
        boolean rod = item.linkage == Linkage.ROD;
        Component text = plan == null ? text(rod ? "rod_where" : "cable_where").withStyle(ChatFormatting.GRAY)
            : plan.problem() != null ? plan.problem().copy().withStyle(ChatFormatting.RED)
            : text(plan.finishes() ? "linkage_finish" : "linkage_clip", Laying.number(plan.route().length), item.linkage.reach);
        draw(g, mc, mc.player.getMainHandItem().getHoverName(), mc.player.getMainHandItem(), text, plan == null || plan.route() == null ? -1 : (float) Math.min(1, plan.route().length / item.linkage.reach));
    }

    /** One that stands apart from every gearbox and has nothing to reach one with. */
    private static void lever(GuiGraphics g, Minecraft mc, GearLeverBlockEntity lever) {
        if (lever.linkage() == null && lever.gearbox() == null && Config.LINKAGES.get()) {
            draw(g, mc, lever.getBlockState().getBlock().getName(), ModRegistry.LINKAGES.get(Linkage.CABLE).toStack(), text("lever_apart").withStyle(ChatFormatting.RED), -1);
        }
    }

    private static Component crane(Minecraft mc, EngineCrane crane) {
        if (crane.hooked() == null) {
            return text("crane_grab");
        }
        EngineCore core = mc.level.getBlockEntity(crane.hooked()) instanceof EngineHost host ? host.core() : null;
        return core == null || core.mount.holds() ? text("crane_unhook") : core.mount.work() == 0 ? text("crane_lift_back") : text("crane_waits");
    }

    /** Of an engine or a stand: always while it is loose, and when it is not, for whoever comes with a spanner. */
    private static void bolts(GuiGraphics g, Minecraft mc, BlockPos pos) {
        Bolted bolted = Bolting.at(mc.level, pos);
        if (bolted == null) {
            return;
        }
        EngineMount mount = bolted instanceof EngineMount engine ? engine : null;
        boolean spanner = Bolting.isSpanner(mc.player.getMainHandItem()), done = mount == null ? bolted.isBolted() : mount.holds();
        if (done && !spanner) {
            return;
        }
        ItemStack icon = bolted.work() < bolted.bolts() ? ModRegistry.ENGINE_BOLT.toStack() : ModRegistry.TOOLS.get(Tool.ENGINE_SPANNER).toStack();
        draw(g, mc, mc.level.getBlockState(pos).getBlock().getName(), icon, state(bolted, mount, done), bolted.work() / (2f * bolted.bolts()));
    }

    private static Component state(Bolted bolted, @Nullable EngineMount mount, boolean done) {
        if (done) {
            return text("bolted").withStyle(ChatFormatting.GREEN);
        }
        if (bolted.isBolted()) {
            return text(mount.isOnLooseStand() ? "bolt_stand" : "base_gone").withStyle(ChatFormatting.RED);
        }
        if (mount != null && bolted.work() == 0 && !mount.hasBase()) {
            return text("no_base").withStyle(ChatFormatting.RED);
        }
        return bolted.work() < bolted.bolts() ? text("put_bolts", bolted.work(), bolted.bolts()) : text("tighten_bolts", bolted.boltsTight(), bolted.bolts());
    }

    private static MutableComponent text(String key, Object... values) {
        return Component.translatable("hint.aeroengines." + key, values);
    }

    private static void draw(GuiGraphics g, Minecraft mc, Component title, ItemStack icon, Component text, float progress) {
        // Create's goggles write to the right of the crosshair
        boolean goggles = GogglesItem.isWearingGoggles(mc.player) && mc.hitResult instanceof BlockHitResult hit
            && mc.level.getBlockEntity(hit.getBlockPos()) instanceof IHaveGoggleInformation;
        TableHint.draw(g, mc.font, title, icon, text, progress, goggles);
    }
}
