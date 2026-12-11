package com.cstav.evenmoreinstruments.neoforge.platform;

import com.cstav.evenmoreinstruments.platform.services.ICreativeTabHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;

public class NeoForgeCreativeTabHelper implements ICreativeTabHelper {

    @Override
    public CreativeModeTab.Builder withTabsBefore(final CreativeModeTab.Builder builder, final ResourceKey<CreativeModeTab> tab) {
        return builder.withTabsBefore(tab);
    }

}
