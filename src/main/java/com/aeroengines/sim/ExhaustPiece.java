package com.aeroengines.sim;

import java.util.Locale;

/** What an exhaust line is put together from, and what each piece does to the gas that goes through it. */
public enum ExhaustPiece {
    EXHAUST_TUBE(0.15, 0.99, 1, false, 14),
    /** Straight through, with wool round a pipe full of holes. */
    STRAIGHT_MUFFLER(0.8, 0.30, 1, false, 22),
    /** The gas has to turn back twice between three chambers. */
    CHAMBER_MUFFLER(3.0, 0.10, 0.9, true, 45),
    CATALYTIC_CONVERTER(1.6, 0.70, 0.10, true, 30),
    FLAME_DAMPER(0.9, 0.80, 1, true, 18),
    /** Gives heat to what stands on it. */
    EXHAUST_HEATER(1.5, 0.60, 1, true, 60),
    EXHAUST_TIP(0.02, 1.15, 1, false, 6),
    RAIN_FLAP(0.25, 0.95, 1, false, 9);

    /** What it costs to push the gas through; see {@link ExhaustFlow}. */
    public final double resistance;
    /** What is left of the noise, as the volume it is played at: a tenth is 20 decibels less. */
    public final double noise;
    /** What is left of the smoke, and of what is poisonous in it. */
    public final double smoke;
    /** No flame or spark gets through. */
    public final boolean stopsFlames;
    public final double massKg;

    ExhaustPiece(double resistance, double noise, double smoke, boolean stopsFlames, double massKg) {
        this.resistance = resistance;
        this.noise = noise;
        this.smoke = smoke;
        this.stopsFlames = stopsFlames;
        this.massKg = massKg;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
