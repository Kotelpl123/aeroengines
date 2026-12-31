package com.aeroengines.client;

import com.aeroengines.ModRegistry;
import com.aeroengines.block.Surroundings;
import com.aeroengines.gearbox.Laying;
import com.aeroengines.gearbox.LinkageItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.List;

/** The rod or cable that the player is laying, from where it begins to where they look: green if it can be done, red if not. */
final class LinkagePreview {
    private static final float[] GOOD = {0.55f, 1.25f, 0.55f}, BAD = {1.5f, 0.45f, 0.40f};

    private LinkagePreview() {
    }

    /** What a click would do now; null if nothing is being laid, or the player looks at nothing. */
    @Nullable
    static Laying.Plan plan(Minecraft mc) {
        if (mc.player == null || mc.level == null || !(mc.player.getMainHandItem().getItem() instanceof LinkageItem item)
            || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return null;
        }
        Laying laying = mc.player.getMainHandItem().get(ModRegistry.LAYING.get());
        if (laying == null || laying.isFromLever(mc.level) == null || laying.from().equals(hit.getBlockPos())) {
            return null;
        }
        return laying.plan(mc.level, item.linkage, hit.getBlockPos(), hit.getDirection(), hit.getLocation(), item.pieces(mc.player));
    }

    static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Laying.Plan plan = plan(mc);
        if (plan == null || plan.route() == null) {
            return;
        }
        ItemStack stack = mc.player.getMainHandItem();
        Level level = mc.level;
        Vec3 origin = Vec3.atLowerCornerOf(stack.get(ModRegistry.LAYING.get()).from()), eye = event.getCamera().getPosition();
        List<Vector3f> points = plan.route().line.stream().map(p -> Surroundings.toWorld(level, origin.add(p[0], p[1], p[2])).subtract(eye).toVector3f()).toList();
        EngineMesh mesh = LinkageRenderer.whole(points, (float) plan.route().kind.radius * 1.15f);
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        mesh.draw(pose.last(), buffers.getBuffer(RenderType.cutout()), LightTexture.FULL_BRIGHT, false, 0, mesh.quads(), 255, plan.problem() == null ? GOOD : BAD);
        buffers.endBatch(RenderType.cutout());
    }
}
