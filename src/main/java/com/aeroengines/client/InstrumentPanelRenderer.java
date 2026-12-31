package com.aeroengines.client;

import com.aeroengines.block.EngineCore;
import com.aeroengines.panel.InstrumentPanelBlock;
import com.aeroengines.panel.InstrumentPanelBlockEntity;
import com.aeroengines.sim.Lettering;
import com.aeroengines.sim.PanelFace;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** Puts what {@link PanelFace} draws onto the instrument panel, and its two switches. */
public class InstrumentPanelRenderer extends SafeBlockEntityRenderer<InstrumentPanelBlockEntity> {
    private final Font font;

    public InstrumentPanelRenderer(BlockEntityRendererProvider.Context context) {
        font = context.getFont();
    }

    @Override
    protected void renderSafe(InstrumentPanelBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        EngineCore engine = be.engine();
        pose.pushPose();
        pose.translate(0.5f, 0.5f, 0.5f);
        pose.mulPose(InstrumentPanelBlock.turn(be.getBlockState()));
        // from here x is to the pilot's right, y up, z towards them, and 0 on the face of the panel
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.translate(0, 0, (float) InstrumentPanelBlock.DEPTH - 0.5f);

        boolean powered = engine != null && (engine.sim.starter > 0.02 || engine.storedEnergy() > 0);
        float[] needles = new float[be.needles.length];
        for (int i = 0; i < needles.length; i++) {
            needles[i] = Mth.lerp(partialTick, be.before[i], be.needles[i]);
        }
        lever(pose, buffers, light, (float) PanelFace.COCK_X, engine != null && !engine.conditions.fuelCut && engine.spec.fuelTankMb > 0);
        lever(pose, buffers, light, (float) PanelFace.HEAT_X, engine != null && engine.conditions.carbHeat);
        new PanelFace(new Pen(pose, buffers, light)).draw(engine == null ? null : engine.sim, be.gauges(), needles, powered, be.getLevel().getGameTime() / 6 % 2 == 0);
        pose.popPose();
    }

    private final class Pen implements PanelFace.Pen {
        private final PoseStack pose;
        private final MultiBufferSource buffers;
        private final int light, lamp;

        Pen(PoseStack pose, MultiBufferSource buffers, int light) {
            this.pose = pose;
            this.buffers = buffers;
            this.light = light;
            this.lamp = LightTexture.pack(Math.max(LightTexture.block(light), 9), LightTexture.sky(light));
        }

        private int light(PanelFace.Glow glow) {
            return switch (glow) {
                case NONE -> light;
                case LAMP -> lamp;
                case FULL -> LightTexture.FULL_BRIGHT;
            };
        }

        @Override
        public void quad(float z, int argb, PanelFace.Glow glow, float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3) {
            VertexConsumer out = buffers.getBuffer(RenderType.textBackground());
            Matrix4f at = pose.last().pose();
            int lit = light(glow);
            out.addVertex(at, x0, y0, z).setColor(argb).setLight(lit);
            out.addVertex(at, x1, y1, z).setColor(argb).setLight(lit);
            out.addVertex(at, x2, y2, z).setColor(argb).setLight(lit);
            out.addVertex(at, x3, y3, z).setColor(argb).setLight(lit);
        }

        @Override
        public void line(float z, int argb, PanelFace.Glow glow, float x0, float y0, float x1, float y1, float w0, float w1) {
            PanelInk.line(buffers, pose.last().pose(), z, argb, light(glow), x0, y0, x1, y1, w0, w1);
        }

        @Override
        public void text(String text, float x, float y, float unit, int argb, PanelFace.Glow glow) {
            if (Lettering.knows(text)) {
                PanelInk.text(buffers, pose.last().pose(), text, x, y, 0.0035f, unit, argb, light(glow));
                return;
            }
            pose.pushPose();
            pose.translate(x, y, 0.0035f);
            pose.scale(unit, -unit, unit);
            font.drawInBatch(text, -(font.width(text) - 1) / 2f, -3.5f, argb, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light(glow));
            pose.popPose();
        }

        @Override
        public float width(String text) {
            return Lettering.knows(text) ? Lettering.width(text) : font.width(text);
        }

        @Override
        public String say(String key) {
            return Component.translatable("gauge.aeroengines." + key).getString();
        }
    }

    /** A bat-handle switch, up when it is on. */
    private static void lever(PoseStack pose, MultiBufferSource buffers, int light, float x, boolean on) {
        pose.pushPose();
        pose.translate(x, (float) PanelFace.SWITCH_Y, 0);
        pose.mulPose(Axis.XP.rotationDegrees(on ? -24 : 24));
        // the model stands on 0 and sticks out along +z
        AeroEnginesClient.workshop("panel_switch").draw(pose.last(), buffers.getBuffer(RenderType.cutout()), light, true);
        pose.popPose();
    }

    @Override
    public int getViewDistance() {
        return 20;
    }
}
