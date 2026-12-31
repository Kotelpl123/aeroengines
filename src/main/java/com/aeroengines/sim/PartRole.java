package com.aeroengines.sim;

import java.util.List;
import java.util.Locale;

import static com.aeroengines.sim.PartMaterial.*;

/**
 * Parts that are made of more than one material, and how much each matters to the whole engine: its share of the mass, of
 * the cooling, of what limits the heat, of the wear and of what has to be sped up. Named like their items.
 */
public enum PartRole {
    // piston engines
    ENGINE_PISTON(new Weights().mass(.05).cools(.05).hot(.06).wears(.25).turns(.5).lightGives(.04).slides(), ALUMINIUM, TITANIUM, CERAMIC),
    CYLINDER(new Weights().mass(.22).cools(.12).hot(.05).wears(.20), ALUMINIUM, NICKEL, CERAMIC),
    CYLINDER_BLOCK(new Weights().mass(.35).cools(.06).hot(.04).wears(.15), ALUMINIUM, MAGNESIUM),
    CYLINDER_HEAD(new Weights().mass(.12).cools(.10).hot(.06).wears(.10), ALUMINIUM, COPPER),
    CRANKCASE(new Weights().mass(.20).cools(.03).hot(.03).wears(.10), ALUMINIUM, MAGNESIUM),
    CRANKSHAFT(new Weights().mass(.15).wears(.30).turns(.45).slides(), TITANIUM, NICKEL),
    WANKEL_ROTOR(new Weights().mass(.12).cools(.04).hot(.06).wears(.30).turns(.5).lightGives(.03).slides(), ALUMINIUM, TITANIUM),
    ROTOR_HOUSING(new Weights().mass(.30).cools(.10).hot(.05).wears(.20), ALUMINIUM, CERAMIC),
    EXHAUST_PIPE(new Weights().mass(.05).cools(.02).hot(.02).wears(.06), TITANIUM, NICKEL),
    // turbines and jets
    ENGINE_SHAFT(new Weights().mass(.08).wears(.25).turns(.25).slides(), TITANIUM, NICKEL),
    COMPRESSOR_DISC(new Weights().mass(.15).cools(.04).hot(.02).wears(.15).turns(.5), ALUMINIUM, TITANIUM, CARBON),
    TURBINE_DISC(new Weights().mass(.12).hot(.08).wears(.35).turns(.35), TITANIUM, NICKEL, CERAMIC),
    COMBUSTION_CHAMBER(new Weights().mass(.08).cools(.05).hot(.07).wears(.25).burns(.04).rocket(.04), NICKEL, CERAMIC, COPPER),
    ENGINE_CASING(new Weights().mass(.30).cools(.03).hot(.02).wears(.10), ALUMINIUM, TITANIUM, MAGNESIUM, CARBON),
    FAN_BLADE(new Weights().mass(.10).cools(.02).hot(.01).wears(.15).turns(.35), ALUMINIUM, TITANIUM, CARBON),
    AIR_INTAKE(new Weights().mass(.06).hot(.01).wears(.04), ALUMINIUM, CARBON),
    COWL_PANEL(new Weights().mass(.08).hot(.01).wears(.04), ALUMINIUM, CARBON),
    AFTERBURNER(new Weights().mass(.08).cools(.02).hot(.05).wears(.15), TITANIUM, NICKEL, CERAMIC),
    JET_NOZZLE(new Weights().mass(.06).cools(.02).hot(.04).wears(.10), TITANIUM, NICKEL, CERAMIC),
    FLAME_HOLDER(new Weights().mass(.07).cools(.03).hot(.06).wears(.30).burns(.03), NICKEL, CERAMIC),
    REED_VALVE(new Weights().mass(.04).hot(.05).wears(.80).turns(.3), TITANIUM, NICKEL, CARBON),
    // rockets
    ROCKET_NOZZLE(new Weights().mass(.20).cools(.10).hot(.10).wears(.25).rocket(.03), COPPER, TITANIUM, NICKEL, CERAMIC),
    MOTOR_CASE(new Weights().mass(.35).holds(.15), ALUMINIUM, TITANIUM, CARBON),
    // electric ones; copper is what a coil is normally made of
    STATOR_COIL(COPPER, new Weights().mass(.20).cools(.15).leads(.08), ALUMINIUM),
    // gearboxes; their cases are cast in aluminium, and the lining of a clutch is sintered bronze
    GEAR_SET(new Weights().mass(.35).wears(.50).carries(.50).slides(), NICKEL, TITANIUM),
    GEARBOX_CASE(ALUMINIUM, new Weights().mass(.35).cools(.12).wears(.10).carries(.15), STEEL, MAGNESIUM),
    CLUTCH_DISC(COPPER, new Weights().mass(.05).cools(.05).wears(.20).grips(.12), CERAMIC);

    static final class Weights {
        double mass, cools, hot, wears, turns, lightGives, burns, rocket, holds, leads, carries, grips;
        boolean slides;

        Weights mass(double v) {
            mass = v;
            return this;
        }

        Weights cools(double v) {
            cools = v;
            return this;
        }

        Weights hot(double v) {
            hot = v;
            return this;
        }

        Weights wears(double v) {
            wears = v;
            return this;
        }

        /** It is sped up and slowed down with the engine. */
        Weights turns(double v) {
            turns = v;
            return this;
        }

        /** Being lighter gives power. */
        Weights lightGives(double v) {
            lightGives = v;
            return this;
        }

        /** Standing more heat saves fuel. */
        Weights burns(double v) {
            burns = v;
            return this;
        }

        /** Only in a rocket: a wall that leads heat away lets the chamber run harder. */
        Weights rocket(double v) {
            rocket = v;
            return this;
        }

        /** What stands less heat needs thicker walls, which leaves less room for propellant. */
        Weights holds(double v) {
            holds = v;
            return this;
        }

        /** Current runs through it. */
        Weights leads(double v) {
            leads = v;
            return this;
        }

        /** Teeth and what holds them: what lasts longer also takes more. */
        Weights carries(double v) {
            carries = v;
            return this;
        }

        /** Rubs to hold: what stands more heat holds more. */
        Weights grips(double v) {
            grips = v;
            return this;
        }

        Weights slides() {
            slides = true;
            return this;
        }
    }

    /** What the part is made of when nothing else is said. */
    public final PartMaterial standard;
    /** The other ones it can be made of. */
    public final List<PartMaterial> others;
    private final Weights w;

    PartRole(Weights weights, PartMaterial... others) {
        this(STEEL, weights, others);
    }

    PartRole(PartMaterial standard, Weights weights, PartMaterial... others) {
        this.standard = standard;
        this.w = weights;
        this.others = List.of(others);
    }

    public String item() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Null if that item always comes in the same material. */
    public static PartRole of(String item) {
        for (PartRole role : values()) {
            if (role.item().equals(item)) {
                return role;
            }
        }
        return null;
    }

    /** Whether parts of different weight throw the engine out of balance. */
    boolean mustMatch() {
        return w.turns > 0;
    }

    /** What the engine gains and loses when this share (0 to 1) of these parts is made of that. */
    void add(Tuning to, PartMaterial of, double share, boolean rocket) {
        double mass = (of.mass - standard.mass) * share, conducts = (of.conducts - standard.conducts) * share;
        double hot = (of.hot - standard.hot) * share, wear = (of.wear - standard.wear) * share;
        to.add(Effect.MASS, w.mass * mass);
        to.add(Effect.HEAT, -w.cools * conducts);
        to.add(Effect.LIMIT, w.hot * hot);
        to.add(Effect.WEAR, w.wears * (wear + (w.slides && of == TITANIUM ? 0.6 * share : 0)));
        to.add(Effect.SPOOL, w.turns * mass);
        to.add(Effect.POWER, -w.lightGives * mass + w.leads * conducts + (rocket ? w.rocket * conducts : 0));
        to.add(Effect.FUEL, -w.burns * hot);
        to.add(Effect.CHARGE, w.holds * hot);
        to.add(Effect.TORQUE, -w.carries * wear);
        to.add(Effect.GRIP, w.grips * hot);
        to.brittle |= of == CERAMIC && share > 0 && w.grips == 0;
        to.burns |= of == MAGNESIUM && share > 0;
    }
}
