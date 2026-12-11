package com.cstav.evenmoreinstruments.item.emirecord;

import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.item.partial.IDynamicStackSize;
import com.cstav.evenmoreinstruments.util.CommonUtil;
import com.cstav.evenmoreinstruments.util.migration.LegacyLooperMigration;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

public class WritableRecordItem extends EMIRecordItem implements IDynamicStackSize {
    public WritableRecordItem(Properties properties) {
        super(properties);
    }

    public boolean isBurned(final ItemStack stack) {
        final CompoundTag tag = stack.getTag();
        if (tag == null)
            return false;

        return (tag.contains(CHANNEL_TAG, Tag.TAG_COMPOUND) && !tag.getCompound(CHANNEL_TAG).getBoolean(WRITABLE_TAG))
                // May also be media burned
                || tag.contains(BurnedRecordItem.BURNED_MEDIA_TAG);
    }

    @Override
    public boolean isFoil(@NotNull ItemStack pStack) {
        return isBurned(pStack);
    }

    @Override
    public void onInsert(final ItemStack stack, final LooperBlockEntity lbe) {
        if (stack.getOrCreateTag().contains(BurnedRecordItem.BURNED_MEDIA_TAG))
            return;

        final CompoundTag channel = CommonUtil.getOrCreateElementTag(stack.getOrCreateTag(), CHANNEL_TAG);

        if (!channel.getBoolean(WRITABLE_TAG) && !channel.contains(NOTES_TAG, Tag.TAG_LIST)) {
            // Record is empty; check if is legacy looper
            LegacyLooperMigration.migrate(lbe).ifPresentOrElse(
                (recordData) -> stack.getOrCreateTag().put(CHANNEL_TAG, recordData),
                // 100% empty
                () -> channel.putBoolean(WRITABLE_TAG, true)
            );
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
