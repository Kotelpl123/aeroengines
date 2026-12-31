package com.aeroengines.client;

import com.aeroengines.gearbox.GearboxBlock;
import com.aeroengines.gearbox.GearboxBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** The couplings of a gearbox with the ends of the shafts in them, each as fast as its own shaft turns. */
public class GearboxRenderer extends SafeBlockEntityRenderer<GearboxBlockEntity> {
    public GearboxRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    protected void renderSafe(GearboxBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = be.getBlockState();
        for (Direction side : Direction.values()) {
            if (!((GearboxBlock) state.getBlock()).hasShaftTowards(be.getLevel(), be.getBlockPos(), state, side)) {
                continue;
            }
            float time = AnimationTickHolder.getRenderTime(be.getLevel());
            float degrees = (time * be.speedOf(side) * 3 / 10 + KineticBlockEntityRenderer.getRotationOffsetForPosition(be, be.getBlockPos(), side.getAxis())) % 360;
            pose.pushPose();
            pose.translate(0.5f, 0.5f, 0.5f);
            pose.mulPose(switch (side.getAxis()) {
                case X -> Axis.XP.rotationDegrees(degrees);
                case Y -> Axis.YP.rotationDegrees(degrees);
                case Z -> Axis.ZP.rotationDegrees(degrees);
            });
            pose.mulPose(EngineRendering.turnTo(side));
            pose.translate(-0.5f, -0.5f, -0.5f);
            EngineRendering.model(AeroEnginesClient.COUPLING, be, pose, buffers, light);
            EngineRendering.model(AeroEnginesClient.SHAFT, be, pose, buffers, light);
            pose.popPose();
        }
    }
}
