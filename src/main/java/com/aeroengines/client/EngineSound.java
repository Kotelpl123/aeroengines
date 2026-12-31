package com.aeroengines.client;

import com.aeroengines.ClientConfig;
import com.aeroengines.ModRegistry;
import com.aeroengines.block.Surroundings;
import com.aeroengines.sim.EngineSpec;
import com.aeroengines.sim.EngineVoice;
import com.aeroengines.sim.Hearing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/**
 * One loop of an engine's sound, following what the engine does. Handles the "should it be playing" question for a loop that
 * can end (out of range, not needed at this speed) and start again; the sound itself is a new {@link Playing} each time.
 */
final class EngineSound {
    /** The sound engine drops loops that are out of range, so ask again only now and then [ticks]. */
    private static final int RETRY = 10;

    private final BlockEntity be;
    private final ClientEngine engine;
    private final EngineVoice.Loop loop;
    private final SoundEvent event;
    private Playing playing;
    private long asked = Long.MIN_VALUE / 2;

    private EngineSound(BlockEntity be, ClientEngine engine, EngineVoice.Loop loop) {
        this.be = be;
        this.engine = engine;
        this.loop = loop;
        event = ModRegistry.sound(loop.sound());
    }

    static EngineSound[] create(BlockEntity be, ClientEngine engine, EngineSpec spec) {
        return EngineVoice.of(spec).stream().map(loop -> new EngineSound(be, engine, loop)).toArray(EngineSound[]::new);
    }

    private double wanted() {
        return loop.volume().of(engine.voice) * engine.noise() * (1 - engine.missing) * Hearing.facing(loop.sound(), engine.ahead) * Hearing.through(engine.walls);
    }

    void startIfNeeded() {
        long now = be.getLevel().getGameTime();
        if (now - asked < RETRY || wanted() < 0.012 || playing != null && !playing.isStopped()
            && Minecraft.getInstance().getSoundManager().isActive(playing)) {
            return;
        }
        asked = now;
        playing = new Playing();
        Minecraft.getInstance().getSoundManager().play(playing);
    }

    private final class Playing extends AbstractTickableSoundInstance {
        private int silent;
        /** What its filter lets through of the high tones now. */
        private float filtered = 1;

        Playing() {
            super(event, SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            looping = true;
            volume = 0;
            delay = 0;
            follow();
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            if (be.isRemoved() || Minecraft.getInstance().level != be.getLevel()) {
                stop();
                return;
            }
            follow();
            float high = (float) (ClientConfig.HEARING.get() ? Hearing.high(engine.distance, engine.walls) : 1);
            if (Math.abs(high - filtered) > 0.03f * filtered) {
                filtered = high;
                SoundFilter.apply(this, high);
            }
            silent = volume <= 0.005f ? silent + 1 : 0;
            if (silent > 20) {
                stop();
            }
        }

        private void follow() {
            Vec3 at = Surroundings.toWorld(be.getLevel(), Vec3.atCenterOf(be.getBlockPos()));
            x = at.x;
            y = at.y;
            z = at.z;
            // a jump in loudness from one tick to the next would click
            volume += 0.4f * ((float) Mth.clamp(wanted(), 0, 1) - volume);
            pitch = (float) Mth.clamp(loop.pitch().of(engine.voice) * engine.hearing.doppler(), 0.5, 2);
        }
    }
}
