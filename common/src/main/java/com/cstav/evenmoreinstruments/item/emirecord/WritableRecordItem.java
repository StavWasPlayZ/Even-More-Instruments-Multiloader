package com.cstav.evenmoreinstruments.item.emirecord;

import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.item.component.ModDataComponents;
import com.cstav.evenmoreinstruments.item.partial.IDynamicStackSize;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

public class WritableRecordItem extends EMIRecordItem implements IDynamicStackSize {
    public WritableRecordItem(Properties properties) {
        super(properties);
    }

    public boolean isBurned(final ItemStack stack) {
        final RecordChannel channel = stack.get(ModDataComponents.CHANNEL.get());

        return ((channel != null) && !channel.writable())
                // May also be media burned
                || stack.has(ModDataComponents.BURNED_MEDIA.get());
    }

    @Override
    public boolean isFoil(@NotNull ItemStack pStack) {
        return isBurned(pStack);
    }

    @Override
    public void onInsert(final ItemStack stack, final LooperBlockEntity lbe) {
        if (stack.has(ModDataComponents.BURNED_MEDIA.get()))
            return;

        final RecordChannel channel = stack.get(ModDataComponents.CHANNEL.get());

        if ((channel == null) || (!channel.writable() && !channel.hasFootage())) {
            // Record is empty; check if is legacy looper
            final RecordChannel newChannel = lbe.takeLegacyChannel().orElseGet(() ->
                // 100% empty
                (channel == null) ? RecordChannel.EMPTY_WRITABLE : channel.withWritable(true)
            );
            stack.set(ModDataComponents.CHANNEL.get(), newChannel);
        }
    }

    @Override
    public @NotNull Component getName(@NotNull ItemStack pStack) {
        return Component.translatable(String.format(
            "item.evenmoreinstruments.%s_record",
            isBurned(pStack) ? "burned" : "writable"
        ));
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return isBurned(stack) ? 1 : 16;
    }
}
