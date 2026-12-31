package com.aeroengines.sim;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Where the stick of a gear lever can stand on its plate: x to the right and y away from the driver, in blocks from the
 * middle. A manual has its H, an automatic its line, and a sequential one springs back to the middle.
 */
public final class GearGate {
    /** @param lever where the lever of the gearbox stands then */
    public record Spot(int lever, String name, double x, double y) {
    }

    /** A slot in the plate, from one place to another. */
    public record Slot(double x0, double y0, double x1, double y1) {
    }

    private static final double COLUMN = 0.13, ROW = 0.17, LINE = 0.095;
    /** How far a sequential lever is pushed or pulled. */
    public static final double PUSH = 0.12;
    /** How far from the middle of a place a click still finds it. */
    private static final double ROOM = 0.10;

    public final List<Spot> spots;
    public final List<Slot> slots;
    private final GearboxSpec spec;

    private GearGate(GearboxSpec spec) {
        this.spec = spec;
        List<Spot> places = new ArrayList<>();
        List<Slot> cuts = new ArrayList<>();
        switch (spec.kind) {
            case MANUAL -> {
                // 1 3 5
                // 2 4 R
                for (int gear = 1; gear <= 5; gear++) {
                    places.add(new Spot(gear, String.valueOf(gear), ((gear - 1) / 2 - 1) * COLUMN, gear % 2 == 1 ? ROW : -ROW));
                }
                places.add(new Spot(GearboxSim.REVERSE, "R", COLUMN, -ROW));
                places.add(new Spot(GearboxSim.NEUTRAL, "N", 0, 0));
                cuts.add(new Slot(-COLUMN, 0, COLUMN, 0));
                for (int column = -1; column <= 1; column++) {
                    cuts.add(new Slot(column * COLUMN, -ROW, column * COLUMN, ROW));
                }
            }
            case AUTOMATIC, CVT -> {
                for (int lever = spec.leverFrom(); lever <= spec.leverTo(); lever++) {
                    places.add(new Spot(lever, spec.leverName(lever), 0, -lever * LINE));
                }
                cuts.add(new Slot(0, spec.leverTo() * -LINE, 0, spec.leverFrom() * -LINE));
            }
            case SEQUENTIAL -> cuts.add(new Slot(0, -PUSH, 0, PUSH));
            default -> {
            }
        }
        spots = List.copyOf(places);
        slots = List.copyOf(cuts);
    }

    private static final Map<GearboxSpec, GearGate> ALL = new ConcurrentHashMap<>();

    public static GearGate of(GearboxSpec spec) {
        return ALL.computeIfAbsent(spec, GearGate::new);
    }

    /** Where a click on the plate moves the lever to; null if it is on nothing. */
    public Integer pick(double x, double y, int lever) {
        if (spec.kind == GearboxSpec.Kind.SEQUENTIAL) {
            return Math.abs(x) > 0.2 || Math.abs(y) < 0.03 ? null : lever + (y > 0 ? 1 : -1);
        }
        Spot best = null;
        double least = ROOM;
        for (Spot spot : spots) {
            double off = Math.hypot(spot.x - x, spot.y - y);
            if (off < least) {
                least = off;
                best = spot;
            }
        }
        return best == null ? null : best.lever;
    }

    /** Where the stick stands. */
    public double[] stick(int lever) {
        for (Spot spot : spots) {
            if (spot.lever == lever) {
                return new double[]{spot.x, spot.y};
            }
        }
        return new double[2];
    }
}
