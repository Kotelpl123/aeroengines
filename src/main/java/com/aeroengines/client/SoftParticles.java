package com.aeroengines.client;

import com.aeroengines.AeroEngines;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureManager;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;

/**
 * Clouds whose edges fade away. The game's own particles are cut off where they are thin, which gives thin smoke a hard
 * edge, and one hides those behind it.
 */
final class SoftParticles implements ParticleRenderType {
    static final ParticleRenderType SHEET = new SoftParticles();
    @Nullable
    private static ShaderInstance soft;

    private SoftParticles() {
    }

    static void register(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), AeroEngines.id("soft_particle"), DefaultVertexFormat.PARTICLE), shader -> soft = shader);
        } catch (IOException e) {
            soft = null; // they are drawn like all others then
            LogUtils.getLogger().error("No shader for soft smoke", e);
        }
    }

    /** A shader pack puts its own shaders in place of the game's, and only knows those: then clouds are drawn with them. */
    @Nullable
    private static ShaderInstance shader() {
        ShaderInstance usual = GameRenderer.getParticleShader();
        return soft == null || usual != null && usual.getClass() != ShaderInstance.class ? usual : soft;
    }

    @Override
    public BufferBuilder begin(Tesselator tesselator, TextureManager textures) {
        RenderSystem.setShader(SoftParticles::shader);
        RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        return tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
    }

    @Override
    public String toString() {
        return "AEROENGINES_SOFT";
    }
}
