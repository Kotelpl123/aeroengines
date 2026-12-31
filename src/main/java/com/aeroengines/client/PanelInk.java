package com.aeroengines.client;

import com.aeroengines.AeroEngines;
import com.aeroengines.sim.Lettering;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/** Letters and fine lines on instruments. They come from one picture that is kept in several sizes, so they stay whole from afar. */
final class PanelInk extends RenderType {
    private static final ResourceLocation PLACE = AeroEngines.id("panel_ink");
    private static final RenderType TYPE = create("aeroengines_panel_ink", DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP, VertexFormat.Mode.QUADS, 4096, false, false,
        CompositeState.builder()
            .setShaderState(RENDERTYPE_TEXT_SHADER)
            .setTextureState(new TextureStateShard(PLACE, true, true))
            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
            .setLightmapState(LIGHTMAP)
            .setWriteMaskState(COLOR_WRITE)
            .createCompositeState(false));
    /** Render thread only. */
    @Nullable
    private static Lettering.Sheet sheet;

    private PanelInk() {
        super("", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 0, false, false, () -> {
        }, () -> {
        });
    }

    private static VertexConsumer start(MultiBufferSource buffers) {
        if (sheet == null) {
            sheet = new Lettering.Sheet();
            Minecraft.getInstance().getTextureManager().register(PLACE, new Picture());
        }
        return buffers.getBuffer(TYPE);
    }

    /** With its middle here, 7 units high. */
    static void text(MultiBufferSource buffers, Matrix4f at, String text, float x, float y, float z, float unit, int argb, int light) {
        VertexConsumer out = start(buffers);
        float left = x - Lettering.width(text) / 2 * unit, foot = y - 3.5f * unit;
        for (Lettering.Placed letter : Lettering.lay(text)) {
            float[] p = sheet.place(letter.glyph());
            float x0 = left + (letter.x() + p[0]) * unit, x1 = left + (letter.x() + p[2]) * unit, y0 = foot + (letter.y() + p[1]) * unit, y1 = foot + (letter.y() + p[3]) * unit;
            out.addVertex(at, x0, y0, z).setColor(argb).setUv(p[4], p[5]).setLight(light);
            out.addVertex(at, x1, y0, z).setColor(argb).setUv(p[6], p[5]).setLight(light);
            out.addVertex(at, x1, y1, z).setColor(argb).setUv(p[6], p[7]).setLight(light);
            out.addVertex(at, x0, y1, z).setColor(argb).setUv(p[4], p[7]).setLight(light);
        }
    }

    /** From one point to another, as wide as this at each. */
    static void line(MultiBufferSource buffers, Matrix4f at, float z, int argb, int light, float x0, float y0, float x1, float y1, float w0, float w1) {
        VertexConsumer out = start(buffers);
        float[] u = Lettering.Sheet.line();
        float length = (float) Math.hypot(x1 - x0, y1 - y0), nx = (y1 - y0) / length * 1.5f, ny = -(x1 - x0) / length * 1.5f;
        out.addVertex(at, x0 + nx * w0, y0 + ny * w0, z).setColor(argb).setUv(u[1], u[2]).setLight(light);
        out.addVertex(at, x1 + nx * w1, y1 + ny * w1, z).setColor(argb).setUv(u[1], u[2]).setLight(light);
        out.addVertex(at, x1 - nx * w1, y1 - ny * w1, z).setColor(argb).setUv(u[0], u[2]).setLight(light);
        out.addVertex(at, x0 - nx * w0, y0 - ny * w0, z).setColor(argb).setUv(u[0], u[2]).setLight(light);
    }

    private static final class Picture extends AbstractTexture {
        @Override
        public void load(ResourceManager resources) {
            int size = Lettering.Sheet.SIZE;
            float[] level = new float[size * size];
            for (int i = 0; i < level.length; i++) {
                level[i] = sheet.pixels[i] & 255;
            }
            TextureUtil.prepareImage(getId(), Lettering.Sheet.HALVES, size, size);
            for (int n = 0; n <= Lettering.Sheet.HALVES; n++, size /= 2) {
                if (n > 0) {
                    level = half(level, size * 2);
                }
                try (NativeImage image = new NativeImage(size, size, false)) {
                    for (int y = 0; y < size; y++) {
                        for (int x = 0; x < size; x++) {
                            image.setPixelRGBA(x, y, Math.round(level[y * size + x]) << 24 | 0xFFFFFF);
                        }
                    }
                    image.upload(n, 0, 0, 0, 0, size, size, true, true, true, false);
                }
            }
        }

        private static float[] half(float[] from, int size) {
            int small = size / 2;
            float[] to = new float[small * small];
            for (int y = 0; y < small; y++) {
                for (int x = 0; x < small; x++) {
                    int i = 2 * y * size + 2 * x;
                    to[y * small + x] = (from[i] + from[i + 1] + from[i + size] + from[i + size + 1]) / 4;
                }
            }
            return to;
        }
    }
}
