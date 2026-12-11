package com.cstav.evenmoreinstruments.util.migration;

import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.item.emirecord.EMIRecordItem;
import com.cstav.evenmoreinstruments.item.emirecord.RecordChannel;
import com.cstav.evenmoreinstruments.util.CommonUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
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
     * Migrates the data of a looper saved before records existed, which kept its footage on itself under the old keys.
     * @param looperData The looper's old data. Its old keys are replaced by the current ones,
     *                   and the footage is taken out of it.
     * @return The footage as a record channel, to be burned into a record. Empty if the looper isn't a legacy one.
     */
    public static Optional<RecordChannel> migrate(final CompoundTag looperData) {
        if (!looperData.contains("channel", Tag.TAG_COMPOUND))
            return Optional.empty();

        final CompoundTag converted = CommonUtil.deepConvertCompound(looperData, LOOPER_LEGACY_MAPPER);
        final CompoundTag channel = converted.getCompound(EMIRecordItem.CHANNEL_TAG);
        // Writable is a new tag. This record will be burned:
        channel.putBoolean(EMIRecordItem.WRITABLE_TAG, false);
        // RepeatTick moved from looper to channel
        CommonUtil.moveTags(converted, channel, EMIRecordItem.REPEAT_TICK_TAG);

        // Replace all old looper tags with everything but the channel, which belongs to a record
        looperData.getAllKeys()
            .stream().toList() // Convert to list as to not mess with the internal map
            .forEach(looperData::remove);

        //noinspection DataFlowIssue
        converted.getAllKeys().stream()
            .filter((key) -> !key.equals(EMIRecordItem.CHANNEL_TAG))
            .forEach((key) -> looperData.put(key, converted.get(key)));

        return RecordChannel.CODEC.parse(NbtOps.INSTANCE, channel).result();
    }
}
