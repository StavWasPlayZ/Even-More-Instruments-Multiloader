package com.cstav.evenmoreinstruments.util.migration;

import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.item.emirecord.EMIRecordItem;
import com.cstav.evenmoreinstruments.item.emirecord.RecordChannel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.Map;

import static java.util.Map.entry;
import static org.junit.jupiter.api.Assertions.*;

class LegacyLooperMigrationTest {

    @Test
    void legacyLooperGivesUpItsFootage() {
        final CompoundTag note = new CompoundTag();
        note.putInt("pitch", 2);
        note.putFloat("volume", .5f);
        note.putInt("soundIndex", 1);
        note.putString("soundType", "evenmoreinstruments:guitar_note_0");
        note.putInt("timestamp", 4);
        final ListTag notes = new ListTag();
        notes.add(note);

        final CompoundTag channel = new CompoundTag();
        channel.putString("instrumentId", "evenmoreinstruments:guitar");
        channel.put("notes", notes);

        final CompoundTag looperData = new CompoundTag();
        looperData.put("channel", channel);
        looperData.putInt("repeatTick", 10);
        looperData.putInt("ticks", 3);
        looperData.putBoolean("recording", false);

        final RecordChannel migrated = LegacyLooperMigration.migrate(looperData).orElseThrow();

        final CompoundTag expectedNote = new CompoundTag();
        expectedNote.putInt(EMIRecordItem.PITCH_TAG, 2);
        expectedNote.putFloat(EMIRecordItem.VOLUME_TAG, .5f);
        expectedNote.putInt(EMIRecordItem.SOUND_INDEX_TAG, 1);
        expectedNote.putString(EMIRecordItem.SOUND_TYPE_TAG, "evenmoreinstruments:guitar_note_0");
        expectedNote.putInt(EMIRecordItem.TIMESTAMP_TAG, 4);
        final ListTag expectedNotes = new ListTag();
        expectedNotes.add(expectedNote);

        final CompoundTag expectedChannel = new CompoundTag();
        expectedChannel.putString(EMIRecordItem.INSTRUMENT_ID_TAG, "evenmoreinstruments:guitar");
        expectedChannel.put(EMIRecordItem.NOTES_TAG, expectedNotes);
        expectedChannel.putBoolean(EMIRecordItem.WRITABLE_TAG, false);
        expectedChannel.putInt(EMIRecordItem.REPEAT_TICK_TAG, 10);
        assertEquals(RecordChannel.CODEC.parse(NbtOps.INSTANCE, expectedChannel).getOrThrow(), migrated);

        final CompoundTag expectedLooper = new CompoundTag();
        expectedLooper.putInt(LooperBlockEntity.TICKS_TAG, 3);
        expectedLooper.putBoolean(LooperBlockEntity.RECORDING_TAG, false);
        assertEquals(expectedLooper, looperData, "The looper keeps its own state under the current keys");
    }

    @Test
    void currentLooperIsNotLegacy() {
        final CompoundTag looperData = new CompoundTag();
        looperData.putInt(LooperBlockEntity.TICKS_TAG, 3);

        assertTrue(LegacyLooperMigration.migrate(looperData).isEmpty());
        assertEquals(1, looperData.size(), "Reading doesn't change a current looper");
    }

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
