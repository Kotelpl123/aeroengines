package com.aeroengines.sim;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;

/**
 * One round instrument: what it shows, how its scale runs, and where the scale is green, yellow and red.
 *
 * @param key   what it measures, as in the language files
 * @param unit  printed on the dial
 * @param max   end of the scale; it begins at 0
 * @param step  from one number to the next
 * @param by    what the numbers on the dial are divided by
 */
public record Gauge(String key, String unit, double max, double step, double by, List<Band> bands, ToDoubleFunction<Source> value) {
    /** The needle goes from here over the top to the same place on the other side [degrees from straight up]. */
    public static final double SWEEP = 135;

    public enum Colour {GREEN, YELLOW, RED}

    /** A coloured arc along the scale. */
    public record Band(double from, double to, Colour colour) {
    }

    /** What the instruments are connected to. The levels are shares of a full tank. */
    public record Source(EngineSim sim, Conditions air, double fuel, double second, double energy) {
    }

    /** Where the needle points [degrees from straight up, clockwise]. A little past the end is as far as it goes. */
    public double angle(double shown) {
        return -SWEEP + 2 * SWEEP * Math.max(-0.02, Math.min(1.04, shown / max));
    }

    /** What is written at a number of the scale. */
    public String number(int i) {
        double v = i * step / by;
        return Math.abs(v - Math.rint(v)) < 1e-6 ? String.valueOf(Math.round(v)) : String.valueOf(Math.round(v * 100) / 100.0);
    }

    public int numbers() {
        return (int) Math.round(max / step);
    }

    // ------------------------------------------------------------------ the instruments of each engine

    /** Six for each engine, in two rows of three. */
    public static List<Gauge> of(EngineSpec spec) {
        List<Gauge> all = new ArrayList<>();
        double cruise = EngineSim.speedAt(spec, 14), most = EngineSim.speedAt(spec, 15), idle = EngineSim.speedAt(spec, 1);
        switch (spec.family) {
            case PISTON -> {
                double line = spec.manifold * 1.14;
                all.add(rpm(spec, idle, cruise, most));
                all.add(scale("manifold", "bar", spec.manifold * 1.25, 1, s -> s.sim.manifoldPressure(s.air.pressure),
                    new Band(0.4, spec.manifold, Colour.GREEN), new Band(spec.manifold, line, Colour.YELLOW), new Band(line, 99, Colour.RED)));
                all.add(oilPressure(spec));
                all.add(oilTemperature(spec));
                all.add(temperature(spec, spec.usesCoolant() ? "coolant" : "cylinders"));
                all.add(share("fuel", s -> s.fuel));
            }
            case TURBOSHAFT, JET -> {
                all.add(share("rotor", s -> s.sim.speed, 1.1, new Band(idle, cruise, Colour.GREEN), new Band(cruise, Math.max(most, 1) + 0.02, Colour.YELLOW),
                    new Band(Math.max(most, 1) + 0.02, 9, Colour.RED)));
                all.add(spec.family.drivesShaft() ? power(spec) : thrust(spec));
                all.add(oilPressure(spec));
                all.add(oilTemperature(spec));
                all.add(temperature(spec, "turbine"));
                all.add(share("fuel", s -> s.fuel));
            }
            case ELECTRIC -> {
                all.add(rpm(spec, 0, cruise, most));
                all.add(power(spec));
                all.add(scale("current", "A", spec.maxPowerKw * 1000 / VOLTS * 1.25, 1, s -> s.sim.electricKw * 1000 / VOLTS,
                    new Band(0, spec.powerKw * 1100 / VOLTS, Colour.GREEN), new Band(spec.powerKw * 1100 / VOLTS, spec.maxPowerKw * 1150 / VOLTS, Colour.YELLOW)));
                all.add(temperature(spec, "motor"));
                all.add(share("battery", s -> s.energy));
                all.add(share("condition", s -> s.sim.condition));
            }
            case PULSEJET, RAMJET -> {
                all.add(thrust(spec));
                all.add(scale("airspeed", "m/s", Math.max(spec.designSpeed, 100) * 1.4, 1, s -> Math.max(0, s.air.airspeed),
                    new Band(Math.max(1, spec.minSpeed), Math.max(spec.designSpeed, 100) * 1.2, Colour.GREEN)));
                all.add(temperature(spec, "chamber"));
                all.add(share("rotor", s -> s.sim.speed, 1.1));
                all.add(pressure());
                all.add(share("fuel", s -> s.fuel));
            }
            case ROCKET -> {
                all.add(share("chamber_pressure", s -> s.sim.isLit() ? s.sim.speed : 0, 1.2, new Band(0.35, 1.02, Colour.GREEN), new Band(1.08, 9, Colour.RED)));
                all.add(thrust(spec));
                all.add(temperature(spec, "chamber"));
                all.add(pressure());
                all.add(share("fuel", s -> s.fuel));
                all.add(share("oxidizer", s -> s.second));
            }
            case SOLID -> {
                all.add(thrust(spec));
                all.add(temperature(spec, "chamber"));
                all.add(share("propellant", s -> s.sim.charge));
                all.add(pressure());
            }
            case ION -> {
                all.add(thrust(spec));
                all.add(scale("power", "kW", spec.powerKw * 1.25, 1, s -> s.sim.electricKw, new Band(0, spec.powerKw * 1.05, Colour.GREEN)));
                all.add(temperature(spec, "chamber"));
                all.add(share("xenon", s -> s.sim.charge));
                all.add(share("battery", s -> s.energy));
                all.add(pressure());
            }
        }
        return all;
    }

    /** Of the batteries that electric engines run on. */
    private static final double VOLTS = 400;

    private static Gauge rpm(EngineSpec spec, double idle, double cruise, double most) {
        double n = spec.realRpm;
        return scale("rpm", "×100", n * most * 1.12, 100, s -> s.sim.speed * n, new Band(idle * n, cruise * n, Colour.GREEN),
            new Band(cruise * n, most * n * 1.01, Colour.YELLOW), new Band(most * n * 1.01, 1e9, Colour.RED));
    }

    private static Gauge power(EngineSpec spec) {
        return scale("power", "kW", spec.maxPowerKw * 1.15, 1, s -> s.sim.powerKw, new Band(0, spec.powerKw, Colour.GREEN),
            new Band(spec.powerKw, spec.maxPowerKw * 1.03, Colour.YELLOW), new Band(spec.maxPowerKw * 1.03, 1e9, Colour.RED));
    }

    private static Gauge thrust(EngineSpec spec) {
        double most = Math.max(spec.maxThrustKn, Math.max(spec.thrustKn, spec.vacuumThrustKn));
        boolean small = most < 1;
        double by = small ? 0.001 : 1;
        return scale("thrust", small ? "N" : "kN", most * 1.1, by, s -> s.sim.thrustKn, new Band(0, Math.max(spec.thrustKn, spec.vacuumThrustKn), Colour.GREEN),
            new Band(Math.max(spec.thrustKn, spec.vacuumThrustKn), most * 1.02, Colour.YELLOW));
    }

    private static Gauge oilPressure(EngineSpec spec) {
        double low = Oil.needed(spec, spec.idle);
        return scale("oil_pressure", "bar", spec.oilBar * 1.5, 1, s -> s.sim.oil.pressure, new Band(0, low, Colour.RED),
            new Band(Oil.needed(spec, 1), spec.oilBar * 1.2, Colour.GREEN), new Band(spec.oilBar * 1.3, 1e9, Colour.RED));
    }

    private static Gauge oilTemperature(EngineSpec spec) {
        return scale("oil_temperature", "°C", spec.oilTemp * 1.6, 1, s -> Math.max(0, s.sim.oil.temperature), new Band(EngineSim.WARM, spec.oilTemp * 1.2, Colour.GREEN),
            new Band(spec.oilTemp * 1.2, spec.oilTemp * 1.35, Colour.YELLOW), new Band(spec.oilTemp * 1.35, 1e9, Colour.RED));
    }

    private static Gauge temperature(EngineSpec spec, String key) {
        return scale(key, "°C", spec.limitMax * 1.2, spec.limitMax > 500 ? 100 : 1, s -> Math.max(0, s.sim.temperature),
            new Band(Math.min(EngineSim.WARM, spec.limitCont * 0.5), spec.limitCont, Colour.GREEN), new Band(spec.limitCont, spec.limitMax, Colour.YELLOW), new Band(spec.limitMax, 1e9, Colour.RED));
    }

    private static Gauge pressure() {
        return scale("outside", "bar", 1.2, 1, s -> s.air.pressure);
    }

    /** From empty to full, in percent. */
    private static Gauge share(String key, ToDoubleFunction<Source> value) {
        return share(key, value, 1, new Band(0, 0.1, Colour.RED), new Band(0.1, 0.2, Colour.YELLOW));
    }

    private static Gauge share(String key, ToDoubleFunction<Source> value, double most, Band... bands) {
        return cut(key, "%", 0.2 * Math.ceil(most / 0.2 - 1e-9), 0.2, 0.01, value, bands);
    }

    /** With a scale of round numbers, five to eight of them. */
    private static Gauge scale(String key, String unit, double most, double by, ToDoubleFunction<Source> value, Band... bands) {
        double step = Math.pow(10, Math.floor(Math.log10(most / 4)));
        for (double times : new double[]{5, 2.5, 2, 1}) {
            if (most / (step * times) >= 4) {
                step *= times;
                break;
            }
        }
        // hundreds are written as hundreds only where whole numbers come out
        double shown = by == 100 && step < 100 ? 1 : by;
        String name = by == 100 && !unit.startsWith("×") && shown == 100 ? unit + " ×100" : by == 100 && shown == 1 && unit.startsWith("×") ? "" : unit;
        return cut(key, name, step * Math.ceil(most / step - 1e-9), step, shown, value, bands);
    }

    private static Gauge cut(String key, String unit, double max, double step, double by, ToDoubleFunction<Source> value, Band... bands) {
        List<Band> on = new ArrayList<>();
        for (Band band : bands) {
            double from = Math.max(0, band.from), to = Math.min(max, band.to);
            if (to > from) {
                on.add(new Band(from, to, band.colour));
            }
        }
        return new Gauge(key, unit, max, step, by, List.copyOf(on), value);
    }

    // ------------------------------------------------------------------ warning lights

    public enum Light {
        FIRE(true), OIL(true), HOT(true), ENGINE(false);

        /** Red for what has to be seen to at once, amber for the rest. */
        public final boolean red;

        Light(boolean red) {
            this.red = red;
        }

        public boolean isOn(EngineSim sim) {
            EngineSpec spec = sim.spec;
            return switch (this) {
                case FIRE -> sim.fire > 0;
                case OIL -> spec.usesOil() && (sim.isLit() && sim.oil.isLow(spec, sim.speed) || sim.oil.level < Oil.LOW);
                case HOT -> sim.temperature > spec.limitMax;
                case ENGINE -> sim.phase == EngineSim.Phase.FAILED || sim.condition < 0.25 || sim.isLit() && (sim.running.ice > 0.3 || sim.running.roughness > 0.3)
                    || sim.surge > 0;
            };
        }
    }
}
