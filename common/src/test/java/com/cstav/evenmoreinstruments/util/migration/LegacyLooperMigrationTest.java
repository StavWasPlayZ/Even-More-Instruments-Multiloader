package com.cstav.evenmoreinstruments.util.migration;

import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.item.emirecord.EMIRecordItem;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.Map;

import static java.util.Map.entry;
import static org.junit.jupiter.api.Assertions.assertEquals;

class LegacyLooperMigrationTest {

    @Test
    void legacyMapperCoversTheOldLooperKeys() throws ReflectiveOperationException {
        final Field field = LegacyLooperMigration.class.getDeclaredField("LOOPER_LEGACY_MAPPER");
        field.setAccessible(true);

        assertEquals(Map.ofEntries(
            entry("instrumentId", EMIRecordItem.INSTRUMENT_ID_TAG),
            entry("notes", EMIRecordItem.NOTES_TAG),
            entry("volume", EMIRecordItem.VOLUME_TAG),
            entry("pitch", EMIRecordItem.PITCH_TAG),
            entry("soundIndex", EMIRecordItem.SOUND_INDEX_TAG),
            entry("soundType", EMIRecordItem.SOUND_TYPE_TAG),
            entry("timestamp", EMIRecordItem.TIMESTAMP_TAG),
            entry("recording", LooperBlockEntity.RECORDING_TAG),
            entry("ticks", LooperBlockEntity.TICKS_TAG),
            entry("channel", EMIRecordItem.CHANNEL_TAG),
            entry("repeatTick", EMIRecordItem.REPEAT_TICK_TAG)
        ), field.get(null));
    }
}
