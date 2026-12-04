package com.cstav.evenmoreinstruments.fabric;

import com.cstav.evenmoreinstruments.EMIMain;
import net.fabricmc.api.ModInitializer;

public class EMIFabric implements ModInitializer {

    @Override
    public void onInitialize() {
        EMIMain.init();
    }

}
