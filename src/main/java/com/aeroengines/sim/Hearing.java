package com.aeroengines.sim;

/** How an engine sounds from where one stands: near or far, before or behind it, through a wall, coming or going. */
public final class Hearing {
    /** [m/s] */
    public static final double SPEED_OF_SOUND = 343;
    /** Air swallows the high tones on the way: this far away a third of them is left [m]. */
    private static final double DULL = 75;

    /** How fast the engine moves away from the ear, smoothed [m/s]. */
    private double receding;
    private double distance = Double.NaN;

    /** @param now how far away it is [m], once a tick */
    public void moved(double now) {
        double speed = (now - distance) * 20;
        distance = now;
        // somebody was put somewhere else, or has just come
        if (Double.isNaN(speed) || Math.abs(speed) > 250) {
            receding = 0;
            return;
        }
        receding += 0.25 * (speed - receding);
    }

    /** What the pitch is multiplied with: higher as it comes closer. */
    public double doppler() {
        return SPEED_OF_SOUND / Math.max(SPEED_OF_SOUND * 0.4, SPEED_OF_SOUND + receding);
    }

    /** What is left of the high tones after so many metres of air and so many blocks of wall. */
    public static double high(double metres, double walls) {
        return Math.max(0.01, Math.exp(-metres / DULL) * Math.pow(0.42, walls));
    }

    /** What is left of all of it behind so many blocks of wall. */
    public static double through(double walls) {
        return 1 / (1 + 0.4 * walls);
    }

    /**
     * Which way it sounds. The compressor sings out at the front, the jet roars to the back.
     *
     * @param sound the loop, as in {@link EngineVoice}
     * @param ahead 1 right in front of the engine, -1 right behind it
     */
    public static double facing(String sound, double ahead) {
        if (sound.endsWith("_whine") || sound.endsWith("_buzz")) {
            return 0.72 + 0.28 * ahead;
        }
        if (sound.endsWith("_roar") || sound.endsWith("_burner") || sound.endsWith("_low")) {
            return 0.80 - 0.20 * ahead;
        }
        return 1;
    }
}
