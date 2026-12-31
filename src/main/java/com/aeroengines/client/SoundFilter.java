package com.aeroengines.client;

import com.mojang.blaze3d.audio.Channel;
import com.mojang.logging.LogUtils;
import java.lang.reflect.Field;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import net.neoforged.fml.ModList;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.EXTEfx;

/**
 * Takes the high tones out of a sound that is playing, with OpenAL's own filter: Minecraft itself can only make sounds quieter.
 * Where that does not work, or another mod does it for every sound, everything is as it was without.
 */
final class SoundFilter {
    /** Mods that filter all sounds themselves. */
    private static final String[] OTHERS = {"sound_physics_remastered", "soundphysics"};

    private static Field engine, channels, source;
    private static boolean works = true;

    // ---- used by the sound thread only ----
    private static long context;
    private static int filter;

    static {
        try {
            engine = open(SoundManager.class, "soundEngine");
            channels = open(SoundEngine.class, "instanceToChannel");
            source = open(Channel.class, "source");
            for (String other : OTHERS) {
                works &= !ModList.get().isLoaded(other);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
        }
    }

    private SoundFilter() {
    }

    private static Field open(Class<?> in, String name) throws ReflectiveOperationException {
        Field field = in.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static void fail(Exception e) {
        works = false;
        LogUtils.getLogger().warn("Engine sounds can't be filtered", e);
    }

    /** @param high what is left of the tones above some 5 kHz, 0..1 */
    static void apply(SoundInstance sound, float high) {
        if (!works) {
            return;
        }
        try {
            Map<?, ?> playing = (Map<?, ?>) channels.get(engine.get(Minecraft.getInstance().getSoundManager()));
            if (playing.get(sound) instanceof ChannelAccess.ChannelHandle handle) {
                handle.execute(channel -> set(channel, high));
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
        }
    }

    private static void set(Channel channel, float high) {
        try {
            if (works && prepare()) {
                EXTEfx.alFilterf(filter, EXTEfx.AL_LOWPASS_GAINHF, high);
                AL10.alSourcei(source.getInt(channel), EXTEfx.AL_DIRECT_FILTER, filter); // the source keeps a copy
                if (AL10.alGetError() != AL10.AL_NO_ERROR) {
                    works = false;
                }
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
        }
    }

    /** A new sound device needs a new filter. */
    private static boolean prepare() {
        long now = ALC10.alcGetCurrentContext();
        if (now == 0) {
            return false;
        }
        if (now != context) {
            context = now;
            filter = 0;
            if (ALC10.alcIsExtensionPresent(ALC10.alcGetContextsDevice(now), "ALC_EXT_EFX")) {
                filter = EXTEfx.alGenFilters();
                EXTEfx.alFilteri(filter, EXTEfx.AL_FILTER_TYPE, EXTEfx.AL_FILTER_LOWPASS);
                EXTEfx.alFilterf(filter, EXTEfx.AL_LOWPASS_GAIN, 1);
            }
        }
        return filter != 0;
    }
}
