package com.aeroengines.client;

import com.aeroengines.block.EngineGeometry;
import com.aeroengines.item.EngineItem;
import com.aeroengines.mount.CraneShape;
import com.aeroengines.mount.EngineCrane;
import com.aeroengines.sim.EngineSpec;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The engine crane, put together from its pieces: mast and boom slide out as far as the engine needs. */
public class EngineCraneRenderer extends EntityRenderer<EngineCrane> {
    /** Where the ram stands on the mast, and where it takes hold of the boom: along it from its pin, and below. */
    private static final double RAM_Y = 0.42, RAM_Z = CraneShape.MAST_Z - 0.12, EYE = 0.52, EYE_DOWN = 0.085;
    private static final float LINK = 0.1f;

    public EngineCraneRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.6f;
    }

    @Override
    public void render(EngineCrane crane, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        CraneShape full = crane.shape(partialTick);
        // the tubes of a bigger one are thicker: it is drawn as a smaller one and then made larger
        double stout = full.stoutness();
        CraneShape shape = new CraneShape(full.height() / stout, full.length() / stout);
        double angle = CraneShape.angle(crane.lift(partialTick)), a = Math.toRadians(angle);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        float shake = crane.getHurtTime() - partialTick;
        if (shake > 0) {
            pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(shake) * shake * 0.25f * crane.getHurtDir()));
        }
        pose.pushPose();
        pose.scale((float) stout, (float) stout, (float) stout);
        piece("crane_base", pose, buffers, light);
        pose.pushPose();
        pose.translate(0, CraneShape.MAST_FOOT, CraneShape.MAST_Z);
        pose.scale(1, (float) (shape.height() - CraneShape.MAST_FOOT - 0.1), 1);
        piece("crane_mast", pose, buffers, light);
        pose.popPose();
        pose.pushPose();
        pose.translate(0, shape.height(), CraneShape.MAST_Z);
        piece("crane_head", pose, buffers, light);
        pose.mulPose(Axis.XP.rotationDegrees((float) angle));
        piece("crane_sleeve", pose, buffers, light);
        pose.pushPose();
        pose.scale(1, 1, (float) shape.length());
        piece("crane_boom", pose, buffers, light);
        pose.popPose();
        pose.translate(0, 0, -shape.length());
        piece("crane_tip", pose, buffers, light);
        pose.popPose();

        Vec3 foot = new Vec3(0, RAM_Y, RAM_Z);
        Vec3 eye = new Vec3(0, shape.height() + EYE * Math.sin(a) - EYE_DOWN * Math.cos(a), CraneShape.MAST_Z - EYE * Math.cos(a) - EYE_DOWN * Math.sin(a));
        pose.pushPose();
        pose.translate(foot.x, foot.y, foot.z);
        pose.mulPose(turn(new Vector3f(0, 1, 0), eye.subtract(foot)));
        piece("crane_barrel", pose, buffers, light);
        pose.scale(1, (float) eye.distanceTo(foot), 1);
        piece("crane_rod", pose, buffers, light);
        pose.popPose();
        pose.popPose();

        Vec3 tip = new Vec3(0, shape.height() + shape.length() * Math.sin(a), CraneShape.MAST_Z - shape.length() * Math.cos(a)).scale(stout);
        EngineSpec held = crane.hookedSpec();
        if (held != null) {
            EngineGeometry size = EngineGeometry.of(held);
            Vec3 to = turned(crane.hookedTop().subtract(crane.getPosition(partialTick)), yaw).add(0, CraneShape.sling(size), 0);
            hook(tip, to, pose, buffers, light);
            slings(size, to, turned(crane.hookedFacing(), yaw), pose, buffers, light);
        } else {
            hook(tip, tip.subtract(0, CraneShape.HANGS, 0), pose, buffers, light);
        }
        if (crane.engine().getItem() instanceof EngineItem item) {
            load(item, tip.subtract(0, CraneShape.HANGS, 0), pose, buffers, light);
        }
        pose.popPose();
        super.render(crane, yaw, partialTick, pose, buffers, light);
    }

    /** The chain from the end of the boom, with the hook at its end. */
    private static void hook(Vec3 from, Vec3 to, PoseStack pose, MultiBufferSource buffers, int light) {
        Vec3 way = to.subtract(from);
        double length = Math.max(LINK, way.length() - (CraneShape.HANGS - CraneShape.CHAIN));
        Vec3 end = from.add(way.normalize().scale(length));
        chain(from, end, pose, buffers, light);
        pose.pushPose();
        pose.translate(end.x, end.y, end.z);
        piece("crane_hook", pose, buffers, light);
        pose.popPose();
    }

    /** From the world's axes to those of the crane. */
    private static Vec3 turned(Vec3 world, float yaw) {
        return world.yRot((float) Math.toRadians(yaw - 180));
    }

    /** Two chains from the hook to the engine, one towards its front and one towards its rear. */
    private static void slings(EngineGeometry size, Vec3 hook, Vec3 along, PoseStack pose, MultiBufferSource buffers, int light) {
        double apart = (size.rear() - size.front()) * 0.22, down = CraneShape.sling(size) + 0.35 * size.halfHeight();
        for (int s = -1; s <= 1; s += 2) {
            chain(hook, hook.add(along.x * s * apart, -down, along.z * s * apart), pose, buffers, light);
        }
    }

    /** The engine hangs across the crane on two chains, clear of its mast. */
    private static void load(EngineItem item, Vec3 hook, PoseStack pose, MultiBufferSource buffers, int light) {
        EngineGeometry size = EngineGeometry.of(item.spec());
        slings(size, hook, new Vec3(1, 0, 0), pose, buffers, light);
        pose.pushPose();
        pose.translate(hook.x, hook.y - CraneShape.sling(size) - size.halfHeight(), hook.z);
        pose.mulPose(Axis.YP.rotationDegrees(90));
        pose.translate(-0.5, -0.5 - size.rise(), -(size.front() + size.rear()) / 2);
        EngineRendering.engine(item.spec(), pose, buffers, light);
        pose.popPose();
    }

    private static void chain(Vec3 from, Vec3 to, PoseStack pose, MultiBufferSource buffers, int light) {
        Vec3 way = to.subtract(from);
        int links = Math.max(1, (int) Math.round(way.length() / LINK));
        pose.pushPose();
        pose.translate(from.x, from.y, from.z);
        pose.mulPose(turn(new Vector3f(0, -1, 0), way));
        pose.scale(1, (float) (way.length() / links / LINK), 1);
        for (int i = 0; i < links; i++) {
            piece("crane_chain", pose, buffers, light);
            pose.translate(0, -LINK, 0);
        }
        pose.popPose();
    }

    private static Quaternionf turn(Vector3f from, Vec3 to) {
        return new Quaternionf().rotationTo(from, to.toVector3f().normalize());
    }

    static void piece(String name, PoseStack pose, MultiBufferSource buffers, int light) {
        AeroEnginesClient.workshop(name).draw(pose.last(), buffers.getBuffer(RenderType.cutout()), light, true);
    }

    @Override
    public ResourceLocation getTextureLocation(EngineCrane crane) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
