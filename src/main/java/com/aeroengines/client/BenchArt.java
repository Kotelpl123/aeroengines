package com.aeroengines.client;

import com.aeroengines.ModRegistry;
import com.aeroengines.assembly.AssemblyTableBlockEntity;
import com.aeroengines.assembly.AssemblyTableBlockEntity.Need;
import com.aeroengines.assembly.EngineAssembly;
import com.aeroengines.assembly.Fastener;
import com.aeroengines.assembly.Tool;
import com.aeroengines.assembly.ToolItem;
import com.aeroengines.client.Bench.Target;
import com.aeroengines.client.Hands.Act;
import com.aeroengines.client.ui.Board;
import com.aeroengines.client.ui.Box;
import com.aeroengines.client.ui.Paint;
import com.aeroengines.item.PartItem;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Draws the engine on the table's screen, what the hand holds, and the signs that show where it goes. */
final class BenchArt {
    private static final int LIGHT = LightTexture.FULL_BRIGHT;
    /** How far above its place a bolt or a tool is shown before it is put there [radii of a bolt's head]. */
    private static final float ABOVE = 4.4f;
    /** Tools and bolts in the hand are not drawn smaller than this [pixels to the radius of a bolt's head]. */
    private static final float SMALLEST = 5;

    private final Bench bench;
    private final Hands hands;
    private final GuiCanvas c;
    private final GuiGraphics g;
    private final ItemStack held;
    private final float time;

    BenchArt(GuiCanvas c, Bench bench, Hands hands, ItemStack held, float time) {
        this.c = c;
        this.g = c.g;
        this.bench = bench;
        this.hands = hands;
        this.held = held;
        this.time = time;
    }

    /** Everything that is drawn from here on lies above all that is there. */
    private void above() {
        g.flush();
        RenderSystem.clear(256, Minecraft.ON_OSX);
    }

    /**
     * Sets the engine's own coordinates. All of its depth is squeezed into a little, so that what is drawn later lies above
     * it; only the positions are, so that the light still comes from above.
     */
    private void look(PoseStack pose, float x, float y) {
        float[] box = bench.scene == null ? new float[]{0, 0, 0, 1, 1, 1} : bench.scene.parts.box;
        float deep = 3.2f * Math.max(box[5] - box[2], Math.max(box[4] - box[1], box[3] - box[0])) * bench.camera.zoom();
        pose.translate(x, y, 50);
        pose.last().pose().scale(1, -1, 80 / deep);
        pose.mulPose(bench.camera.rotation());
        float zoom = bench.camera.zoom();
        pose.scale(zoom, zoom, zoom);
    }

    // ------------------------------------------------------------------ the engine

    /** The engine with all that is in it or on its way in. */
    void engine(int shown) {
        EngineScene scene = bench.scene;
        if (scene == null) {
            return;
        }
        Box v = bench.layout.view();
        AssemblyTableBlockEntity table = bench.table;
        PoseStack pose = g.pose();
        pose.pushPose();
        look(pose, v.midX(), v.midY());
        pose.translate(-bench.camera.centre(0), -bench.camera.centre(1), -bench.camera.centre(2));
        boolean model = !bench.isFlat();
        EngineScene.Moved moved = model && (hands.act == Act.PULL || hands.act == Act.PUSH) ? new EngineScene.Moved(hands.place, hands.away()) : null;
        boolean part = moved != null && (hands.act == Act.PULL ? !table.partAt(moved.place()).isEmpty() : table.need(moved.place()) == Need.PART);
        scene.parts(pose, solid(), LIGHT, false, 0, 0, hands::torque, hands.act == Act.PULL ? moved : null);
        scene.under(pose, solid(), LIGHT, false, hands.act == Act.PULL || part ? moved : null, part);
        scene.fasteners(pose, solid(), LIGHT, false, hands::torque);
        if (moved != null && hands.act == Act.PUSH) {
            if (part) {
                EngineParts.Fit fit = scene.fit(moved.place());
                pose.pushPose();
                if (fit != null) {
                    pose.translate(-fit.in().x * moved.away(), -fit.in().y * moved.away(), -fit.in().z * moved.away());
                }
                scene.coming(pose, solid(), LIGHT, moved.place(), PartItem.material(held), 255);
                pose.popPose();
            } else {
                scene.under(pose, solid(), LIGHT, false, moved.place(), held, moved.away(), -hands.off, hands.push.done());
            }
        }
        if (hands.laid >= 0) {
            scene.under(pose, solid(), LIGHT, false, hands.laid, held, 0, -hands.off, 0);
        }
        if (model) {
            atBolt(pose);
        }
        g.flush();
        if (table.isWorkedOn()) {
            var faint = g.bufferSource().getBuffer(Sheets.translucentCullBlockSheet());
            scene.ghosts(pose, faint, LIGHT, false, place -> place != shown, 38);
            scene.ghosts(pose, faint, LIGHT, false, place -> place == shown, (int) (95 + 35 * Mth.sin(time * 3)));
            g.flush();
        }
        pose.popPose();
        above();
    }

    private com.mojang.blaze3d.vertex.VertexConsumer solid() {
        return g.bufferSource().getBuffer(RenderType.cutout());
    }

    /** The bolt that is held over its hole, or the tool on a bolt. */
    private void atBolt(PoseStack pose) {
        Target at = hands.over();
        if (at == null || at.hole() < 0 || bench.now == null) {
            return;
        }
        float[] bolt = bench.bolt(at.place(), at.hole());
        if (bolt == null) {
            return;
        }
        Fastener kind = bench.now.fastener();
        float size = bench.scene.row().size(), torque = hands.torque(at.place(), at.hole());
        Tool tool = fasteningTool();
        if (tool == null && (torque >= 0 || kind.item() == null || !held.is(kind.item()))) {
            return;
        }
        float high = size * (tool == null ? ABOVE : EngineScene.outside(torque, kind) + (hands.act == Act.TOOL ? 0 : 0.6f));
        pose.pushPose();
        pose.translate(bolt[0] + bolt[3] * high, bolt[1] + bolt[4] * high, bolt[2] + bolt[5] * high);
        pose.mulPose(new Quaternionf().rotationTo(0, 0, 1, bolt[3], bolt[4], bolt[5]));
        if (tool != null) {
            pose.mulPose(Axis.ZP.rotation(hands.act == Act.TOOL ? turned(tool, torque, kind) : resting(at)));
            size = Math.max(size, SMALLEST / bench.camera.zoom());
        }
        pose.scale(size, size, size);
        draw(pose, tool == null ? EngineRendering.mesh(AeroEnginesClient.FASTENERS.get(kind)) : AeroEnginesClient.hand("hand_" + tool.id()));
        pose.popPose();
    }

    /** A tool follows the hand round the bolt; an impact driver only shakes. */
    private float turned(Tool tool, float torque, Fastener kind) {
        return tool == Tool.IMPACT_DRIVER ? 0.03f * Mth.sin(time * 90) : hands.handAngle();
    }

    /** Before it is used, the handle points to where the hand is. */
    private float resting(Target at) {
        float[] seen = bench.hole(at.place(), at.hole());
        if (seen == null) {
            return 0;
        }
        var circle = bench.circle(at.place(), at.hole());
        circle.grab(hands.x - seen[0] + 6, hands.y - seen[1] + 4);
        return circle.angle();
    }

    @Nullable
    private Tool fasteningTool() {
        return held.getItem() instanceof ToolItem item && item.tool != Tool.OIL_CAN ? item.tool : null;
    }

    private void draw(PoseStack pose, EngineMesh mesh) {
        mesh.draw(pose.last(), solid(), LIGHT, false, 0, mesh.quads(), 255, MaterialLook.PLAIN);
    }

    // ------------------------------------------------------------------ plates

    /** Flat plates for upgrades, and for engines that have no model whose parts are known. */
    void plates() {
        AssemblyTableBlockEntity table = bench.table;
        EngineAssembly.Step now = bench.now;
        Target over = hands.over();
        for (int place = 0; place < now.places(); place++) {
            Box p = bench.plate(place);
            Need need = table.need(place);
            boolean on = over != null && over.place() == place || hands.aim() == place;
            Paint.round(c, p, 5, on ? 0xFF4A515B : 0xFF363C45);
            Paint.outline(c, p, 5, need == Need.NOTHING ? 1 : c.pixel(), need == Need.NOTHING ? Paint.GOOD : 0xFF6A727D);
            float size = Math.min(32, p.w() - 16);
            ItemStack part = table.partAt(place);
            float lift = hands.act == Act.PULL && hands.place == place ? -48 * hands.push.progress() : 0;
            if (!part.isEmpty()) {
                c.icon(part, p.midX() - size / 2, p.midY() - size / 2 + lift, size);
            } else if (table.isFinished()) {
                Paint.rect(c, p.midX() - 5, p.midY() - 0.75f, 10, 1.5f, Paint.SOFT);
                Paint.rect(c, p.midX() - 0.75f, p.midY() - 5, 1.5f, 10, Paint.SOFT);
            }
            if (hands.act == Act.PUSH && hands.place == place) {
                c.icon(held, p.midX() - size / 2, p.midY() - size / 2 - 48 * (1 - hands.push.progress()), size);
            }
            for (int hole = 0; hole < now.fasteners() && table.isPartIn(place) && now.fastener().item() != null; hole++) {
                float torque = hands.torque(place, hole);
                float[] at = bench.hole(place, hole);
                if (torque >= 0 && at != null) {
                    float size0 = Bench.FLAT_BOLT * (1 + 0.12f * EngineScene.outside(torque, now.fastener()));
                    flat(EngineRendering.mesh(AeroEnginesClient.FASTENERS.get(now.fastener())), at[0], at[1], size0, 0.35f, 0.25f, -EngineScene.turned(torque, now.fastener()));
                }
            }
        }
        Tool tool = fasteningTool();
        if (tool != null && over != null && over.hole() >= 0) {
            float[] at = bench.hole(over.place(), over.hole());
            flat(AeroEnginesClient.hand("hand_" + tool.id()), at[0], at[1], SMALLEST, 0.35f, 0.25f, hands.act == Act.TOOL ? turned(tool, 0, now.fastener()) : resting(over));
        }
        above();
    }

    /** Something small, looked at from its head and a little from the side. */
    private void flat(EngineMesh mesh, float x, float y, float size, float pitch, float yaw, float turn) {
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 60);
        pose.last().pose().scale(1, -1, 0.15f);
        pose.mulPose(new Quaternionf().rotateX(pitch).rotateY(yaw).rotateZ(turn));
        pose.scale(size, size, size);
        draw(pose, mesh);
        g.flush();
        pose.popPose();
    }

    // ------------------------------------------------------------------ signs

    /** Where things go, and how far what the hand does has got. */
    void signs(int shown) {
        AssemblyTableBlockEntity table = bench.table;
        EngineAssembly.Step now = bench.now;
        Target over = hands.over();
        int aim = hands.aim(), next = bench.nextHole(shown, hands::torque);
        boolean quiet = hands.act == Act.TURN_ENGINE || hands.act == Act.MOVE_ENGINE;
        for (int place = 0; place < now.places(); place++) {
            Need need = table.need(place);
            if (!table.isPartIn(place)) {
                float[] at = bench.middle(place);
                boolean working = place == hands.place || place == aim || place == hands.laid;
                if (at != null && need != Need.NOTHING && !working && !(bench.isFlat() && table.isFinished())) {
                    boolean on = !quiet && over != null && over.place() == place;
                    if (bench.isCovered(place, -1) && !on && place != shown) {
                        Paint.disc(c, at[0], at[1], 2, 0x90C6CBD3);
                    } else {
                        Board.place(c, at[0], at[1], table.example(place), place == shown, on, time);
                    }
                }
                continue;
            }
            holes(place, need, place == shown ? next : -1, over);
        }
        if (aim >= 0) {
            guide(aim, hands.act == Act.PUSH ? hands.push.progress() : 0);
        }
        if (hands.act == Act.PULL && !bench.isFlat()) {
            Bench.Way way = hands.way;
            Board.guide(c, way.toX(), way.toY(), way.x(), way.y(), hands.push.progress(), hands.push.isStiff(), time);
        }
        if (hands.act == Act.PUSH && EngineScene.RINGS > 1 && held.is(ModRegistry.PISTON_RING.get())) {
            Bench.Way way = hands.way;
            for (int i = 0; i < EngineScene.RINGS; i++) {
                Paint.disc(c, way.x() + (i - 1) * 7, way.y() - 14, 2.5f, i < hands.push.done() ? Paint.GOOD : 0xFF4B515A);
            }
        }
        if (hands.laid >= 0) {
            float[] at = bench.face(hands.laid);
            float side = bench.side(hands.laid);
            Board.dial(c, at[0], at[1], Math.max(20, 0.7f * bench.reach(hands.laid)), bench.markAngle(hands.laid), side * hands.off);
        }
        for (int place = 0; place < now.places(); place++) {
            float[] at = hands.oiled(place) > 0 ? bench.middle(place) : null;
            if (at != null) {
                Board.progress(c, at[0], at[1], bench.reach(place), hands.oiled(place), "");
            }
        }
        for (Hands.Drop drop : hands.drops) {
            Paint.disc(c, drop.x, drop.y, 1.6f, Paint.fade(0xFFD08A22, 1 - drop.age));
        }
        turning(now.fastener());
    }

    private void holes(int place, Need need, int next, @Nullable Target over) {
        Fastener kind = bench.now.fastener();
        for (int hole = 0; hole < bench.now.fasteners(); hole++) {
            float[] at = bench.hole(place, hole);
            boolean mine = place == hands.place && hole == hands.hole;
            if (at == null || mine) {
                continue;
            }
            float t = hands.torque(place, hole), r = Mth.clamp(at[2] * 1.35f, 3, 40);
            boolean on = over != null && over.place() == place && over.hole() == hole;
            if (bench.isCovered(place, hole) && !on && hole != next) {
                if (t < kind.low) {
                    Paint.disc(c, at[0], at[1], 1.2f, t < 0 ? 0x70FFFFFF : 0x70FFC53D);
                }
            } else if (t < kind.low) {
                Board.hole(c, at[0], at[1], r, t < 0, hole == next, on, time);
            } else if (on) {
                Paint.ring(c, at[0], at[1], r - 0.8f, r + 0.6f, t <= kind.high ? Paint.GOOD : Paint.BAD);
            } else if (need != Need.NOTHING) {
                Paint.disc(c, at[0], at[1], Math.min(1.6f, r / 2), t <= kind.high ? Paint.GOOD : Paint.BAD);
            }
        }
    }

    private void guide(int place, float part) {
        Bench.Way way = bench.way(place);
        if (way == null) {
            return;
        }
        Board.guide(c, way.x(), way.y(), way.toX(), way.toY(), part, hands.act == Act.PUSH && hands.push.isStiff(), time);
        if (hands.act != Act.PUSH) {
            Board.hole(c, way.x(), way.y(), 8, false, true, way.begins(hands.x, hands.y), time);
        }
    }

    /** The gauge of a tool, or how far the fingers have turned a bolt. */
    private void turning(Fastener kind) {
        if (hands.act != Act.SPIN && hands.act != Act.TOOL) {
            return;
        }
        float[] at = bench.hole(hands.place, hands.hole);
        if (at == null) {
            return;
        }
        float r = Mth.clamp(at[2] * 1.6f, 9, 46), torque = hands.torque(hands.place, hands.hole);
        if (hands.act == Act.SPIN) {
            Board.progress(c, at[0], at[1], r, torque / Fastener.HAND, "");
        } else {
            Board.gauge(c, at[0], at[1], Math.max(16, r), kind.low, kind.high, kind.breaks, torque, hands.gauge().getString());
        }
    }

    // ------------------------------------------------------------------ in the hand

    /** What is held, as large as it is on the engine, at the pointer. */
    void held() {
        if (held.isEmpty() || hands.act == Act.PUSH || hands.laid >= 0) {
            return;
        }
        above(); // or it would be behind what lies in the slots
        float x = hands.x, y = hands.y;
        if (!bench.layout.view().has(x, y) || bench.now == null) {
            icon(x, y, 16);
            return;
        }
        Target over = hands.over();
        boolean atHole = over != null && over.hole() >= 0;
        PoseStack pose = g.pose();
        if (held.getItem() instanceof ToolItem item) {
            if (item.tool == Tool.OIL_CAN) {
                flat(AeroEnginesClient.hand("hand_oil_can"), x, y, 5.5f, 0.15f, -0.3f, hands.act == Act.RUB ? 0.35f : 0.1f);
            } else if (!atHole) {
                flat(AeroEnginesClient.hand("hand_" + item.tool.id()), x, y, 5.5f, 0.6f, 0.3f, -0.7f);
            }
            above();
            return;
        }
        Fastener kind = bench.now.fastener();
        if (kind.item() != null && held.is(kind.item())) {
            if (!atHole || hands.act != Act.SPIN && hands.torque(over.place(), over.hole()) >= 0 || bench.isFlat() && hands.act != Act.SPIN) {
                float size = bench.isFlat() ? Bench.FLAT_BOLT : Math.max(SMALLEST, bench.scene.row().size() * bench.camera.zoom());
                flat(EngineRendering.mesh(AeroEnginesClient.FASTENERS.get(kind)), x, y, Math.min(size, 14), -0.9f, 0.5f, 0);
                above();
            }
            count(x, y);
            return;
        }
        int aim = hands.aim();
        EngineParts.Fit fit = aim < 0 || bench.isFlat() ? null : bench.scene.fit(aim);
        if (fit == null) {
            icon(x, y, 24);
            return;
        }
        boolean part = bench.table.need(aim) == Need.PART;
        Vector3f middle = part || held.is(ModRegistry.PISTON_RING.get()) ? fit.centre() : fit.at(fit.along());
        pose.pushPose();
        look(pose, x, y);
        pose.translate(-middle.x, -middle.y, -middle.z);
        if (part) {
            bench.scene.coming(pose, solid(), LIGHT, aim, PartItem.material(held), 255);
        } else {
            // the nearest of the rings lies on the hand
            bench.scene.under(pose, solid(), LIGHT, false, aim, held, held.is(ModRegistry.PISTON_RING.get()) ? 1e-4f : 0, 0.7f, 0);
        }
        g.flush();
        pose.popPose();
        above();
        count(x, y);
    }

    private void icon(float x, float y, float size) {
        c.icon(held, x - size / 2, y - size / 2, size);
        g.pose().pushPose();
        g.pose().translate(x - 8, y - 8, 0);
        g.renderItemDecorations(Minecraft.getInstance().font, held, 0, 0, "");
        g.pose().popPose();
        above();
        count(x, y);
    }

    private void count(float x, float y) {
        if (held.getCount() > 1) {
            String text = String.valueOf(held.getCount());
            Paint.toRight(c, text, x + 9.5f, y + 9.5f, Board.BODY, true, 0xE0000000);
            Paint.toRight(c, text, x + 9, y + 9, Board.BODY, true, Paint.TEXT);
        }
    }
}
