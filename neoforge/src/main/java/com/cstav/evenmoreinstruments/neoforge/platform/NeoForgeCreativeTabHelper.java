package com.cstav.evenmoreinstruments.forge.platform;

import com.cstav.evenmoreinstruments.platform.services.ICreativeTabHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;

public class ForgeCreativeTabHelper implements ICreativeTabHelper {

    @Override
    public CreativeModeTab.Builder withTabsBefore(final CreativeModeTab.Builder builder, final ResourceKey<CreativeModeTab> tab) {
        return builder.withTabsBefore(tab);
    }

}
