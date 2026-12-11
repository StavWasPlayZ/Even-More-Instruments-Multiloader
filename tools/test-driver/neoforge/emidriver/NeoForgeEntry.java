package emidriver;

import net.neoforged.fml.ModLoader;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;

@Mod("emidriver")
public class NeoForgeEntry {
    public NeoForgeEntry() {
        if (FMLEnvironment.getDist().isClient()) {
            EmiDriver.neoforge = true;
            EmiDriver.modsLoaded = () -> !ModLoader.hasErrors();
            EmiDriver.start();
        }
    }
}
