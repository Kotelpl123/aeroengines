package com.aeroengines.sim;

import java.util.List;

/**
 * What a real engine can do. Everything is in real-world units and at sea level (15 °C, 1 atm); the game scaling
 * (thrust and fuel multipliers, stress units per kilowatt) is applied later, in the block entities.
 *
 * <p>This package has no Minecraft classes in it, so the engine model is tested with plain JUnit.</p>
 */
public final class EngineSpec {
    public enum Family {
        /** Drives a shaft; needs warming up and cooling air. */
        PISTON,
        /** A gas turbine that drives a shaft. */
        TURBOSHAFT,
        /** A gas turbine that pushes. */
        JET,
        /** Carries its own oxygen. */
        ROCKET,
        /** Turns a shaft with current from a battery, and gives current back when something else turns the shaft. */
        ELECTRIC,
        /** Burns its fuel in puffs, 45 a second, behind a wall of spring shutters. */
        PULSEJET,
        /** A tube with a flame in it: the speed it flies at is its only compressor. */
        RAMJET,
        /** Once lit it burns until there is nothing left of its charge. */
        SOLID,
        /** Throws out xenon ions; far too weak for anything but a near vacuum. */
        ION;

        public boolean drivesShaft() {
            return this == PISTON || this == TURBOSHAFT || this == ELECTRIC;
        }

        public boolean breathesAir() {
            return hasIntake() || this == PISTON || this == TURBOSHAFT;
        }

        /** Takes its air in through an opening at the front that must not be covered. */
        public boolean hasIntake() {
            return this == JET || this == PULSEJET || this == RAMJET;
        }

        /** Runs on current, not on something that burns. */
        public boolean usesCurrent() {
            return this == ELECTRIC || this == ION;
        }

        /** Loaded by hand with something that is used up: a propellant grain or a bottle of xenon. */
        public boolean usesCharge() {
            return this == SOLID || this == ION;
        }

        /** Has a starter motor or, as a rocket, an igniter, with a limited store of energy. */
        public boolean usesStarter() {
            return this == PISTON || this == TURBOSHAFT || this == JET || this == PULSEJET || this == ROCKET;
        }
    }

    public enum Fuel {
        AVGAS(0.72), KEROSENE(0.80), HYDROGEN(0.0708),
        /** No tank: runs on current or on a charge. */
        NONE(1);

        /** kg per litre (1 mB in the game is 1 litre: a bucket is a cubic metre). */
        public final double density;

        Fuel(double density) {
            this.density = density;
        }
    }

    public enum Cooling {
        AIR, LIQUID, GAS_PATH
    }

    public static final double LOX_DENSITY = 1.14;
    /** Share of the current that a motor turns into work, and of the work that it turns back into current. */
    public static final double MOTOR_EFFICIENCY = 0.93;
    public static final double HP_PER_KW = 1.34102, METRIC_HP_PER_KW = 1.35962;

    // ---- pistons ----

    /** Lycoming O-320: four air-cooled cylinders, 160 hp at 2700 rpm. */
    public static final EngineSpec BOXER = new EngineSpec("boxer_engine", "Lycoming O-320", Family.PISTON, Fuel.AVGAS)
        .mass(122).power(112, 119).rpm(2700, 256, 0.24)
        .start(0.07, 1.5, 1.0).spool(0.7, 0.9)
        .fuel(38 / 3600.0, 41 / 3600.0, 0.18)
        .temps(Cooling.AIR, 190, 200, 235, 260, 60)
        .altitude(1.0, 1.0)
        .tanks(1000, 0)
        .oil(7.5, 0.5, 5.2, 82).wetSump().carburettor().turns(1.2);

    /** Wright R-1820 Cyclone 9: nine cylinders round one crank, 1200 hp for take-off. */
    public static final EngineSpec RADIAL = new EngineSpec("radial_engine", "Wright R-1820 Cyclone", Family.PISTON, Fuel.AVGAS)
        .mass(595).power(746, 895).rpm(2500, 140, 0.24)
        .start(0.06, 3.0, 1.5).spool(1.1, 1.4)
        .fuel(238 / 3600.0, 327 / 3600.0, 0.14)
        .temps(Cooling.AIR, 205, 226, 232, 260, 75)
        .altitude(0.75, 1.0)
        .tanks(2000, 0)
        .oil(45, 5.0, 4.8, 75).carburettor().supercharged(1.55).turns(6);

    /** Packard V-1650-7 (Merlin): liquid-cooled V12 with a two-stage supercharger, 1490 hp, 1720 hp in an emergency. */
    public static final EngineSpec V12 = new EngineSpec("v12_engine", "Packard V-1650-7 Merlin", Family.PISTON, Fuel.AVGAS)
        .mass(778).power(1111, 1283).rpm(3000, 144, 0.22)
        .start(0.06, 2.0, 1.2).spool(0.9, 1.2)
        .fuel(408 / 3600.0, 500 / 3600.0, 0.12)
        .temps(Cooling.LIQUID, 100, 115, 110, 121, 70)
        .altitude(0.42, 1.0)
        .tanks(2000, 1000)
        .oil(45, 5.5, 5.2, 80).supercharged(2.05).turns(3);

    /** Le Rhône 9C: the crankshaft is bolted to the aircraft and the nine cylinders turn with the propeller. */
    public static final EngineSpec ROTARY = new EngineSpec("rotary_engine", "Le Rhône 9C", Family.PISTON, Fuel.AVGAS)
        .mass(155).power(60, 68.6).rpm(1300, 128, 0.45)
        .start(0.10, 1.2, 0.8).spool(0.8, 1.0)
        .fuel(21 / 3600.0, 25 / 3600.0, 0.30)
        .temps(Cooling.AIR, 175, 190, 215, 245, 60).coolsItself()
        .altitude(1.0, 1.0)
        .tanks(1000, 0)
        .oil(24, 6.0, 1.4, 60).carburettor().turns(9.5);

    /** De Havilland Gipsy Major 1: four cylinders in line, hanging upside down under the crankshaft. */
    public static final EngineSpec INLINE = new EngineSpec("inline_engine", "de Havilland Gipsy Major", Family.PISTON, Fuel.AVGAS)
        .mass(136).power(91, 108).rpm(2100, 208, 0.28)
        .start(0.08, 1.5, 1.0).spool(0.7, 0.9)
        .fuel(21.3 / 3600.0, 30 / 3600.0, 0.18)
        .temps(Cooling.AIR, 185, 204, 225, 250, 60)
        .altitude(1.0, 1.0)
        .tanks(1000, 0)
        .oil(9, 1.2, 3.0, 75).carburettor().turns(1.6);

    /** Junkers Jumo 205E: a two-stroke diesel with two pistons in each of its six cylinders. */
    public static final EngineSpec DIESEL = new EngineSpec("diesel_engine", "Junkers Jumo 205E", Family.PISTON, Fuel.KEROSENE)
        .mass(570).power(412, 515).rpm(2250, 144, 0.26)
        .start(0.10, 2.5, 1.0).spool(1.2, 1.3)
        .fuel(412 * 0.231 / 3600, 515 * 0.245 / 3600, 0.10)
        .temps(Cooling.LIQUID, 85, 98, 95, 110, 90)
        .altitude(0.95, 1.0)
        .tanks(2000, 1000)
        .oil(35, 3.0, 4.0, 78).supercharged(1.45).turns(3.5);

    /** Austro Engine AE50R: one three-cornered rotor of 294 cm³ that turns at 7750 rpm. */
    public static final EngineSpec WANKEL = new EngineSpec("wankel_engine", "Austro Engine AE50R", Family.PISTON, Fuel.AVGAS)
        .mass(27.8).power(37.3, 41).rpm(7750, 240, 0.30)
        .start(0.06, 1.2, 0.7).spool(0.5, 0.6)
        .fuel(13 / 3600.0, 14.5 / 3600.0, 0.22)
        .temps(Cooling.LIQUID, 88, 98, 100, 115, 40)
        .altitude(1.0, 1.0)
        .tanks(1000, 500)
        .oil(3, 0.4, 4.0, 85).carburettor().turns(0.05);

    /** Pratt & Whitney R-4360 Wasp Major: 28 cylinders in four stars, each turned a little against the one before. */
    public static final EngineSpec LARGE_RADIAL = new EngineSpec("large_radial_engine", "P&W R-4360 Wasp Major", Family.PISTON, Fuel.AVGAS)
        .mass(1755).power(1975, 2610).rpm(2700, 100, 0.24)
        .start(0.05, 4.0, 2.0).spool(1.4, 1.8)
        .fuel(630 / 3600.0, 953 / 3600.0, 0.13)
        .temps(Cooling.AIR, 205, 228, 232, 260, 85)
        .altitude(0.75, 1.0)
        .tanks(4000, 0)
        .oil(110, 14, 5.5, 80).supercharged(2.0).turns(14);

    // ---- electric ----

    /** Pipistrel E-811: the first electric aircraft engine with a type certificate. Full power for 90 seconds only. */
    public static final EngineSpec ELECTRIC = new EngineSpec("electric_engine", "Pipistrel E-811", Family.ELECTRIC, Fuel.NONE)
        .mass(22.9).power(49.2, 57.6).rpm(2350, 236, 0.10)
        .start(0.02, 0.2, 0.3).spool(0.35, 0.35)
        .temps(Cooling.LIQUID, 80, 118, 100, 110, 60)
        .altitude(0.0, 0.0)
        .tanks(0, 500).buffer(20_000);

    // ---- turbines that drive a shaft ----

    /** Pratt & Whitney Canada PT6A-34: 750 shp from 150 kg. */
    public static final EngineSpec TURBOPROP = new EngineSpec("turboprop_engine", "PT6A-34", Family.TURBOSHAFT, Fuel.KEROSENE)
        .mass(150).power(522, 559).rpm(37500, 220, 0.52)
        .start(0.16, 3.0, 7.0).spool(1.6, 2.0)
        .fuel(190 / 3600.0, 202 / 3600.0, 0.32)
        .temps(Cooling.GAS_PATH, 725, 780, 740, 790, 2.0).turbine(560, 960)
        .altitude(0.85, 0.9)
        .tanks(2000, 0)
        .oil(9, 0.15, 6.2, 75).turns(0.06);

    /** General Electric T700-GE-701C: the helicopter turboshaft, 1890 shp. */
    public static final EngineSpec TURBOSHAFT = new EngineSpec("turboshaft_engine", "GE T700-701C", Family.TURBOSHAFT, Fuel.KEROSENE)
        .mass(152).power(1239, 1409).rpm(44700, 256, 0.62)
        .start(0.20, 3.5, 9.0).spool(1.3, 1.6)
        .fuel(355 / 3600.0, 394 / 3600.0, 0.30)
        .temps(Cooling.GAS_PATH, 805, 880, 851, 903, 1.8).turbine(580, 850)
        .altitude(0.90, 0.95)
        .tanks(3000, 0)
        .oil(7, 0.15, 4.1, 85).turns(0.045);

    // ---- jets ----

    /** General Electric J85-GE-21A: a small turbojet with an afterburner. */
    public static final EngineSpec TURBOJET = new EngineSpec("turbojet_engine", "GE J85-21", Family.JET, Fuel.KEROSENE)
        .mass(310).thrust(15.6, 22.2, 0.05).rpm(16600, 0, 0.48).exhaust(660)
        .start(0.12, 3.0, 6.0).spool(1.4, 1.8)
        .fuel(0.546, 1.33, 0.18).afterburner()
        .temps(Cooling.GAS_PATH, 640, 672, 660, 710, 1.6).turbine(430, 820)
        .altitude(1.0, 0.9)
        .tanks(4000, 0)
        .oil(5, 0.4, 2.8, 85).turns(0.55);

    /** CFM International CFM56-3B: a high-bypass airliner turbofan. */
    public static final EngineSpec TURBOFAN = new EngineSpec("turbofan_engine", "CFM56-3B", Family.JET, Fuel.KEROSENE)
        .mass(1966).thrust(90, 98.3, 0.06).rpm(14460, 0, 0.60).exhaust(325)
        .start(0.22, 6.0, 12.0).spool(2.6, 3.0)
        .fuel(0.95, 1.05, 0.11)
        .temps(Cooling.GAS_PATH, 845, 905, 895, 930, 2.5).turbine(480, 725)
        .altitude(1.0, 0.8)
        .tanks(4000, 0)
        .oil(20, 0.4, 3.5, 90).turns(12);

    /** Pratt & Whitney F119: the F-22's engine, with a flat nozzle. */
    public static final EngineSpec FIGHTER = new EngineSpec("fighter_turbofan_engine", "P&W F119-PW-100", Family.JET, Fuel.KEROSENE)
        .mass(2270).thrust(116, 156, 0.05).rpm(15000, 0, 0.58).exhaust(950)
        .start(0.18, 4.0, 8.0).spool(1.5, 1.9)
        .fuel(2.63, 8.4, 0.10).afterburner()
        .temps(Cooling.GAS_PATH, 870, 930, 900, 980, 1.8).turbine(480, 800)
        .altitude(1.0, 0.85)
        .tanks(8000, 0)
        .oil(18, 0.5, 4.1, 95).turns(9);

    /** General Electric GE90-115B: the Boeing 777's engine, with a fan as wide as an airliner's cabin. */
    public static final EngineSpec LARGE_TURBOFAN = new EngineSpec("large_turbofan_engine", "GE90-115B", Family.JET, Fuel.KEROSENE)
        .mass(8762).thrust(490, 513.9, 0.05).rpm(9332, 0, 0.62).exhaust(278)
        .start(0.20, 6.2, 16.0).spool(3.2, 3.6)
        .fuel(490 * 0.0079, 513.9 * 0.0081, 0.10)
        .temps(Cooling.GAS_PATH, 960, 1055, 1050, 1090, 3).turbine(480, 720)
        .altitude(1.0, 0.8)
        .tanks(8000, 0)
        .oil(27, 0.5, 4.1, 95).turns(210);

    /** Argus As 014: the V-1's pulsejet. Its shutters last about an hour. */
    public static final EngineSpec PULSEJET = new EngineSpec("pulsejet_engine", "Argus As 014", Family.PULSEJET, Fuel.AVGAS)
        .mass(170).thrust(2.2, 3.53, 0).rpm(45 * 60, 0, 0.55).flies(0, 208)
        .start(0.35, 0.8, 0.4).spool(0.25, 0.2)
        .fuel(0.21, 0.21, 1)
        .temps(Cooling.GAS_PATH, 750, 750, 950, 1100, 4)
        .altitude(1.0, 1.0)
        .tanks(4000, 0).lasts(3600);

    /** The ramjet of the Leduc 0.10. Below 60 m/s there is no fire in it. */
    public static final EngineSpec RAMJET = new EngineSpec("ramjet_engine", "Leduc 0.10", Family.RAMJET, Fuel.KEROSENE)
        .mass(800).thrust(15.7, 15.7, 0).rpm(0, 0, 0.35).flies(60, 222)
        .start(0.2, 0.4, 0.5).spool(0.4, 0.3)
        .fuel(2.45, 2.45, 1)
        .temps(Cooling.GAS_PATH, 700, 700, 950, 1100, 4)
        .altitude(1.0, 1.0)
        .tanks(4000, 0);

    // ---- rockets ----

    /**
     * Aerojet 15KS-1000: the bottles that helped heavy aircraft off the ground, 1000 pounds for 15 seconds.
     * The case weighs 27 kg; the 35 kg of propellant follow from the impulse.
     */
    public static final EngineSpec SOLID = new EngineSpec("solid_rocket_engine", "Aerojet 15KS-1000 JATO", Family.SOLID, Fuel.NONE)
        .mass(27).thrust(4.45, 4.45, 0).vacuum(4.9).rpm(0, 0, 0.98)
        .start(0.3, 0.1, 0.1).spool(0.05, 0.1)
        .temps(Cooling.GAS_PATH, 260, 260, 500, 600, 9)
        .tanks(0, 0).charge(15);

    /** Pratt & Whitney RL10A-5: the hydrogen engine of the DC-X, made to work at sea level and to throttle to 30%. */
    public static final EngineSpec HYDROGEN_ROCKET = new EngineSpec("hydrogen_rocket_engine", "RL10A-5", Family.ROCKET, Fuel.HYDROGEN)
        .mass(160).thrust(54.8, 54.8, 0).vacuum(64.7).rpm(36000, 0, 0.41)
        .start(0.3, 0.8, 0.8).spool(0.35, 0.25)
        .rocketFuel(17.69, 6.0)
        .temps(Cooling.GAS_PATH, 320, 320, 600, 700, 3)
        .tanks(8000, 4000);

    /** Rocketdyne RS-25 at 109%: the Space Shuttle's main engine. */
    public static final EngineSpec LARGE_HYDROGEN_ROCKET = new EngineSpec("large_hydrogen_rocket_engine", "RS-25", Family.ROCKET, Fuel.HYDROGEN)
        .mass(3177).thrust(1860, 1860, 0).vacuum(2279).rpm(35360, 0, 0.70)
        .start(0.4, 1.5, 1.5).spool(0.5, 0.35)
        .rocketFuel(514.5, 6.03)
        .temps(Cooling.GAS_PATH, 480, 480, 700, 800, 3)
        .tanks(64000, 32000);

    /** Rocketdyne F-1: five of them lifted the Saturn V. It is either off or at full thrust. */
    public static final EngineSpec HEAVY_ROCKET = new EngineSpec("heavy_rocket_engine", "Rocketdyne F-1", Family.ROCKET, Fuel.KEROSENE)
        .mass(8400).thrust(6770, 6770, 0).vacuum(7770).rpm(5500, 0, 1.0)
        .start(0.3, 1.5, 2.0).spool(0.5, 0.35)
        .rocketFuel(2577, 2.27)
        .temps(Cooling.GAS_PATH, 520, 520, 700, 800, 4)
        .tanks(64000, 96000);

    /** The X3 of the University of Michigan and NASA: three rings of xenon plasma, 102 kW for 5.4 newtons. */
    public static final EngineSpec ION = new EngineSpec("ion_engine", "X3 Hall thruster", Family.ION, Fuel.NONE)
        .mass(95).thrust(0.0054, 0.0054, 0).power(102, 102).rpm(0, 0, 0.20)
        .start(0.05, 5.0, 2.0).spool(0.8, 0.4)
        .temps(Cooling.GAS_PATH, 480, 480, 600, 700, 40)
        .tanks(0, 0).buffer(60_000).charge(3600);

    /** Rocket Lab Rutherford: a small engine with electric pumps. */
    public static final EngineSpec SMALL_ROCKET = new EngineSpec("small_rocket_engine", "Rutherford", Family.ROCKET, Fuel.KEROSENE)
        .mass(35).thrust(24.9, 24.9, 0).vacuum(27.6).rpm(40000, 0, 0.60)
        .start(0.5, 0.5, 0.5).spool(0.25, 0.2)
        .rocketFuel(8.16, 2.6)
        .temps(Cooling.GAS_PATH, 430, 430, 700, 800, 3)
        .tanks(4000, 4000);

    /** SpaceX Merlin 1D: 845 kN at sea level from 470 kg. */
    public static final EngineSpec LARGE_ROCKET = new EngineSpec("large_rocket_engine", "Merlin 1D", Family.ROCKET, Fuel.KEROSENE)
        .mass(790).thrust(845, 845, 0).vacuum(914).rpm(36000, 0, 0.57)
        .start(0.5, 1.2, 0.8).spool(0.35, 0.25)
        .rocketFuel(305.5, 2.34)
        .temps(Cooling.GAS_PATH, 480, 480, 700, 800, 3)
        .tanks(16000, 16000);

    public static final List<EngineSpec> ALL = List.of(
        BOXER, INLINE, WANKEL, ROTARY, RADIAL, LARGE_RADIAL, V12, DIESEL, ELECTRIC,
        TURBOPROP, TURBOSHAFT,
        TURBOJET, FIGHTER, TURBOFAN, LARGE_TURBOFAN, PULSEJET, RAMJET,
        SOLID, SMALL_ROCKET, LARGE_ROCKET, HEAVY_ROCKET, HYDROGEN_ROCKET, LARGE_HYDROGEN_ROCKET, ION);

    public final String id;
    /** The real engine it is modelled on. */
    public final String model;
    public final Family family;
    public final Fuel fuel;

    /**
     * The real mass, except where a smaller engine would then be heavier than a clearly bigger one: those are made to
     * follow their size (electric, rotary, turboshaft, ramjet, ion, hydrogen and large rocket). The solid one is empty.
     */
    public double massKg;
    /** Shaft power that can be held for good, and the short-time maximum (lever at 15) [kW]. */
    public double powerKw, maxPowerKw;
    /** Thrust that can be held for good, and the maximum (lever at 15: take-off or afterburner) [kN]. */
    public double thrustKn, maxThrustKn;
    public double idleThrust;
    public double vacuumThrustKn;
    /** Thrust divided by the air it moves [m/s]: how fast the engine can fly before its thrust fades. */
    public double exhaustVelocity;
    public boolean afterburner;
    /** Real speed at 100% (crankshaft, gas generator or turbopump) [rpm]. */
    public double realRpm;
    /** Speed of the output shaft in the game at 100%: a tenth of the real propeller speed, Create's 256 at most. */
    public double shaftRpm;
    public double idle;
    /** Speed at which it lights, seconds the starter needs to reach it, and seconds from there to idle. */
    public double lightOff, crankSeconds, runUpSeconds;
    public double tauUp, tauDown;
    /** Fuel burnt at full continuous power and with the lever at 15 [kg/s]; idle as a fraction of the former. */
    public double fuelKgS, maxFuelKgS, idleFuel;
    public double oxidizerKgS;
    public Cooling cooling = Cooling.GAS_PATH;
    /** Settled temperature in flight at full continuous power and with the lever at 15 [°C]. */
    public double tempCont, tempMax;
    /** Hotter than this wears the engine; hotter than the red line destroys it [°C]. */
    public double limitCont, limitMax;
    public double thermalTau;
    public double tempIdle, tempStart;
    /** Down to this air pressure [atm] the engine keeps its full power. */
    public double criticalPressure = 1;
    public double altitudeExponent = 1;
    public int fuelTankMb, secondTankMb;
    /** Share of the cooling that is left when standing still, from the propeller's own wash. */
    public double staticCooling = 0.72;
    /** Slowest speed at which it burns, and the speed at which it gives its greatest thrust [m/s]. */
    public double minSpeed, designSpeed;
    /** Running time after which it is worn out [s]; 0 for engines that last. */
    public double lifeSeconds;
    /** Energy it can store for itself [FE]. */
    public int bufferFe;
    /** How long a propellant grain or a bottle of xenon lasts at full thrust [s]. */
    public double chargeSeconds;

    /** The engine as it comes out of the catalogue: itself, unless this is a {@link #tuned} one. */
    public final EngineSpec base;
    /** How fast it wears compared with an ordinary one, and how much of the starter battery it uses. */
    public double wearFactor = 1, starterFactor = 1;
    /** How loud it is. */
    public double noise = 1;
    /** Oil tank [l], what it burns of it at full power [l/h], and the usual pressure [bar] and temperature [°C]. 0: needs none. */
    public double oilLitres, oilLitresPerHour, oilBar, oilTemp;
    /** Keeps its oil in the bottom of the crankcase, where it stays only the right way up. */
    public boolean wetSump;
    /** Mixes its petrol in a carburettor with a float, which ices up, and runs dry upside down. */
    public boolean carburettor;
    /** Runs on sparks from plugs that can foul; has an electronic ignition, which keeps them clean for longer. */
    public boolean sparkPlugs, cleanIgnition;
    /** Has a filter in front of its intake. */
    public boolean filtered;
    /** Pressure in its intake pipe at full power [atm]. */
    public double manifold = 1;
    /** Moment of inertia of what turns in it, as if all of it went at its full speed [kg·m²]. */
    public double inertia;

    /** Has ceramic parts, which crack when it is pushed cold; has magnesium parts, which burn past the red line. */
    public boolean brittle, burns;

    private EngineSpec(String id, String model, Family family, Fuel fuel) {
        this.id = id;
        this.model = model;
        this.family = family;
        this.fuel = fuel;
        this.base = this;
        this.sparkPlugs = family == Family.PISTON && fuel == Fuel.AVGAS;
    }

    private EngineSpec(EngineSpec from) {
        id = from.id;
        model = from.model;
        family = from.family;
        fuel = from.fuel;
        base = from.base;
        massKg = from.massKg;
        powerKw = from.powerKw;
        maxPowerKw = from.maxPowerKw;
        thrustKn = from.thrustKn;
        maxThrustKn = from.maxThrustKn;
        idleThrust = from.idleThrust;
        vacuumThrustKn = from.vacuumThrustKn;
        exhaustVelocity = from.exhaustVelocity;
        afterburner = from.afterburner;
        realRpm = from.realRpm;
        shaftRpm = from.shaftRpm;
        idle = from.idle;
        lightOff = from.lightOff;
        crankSeconds = from.crankSeconds;
        runUpSeconds = from.runUpSeconds;
        tauUp = from.tauUp;
        tauDown = from.tauDown;
        fuelKgS = from.fuelKgS;
        maxFuelKgS = from.maxFuelKgS;
        idleFuel = from.idleFuel;
        oxidizerKgS = from.oxidizerKgS;
        cooling = from.cooling;
        tempCont = from.tempCont;
        tempMax = from.tempMax;
        limitCont = from.limitCont;
        limitMax = from.limitMax;
        thermalTau = from.thermalTau;
        tempIdle = from.tempIdle;
        tempStart = from.tempStart;
        criticalPressure = from.criticalPressure;
        altitudeExponent = from.altitudeExponent;
        fuelTankMb = from.fuelTankMb;
        secondTankMb = from.secondTankMb;
        staticCooling = from.staticCooling;
        minSpeed = from.minSpeed;
        designSpeed = from.designSpeed;
        lifeSeconds = from.lifeSeconds;
        bufferFe = from.bufferFe;
        chargeSeconds = from.chargeSeconds;
        oilLitres = from.oilLitres;
        oilLitresPerHour = from.oilLitresPerHour;
        oilBar = from.oilBar;
        oilTemp = from.oilTemp;
        wetSump = from.wetSump;
        carburettor = from.carburettor;
        sparkPlugs = from.sparkPlugs;
        manifold = from.manifold;
        inertia = from.inertia;
    }

    /** The same engine as somebody built it. Unlike one from the catalogue it has a service life. */
    public EngineSpec tuned(Tuning t) {
        EngineSpec s = new EngineSpec(base);
        double power = t.factor(Effect.POWER), boost = t.factor(Effect.BOOST), fuel = power * t.factor(Effect.FUEL);
        s.massKg *= t.factor(Effect.MASS);
        s.powerKw *= power;
        s.maxPowerKw = power * (base.powerKw + (base.maxPowerKw - base.powerKw) * boost);
        double sea = t.factor(Effect.SEA_LEVEL);
        s.thrustKn *= power * sea;
        s.maxThrustKn = power * sea * (base.thrustKn + (base.maxThrustKn - base.thrustKn) * boost);
        s.vacuumThrustKn *= power * t.factor(Effect.VACUUM);
        s.fuelKgS *= fuel;
        s.maxFuelKgS = fuel * (base.fuelKgS + (base.maxFuelKgS - base.fuelKgS) * boost);
        s.oxidizerKgS *= fuel;
        s.idleFuel = Math.min(1, base.idleFuel * t.factor(Effect.IDLE_FUEL));
        double heat = t.factor(Effect.HEAT), limit = t.factor(Effect.LIMIT);
        s.tempCont = warmer(base.tempCont, heat);
        s.tempMax = warmer(base.tempMax, heat);
        s.tempIdle = base.tempIdle == 0 ? 0 : warmer(base.tempIdle, heat);
        s.tempStart = base.tempStart == 0 ? 0 : warmer(base.tempStart, heat);
        s.limitCont = warmer(base.limitCont, limit);
        s.limitMax = warmer(base.limitMax, limit);
        s.thermalTau *= t.factor(Effect.WARM_UP);
        s.tauUp *= t.factor(Effect.SPOOL);
        s.tauDown *= t.factor(Effect.SPOOL);
        s.crankSeconds *= t.factor(Effect.START);
        s.runUpSeconds *= t.factor(Effect.START);
        s.starterFactor = t.factor(Effect.STARTER);
        s.criticalPressure /= t.factor(Effect.ALTITUDE);
        s.bufferFe = (int) Math.round(base.bufferFe * t.factor(Effect.BUFFER));
        s.chargeSeconds *= t.factor(Effect.CHARGE);
        s.wearFactor = t.factor(Effect.WEAR);
        s.noise = t.factor(Effect.NOISE);
        s.lifeSeconds = base.serviceSeconds();
        s.brittle = t.brittle;
        s.burns = t.burns;
        s.filtered = t.filtered;
        s.cleanIgnition = t.cleanIgnition;
        return s;
    }

    private static double warmer(double celsius, double factor) {
        return 15 + (celsius - 15) * factor;
    }

    /** Running time after which an engine somebody built wants an overhaul [s]. */
    public double serviceSeconds() {
        return lifeSeconds > 0 ? lifeSeconds : 3600 * switch (family) {
            case PISTON -> 20;
            case TURBOSHAFT, JET -> 30;
            case ELECTRIC -> 60;
            case ION -> 100;
            case RAMJET -> 5;
            case ROCKET, PULSEJET -> 1;
            case SOLID -> 0;
        };
    }

    private EngineSpec mass(double kg) {
        massKg = kg;
        return this;
    }

    private EngineSpec power(double continuous, double max) {
        powerKw = continuous;
        maxPowerKw = max;
        return this;
    }

    private EngineSpec thrust(double continuous, double max, double idleFraction) {
        thrustKn = continuous;
        maxThrustKn = max;
        vacuumThrustKn = max;
        idleThrust = idleFraction;
        return this;
    }

    private EngineSpec vacuum(double kn) {
        vacuumThrustKn = kn;
        return this;
    }

    private EngineSpec exhaust(double velocity) {
        exhaustVelocity = velocity;
        return this;
    }

    private EngineSpec afterburner() {
        afterburner = true;
        return this;
    }

    private EngineSpec rpm(double real, double shaft, double idleFraction) {
        realRpm = real;
        shaftRpm = shaft;
        idle = idleFraction;
        return this;
    }

    private EngineSpec start(double lightOffFraction, double crank, double runUp) {
        lightOff = lightOffFraction;
        crankSeconds = crank;
        runUpSeconds = runUp;
        return this;
    }

    private EngineSpec spool(double up, double down) {
        tauUp = up;
        tauDown = down;
        return this;
    }

    private EngineSpec fuel(double continuous, double max, double idleFraction) {
        fuelKgS = continuous;
        maxFuelKgS = max;
        idleFuel = idleFraction;
        return this;
    }

    /** Splits the propellant flow by its mixture ratio (oxidizer to fuel, by mass). */
    private EngineSpec rocketFuel(double totalKgS, double mixtureRatio) {
        fuelKgS = maxFuelKgS = totalKgS / (1 + mixtureRatio);
        oxidizerKgS = totalKgS - fuelKgS;
        return this;
    }

    private EngineSpec temps(Cooling how, double continuous, double max, double continuousLimit, double redLine, double tau) {
        cooling = how;
        tempCont = continuous;
        tempMax = max;
        limitCont = continuousLimit;
        limitMax = redLine;
        thermalTau = tau;
        return this;
    }

    private EngineSpec turbine(double idleTemp, double startPeak) {
        tempIdle = idleTemp;
        tempStart = startPeak;
        return this;
    }

    private EngineSpec altitude(double critical, double exponent) {
        criticalPressure = critical;
        altitudeExponent = exponent;
        return this;
    }

    private EngineSpec tanks(int fuelMb, int secondMb) {
        fuelTankMb = fuelMb;
        secondTankMb = secondMb;
        return this;
    }

    /** The cylinders fly round by themselves and need no wind. */
    private EngineSpec coolsItself() {
        staticCooling = 1;
        return this;
    }

    private EngineSpec flies(double slowest, double best) {
        minSpeed = slowest;
        designSpeed = best;
        return this;
    }

    private EngineSpec lasts(double seconds) {
        lifeSeconds = seconds;
        return this;
    }

    private EngineSpec oil(double litres, double litresPerHour, double bar, double celsius) {
        oilLitres = litres;
        oilLitresPerHour = litresPerHour;
        oilBar = bar;
        oilTemp = celsius;
        return this;
    }

    private EngineSpec wetSump() {
        wetSump = true;
        return this;
    }

    private EngineSpec carburettor() {
        carburettor = true;
        return this;
    }

    private EngineSpec supercharged(double atm) {
        manifold = atm;
        return this;
    }

    private EngineSpec turns(double kgm2) {
        inertia = kgm2;
        return this;
    }

    private EngineSpec buffer(int fe) {
        bufferFe = fe;
        return this;
    }

    private EngineSpec charge(double seconds) {
        chargeSeconds = seconds;
        return this;
    }

    /** Pistons, the turboprop and the electric motor may stand against a firewall; the others blow out at the back. */
    public boolean exhaustAtTheBack() {
        return family != Family.PISTON && family != Family.ELECTRIC && base != TURBOPROP;
    }

    /** Whether pipes and mufflers can be joined to it: jets and rockets need their nozzles, and electric motors have none. */
    public boolean hasExhaustPipes() {
        return family == Family.PISTON || family == Family.TURBOSHAFT;
    }

    /** The last notch of the lever gives more than the engine can hold for good. */
    public boolean hasBoost() {
        return family == Family.JET || family.drivesShaft();
    }

    /** One of the big ones, for sounds and explosions. */
    public boolean isBig() {
        return base.massKg > 400 || base == TURBOJET;
    }

    public boolean usesOxidizer() {
        return family == Family.ROCKET;
    }

    /** Has bearings that need oil, and somewhere to pour it in. */
    public boolean usesOil() {
        return oilLitres > 0;
    }

    /** Has a compressor that can stall. */
    public boolean canSurge() {
        return family == Family.TURBOSHAFT || family == Family.JET;
    }

    public boolean usesCoolant() {
        return cooling == Cooling.LIQUID;
    }

    public static EngineSpec byId(String id) {
        for (EngineSpec spec : ALL) {
            if (spec.id.equals(id)) {
                return spec;
            }
        }
        throw new IllegalArgumentException("Unknown engine " + id);
    }

    @Override
    public String toString() {
        return id;
    }
}
