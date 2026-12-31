package com.aeroengines.sim;

import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Everything that the way an engine was built changes about it, added up. */
public final class Tuning {
    /** How carefully engines are put together when nobody says: neither better nor worse than the book. */
    public static final double USUAL_QUALITY = 0.8;
    /** What parts of different weight on one shaft do to it. */
    public static final double UNBALANCED = 0.25;

    private final EnumMap<Effect, Double> changes = new EnumMap<>(Effect.class);
    /** Has ceramic in it: hard work on a cold engine cracks it. */
    public boolean brittle;
    /** Has magnesium in it, which catches fire past the red line. */
    public boolean burns;
    /** Has a filter in front of its intake; has an ignition that keeps the plugs clean. */
    public boolean filtered, cleanIgnition;
    /** Parts that turn or go up and down are not all of the same material. */
    public boolean unbalanced;

    void add(Effect what, double share) {
        if (Math.abs(share) > 1e-9) {
            changes.merge(what, share, Double::sum);
        }
    }

    /** 0.1 for ten percent more, 0 for no change. */
    public double get(Effect what) {
        return changes.getOrDefault(what, 0.0);
    }

    /** What to multiply by. */
    public double factor(Effect what) {
        return Math.max(0.3, 1 + get(what));
    }

    /**
     * @param spec      null for a gearbox
     * @param materials for each part item with a choice of materials, the letters of the ones used, see {@link PartMaterial#code}
     * @param quality   how well it was put together, 0 to 1
     */
    public static Tuning of(@Nullable EngineSpec spec, Map<String, String> materials, double quality, Collection<Upgrade> upgrades) {
        Tuning t = new Tuning();
        materials.forEach((item, letters) -> {
            PartRole role = PartRole.of(item);
            if (role == null || letters.isEmpty()) {
                return;
            }
            for (PartMaterial m : PartMaterial.values()) {
                long n = letters.chars().filter(c -> c == m.code).count();
                if (n > 0) {
                    role.add(t, m, n / (double) letters.length(), spec != null && spec.family == EngineSpec.Family.ROCKET);
                }
            }
            t.unbalanced |= role.mustMatch() && letters.chars().distinct().count() > 1;
        });
        for (Upgrade u : upgrades) {
            u.effects.forEach(t::add);
        }
        t.filtered = upgrades.contains(Upgrade.AIR_FILTER);
        t.cleanIgnition = upgrades.contains(Upgrade.ELECTRONIC_IGNITION);
        if (upgrades.contains(Upgrade.VIBRATION_DAMPER)) {
            t.unbalanced = false;
        }
        if (t.unbalanced) {
            t.add(Effect.WEAR, UNBALANCED);
        }
        t.add(spec == null ? Effect.TORQUE : Effect.POWER, (spec == null ? 0.30 : 0.10) * (quality - USUAL_QUALITY));
        t.add(Effect.WEAR, -1.25 * (quality - USUAL_QUALITY));
        return t;
    }

    /** What a single material does, if every such part of the engine is made of it. */
    public static Tuning of(PartRole role, PartMaterial material, boolean rocket) {
        Tuning t = new Tuning();
        role.add(t, material, 1, rocket);
        return t;
    }

    /** The changes worth telling about, the good ones first. */
    public List<Map.Entry<Effect, Double>> worthTelling() {
        return changes.entrySet().stream().filter(e -> Math.abs(e.getValue()) >= 0.005)
            .sorted(java.util.Comparator.comparing(e -> !e.getKey().isGood(e.getValue()))).toList();
    }
}
