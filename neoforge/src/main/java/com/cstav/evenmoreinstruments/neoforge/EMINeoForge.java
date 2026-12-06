package com.cstav.evenmoreinstruments.neoforge;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.neoforge.attachment.ModAttachments;
import com.cstav.evenmoreinstruments.neoforge.client.NeoForgeClientInit;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;

@Mod(EMIMain.MODID)
public class EMINeoForge {

    public EMINeoForge(final IEventBus modBus, final ModContainer container) {
        modBus.addListener(ProtocolPayload::register);
        ModAttachments.register(modBus);

        EMIMain.init();

        if (FMLEnvironment.getDist() == Dist.CLIENT) {
            NeoForgeClientInit.init(modBus, container);
        }
    }

}
