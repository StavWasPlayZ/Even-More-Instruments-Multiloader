package com.cstav.evenmoreinstruments.util.looper;

import com.cstav.evenmoreinstruments.block.LooperLink;
import com.cstav.evenmoreinstruments.item.component.LegacyItemData;
import com.cstav.evenmoreinstruments.item.component.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * The looper links of item instruments
 */
public final class ItemLooperLinks {
    private ItemLooperLinks() {}

    /**
     * Reading doesn't change the item, as {@code instrument} may be any item, even {@link ItemStack#EMPTY}.
     * Reads a looper tag saved before 1.20.5 too, which instruments of any mod may carry.
     * @return The looper the instrument is paired to
     */
    public static Optional<LooperLink> getLooperLink(final ItemStack instrument) {
        final LooperLink link = instrument.get(ModDataComponents.LOOPER_LINK.get());
        if (link != null)
            return Optional.of(link);

        return LegacyItemData.readInstrumentLooperLink(instrument);
    }
    public static boolean hasLooperLink(final ItemStack instrument) {
        return getLooperLink(instrument).isPresent();
    }

    public static void createLooperLink(final ItemStack instrument, final BlockPos looperPos) {
        LegacyItemData.removeInstrumentLooperLink(instrument);
        instrument.set(ModDataComponents.LOOPER_LINK.get(), new LooperLink(looperPos));
    }
    /**
     * Unpairs the instrument, dropping a looper tag saved before 1.20.5 with it
     */
    public static void remLooperLink(final ItemStack instrument) {
        instrument.remove(ModDataComponents.LOOPER_LINK.get());
        LegacyItemData.removeInstrumentLooperLink(instrument);
    }

}
