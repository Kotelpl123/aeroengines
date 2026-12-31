package com.aeroengines.client;

import com.aeroengines.block.EngineCore;
import com.aeroengines.block.EngineGeometry;
import com.aeroengines.mount.EngineMount;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** What an engine is bolted down with: a plate on the block beside it, arms from there to the engine, and the bolts. */
final class MountRenderer {
    /** Half the plate, its thickness, where its two rails are, and where the arms stand on it; see tools/CraneModels. */
    private static final float HALF = 0.42f, THICK = 0.030f, RAIL = 0.33f, ARM_X = 0.255f, ARM_Y = 0.05f, ARM_Z = 0.300f;
    /** How far a bolt sticks out that is only in by hand. */
    private static final float LOOSE = 0.040f;

    private MountRenderer() {
    }

    /** @param pose at the corner of the engine's block */
    static void draw(EngineCore core, Direction facing, PoseStack pose, MultiBufferSource buffers, int light) {
        EngineMount mount = core.mount;
        if (mount.side() == null || mount.work() == 0) {
            return;
        }
        Quaternionf turn = turnTo(mount.side());
        AABB engine = beside(EngineGeometry.of(core.spec).box(facing), turn);
        if (engine.minY <= 0 && engine.minX < -HALF && engine.maxX > HALF && engine.minZ < -HALF && engine.maxZ > HALF) {
            return; // hidden inside the engine
        }
        pose.pushPose();
        pose.translate(0.5f, 0.5f, 0.5f);
        pose.mulPose(turn);
        pose.translate(0, -0.5f, 0);
        EngineCraneRenderer.piece("mount_plate", pose, buffers, light);
        for (int i = 0; i < 4; i++) {
            arm(new Vector3f(i % 2 == 0 ? -ARM_X : ARM_X, ARM_Y, i < 2 ? -ARM_Z : ARM_Z), engine, pose, buffers, light);
        }
        int row = mount.bolts() / 2;
        for (int i = 0; i < mount.boltsIn(); i++) {
            pose.pushPose();
            // the one across follows each, as bolts should be done
            pose.translate(row == 1 ? 0 : -0.36f + 0.72f * (i / 2) / (row - 1), THICK + (i < mount.boltsTight() ? 0 : LOOSE), i % 2 == 0 ? -RAIL : RAIL);
            EngineCraneRenderer.piece("mount_bolt", pose, buffers, light);
            pose.popPose();
        }
        pose.popPose();
    }

    /** From its foot to the nearest place well inside the engine. */
    private static void arm(Vector3f foot, AABB engine, PoseStack pose, MultiBufferSource buffers, int light) {
        AABB core = engine.deflate(0.22 * engine.getXsize(), 0.22 * engine.getYsize(), 0.12 * engine.getZsize());
        Vector3f way = new Vector3f((float) Mth.clamp(foot.x, core.minX, core.maxX), (float) Mth.clamp(foot.y, core.minY, core.maxY), (float) Mth.clamp(foot.z, core.minZ, core.maxZ)).sub(foot);
        float length = way.length();
        if (length < 0.03f) {
            return;
        }
        pose.pushPose();
        pose.translate(foot.x, foot.y, foot.z);
        pose.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), way.div(length)));
        pose.scale(1, length, 1);
        EngineCraneRenderer.piece("mount_arm", pose, buffers, light);
        pose.popPose();
    }

    /** The engine's box, seen from the middle of the plate with the plate below. */
    private static AABB beside(AABB box, Quaternionf turn) {
        Quaternionf back = turn.conjugate(new Quaternionf());
        Vector3f a = back.transform(new Vector3f((float) box.minX - 0.5f, (float) box.minY - 0.5f, (float) box.minZ - 0.5f));
        Vector3f b = back.transform(new Vector3f((float) box.maxX - 0.5f, (float) box.maxY - 0.5f, (float) box.maxZ - 0.5f));
        return new AABB(a.x, a.y + 0.5, a.z, b.x, b.y + 0.5, b.z);
    }

    /** From below to that side. */
    private static Quaternionf turnTo(Direction side) {
        return switch (side) {
            case DOWN -> new Quaternionf();
            case UP -> Axis.XP.rotationDegrees(180);
            case NORTH -> Axis.XP.rotationDegrees(90);
            case SOUTH -> Axis.XP.rotationDegrees(-90);
            case EAST -> Axis.ZP.rotationDegrees(90);
            case WEST -> Axis.ZP.rotationDegrees(-90);
        };
    }
}
