package com.aeroengines;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server config: serverconfig/aeroengines-server.toml in the world folder. */
public final class Config {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.DoubleValue THRUST_SCALE = B
        .comment("Thrust multiplier. The engines use real data in kN, but an aircraft made of blocks weighs about ten times",
            "what a real one of its size does (a plain block is a tonne). 10 keeps the thrust-to-weight ratio of the real",
            "aircraft; 1 is the true thrust.")
        .defineInRange("thrustScale", 10.0, 0.1, 1000.0);
    public static final ModConfigSpec.DoubleValue FUEL_SCALE = B
        .comment("Fuel consumption multiplier. 1 is the real consumption with a bucket as 1000 litres. The default matches",
            "thrustScale, so a kilonewton costs as much fuel as in reality.")
        .defineInRange("fuelScale", 10.0, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue SU_PER_KW = B
        .comment("Stress units for each kilowatt on the shaft of piston, turboprop, turboshaft and electric engines.")
        .defineInRange("stressUnitsPerKilowatt", 40.0, 0.1, 10000.0);
    public static final ModConfigSpec.DoubleValue FE_PER_KW = B
        .comment("Energy that a kilowatt costs an electric or ion engine [FE per tick]. 5 makes one FE ten joules.")
        .defineInRange("energyPerKilowatt", 5.0, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue ION_SCALE = B
        .comment("Extra thrust multiplier of the ion engine, on top of thrustScale. The real one pushes as hard as a sheet of",
            "paper weighs, which would take a craft hours to notice. 1 is the same scale as for the other engines.")
        .defineInRange("ionThrustScale", 100.0, 1.0, 100000.0);
    public static final ModConfigSpec.BooleanValue OVERHEATING = B
        .comment("Engines wear out and fail when they run too hot, or at high power while cold.")
        .define("overheatingAndWear", true);
    public static final ModConfigSpec.BooleanValue STARTER = B
        .comment("Starting uses up the starter battery (rockets: the igniter).")
        .define("starterBattery", true);
    public static final ModConfigSpec.BooleanValue DANGEROUS = B
        .comment("Jet and rocket exhaust burns and pushes creatures, jet intakes pull them in, and hot exhaust pipes burn those who touch them.")
        .define("dangerousExhaust", true);
    public static final ModConfigSpec.BooleanValue FUMES = B
        .comment("Exhaust gas of piston engines and turbines gathers in closed rooms: it makes dizzy, then poisons (but never kills).",
            "Lead it outside with exhaust pipes.")
        .define("exhaustFumes", true);
    public static final ModConfigSpec.DoubleValue FAILURE_EXPLOSION = B
        .comment("Explosion power when an engine is destroyed. 0: smoke and a bang only, no damage to blocks (TNT is 4).")
        .defineInRange("failureExplosion", 0.0, 0.0, 16.0);

    public static final ModConfigSpec.DoubleValue HAND_LIMIT = B
        .comment("Heaviest engine that hands can put down, pick up and take off the assembly table [kg]. Anything heavier needs an",
            "engine crane. A very large number: cranes are never needed.")
        .defineInRange("handLimitKg", 100.0, 0.0, 1000000.0);
    public static final ModConfigSpec.BooleanValue CREATIVE_CRANE = B
        .comment("In creative mode too, heavy engines need the crane.")
        .define("craneInCreative", true);
    public static final ModConfigSpec.BooleanValue WEIGHT_SLOWS = B
        .comment("Carrying engines makes walking slower, the more they weigh.")
        .define("carriedEnginesSlowDown", true);
    public static final ModConfigSpec.BooleanValue BOLTS = B
        .comment("Engines have to be bolted to a block, or to an engine stand that is bolted down itself. Others come off as soon as",
            "they run, the craft moves, or nothing is under them. Engines from older worlds count as bolted.")
        .define("enginesNeedBolts", true);

    public static final ModConfigSpec.BooleanValue OIL = B
        .comment("Piston engines and turbines need oil. They use it up and it gets old, as fast as fuelScale says; without it they seize.",
            "Engines from the assembly table come without any. Off: they are always full.")
        .define("engineOil", true);
    public static final ModConfigSpec.BooleanValue ICING = B
        .comment("Carburettors ice up in cold and wet air when the engine runs slowly, until it stops. Carburettor heat melts the ice.")
        .define("carburettorIcing", true);
    public static final ModConfigSpec.BooleanValue SURGES = B
        .comment("Jet compressors stall when the air comes in at an angle, or when a worn engine is throttled up at once.")
        .define("compressorStalls", true);
    public static final ModConfigSpec.BooleanValue SWALLOWING = B
        .comment("What jet intakes pull in goes through the engine and harms it: creatures and things that lie about.")
        .define("foreignObjectDamage", true);
    public static final ModConfigSpec.BooleanValue DUST = B
        .comment("Sand, dust and ash near the ground wear engines out faster. An air filter keeps most of it out.")
        .define("dustWear", true);
    public static final ModConfigSpec.BooleanValue FIRES = B
        .comment("Badly worn, overheated and wrecked engines can catch fire. It dies when the fuel is cut off, or it can be put out.")
        .define("engineFires", true);
    public static final ModConfigSpec.BooleanValue FIRE_SPREADS = B
        .comment("An engine on fire sets light to blocks beside it that burn (only with the game rule doFireTick).")
        .define("engineFireSpreads", false);
    public static final ModConfigSpec.DoubleValue TORQUE = B
        .comment("The craft is turned against its propellers, as in reality: a plane with one big propeller rolls, and a helicopter without a",
            "tail rotor spins. Two propellers that turn opposite ways cancel out. 1 is real, 0 switches it off.")
        .defineInRange("torqueReaction", 1.0, 0.0, 10.0);
    public static final ModConfigSpec.DoubleValue GYRO = B
        .comment("What spins fast in an engine resists being tilted and pushes the craft sideways instead, most of all in the rotary engine.",
            "1 is real, 0 switches it off.")
        .defineInRange("gyroscopicForces", 1.0, 0.0, 10.0);

    public static final ModConfigSpec.DoubleValue GEARBOX_TORQUE = B
        .comment("How much torque gearboxes take before their teeth wear out quickly and their clutches slip, compared with what their tooltip",
            "says. 1 is meant for the engines of this mod at the default stressUnitsPerKilowatt.")
        .defineInRange("gearboxTorque", 1.0, 0.1, 1000.0);

    public static final ModConfigSpec.BooleanValue LINKAGES = B
        .comment("Gear levers that do not touch their gearbox need a shift rod or a shift cable to it. Otherwise they work the nearest one",
            "without anything in between.")
        .define("gearLeversNeedLinkage", true);

    public static final ModConfigSpec SPEC = B.build();

    private Config() {
    }
}
