package com.cstav.evenmoreinstruments.fabric.platform;

import com.cstav.evenmoreinstruments.platform.services.ICreativeTabHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;

/**
 * Fabric API 1.20.1 has no tab ordering; mod tabs appear in registration order.
 */
public class FabricCreativeTabHelper implements ICreativeTabHelper {

    @Override
    public CreativeModeTab.Builder withTabsBefore(final CreativeModeTab.Builder builder, final ResourceKey<CreativeModeTab> tab) {
        return builder;
    }

}
