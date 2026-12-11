package com.cstav.evenmoreinstruments.fabric;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.client.ClientInitiator;
import com.cstav.evenmoreinstruments.client.ModClientConfigs;
import fuzs.forgeconfigapiport.fabric.api.neoforge.v4.NeoForgeConfigRegistry;
import net.fabricmc.api.ClientModInitializer;
import net.neoforged.fml.config.ModConfig;

public class EMIFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        // The Forge donor's file name, so both loaders read the same file
        NeoForgeConfigRegistry.INSTANCE.register(EMIMain.MODID, ModConfig.Type.CLIENT, ModClientConfigs.CONFIGS,
            ModClientConfigs.FILE_NAME
        );

        ClientInitiator.initClient();
    }

}
