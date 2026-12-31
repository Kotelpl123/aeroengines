package com.aeroengines.sim;

/** The light of hot metal: a dark red that is only seen at night, then cherry, orange, yellow. */
public final class Incandescence {
    /** Below this nothing is seen even in the dark [°C]. */
    public static final double FIRST = 510;

    private Incandescence() {
    }

    /** How bright it is, 0..1. */
    public static double brightness(double celsius) {
        double t = Math.max(0, Math.min(1, (celsius - FIRST) / 520));
        return Math.pow(t, 1.1);
    }

    /**
     * How much of it the eye sees against the light that falls on the metal: hardly any in the sun, all of it at night,
     * most of it by lamplight.
     *
     * @param lamps light of blocks, 0..1
     * @param sky   how open to the sky the place is, 0..1
     * @param sun   how light the sky is now, 0..1
     */
    public static double seen(double lamps, double sky, double sun) {
        return 1 - 0.90 * Math.max(0, Math.min(1, Math.max(0.4 * lamps, sky * sun)));
    }

    /** Its colour, red in the highest byte. */
    public static int colour(double celsius) {
        double t = Math.max(0, celsius - FIRST);
        int green = (int) Math.min(255, 18 + 0.125 * t + 2.0e-5 * t * t), blue = (int) Math.min(255, Math.max(0, 0.00008 * (t - 400) * Math.abs(t - 400)));
        return 0xFF0000 | green << 8 | blue;
    }
}
