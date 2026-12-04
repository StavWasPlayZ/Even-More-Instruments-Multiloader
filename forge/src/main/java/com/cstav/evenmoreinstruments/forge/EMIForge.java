package com.cstav.evenmoreinstruments.forge;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.forge.client.ForgeClientInit;
import com.cstav.evenmoreinstruments.networking.EMIPacketHandler;
import dev.architectury.platform.forge.EventBuses;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.NetworkRegistry;

@Mod(EMIMain.MODID)
public class EMIForge {

    public EMIForge() {
        // Before anything registers - Architectury's Forge registries attach to it
        EventBuses.registerModEventBus(EMIMain.MODID, FMLJavaModLoadingContext.get().getModEventBus());

        // Empty channel.
        // Exists only to keep Forge's handshake refusing mismatched EMI versions.
        NetworkRegistry.newSimpleChannel(
            new ResourceLocation(EMIMain.MODID, "main"),
            () -> EMIPacketHandler.PROTOCOL_VERSION,
            EMIPacketHandler.PROTOCOL_VERSION::equals,
            EMIPacketHandler.PROTOCOL_VERSION::equals
        );

        EMIMain.init();

        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ForgeClientInit::init);
    }

}
