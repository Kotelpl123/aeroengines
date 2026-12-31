package com.aeroengines.client;

import com.aeroengines.AeroEngines;
import com.aeroengines.client.ui.Canvas;
import com.aeroengines.sim.EngineSpec;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/** Draws the table's screen in the game. What is drawn later lies above what was drawn before, whatever its depth. */
final class GuiCanvas implements Canvas {
    private static final Map<Integer, Style> REGULAR = new HashMap<>(), BOLD = new HashMap<>();

    static {
        for (int height : HEIGHTS) {
            REGULAR.put(height, Style.EMPTY.withFont(AeroEngines.id("screen_" + height)));
            BOLD.put(height, Style.EMPTY.withFont(AeroEngines.id("screen_bold_" + height)));
        }
    }

    private static final int THIN = 15;

    final GuiGraphics g;
    private final Font font;
    /** Pixels of the monitor to one of the canvas. */
    private final float scale;

    GuiCanvas(GuiGraphics g, Font font, float scale) {
        this.g = g;
        this.font = font;
        this.scale = scale;
    }

    /**
     * What has been drawn so far goes to the monitor when something of another kind follows. The kinds used here do not
     * care for depth, but neither do they see to it that nobody else does: without this, letters are hidden behind icons.
     */
    private VertexConsumer begin() {
        RenderSystem.disableDepthTest();
        return g.bufferSource().getBuffer(RenderType.guiOverlay());
    }

    @Override
    public float pixel() {
        return 1 / scale;
    }

    @Override
    public void quad(float ax, float ay, int a, float bx, float by, int b, float cx, float cy, int c, float dx, float dy, int d) {
        Matrix4f at = g.pose().last().pose();
        VertexConsumer out = begin();
        out.addVertex(at, ax, ay, 0).setColor(a);
        if ((cx - ax) * (dy - by) - (cy - ay) * (dx - bx) <= 0) { // the way round that is not culled
            out.addVertex(at, bx, by, 0).setColor(b);
            out.addVertex(at, cx, cy, 0).setColor(c);
            out.addVertex(at, dx, dy, 0).setColor(d);
        } else {
            out.addVertex(at, dx, dy, 0).setColor(d);
            out.addVertex(at, cx, cy, 0).setColor(c);
            out.addVertex(at, bx, by, 0).setColor(b);
        }
    }

    /** Whether the font of the screen may lack some of these letters; the game's own has nearly all there are. */
    private static boolean isForeign(String text) {
        return text.codePoints().anyMatch(c -> c > 0x52F && (c < 0x2000 || c > 0x22FF));
    }

    private int step(float size) {
        return Math.max(1, Math.round(size * scale / 8));
    }

    @Override
    public void text(String text, float x, float y, float size, boolean bold, int colour) {
        if (text.isEmpty() || (colour >>> 24) < 4) {
            return;
        }
        boolean foreign = isForeign(text);
        int height = Canvas.height(size * scale), by = foreign ? step(size) : 1;
        Component drawn = Component.literal(text).withStyle(foreign ? Style.EMPTY : (bold ? BOLD : REGULAR).get(height));
        PoseStack pose = g.pose();
        pose.pushPose();
        // one pixel of the font to one of the monitor; its letters stand 7 below the top
        pose.translate(Math.round(x * scale) / scale, Math.round(y * scale) / scale, 0);
        pose.scale(by / scale, by / scale, 1);
        RenderSystem.disableDepthTest();
        // the strokes of small letters are thinner than a pixel: twice over they are strong enough to read
        for (int i = !bold && !foreign && height <= THIN ? 0 : 1; i < 2; i++) {
            font.drawInBatch(drawn, 0, -7, colour, false, pose.last().pose(), g.bufferSource(), Font.DisplayMode.SEE_THROUGH, 0, LightTexture.FULL_BRIGHT);
        }
        pose.popPose();
    }

    @Override
    public float width(String text, float size, boolean bold) {
        if (isForeign(text)) {
            return font.width(text) * step(size) / scale;
        }
        return font.width(Component.literal(text).withStyle((bold ? BOLD : REGULAR).get(Canvas.height(size * scale)))) / scale;
    }

    /** Knows items, engines and pictures of 64 x 64 pixels. */
    @Override
    public void icon(Object what, float x, float y, float size) {
        PoseStack pose = g.pose();
        g.flush();
        pose.pushPose();
        pose.translate(x, y, 0);
        if (what instanceof ItemStack stack) {
            pose.scale(size / 16, size / 16, 0.1f);
            g.renderItem(stack, 0, 0);
        } else {
            ResourceLocation picture = what instanceof EngineSpec spec ? AeroEngines.id("textures/item/icon/" + spec.id + ".png") : (ResourceLocation) what;
            pose.scale(size / 64, size / 64, 1);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            g.blit(picture, 0, 0, 64, 64, 0, 0, 64, 64, 64, 64);
            RenderSystem.disableBlend();
        }
        pose.popPose();
    }
}
