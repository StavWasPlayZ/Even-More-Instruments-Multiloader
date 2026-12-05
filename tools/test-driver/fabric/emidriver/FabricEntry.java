package emidriver;

import net.fabricmc.api.ClientModInitializer;

public class FabricEntry implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EmiDriver.start();
    }
}
