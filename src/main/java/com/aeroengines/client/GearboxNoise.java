package com.aeroengines.client;

import com.aeroengines.ClientConfig;
import com.aeroengines.ModRegistry;
import com.aeroengines.block.Surroundings;
import com.aeroengines.gearbox.GearboxBlock;
import com.aeroengines.gearbox.GearboxBlockEntity;
import com.aeroengines.sim.GearVoice;
import com.aeroengines.sim.Hearing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The whine of the teeth of a gearbox: higher the faster they turn, louder the harder they are pressed together. */
public final class GearboxNoise {
    /** The sound engine drops loops that are out of range, so ask again only now and then [ticks]. */
    private static final int RETRY = 10, LOOK_FOR_WALLS = 10;

    private final GearboxBlockEntity be;
    private final Hearing hearing = new Hearing();
    private double distance, walls, volume, pitch = 1;
    private Vec3 at = Vec3.ZERO;
    private Playing playing;
    private int age, asked = -RETRY;

    public GearboxNoise(GearboxBlockEntity be) {
        this.be = be;
    }

    /** Once a tick. */
    public void tick() {
        age++;
        double input = Math.abs(be.speedOf(GearboxBlock.input(be.getBlockState()))), output = Math.abs(be.speedOf(GearboxBlock.output(be.getBlockState())));
        volume = GearVoice.volume(be.spec, input, be.sim.torque(), be.sim.condition);
        if (volume <= 0 && playing == null) {
            return;
        }
        pitch = GearVoice.pitch(be.spec, input, output);
        Vec3 centre = Vec3.atCenterOf(be.getBlockPos()), ear = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        at = Surroundings.toWorld(be.getLevel(), centre);
        distance = ear.distanceTo(at);
        boolean real = ClientConfig.HEARING.get();
        hearing.moved(real ? distance : 0);
        if (!real || distance > 64) {
            walls = 0;
        } else if (age % LOOK_FOR_WALLS == 0) {
            walls = ClientEngine.walls(be.getLevel(), centre, Surroundings.fromWorld(be.getLevel(), centre, ear))
                + (at.distanceToSqr(centre) > 1 ? ClientEngine.walls(be.getLevel(), at, ear) : 0);
        }
        if (playing != null && (playing.isStopped() || !Minecraft.getInstance().getSoundManager().isActive(playing))) {
            playing = null;
        }
        if (playing == null && wanted() > 0.012 && age - asked >= RETRY) {
            asked = age;
            playing = new Playing();
            Minecraft.getInstance().getSoundManager().play(playing);
        }
    }

    private double wanted() {
        return volume * Hearing.through(walls);
    }

    private final class Playing extends AbstractTickableSoundInstance {
        private int silent;
        private float filtered = 1;

        Playing() {
            super(ModRegistry.sound(GearVoice.sound(be.spec)), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            looping = true;
            delay = 0;
            volume = 0;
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
            float high = (float) (ClientConfig.HEARING.get() ? Hearing.high(distance, walls) : 1);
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
            x = at.x;
            y = at.y;
            z = at.z;
            volume += 0.3f * ((float) Mth.clamp(wanted(), 0, 1) - volume);
            // the shafts change their speed in steps, the teeth do not
            float to = (float) Mth.clamp(GearboxNoise.this.pitch * hearing.doppler(), 0.5, 2);
            pitch = volume < 0.01f ? to : pitch + 0.3f * (to - pitch);
        }
    }
}
