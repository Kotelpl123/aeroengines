package com.aeroengines.client;

import com.aeroengines.block.Surroundings;
import com.aeroengines.gearbox.GearLeverBlock;
import com.aeroengines.gearbox.GearLeverBlockEntity;
import com.aeroengines.gearbox.GearboxBlockEntity;
import com.aeroengines.panel.InstrumentPanelBlock;
import com.aeroengines.sim.GearGate;
import com.aeroengines.sim.GearboxSim;
import com.aeroengines.sim.GearboxSpec;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** The slots and letters on the plate of a gear lever, which belong to the gearbox that it is wired to, and the stick. */
public class GearLeverRenderer extends SafeBlockEntityRenderer<GearLeverBlockEntity> {
    private static final int SLOT = 0xFF050506, EDGE = 0xFF55585C, LETTER = 0xFFD9D7CC, LIT = 0xFFFFB347;
    private static final float ABOVE = 0.0016f, UNIT = 0.0062f;
    /** How far the stick leans at the end of a slot [degrees]. */
    private static final float LEAN = 13;
    /** From how far away the plate and the stick are seen, and the rod or cable [blocks]. */
    private static final int PLATE = 24, LINKAGE = 64;

    public GearLeverRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    protected void renderSafe(GearLeverBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        GearboxBlockEntity box = be.gearbox();
        float x = (float) Mth.lerp(partialTick, be.before[0], be.stick[0]), y = (float) Mth.lerp(partialTick, be.before[1], be.stick[1]);
        LinkageRenderer.draw(be, (float) Mth.lerp(partialTick, be.armBefore, be.arm) / 0.17f, pose, buffers);
        // seen from the far end of a cable, the lever itself is too small to be worth it
        Vec3 at = Surroundings.toWorld(be.getLevel(), Vec3.atCenterOf(be.getBlockPos()));
        if (at.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) > PLATE * PLATE) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5f, 0.5f, 0.5f);
        pose.mulPose(InstrumentPanelBlock.turn(be.getBlockState()));
        // from here x is to the driver's right, y away from them, z up from the plate, and 0 on it
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.translate(0, 0, (float) GearLeverBlock.DEPTH - 0.5f);
        if (box != null) {
            plate(box, pose.last().pose(), buffers, light);
        }
        pose.translate(x, y, 0);
        pose.mulPose(Axis.XP.rotationDegrees(-LEAN * y / 0.17f));
        pose.mulPose(Axis.YP.rotationDegrees(LEAN * x / 0.17f));
        AeroEnginesClient.workshop("gear_stick").draw(pose.last(), buffers.getBuffer(RenderType.cutout()), light, true);
        pose.popPose();
    }

    private static void plate(GearboxBlockEntity box, Matrix4f at, MultiBufferSource buffers, int light) {
        GearGate gate = GearGate.of(box.spec);
        for (int layer = 0; layer < 2; layer++) {
            float width = layer == 0 ? 0.013f : 0.0095f, more = layer == 0 ? 0.010f : 0.0075f;
            for (GearGate.Slot slot : gate.slots) {
                float dx = Math.signum((float) (slot.x1() - slot.x0())) * more, dy = Math.signum((float) (slot.y1() - slot.y0())) * more;
                PanelInk.line(buffers, at, ABOVE + layer * 0.0004f, layer == 0 ? EDGE : SLOT, light, (float) slot.x0() - dx, (float) slot.y0() - dy,
                    (float) slot.x1() + dx, (float) slot.y1() + dy, width, width);
            }
        }
        for (GearGate.Spot spot : gate.spots) {
            boolean here = spot.lever() == box.sim.lever;
            switch (box.spec.kind) {
                case MANUAL -> {
                    if (spot.lever() != GearboxSim.NEUTRAL) {
                        text(at, buffers, light, here, spot.name(), (float) spot.x(), (float) (spot.y() + Math.signum(spot.y()) * 0.052), UNIT);
                    }
                }
                default -> text(at, buffers, light, here, spot.name(), 0.075f, (float) spot.y(), UNIT);
            }
        }
        if (box.spec.kind == GearboxSpec.Kind.SEQUENTIAL) {
            float y = (float) GearGate.PUSH + 0.060f, half = 0.020f, w = 0.0045f;
            PanelInk.line(buffers, at, ABOVE, LETTER, light, -half, y, half, y, w, w);
            PanelInk.line(buffers, at, ABOVE, LETTER, light, 0, y - half, 0, y + half, w, w);
            PanelInk.line(buffers, at, ABOVE, LETTER, light, -half, -y, half, -y, w, w);
        }
        // which gear is in, for boxes whose lever does not say so
        if (box.spec.kind == GearboxSpec.Kind.SEQUENTIAL || box.spec.kind == GearboxSpec.Kind.AUTOMATIC && box.sim.gear > 0) {
            String gear = box.sim.gear > 0 ? String.valueOf(box.sim.gear) : box.spec.leverName(box.sim.gear);
            text(at, buffers, light, true, gear, -0.135f, 0, 2.2f * UNIT);
        }
    }

    private static void text(Matrix4f at, MultiBufferSource buffers, int light, boolean lit, String text, float x, float y, float unit) {
        PanelInk.text(buffers, at, text, x, y, ABOVE, unit, lit ? LIT : LETTER, lit ? LightTexture.FULL_BRIGHT : light);
    }

    @Override
    public int getViewDistance() {
        return LINKAGE;
    }

    @Override
    public boolean shouldRenderOffScreen(GearLeverBlockEntity be) {
        return be.linkage() != null;
    }

    @Override
    public AABB getRenderBoundingBox(GearLeverBlockEntity be) {
        return LinkageRenderer.bounds(be);
    }
}
