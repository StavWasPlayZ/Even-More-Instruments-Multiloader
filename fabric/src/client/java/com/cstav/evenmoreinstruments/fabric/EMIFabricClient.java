package com.cstav.evenmoreinstruments.fabric;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.client.ClientInitiator;
import com.cstav.evenmoreinstruments.client.ModClientConfigs;
import com.cstav.evenmoreinstruments.client.KeyMappings;
import fuzs.forgeconfigapiport.fabric.api.v6.ConfigRegistry;
import fuzs.forgeconfigapiport.fabric.fml.config.ModConfig;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.KeyMapping;

public class EMIFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        // The Forge donor's file name, so both loaders read the same file
        ConfigRegistry.INSTANCE.register(EMIMain.MODID, ModConfig.Type.CLIENT, ModClientConfigs.CONFIGS,
            ModClientConfigs.FILE_NAME
        );

        ClientInitiator.initClient();
        KeyMapping.Category.register(KeyMappings.CATEGORY.id());
    }

}
