package com.aeroengines.client;

import com.aeroengines.assembly.AssemblyTableBlock;
import com.aeroengines.assembly.AssemblyTableBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The engine on the assembly table: the parts that are in, the one arriving, and faintly the one that comes next. */
public class AssemblyTableRenderer extends SafeBlockEntityRenderer<AssemblyTableBlockEntity> {
    /** Room above the table [blocks]: bigger engines are drawn smaller. */
    private static final float LENGTH = 3.0f, HEIGHT = 1.6f, WIDTH = 1.7f;
    /** The saddles on the table are this much above its top. */
    private static final float SADDLE = 0.052f;
    /** Bolts are too small to be seen from further away [blocks], and there are many of them. */
    private static final double BOLTS = 7;

    public AssemblyTableRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    protected void renderSafe(AssemblyTableBlockEntity table, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        EngineScene scene = EngineScene.of(table);
        if (scene == null || !(table.getBlockState().getBlock() instanceof AssemblyTableBlock)) {
            return;
        }
        Direction right = AssemblyTableBlock.towardsOther(table.getBlockState());
        light = LevelRenderer.getLightColor(table.getLevel(), table.getBlockPos().above());
        float[] box = scene.parts.box;
        float size = Math.min(1, Math.min(LENGTH / (box[5] - box[2]), Math.min(HEIGHT / (box[4] - box[1]), WIDTH / (box[3] - box[0]))));
        pose.pushPose();
        // the middle of both blocks, with the front of the engine to the right of whoever works on it
        pose.translate(0.5 + 0.5 * right.getStepX(), AssemblyTableBlock.TOP + SADDLE, 0.5 + 0.5 * right.getStepZ());
        pose.mulPose(EngineRendering.turnTo(right));
        pose.scale(size, size, size);
        int next = table.isWorkedOn() ? table.firstOpen() : -1;
        // it lies on what it has so far, and rises when a part comes that reaches lower
        float low = Float.MAX_VALUE;
        for (EngineParts.Piece piece : scene.parts.pieces) {
            if (scene.isIn(piece) || scene.step(piece) == table.step() && scene.place(piece) == next) {
                low = Math.min(low, piece.box()[1]);
            }
        }
        double now = table.getLevel().getGameTime() + (double) partialTick;
        pose.translate(-0.5f, -table.settle(low == Float.MAX_VALUE ? box[1] : low, now), -(box[2] + box[5]) / 2);

        boolean inWorld = table.getLevel() == Minecraft.getInstance().level;
        scene.parts(pose, buffers.getBuffer(RenderType.cutout()), light, inWorld, now, size, table::torque, null);
        scene.under(pose, buffers.getBuffer(RenderType.cutout()), light, inWorld, null, false);
        if (!inWorld || Vec3.atCenterOf(table.getBlockPos()).closerThan(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition(), BOLTS)) {
            scene.fasteners(pose, buffers.getBuffer(RenderType.cutout()), light, inWorld, table::torque);
        }
        if (next >= 0) {
            float wave = Mth.sin((table.getLevel().getGameTime() % 40 + partialTick) * Mth.TWO_PI / 40);
            scene.ghosts(pose, buffers.getBuffer(Sheets.translucentCullBlockSheet()), light, inWorld, place -> place == next, (int) (80 + 35 * wave));
        }
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(AssemblyTableBlockEntity table) {
        return new AABB(table.getBlockPos()).inflate(3);
    }

    @Override
    public boolean shouldRender(AssemblyTableBlockEntity table, Vec3 camera) {
        return Vec3.atCenterOf(table.getBlockPos()).closerThan(camera, getViewDistance());
    }
}
