package com.aeroengines.client;

import com.aeroengines.AeroEngines;
import com.aeroengines.ModRegistry;
import com.aeroengines.assembly.AssemblyTableBlock;
import com.aeroengines.assembly.AssemblyTableBlockEntity;
import com.aeroengines.assembly.EngineAssembly;
import com.aeroengines.mount.EngineCrane;
import com.aeroengines.mount.Lifting;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** Under the crosshair, for whoever looks at the assembly table: what to do next. */
final class TableHint {
    private static final int PAD = 4, LINE = 11, ICON = 16;

    private TableHint() {
    }

    static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, AeroEngines.id("assembly_hint"), TableHint::render);
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.screen != null || mc.level == null || mc.player == null || mc.player.isSpectator()
            || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        AssemblyTableBlockEntity table = AssemblyTableBlock.table(mc.level, hit.getBlockPos());
        if (table == null || EngineCrane.pulledBy(mc.player) != null) { // with a crane there is another hint
            return;
        }
        EngineAssembly assembly = table.assembly();
        if (table.isFinished() && assembly != null) {
            draw(g, mc.font, assembly.result().getHoverName(), assembly.result(), (Lifting.isTooHeavyFor(mc.player, table.product())
                ? Component.translatable("message.aeroengines.take_by_crane") : table.whatNext().copy()).withStyle(ChatFormatting.GREEN), 1);
            return;
        }
        EngineAssembly.Step now = table.current();
        if (now == null) {
            draw(g, mc.font, ModRegistry.ASSEMBLY_TABLE.get().getName(), ItemStack.EMPTY, Component.translatable(table.engine() == null ? "screen.aeroengines.click_to_choose" : "screen.aeroengines.click_to_look"), -1);
            return;
        }
        int steps = assembly.steps().size();
        Component title = Component.translatable("screen.aeroengines.step", assembly.result().getHoverName(), table.step() + 1, steps);
        draw(g, mc.font, title, table.example(table.firstOpen()), now.name().copy().append(": ").append(table.whatNext()), (table.step() + table.stepProgress()) / steps);
    }

    /** @param progress of the whole engine, 0 to 1; negative for no bar */
    static void draw(GuiGraphics g, Font font, Component title, ItemStack icon, Component text, float progress) {
        draw(g, font, title, icon, text, progress, false);
    }

    /** @param left whether to keep it to the left of the crosshair, because something else is shown on the right */
    static void draw(GuiGraphics g, Font font, Component title, ItemStack icon, Component text, float progress, boolean left) {
        int indent = icon.isEmpty() ? 0 : ICON + 4;
        int width = Math.max(font.width(title), indent + font.width(text)) + 2 * PAD;
        int height = PAD + LINE + (icon.isEmpty() ? LINE : ICON) + (progress < 0 ? 0 : 5) + PAD - 1;
        int x = left ? Math.max(2, g.guiWidth() / 2 + 6 - width) : (g.guiWidth() - width) / 2, y = Math.min(g.guiHeight() / 2 + 14, g.guiHeight() - 60 - height);
        g.fill(x, y, x + width, y + height, 0xB0101114);
        g.renderOutline(x, y, width, height, 0x60FFFFFF);
        g.drawString(font, title, x + PAD, y + PAD, 0xFFD9A441);
        int row = y + PAD + LINE;
        if (!icon.isEmpty()) {
            g.renderItem(icon, x + PAD, row);
        }
        g.drawString(font, text, x + PAD + indent, row + (icon.isEmpty() ? 0 : 4), 0xFFFFFFFF);
        if (progress >= 0) {
            int bar = y + height - PAD - 2, full = width - 2 * PAD;
            g.fill(x + PAD, bar, x + PAD + full, bar + 2, 0x60FFFFFF);
            g.fill(x + PAD, bar, x + PAD + Math.round(full * Math.min(1, progress)), bar + 2, 0xFFD9A441);
        }
    }
}
