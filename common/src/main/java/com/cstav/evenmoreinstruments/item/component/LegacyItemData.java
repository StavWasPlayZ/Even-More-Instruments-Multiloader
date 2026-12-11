package com.cstav.evenmoreinstruments.item.component;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.block.LooperLink;
import com.cstav.evenmoreinstruments.item.emirecord.EMIRecordItem;
import com.cstav.evenmoreinstruments.item.emirecord.RecordChannel;
import com.cstav.evenmoreinstruments.item.partial.ILegacyDataItem;
import com.cstav.evenmoreinstruments.util.CommonUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.Optional;

/**
 * Up to 1.20.4, EMI kept its item data in the item's NBT. 1.20.5's data fixer moves NBT it doesn't
 * know into the {@code minecraft:custom_data} component, where this class finds it and moves it
 * into EMI's own {@link ModDataComponents}.
 * <p>
 * 1.20.1 layout: a record's {@code Channel} compound and {@code BurnedMedia} string at the root;
 * an instrument's {@code evenmoreinstruments.looper} compound; a looper adapter's
 * {@code evenmoreinstruments.looperAdapter} compound. Block positions in them are {@code {X, Y, Z}}
 * compounds, which the data fixer leaves as they are.
 */
public final class LegacyItemData {
    private LegacyItemData() {}

    public static final String
        CHANNEL_TAG = EMIRecordItem.CHANNEL_TAG,
        BURNED_MEDIA_TAG = "BurnedMedia",
        LOOPER_TAG = "looper",
        LOOPER_ADAPTER_TAG = "looperAdapter",
        ADAPTER_LOOPER_POS_TAG = "looper",
        ADAPTER_INSTRUMENT_POS_TAG = "instrument_block"
    ;


    /**
     * Moves the legacy data of a stack of an {@link ILegacyDataItem} into its components.
     * Called as every stack is decoded.
     */
    public static void migrateOnLoad(final ItemStack stack) {
        if (stack.getItem() instanceof ILegacyDataItem legacyDataItem) {
            legacyDataItem.migrateLegacyData(stack);
        }
    }

    /**
     * Moves a record's legacy data into its components
     */
    public static void migrateRecord(final ItemStack stack) {
        migrate(stack, (data) -> {
            final boolean changed = data.contains(CHANNEL_TAG) || data.contains(BURNED_MEDIA_TAG);

            if (data.get(CHANNEL_TAG) instanceof CompoundTag channelTag) {
                RecordChannel.CODEC.parse(NbtOps.INSTANCE, channelTag).result().ifPresent((channel) ->
                    setIfAbsent(stack, ModDataComponents.CHANNEL.get(), channel)
                );
            }
            if (data.get(BURNED_MEDIA_TAG) instanceof StringTag(String burnedMedia)) {
                final Identifier media = Identifier.tryParse(burnedMedia);
                if (media != null) {
                    setIfAbsent(stack, ModDataComponents.BURNED_MEDIA.get(), media);
                }
            }

            data.remove(CHANNEL_TAG);
            data.remove(BURNED_MEDIA_TAG);
            return changed;
        });
    }

    /**
     * Drops an instrument's legacy looper link
     */
    public static void removeInstrumentLooperLink(final ItemStack stack) {
        migrateModTag(stack, (modTag) -> {
            if (!modTag.contains(LOOPER_TAG))
                return false;

            modTag.remove(LOOPER_TAG);
            return true;
        });
    }

    /**
     * Moves a looper adapter's legacy selection into its components
     */
    public static void migrateLooperAdapter(final ItemStack stack) {
        migrateModTag(stack, (modTag) -> {
            if (!modTag.contains(LOOPER_ADAPTER_TAG))
                return false;

            final CompoundTag adapterTag = modTag.getCompoundOrEmpty(LOOPER_ADAPTER_TAG);
            CommonUtil.readBlockPos(adapterTag, ADAPTER_LOOPER_POS_TAG).ifPresent((pos) ->
                setIfAbsent(stack, ModDataComponents.LOOPER_POS.get(), pos)
            );
            CommonUtil.readBlockPos(adapterTag, ADAPTER_INSTRUMENT_POS_TAG).ifPresent((pos) ->
                setIfAbsent(stack, ModDataComponents.BLOCK_INSTRUMENT_POS.get(), pos)
            );

            modTag.remove(LOOPER_ADAPTER_TAG);
            return true;
        });
    }

    /**
     * @return An instrument's legacy looper link, without moving it. Instruments may be any mod's
     * items, so EMI can't move their data when they load.
     */
    public static Optional<LooperLink> readInstrumentLooperLink(final ItemStack stack) {
        final CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null)
            return Optional.empty();

        return customData.copyTag().getCompoundOrEmpty(EMIMain.MODID).getCompound(LOOPER_TAG)
            .flatMap((looperTag) -> LooperLink.CODEC.parse(NbtOps.INSTANCE, looperTag).result());
    }


    private interface IMigration {
        /**
         * @param data A copy of the item's custom data, to remove the migrated keys from
         * @return Whether the custom data changed
         */
        boolean migrate(CompoundTag data);
    }

    private static void migrate(final ItemStack stack, final IMigration migration) {
        final CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null)
            return;

        final CompoundTag data = customData.copyTag();
        if (!migration.migrate(data))
            return;

        if (data.isEmpty()) {
            stack.remove(DataComponents.CUSTOM_DATA);
        } else {
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        }
    }
    private static void migrateModTag(final ItemStack stack, final IMigration migration) {
        migrate(stack, (data) -> {
            if (!(data.get(EMIMain.MODID) instanceof CompoundTag modTag))
                return false;

            if (!migration.migrate(modTag))
                return false;

            if (modTag.isEmpty()) {
                data.remove(EMIMain.MODID);
            }
            return true;
        });
    }

    private static <T> void setIfAbsent(final ItemStack stack, final DataComponentType<T> type, final T value) {
        if (!stack.has(type)) {
            stack.set(type, value);
        }
    }
}
