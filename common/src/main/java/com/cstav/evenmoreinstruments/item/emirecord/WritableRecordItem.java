package com.cstav.evenmoreinstruments.item.emirecord;

import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.item.component.ModDataComponents;
import com.cstav.evenmoreinstruments.item.partial.IDynamicStackSize;
import com.cstav.evenmoreinstruments.util.LooperUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.NotNull;

public class WritableRecordItem extends EMIRecordItem implements IDynamicStackSize {
    public WritableRecordItem(Properties properties) {
        super(properties);
    }

    public boolean isBurned(final ItemStack stack) {
        final CustomData channel = stack.get(ModDataComponents.CHANNEL.get());

        return ((channel != null) && !channel.copyTag().getBooleanOr(WRITABLE_TAG, false))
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

        final CustomData channelData = stack.get(ModDataComponents.CHANNEL.get());
        final CompoundTag channel = (channelData == null) ? new CompoundTag() : channelData.copyTag();

        if (!channel.getBooleanOr(WRITABLE_TAG, false) && !(channel.get(NOTES_TAG) instanceof ListTag)) {
            // Record is empty; check if is legacy looper
            final CompoundTag newChannel = LooperUtil.migrateLegacyLooper(lbe).orElseGet(() -> {
                // 100% empty
                channel.putBoolean(WRITABLE_TAG, true);
                return channel;
            });
            stack.set(ModDataComponents.CHANNEL.get(), CustomData.of(newChannel));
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
