package com.aeroengines;

import net.neoforged.neoforge.common.ModConfigSpec;

/** What each player sets for themselves: config/aeroengines-client.toml. */
public final class ClientConfig {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue SHAKE = B
        .comment("Running engines near you shake on their mounts. Off saves time on slow computers.")
        .define("enginesShake", true);
    public static final ModConfigSpec.BooleanValue GLOW = B
        .comment("Hot exhaust pipes glow red.")
        .define("hotPipesGlow", true);
    public static final ModConfigSpec.BooleanValue TRAILS = B
        .comment("Engines leave white trails in the cold high air, and blow dust and spray off the ground.")
        .define("trailsAndDust", true);
    public static final ModConfigSpec.BooleanValue HEARING = B
        .comment("Engines sound duller from far away and behind walls, and higher as they come closer.")
        .define("realisticHearing", true);

    public static final ModConfigSpec SPEC = B.build();

    private ClientConfig() {
    }
}
