package com.cstav.evenmoreinstruments.platform.services;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;

public interface ICreativeTabHelper {

    /**
     * Orders the tab being built after the given one, where the loader supports tab ordering.
     */
    CreativeModeTab.Builder withTabsBefore(CreativeModeTab.Builder builder, ResourceKey<CreativeModeTab> tab);

}
