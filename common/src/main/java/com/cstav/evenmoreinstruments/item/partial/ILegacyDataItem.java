package com.cstav.evenmoreinstruments.item.partial;

import com.cstav.evenmoreinstruments.item.component.LegacyItemData;
import com.cstav.evenmoreinstruments.mixins.required.LegacyItemDataInjector;
import net.minecraft.world.item.ItemStack;

/**
 * An item whose stacks saved before 1.20.5 hold data to move into their components, see {@link LegacyItemData}.
 * Up to 1.21.4 vanilla's {@code Item#verifyComponentsAfterLoad} did this; EMI's
 * {@link LegacyItemDataInjector} mixin now calls {@link #migrateLegacyData} from the same place,
 * as a stack is decoded.
 */
public interface ILegacyDataItem {

    void migrateLegacyData(ItemStack stack);

}
