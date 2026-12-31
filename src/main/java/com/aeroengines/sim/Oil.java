package com.aeroengines.sim;

/**
 * The oil of an engine: how much of it there is, how warm and how old, and whether it reaches the bearings. Cold oil is
 * thick and takes its time, hot oil is thin; with too little of it the pump sucks air. An engine runs for a few seconds
 * on the film that is left in its bearings, and then on bare metal.
 */
public final class Oil {
    /** Below this share of a full tank the pump begins to suck air. */
    public static final double LOW = 0.2;
    /** Below this it is time to top it up. */
    public static final double TOP_UP = 0.4;
    /** Running time after which the oil has to be changed [s], at the real rate of ageing: 25 hours. */
    private static final double CHANGE_AFTER = 25 * 3600;
    /** How long the bearings run on what sticks to them [s]. */
    private static final double FILM = 9;
    /** Pressure at which the relief valve opens, compared with the usual. */
    private static final double RELIEF = 1.35;

    /** 0 empty, 1 full. */
    public double level = 1;
    /** 0 fresh, 1 black: should have been changed. */
    public double age;
    /** [°C] */
    public double temperature = 15;
    /** What the gauge shows [bar]. */
    public double pressure;
    /** Oil between the metal, 1 when there is enough. */
    public double film = 1;

    /** Whether the needle is where it should be. */
    public boolean isLow(EngineSpec spec, double speed) {
        return pressure < needed(spec, speed);
    }

    /** Pressure that the bearings want at this speed [bar]. */
    public static double needed(EngineSpec spec, double speed) {
        return spec.oilBar * (0.10 + 0.32 * speed);
    }

    /** How thick it is compared with oil at its usual temperature. */
    public double thickness(EngineSpec spec) {
        double cold = EngineSim.clamp((spec.oilTemp - temperature) / 90, 0, 1);
        double hot = EngineSim.clamp((temperature - spec.oilTemp) / 60, 0, 1.2);
        return (1 + 1.4 * cold * cold) * (1 - 0.55 * hot);
    }

    /** Pours in fresh oil. @return what fitted in, of a full tank */
    public double pour(double share) {
        double in = Math.min(share, 1 - level);
        if (in > 0) {
            age = age * level / (level + in);
            level += in;
        }
        return in;
    }

    /** Lets some out. @return how much came, of a full tank */
    public double drain(double share) {
        double out = Math.min(share, level);
        level -= out;
        return out;
    }

    void tick(double dt, EngineSim sim, Conditions c) {
        EngineSpec spec = sim.spec;
        boolean lit = sim.isLit();
        double warm = EngineSim.clamp((sim.temperature - c.airTemp) / (spec.tempCont - 15), 0, 1.5);
        double target = lit ? c.airTemp + (spec.oilTemp - 15) * (0.25 + 0.75 * warm) * (1 + 0.35 * (1 - level)) : c.airTemp;
        double tau = lit ? 1.7 * Math.max(40, Math.min(spec.thermalTau, 90)) : 220;
        temperature += (target - temperature) * (1 - Math.exp(-dt / tau));

        if (!c.usesOil) {
            level = 1;
            age = 0;
        }
        double pickup = EngineSim.clamp(level / LOW, 0, 1);
        if (c.upsideDown && spec.wetSump) {
            pickup = 0; // it lies on the wrong side of the crankcase
        }
        double pump = Math.pow(EngineSim.clamp(sim.speed, 0, 1), 0.55);
        double thickness = thickness(spec);
        double wanted = Math.min(RELIEF, pump * thickness) * spec.oilBar * pickup * (1 - 0.15 * age) * (0.75 + 0.25 * Math.min(1, 2 * sim.condition));
        // thick oil creeps through the pipes
        double rise = wanted > pressure ? 0.9 * thickness * thickness * thickness : 0.5;
        pressure += (wanted - pressure) * (1 - Math.exp(-dt / rise));
        if (sim.speed <= 0 && pressure < 0.01) {
            pressure = 0;
        }

        if (!lit) {
            // what has run off comes back with the first turns of the starter
            film = level > 0 ? Math.min(1, film + dt / 20) : film;
            return;
        }
        double fed = EngineSim.clamp(pressure / needed(spec, sim.speed), 0, 1);
        film += fed >= 1 ? (1 - film) * (1 - Math.exp(-dt / 1.5)) : (fed - film) * (1 - Math.exp(-dt / FILM));
        if (c.usesOil) {
            // worn rings let it into the cylinders, and there it burns
            double worn = 1 + 3 * (1 - sim.condition) * (1 - sim.condition);
            level = Math.max(0, level - spec.oilLitresPerHour / 3600 / spec.oilLitres * c.oilScale * (0.3 + 0.7 * sim.speed) * worn * dt);
            age = Math.min(1, age + c.oilScale * dt / CHANGE_AFTER * (temperature > spec.oilTemp + 25 ? 2 : 1));
        }
    }

    /** What running without oil costs an engine [share of its life per second]. */
    double wear(double speed) {
        double bare = 1 - film;
        return bare < 0.15 ? 0 : (0.0035 + 0.022 * speed * speed) * bare;
    }
}
