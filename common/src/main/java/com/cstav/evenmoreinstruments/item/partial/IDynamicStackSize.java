package com.cstav.evenmoreinstruments.item.partial;

import net.minecraft.world.item.ItemStack;

/**
 * An item whose max stack size depends on its stack. The signature matches Forge's {@code IForgeItem} hook.
 */
public interface IDynamicStackSize {

    int getMaxStackSize(ItemStack stack);

}
