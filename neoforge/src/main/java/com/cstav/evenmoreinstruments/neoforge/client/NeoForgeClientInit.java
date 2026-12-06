package com.cstav.evenmoreinstruments.neoforge.client;

import com.cstav.evenmoreinstruments.client.ClientInitiator;
import com.cstav.evenmoreinstruments.client.KeyMappings;
import com.cstav.evenmoreinstruments.client.ModClientConfigs;
import com.cstav.evenmoreinstruments.neoforge.EMINeoForge;
import com.cstav.genshinstrument.neoforge.client.InstrumentKeyConflictContext;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

/**
 * NeoForge client init. Runs during mod construction - see {@link EMINeoForge}.
 */
public final class NeoForgeClientInit {
    private NeoForgeClientInit() {}


    public static void init(final IEventBus modBus, final ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, ModClientConfigs.CONFIGS, ModClientConfigs.FILE_NAME);

        ClientInitiator.initClient();

        KeyMappings.INSTRUMENT_TYPE_MODIFIER.setKeyConflictContext(InstrumentKeyConflictContext.INSTANCE);
        KeyMappings.RECORD.setKeyConflictContext(InstrumentKeyConflictContext.INSTANCE);

        modBus.addListener(NeoForgeClientInit::registerKeyCategory);
    }

    // Architectury registers the key mappings, but not their category
    private static void registerKeyCategory(final RegisterKeyMappingsEvent event) {
        event.registerCategory(KeyMappings.CATEGORY);
    }

}
