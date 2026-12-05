package emidriver;

import net.minecraftforge.fml.common.Mod;

@Mod("emidriver")
public class ForgeEntry {
    public ForgeEntry() {
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient()) {
            EmiDriver.start();
        }
    }
}
