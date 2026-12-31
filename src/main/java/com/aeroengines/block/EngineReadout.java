package com.aeroengines.block;

import com.aeroengines.sim.EngineSim;
import com.aeroengines.sim.EngineSpec;
import com.aeroengines.sim.Oil;
import com.simibubi.create.foundation.utility.CreateLang;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import java.util.List;
import java.util.Locale;

/** The gauges shown to a player with Engineer's Goggles. */
public final class EngineReadout {
    private static final String KEY = "goggles.aeroengines.";

    private EngineReadout() {
    }

    public static void add(EngineCore core, List<Component> out, boolean detailed) {
        EngineSpec spec = core.sim.spec;
        EngineSim sim = core.sim;
        line(out, 0, Component.translatable("block.aeroengines." + spec.id));
        line(out, 1, text("state").append(Component.translatable(KEY + "phase." + sim.phase.name().toLowerCase(Locale.ROOT))
            .withStyle(switch (sim.phase) {
                case RUNNING -> ChatFormatting.GREEN;
                case CRANKING, RUN_UP -> ChatFormatting.YELLOW;
                case OFF -> ChatFormatting.WHITE;
                case FAILED -> ChatFormatting.RED;
            })));
        if (sim.trouble != EngineSim.Trouble.NONE) {
            // only the one about flying too slowly has a number in it
            line(out, 1, Component.translatable(KEY + "trouble." + sim.trouble.name().toLowerCase(Locale.ROOT), Math.round(spec.minSpeed))
                .withStyle(ChatFormatting.RED));
        } else if (sim.lacksSignal()) {
            warn(out, "no_signal", ChatFormatting.GOLD);
        }

        if (sim.fire > 0) {
            warn(out, "fire", ChatFormatting.RED);
        }
        if (spec.usesOil()) {
            if (sim.oil.level < 0.02) {
                warn(out, "no_oil", ChatFormatting.RED);
            } else if (sim.phase == EngineSim.Phase.RUNNING && sim.oil.film < 0.9 && sim.oil.isLow(spec, sim.speed)) {
                warn(out, core.conditions.upsideDown && spec.wetSump ? "upside_down" : "low_oil", ChatFormatting.RED);
            } else if (sim.oil.level < Oil.TOP_UP) {
                warn(out, "top_up_oil", ChatFormatting.GOLD);
            }
            if (sim.oil.age > 0.8) {
                warn(out, "old_oil", ChatFormatting.GOLD);
            }
        }
        if (sim.running.ice > 0.12) {
            line(out, 1, Component.translatable(KEY + "warning.ice", Math.round(sim.running.ice * 100) + "%").withStyle(sim.running.ice > 0.5 ? ChatFormatting.RED : ChatFormatting.GOLD));
        }
        if (core.conditions.carbHeat) {
            line(out, 1, Component.translatable(KEY + "carb_heat").withStyle(ChatFormatting.GREEN));
        }
        if (sim.running.fouling > 0.35) {
            warn(out, "fouled", ChatFormatting.GOLD);
        }
        if (sim.isLit() && core.conditions.dust > 0.3 && !spec.filtered) {
            warn(out, "dust", ChatFormatting.GOLD);
        }

        if (!core.mount.holds()) {
            line(out, 1, Component.translatable(KEY + "warning.not_bolted").withStyle(ChatFormatting.RED));
        }

        if (spec.family == EngineSpec.Family.PULSEJET && sim.isLit()) {
            line(out, 1, text("pulses").append(value(Math.round(spec.realRpm / 60) + " Hz", ChatFormatting.AQUA)));
        } else if (spec.realRpm > 0 && spec.family != EngineSpec.Family.PULSEJET && sim.speed > 0.01) {
            line(out, 1, text("speed").append(value(Math.round(sim.speed * 100) + "%", ChatFormatting.AQUA))
                .append(dim(" (" + Math.round(sim.speed * spec.realRpm) + " rpm)")));
        }
        boolean hot = sim.temperature > spec.limitMax;
        boolean warm = sim.temperature > spec.limitCont;
        line(out, 1, text(switch (spec.family) {
            case PISTON -> spec.usesCoolant() ? "temperature.coolant" : "temperature.head";
            case ELECTRIC -> "temperature.motor";
            case TURBOSHAFT, JET -> "temperature.turbine";
            case ROCKET, SOLID, PULSEJET, RAMJET, ION -> "temperature.chamber";
        })
            .append(value(Math.round(sim.temperature) + " °C", hot ? ChatFormatting.RED : warm ? ChatFormatting.GOLD : ChatFormatting.AQUA))
            .append(dim(" / " + Math.round(spec.limitMax) + " °C")));
        if (sim.phase == EngineSim.Phase.RUNNING) {
            if (hot) {
                line(out, 1, Component.translatable(KEY + "warning.overheating").withStyle(ChatFormatting.RED));
            } else if (sim.isColdAndPushed(core.conditions.throttle)) {
                line(out, 1, Component.translatable(KEY + "warning.cold").withStyle(ChatFormatting.GOLD));
            } else if (sim.isShocked()) {
                warn(out, "shock", ChatFormatting.GOLD);
            } else if (sim.isTooHotToStop() && core.conditions.throttle <= 1) {
                warn(out, "let_it_cool", ChatFormatting.GOLD);
            }
            if ((spec.family == EngineSpec.Family.PISTON || spec.usesCoolant()) && core.conditions.coolingOpenness < 1) {
                line(out, 1, Component.translatable(KEY + "warning.no_cooling").withStyle(ChatFormatting.GOLD));
            }
            if (spec.family.drivesShaft()) {
                line(out, 1, text("power").append(value(number(sim.powerKw) + " kW", ChatFormatting.AQUA))
                    .append(dim(" (" + Component.translatable(KEY + "horsepower", Math.round(sim.powerKw * EngineSpec.HP_PER_KW),
                        Math.round(sim.powerKw * EngineSpec.METRIC_HP_PER_KW)).getString() + ")")));
            } else {
                String thrust = sim.thrustKn < 0.1 ? number(sim.thrustKn * 1000) + " N" : number(sim.thrustKn) + " kN";
                line(out, 1, text("thrust").append(value(thrust, ChatFormatting.AQUA))
                    .append(dim(" (" + Component.translatable(KEY + "in_game", number(core.scaledThrust())).getString() + ")")));
            }
        }

        if (spec.usesOil() && (detailed || sim.isLit())) {
            Oil oil = sim.oil;
            MutableComponent line = text("oil");
            if (sim.isLit()) {
                line.append(value(number(oil.pressure) + " bar", oil.isLow(spec, sim.speed) ? ChatFormatting.RED : ChatFormatting.AQUA)).append(dim("  "))
                    .append(value(Math.round(oil.temperature) + " °C", oil.temperature > spec.oilTemp * 1.35 ? ChatFormatting.RED : ChatFormatting.AQUA)).append(dim("  "));
            }
            line(out, 1, line.append(value(Math.round(oil.level * 100) + "%", oil.level < Oil.LOW ? ChatFormatting.RED : oil.level < Oil.TOP_UP ? ChatFormatting.GOLD : ChatFormatting.AQUA)));
        }
        if (detailed && spec.family == EngineSpec.Family.PISTON && sim.isLit()) {
            line(out, 1, text("manifold").append(value(String.format(Locale.ROOT, "%.2f bar", sim.manifoldPressure(core.conditions.pressure)), ChatFormatting.AQUA)));
        }

        if (core.line.isPlugged()) {
            line(out, 1, Component.translatable(KEY + "warning.pipes_plugged").withStyle(ChatFormatting.RED));
        } else if (core.line.isConnected()) {
            double lost = core.conditions.exhaustLoss;
            line(out, 1, text("pipes").append(value("−" + number(lost * 100) + "%", lost > 0.12 ? ChatFormatting.RED : lost > 0.06 ? ChatFormatting.GOLD : ChatFormatting.AQUA))
                .append(dim(" ")).append(Component.translatable(KEY + "loudness", Math.round(core.line.loudness(spec) * 100) + "%").withStyle(ChatFormatting.DARK_GRAY)));
        }

        if (spec.fuelTankMb > 0) {
            tank(out, "fuel", core.fuel, core.shownFuelFlow);
        }
        if (spec.family.usesCurrent()) {
            MutableComponent line = text("energy").append(value(String.valueOf(core.storedEnergy()), core.storedEnergy() == 0 ? ChatFormatting.RED : ChatFormatting.AQUA))
                .append(dim(" / " + spec.bufferFe + " FE"));
            if (sim.electricKw > 0) {
                line.append(dim("  −" + number(sim.electricKw) + " kW"));
            }
            line(out, 1, line);
            if (core.generatedKw > 0) {
                line(out, 1, text("generating").append(value(number(core.generatedKw) + " kW", ChatFormatting.GREEN)));
            }
        }
        if (spec.family.usesCharge()) {
            line(out, 1, text(spec.family == EngineSpec.Family.ION ? "xenon" : "propellant").append(percent(sim.charge)));
        }
        if (core.second != null) {
            tank(out, spec.usesOxidizer() ? "oxidizer" : "coolant", core.second, core.shownOxidizerFlow);
        }
        if (detailed || sim.condition < 0.995) {
            line(out, 1, text("condition").append(percent(sim.condition)));
        }
        if (spec.family.usesStarter() && (detailed || sim.starter < 0.995)) {
            line(out, 1, text(spec.usesOxidizer() ? "igniter" : "starter").append(percent(sim.starter)));
        }
        if (detailed) {
            line(out, 1, text("hours").append(value(number(sim.seconds / 3600) + " h", ChatFormatting.AQUA)));
            line(out, 1, text("pressure").append(value(String.format(Locale.ROOT, "%.2f atm", core.conditions.pressure), ChatFormatting.AQUA)));
        }
    }

    private static void warn(List<Component> out, String what, ChatFormatting colour) {
        line(out, 1, Component.translatable(KEY + "warning." + what).withStyle(colour));
    }

    private static void tank(List<Component> out, String key, FluidTank tank, float flow) {
        MutableComponent line = text(key)
            .append(value(tank.getFluidAmount() + "", tank.isEmpty() ? ChatFormatting.RED : ChatFormatting.AQUA))
            .append(dim(" / " + tank.getCapacity() + " mB"));
        if (flow > 0) {
            line.append(dim("  −" + number(flow * 20) + " mB/s"));
        }
        line(out, 1, line);
    }

    private static Component percent(double v) {
        return value(Math.round(v * 100) + "%", v < 0.25 ? ChatFormatting.RED : v < 0.5 ? ChatFormatting.GOLD : ChatFormatting.AQUA);
    }

    private static MutableComponent text(String key) {
        return Component.translatable(KEY + key).append(" ").withStyle(ChatFormatting.GRAY);
    }

    private static MutableComponent value(String s, ChatFormatting colour) {
        return Component.literal(s).withStyle(colour);
    }

    private static MutableComponent dim(String s) {
        return Component.literal(s).withStyle(ChatFormatting.DARK_GRAY);
    }

    static String number(double v) {
        return v >= 100 ? String.valueOf(Math.round(v)) : String.format(Locale.ROOT, v >= 1 ? "%.1f" : "%.2f", v);
    }

    private static void line(List<Component> out, int indent, MutableComponent text) {
        CreateLang.builder().add(text).forGoggles(out, indent);
    }
}
