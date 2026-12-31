package com.aeroengines.sim;

import java.util.Locale;

/**
 * What a part can be made of. The numbers say how a part of it compares with the same one of steel: how much lighter it
 * is (thicker walls allowed for), how well it leads heat away, how it stands heat, and how fast it wears.
 */
public enum PartMaterial {
    STEEL('S', "Fe", 0, 0, 0, 0),
    /** Light and cools well, but soft when hot. */
    ALUMINIUM('A', "Al", -0.45, 0.7, -0.7, 0.4),
    /** Light and strong; holds its heat in, and seizes when it rubs. */
    TITANIUM('T', "Ti", -0.38, -0.5, -0.3, -0.2),
    /** Heavy, but does not mind being red-hot. */
    NICKEL('N', "Ni", 0.08, -0.4, 0.8, -0.5),
    /** The lightest metal; it burns. */
    MAGNESIUM('M', "Mg", -0.60, 0.5, -0.9, 0.7),
    /** Carbon fibre in resin: the lightest of all, until the resin gets hot. */
    CARBON('C', "C", -0.65, -0.6, -1.0, 0.3),
    /** Silicon carbide fibres in silicon carbide: light, stands any heat, breaks like a plate. */
    CERAMIC('K', "SiC", -0.55, -0.2, 1.3, 0.35),
    COPPER('U', "Cu", 0.14, 1.0, -0.4, 0.5);

    /** One letter for it in saved engines. */
    public final char code;
    public final String symbol;
    final double mass, conducts, hot, wear;

    PartMaterial(char code, String symbol, double mass, double conducts, double hot, double wear) {
        this.code = code;
        this.symbol = symbol;
        this.mass = mass;
        this.conducts = conducts;
        this.hot = hot;
        this.wear = wear;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Steel for anything unknown. */
    public static PartMaterial byCode(char code) {
        for (PartMaterial m : values()) {
            if (m.code == code) {
                return m;
            }
        }
        return STEEL;
    }
}
