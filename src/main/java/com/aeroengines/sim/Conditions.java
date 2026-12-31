package com.aeroengines.sim;

/** What the engine feels in one step: the lever, its supplies and the air around it. */
public final class Conditions {
    /** Redstone lever: 0 off, 1 idle, 14 full continuous power, 15 take-off / emergency power or afterburner; full power is at 15 for engines without either. */
    public int throttle;
    public boolean hasFuel = true;
    public boolean hasOxidizer = true;
    /** There is current for an electric engine. */
    public boolean hasEnergy = true;
    /** Coolant left, 0..1 (liquid-cooled engines). */
    public double coolant = 1;
    /** Air pressure [atm]. */
    public double pressure = 1;
    /** Outside air temperature [°C]. */
    public double airTemp = 15;
    /** Speed through the air, along the engine's own axis [m/s]. */
    public double airspeed;
    public boolean submerged;
    public boolean intakeBlocked;
    public boolean exhaustBlocked;
    /** The pipes it breathes out through are closed at their ends. */
    public boolean pipesPlugged;
    /** Share of the power it takes to push the gas through the pipes and mufflers, 0..1. */
    public double exhaustLoss;
    /** 1 when cooling air can reach the cylinders, less when the engine is walled in. */
    public double coolingOpenness = 1;
    /** Something else turns the output shaft at this speed [game rpm]. */
    public double drivenRpm;
    /** Share of the engine's torque that its load takes, 0..1. */
    public double load;
    /** The load is more than the engine can turn. */
    public boolean overloaded;

    /** Water in the air, 0..1: a desert, a plain, a swamp in the rain. */
    public double humidity;
    /** Sand, dust or ash in the air it breathes, 0..1. */
    public double dust;
    /** Wind across the engine [m/s]. */
    public double sideWind;
    /** The craft hangs on its head. */
    public boolean upsideDown;
    /** Rain falls on it. */
    public boolean rain;

    // ---- switches ----
    /** Warm air from round the exhaust pipes for the carburettor. */
    public boolean carbHeat;
    /** The fuel cock is shut. */
    public boolean fuelCut;

    // ---- rules a server may switch off ----
    public boolean overheating = true;
    public boolean freeStarter;
    /** Its oil is used up and gets old, that many times as fast as a real engine's. */
    public boolean usesOil = true;
    public double oilScale = 1;
    public boolean icing = true;
    public boolean surges = true;
    public boolean fires = true;
}
