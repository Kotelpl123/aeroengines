package com.aeroengines.client;

import com.aeroengines.block.EngineBlock;
import com.aeroengines.mount.FallingEngine;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** An engine that has come off. The game's own falling blocks leave out the long ones, and all that turns. */
public class FallingEngineRenderer extends EntityRenderer<FallingEngine> {
    public FallingEngineRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.5f;
    }

    @Override
    public void render(FallingEngine engine, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        BlockState state = engine.getBlockState();
        if (!(state.getBlock() instanceof EngineBlock block)) {
            return;
        }
        pose.pushPose();
        pose.translate(0, 0.5, 0);
        pose.mulPose(EngineRendering.turnTo(state.getValue(BlockStateProperties.FACING)));
        pose.translate(-0.5, -0.5, -0.5);
        EngineRendering.engine(block.spec(), pose, buffers, light);
        pose.popPose();
        super.render(engine, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(FallingEngine engine) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
