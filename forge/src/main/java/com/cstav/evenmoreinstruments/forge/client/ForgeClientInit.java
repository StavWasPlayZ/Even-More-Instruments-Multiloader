package com.cstav.evenmoreinstruments.forge.client;

import com.cstav.evenmoreinstruments.client.ClientInitiator;
import com.cstav.evenmoreinstruments.client.KeyMappings;
import com.cstav.evenmoreinstruments.client.ModClientConfigs;
import com.cstav.evenmoreinstruments.forge.EMIForge;
import com.cstav.genshinstrument.forge.client.InstrumentKeyConflictContext;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

/**
 * Forge client init. Runs during mod construction - see {@link EMIForge}.
 */
public class ForgeClientInit {

    public static void init() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, ModClientConfigs.CONFIGS, ModClientConfigs.FILE_NAME);

        ClientInitiator.initClient();

        KeyMappings.INSTRUMENT_TYPE_MODIFIER.setKeyConflictContext(InstrumentKeyConflictContext.INSTANCE);
        KeyMappings.RECORD.setKeyConflictContext(InstrumentKeyConflictContext.INSTANCE);
    }

}
