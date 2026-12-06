package com.cstav.evenmoreinstruments.fabric;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.fabric.attachment.ModAttachments;
import net.fabricmc.api.ModInitializer;

public class EMIFabric implements ModInitializer {

    @Override
    public void onInitialize() {
        ModAttachments.register();
        EMIMain.init();
    }

}
