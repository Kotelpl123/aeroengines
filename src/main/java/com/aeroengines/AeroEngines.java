package com.aeroengines;

import com.aeroengines.client.AeroEnginesClient;
import com.aeroengines.mount.Lifting;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;

@Mod(AeroEngines.MODID)
public final class AeroEngines {
    public static final String MODID = "aeroengines";

    public AeroEngines(IEventBus modBus, ModContainer container) {
        ModRegistry.register(modBus);
        ModFluids.register(modBus);
        Lifting.register(NeoForge.EVENT_BUS);
        container.registerConfig(ModConfig.Type.SERVER, Config.SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            AeroEnginesClient.init(modBus, container);
        }
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
