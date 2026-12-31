package com.aeroengines.client;

import com.aeroengines.block.EngineGeometry;
import com.aeroengines.block.ShaftEngineBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;

/** What turns at the front: the end of a Create shaft, in step with the shaft it meets, and the socket that holds it. Works with Flywheel on or off. */
public class ShaftEngineRenderer extends SafeBlockEntityRenderer<ShaftEngineBlockEntity> {
    public ShaftEngineRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    protected void renderSafe(ShaftEngineBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Direction facing = be.facing();
        ClientEngine engine = be.core().client();
        pose.pushPose();
        pose.translate(0.5f, 0.5f, 0.5f);
        pose.mulPose(EngineRendering.turnTo(facing));
        EngineRendering.shake(engine, pose, partialTick);
        EngineRendering.body(be, be.core(), pose, buffers, light, engine.isLoose());
        pose.popPose();
        float angle = KineticBlockEntityRenderer.getAngleForBe(be, be.getBlockPos(), facing.getAxis());
        pose.pushPose();
        pose.translate(0.5f, 0.5f, 0.5f);
        pose.mulPose(switch (facing.getAxis()) {
            case X -> Axis.XP.rotation(angle);
            case Y -> Axis.YP.rotation(angle);
            case Z -> Axis.ZP.rotation(angle);
        });
        pose.mulPose(EngineRendering.turnTo(facing));
        pose.translate(-0.5f, -0.5f, -0.5f);
        EngineRendering.model(AeroEnginesClient.ROTORS.get(be.core().spec.id), be, pose, buffers, light);
        EngineRendering.model(AeroEnginesClient.SHAFT, be, pose, buffers, light);
        pose.popPose();
        PipeRenderer.draw(be.core(), facing, pose, buffers, light, be.getLevel() == Minecraft.getInstance().level);
        MountRenderer.draw(be.core(), facing, pose, buffers, light);
    }

    @Override
    public AABB getRenderBoundingBox(ShaftEngineBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(Math.max(1, EngineGeometry.of(be.core().spec).rear()) + (be.core().line.isConnected() ? 4 : 0.5));
    }
}
