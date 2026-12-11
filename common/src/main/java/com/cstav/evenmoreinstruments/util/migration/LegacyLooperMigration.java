package com.cstav.evenmoreinstruments.util.migration;

import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.item.emirecord.EMIRecordItem;
import com.cstav.evenmoreinstruments.util.CommonUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.Map;
import java.util.Optional;

import static java.util.Map.entry;

/**
 * Migrates loopers saved before records existed
 */
public final class LegacyLooperMigration {
    private LegacyLooperMigration() {}

    /**
     * Maps the old keys to the new ones
     */
    private static final Map<String, String> LOOPER_LEGACY_MAPPER = Map.ofEntries(
        // Record
        entry("instrumentId", EMIRecordItem.INSTRUMENT_ID_TAG),
        entry("notes", EMIRecordItem.NOTES_TAG),
        entry("volume", EMIRecordItem.VOLUME_TAG),
        entry("pitch", EMIRecordItem.PITCH_TAG),
        entry("soundIndex", EMIRecordItem.SOUND_INDEX_TAG),
        entry("soundType", EMIRecordItem.SOUND_TYPE_TAG),
        entry("timestamp", EMIRecordItem.TIMESTAMP_TAG),
        // Looper
        entry("recording", LooperBlockEntity.RECORDING_TAG),
        entry("ticks", LooperBlockEntity.TICKS_TAG),
        // Looper -> Record
        entry("channel", EMIRecordItem.CHANNEL_TAG),
        entry("repeatTick", EMIRecordItem.REPEAT_TICK_TAG)
    );

    /**
     * Migrates all keys of a looper, if it is a legacy one.
     * @return A new record channel compound data containing the old looper's data.
     * To be burned into a record.
     */
    public static Optional<CompoundTag> migrate(final LooperBlockEntity lbe) {
        final CompoundTag lbed = lbe.getLooperData();

        if (!lbed.contains("channel", Tag.TAG_COMPOUND))
            return Optional.empty();

        final CompoundTag looperData = CommonUtil.deepConvertCompound(lbed, LOOPER_LEGACY_MAPPER);
        final CompoundTag channel = looperData.getCompound(EMIRecordItem.CHANNEL_TAG);
        // Writable is a new tag. This record will be burned:
        channel.putBoolean(EMIRecordItem.WRITABLE_TAG, false);
        // RepeatTick moved from looper to channel
        CommonUtil.moveTags(looperData, channel, EMIRecordItem.REPEAT_TICK_TAG);

        // Remove all old looper tags
        lbed.getAllKeys()
            .stream().toList() // Convert to list as to not mess with the internal map
            .forEach(lbed::remove);

        // Add everything back except for the channel; which belongs to a record
        //noinspection DataFlowIssue
        looperData.getAllKeys().stream()
            .filter((key) -> !key.equals(EMIRecordItem.CHANNEL_TAG))
            .forEach((key) -> lbed.put(key, looperData.get(key)));

        return Optional.of(channel);
    }
}
