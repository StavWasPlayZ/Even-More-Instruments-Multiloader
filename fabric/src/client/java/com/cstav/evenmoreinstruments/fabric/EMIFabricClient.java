package com.cstav.evenmoreinstruments.fabric;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.client.ClientInitiator;
import com.cstav.evenmoreinstruments.client.ModClientConfigs;
import fuzs.forgeconfigapiport.api.config.v2.ForgeConfigRegistry;
import net.fabricmc.api.ClientModInitializer;
import net.minecraftforge.fml.config.ModConfig;

public class EMIFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        // The Forge donor's file name, so both loaders read the same file
        ForgeConfigRegistry.INSTANCE.register(EMIMain.MODID, ModConfig.Type.CLIENT, ModClientConfigs.CONFIGS,
            ModClientConfigs.FILE_NAME
        );

        ClientInitiator.initClient();
    }

}
