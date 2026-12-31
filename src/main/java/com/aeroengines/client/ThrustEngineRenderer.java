package com.aeroengines.client;

import com.aeroengines.block.EngineGeometry;
import com.aeroengines.block.Exhaust;
import com.aeroengines.block.ThrustEngineBlockEntity;
import com.aeroengines.sim.EngineSpec;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.phys.AABB;

/** The turning fan, the afterburner flame with its shock diamonds, and the rocket plume. */
public class ThrustEngineRenderer extends SafeBlockEntityRenderer<ThrustEngineBlockEntity> {
    public ThrustEngineRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    protected void renderSafe(ThrustEngineBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        EngineSpec spec = be.core().spec;
        ClientEngine engine = be.core().client();
        MountRenderer.draw(be.core(), be.facing(), pose, buffers, light);
        pose.pushPose();
        pose.translate(0.5f, 0.5f, 0.5f);
        pose.mulPose(EngineRendering.turnTo(be.facing()));

        boolean whole = EngineGeometry.of(spec).drawnWhole();
        if (whole || engine.isLoose()) {
            EngineRendering.shake(engine, pose, partialTick);
        }
        EngineRendering.body(be, be.core(), pose, buffers, light, whole || engine.isLoose());

        ModelResourceLocation rotor = AeroEnginesClient.ROTORS.get(spec.id);
        if (rotor != null) {
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(engine.rotor(partialTick)));
            pose.translate(-0.5f, -0.5f, -0.5f);
            EngineRendering.model(rotor, be, pose, buffers, light);
            pose.popPose();
        }

        float thrust = engine.thrust(partialTick);
        float boost = engine.boost(partialTick);
        // flicker, the same for everyone looking at the same moment
        float time = (be.getLevel().getGameTime() % 24000) + partialTick;
        float flicker = 1 + 0.05f * (float) Math.sin(time * 2.7) + 0.04f * (float) Math.sin(time * 4.3 + 1);
        pose.translate(0, 0, EngineGeometry.of(spec).rear() - 0.5);
        switch (spec.family) {
            case ROCKET, SOLID -> {
                if (thrust > 0.02f) {
                    rocketPlume(spec, pose, buffers, thrust, flicker, (float) be.core().conditions.pressure);
                }
            }
            case JET -> {
                if (spec.afterburner && boost > 0.02f) {
                    boolean flat = spec == EngineSpec.FIGHTER;
                    if (flat) {
                        // its nozzle is a slot, twice as wide as it is high
                        pose.scale(1.35f, 0.62f, 1);
                    }
                    afterburner(pose, buffers, flat ? 0.36f : 0.19f, boost, flicker);
                }
            }
            case PULSEJET -> {
                if (thrust > 0.02f) {
                    // 45 puffs a second, faster than the picture changes: every frame catches another moment of one
                    pulse(pose, buffers, Math.min(1, thrust), 0.5f + 0.5f * (float) Math.sin(time * 13.1f));
                }
            }
            case RAMJET -> {
                if (be.core().sim.isLit()) {
                    burner(pose, buffers, Math.min(1, 0.35f + thrust), flicker);
                }
            }
            case ION -> {
                if (thrust > 0.02f) {
                    plasma(pose, buffers, Math.min(1, thrust), flicker);
                }
            }
            case PISTON, TURBOSHAFT, ELECTRIC -> {
            }
        }
        pose.popPose();
    }

    /** An orange puff at the end of the tailpipe, growing and going out. */
    private static void pulse(PoseStack pose, MultiBufferSource buffers, float a, float phase) {
        VertexConsumer out = buffers.getBuffer(GlowRenderType.GLOW);
        float r = 0.17f, length = 0.35f + 1.1f * phase;
        EngineRendering.glow(pose, out, r, -0.7f, EngineRendering.argb(0.5 * a, 0xFF7A30), r, 0, EngineRendering.argb(0.45 * a, 0xFF8A3A));
        EngineRendering.glow(pose, out, r, 0, EngineRendering.argb((0.35 + 0.3 * phase) * a, 0xFF8A3A), r * (0.5f + 0.4f * phase), length, EngineRendering.argb(0, 0xFF5018));
        EngineRendering.glow(pose, out, r * 0.6f, -0.3f, EngineRendering.argb(0.5 * a, 0xFFD9A0), r * 0.25f, length * 0.6f, EngineRendering.argb(0, 0xFF9040));
    }

    /** Rings of flame behind the gutters of a ramjet, blue where they are held and yellow further back. */
    private static void burner(PoseStack pose, MultiBufferSource buffers, float a, float flicker) {
        VertexConsumer out = buffers.getBuffer(GlowRenderType.GLOW);
        float length = 2.2f * a * flicker;
        for (float r : new float[]{0.36f, 0.20f}) {
            EngineRendering.glow(pose, out, r, -1.6f, EngineRendering.argb(0.35 * a, 0x6A8CFF), r * 1.05f, -0.6f, EngineRendering.argb(0.45 * a, 0xFFB468));
            EngineRendering.glow(pose, out, r * 1.05f, -0.6f, EngineRendering.argb(0.45 * a, 0xFFB468), r * 0.5f, length, EngineRendering.argb(0, 0xFF6A28));
        }
    }

    /** Three rings of xenon plasma, one inside the other, and the cathode in the middle. It hardly flickers. */
    private static void plasma(PoseStack pose, MultiBufferSource buffers, float a, float flicker) {
        VertexConsumer out = buffers.getBuffer(GlowRenderType.GLOW);
        float steady = 1 + (flicker - 1) * 0.2f;
        for (float r : new float[]{0.345f, 0.235f, 0.125f}) {
            EngineRendering.glow(pose, out, r, -0.05f, EngineRendering.argb(0.55 * a, 0xB8D4FF), r, 0.10f, EngineRendering.argb(0.40 * a, 0x7FA8FF));
            EngineRendering.glow(pose, out, r, 0.10f, EngineRendering.argb(0.40 * a, 0x7FA8FF), r * 0.8f, 1.5f * a * steady, EngineRendering.argb(0, 0x4A60FF));
        }
        EngineRendering.glow(pose, out, 0.03f, -0.02f, EngineRendering.argb(0.9 * a, 0xF0F4FF), 0.01f, 0.35f * steady, EngineRendering.argb(0, 0x90B0FF));
    }

    private static void afterburner(PoseStack pose, MultiBufferSource buffers, float r, float boost, float flicker) {
        VertexConsumer out = buffers.getBuffer(GlowRenderType.GLOW);
        float size = r / 0.19f, length = (1.1f + 2.4f * boost) * flicker * size;
        EngineRendering.glow(pose, out, r, -0.35f, EngineRendering.argb(0.55 * boost, 0xFFB070), r * 0.95f, 0.1f, EngineRendering.argb(0.5 * boost, 0xFF9A50));
        EngineRendering.glow(pose, out, r * 0.95f, 0.1f, EngineRendering.argb(0.5 * boost, 0xFF9A50), r * 0.35f, length, EngineRendering.argb(0, 0xFF5A20));
        EngineRendering.glow(pose, out, r * 0.6f, -0.2f, EngineRendering.argb(0.6 * boost, 0xC8D8FF), r * 0.15f, length * 0.7f, EngineRendering.argb(0, 0x6080FF));
        diamonds(pose, out, r * 0.55f, 0.34f * size, 5, 0.55f * boost, 0xFFE8C8);
    }

    /**
     * How a rocket's exhaust looks: kerosene burns yellow, because of the soot in it; hydrogen leaves a pale violet jet one
     * can almost look through; a solid motor is the brightest.
     *
     * @param radius  of the nozzle's opening [m]
     * @param opacity of the whole flame
     * @param dark    length of the dim stretch right behind the nozzle [m]
     */
    private record Plume(float radius, float opacity, float dark, int hot, int middle, int edge, float diamonds) {
        static Plume of(EngineSpec spec) {
            float radius = spec == EngineSpec.HEAVY_ROCKET ? 1.72f : spec == EngineSpec.LARGE_HYDROGEN_ROCKET ? 1.12f
                : spec == EngineSpec.LARGE_ROCKET ? 0.46f : spec == EngineSpec.HYDROGEN_ROCKET ? 0.40f : spec == EngineSpec.SOLID ? 0.075f : 0.12f;
            if (spec.fuel == EngineSpec.Fuel.HYDROGEN) {
                return new Plume(radius, 0.42f, 0, 0xE8ECFF, 0x9DB0FF, 0x6A78E8, 1.6f);
            }
            if (spec.family == EngineSpec.Family.SOLID) {
                return new Plume(radius, 1.1f, 0, 0xFFFFF4, 0xFFE9B0, 0xFFB050, 0.4f);
            }
            // the F-1 cools its nozzle with the cold, sooty exhaust of its turbine, so its flame begins dark
            return new Plume(radius, 1, spec == EngineSpec.HEAVY_ROCKET ? 2.2f : 0, 0xFFF6E0, 0xFFB458, 0xFF6A20, 1);
        }
    }

    private static void rocketPlume(EngineSpec spec, PoseStack pose, MultiBufferSource buffers, float thrust, float flicker, float pressure) {
        VertexConsumer out = buffers.getBuffer(GlowRenderType.GLOW);
        Plume plume = Plume.of(spec);
        float r = plume.radius, z = plume.dark;
        float length = (float) Exhaust.length(spec, thrust, 0) * 0.6f * flicker;
        // with less air around it the plume spreads out
        float spread = 1.1f + 2.5f * Math.max(0, 1 - pressure);
        float a = Math.min(1, thrust) * plume.opacity;
        if (z > 0) {
            EngineRendering.glow(pose, out, r * 0.95f, -0.2f, EngineRendering.argb(0.10 * a, 0xA04818), r * 1.02f, z, EngineRendering.argb(0.75 * a, plume.middle));
            EngineRendering.glow(pose, out, r * 0.45f, z - 1.6f, EngineRendering.argb(0, plume.middle), r * 0.6f, z - 0.1f, EngineRendering.argb(0.9 * a, plume.hot));
        }
        // it goes on where the dim stretch ends, or starts inside the nozzle
        EngineRendering.glow(pose, out, z > 0 ? r * 1.02f : r * 0.9f, z > 0 ? z : -0.15f, EngineRendering.argb(0.75 * a, plume.middle), r * spread, z + length * 0.25f, EngineRendering.argb(0.55 * a, plume.middle));
        EngineRendering.glow(pose, out, r * spread, z + length * 0.25f, EngineRendering.argb(0.55 * a, plume.middle), r * spread * 0.7f, z + length, EngineRendering.argb(0, plume.edge));
        EngineRendering.glow(pose, out, r * 0.6f, z - 0.1f, EngineRendering.argb(0.9 * a, plume.hot), r * 0.35f, z + length * 0.6f, EngineRendering.argb(0, plume.middle));
        if (z == 0) {
            diamonds(pose, out, r * 0.5f, r * (r > 0.3f ? 2.06f : 2.33f), 4, 0.5f * Math.min(1, thrust) * plume.diamonds * Math.min(1, pressure), plume.hot);
        }
    }

    /** Bright knots where the exhaust is squeezed again and again by the air around it. */
    private static void diamonds(PoseStack pose, VertexConsumer out, float radius, float spacing, int count, float alpha, int rgb) {
        for (int i = 0; i < count; i++) {
            float fade = 1 - i / (float) count;
            float z = spacing * (i + 0.6f), r = radius * (0.6f + 0.4f * fade);
            int edge = EngineRendering.argb(alpha * fade * 0.15, rgb), middle = EngineRendering.argb(alpha * fade, rgb);
            EngineRendering.glow(pose, out, r, z - spacing * 0.36f, edge, 0.01f, z, middle);
            EngineRendering.glow(pose, out, 0.01f, z, middle, r, z + spacing * 0.36f, edge);
        }
    }

    @Override
    public boolean shouldRenderOffScreen(ThrustEngineBlockEntity be) {
        return be.core().spec == EngineSpec.LARGE_ROCKET || EngineGeometry.of(be.core().spec).drawnWhole();
    }

    @Override
    public int getViewDistance() {
        return 192;
    }

    @Override
    public AABB getRenderBoundingBox(ThrustEngineBlockEntity be) {
        double reach = EngineGeometry.of(be.core().spec).rear() + Exhaust.length(be.core().spec, 1, 1) * 0.7;
        return new AABB(be.getBlockPos()).inflate(Math.max(2, reach));
    }
}
