package com.cstav.evenmoreinstruments.item.emirecord;

import com.cstav.evenmoreinstruments.block.util.WritableNoteType;
import com.cstav.genshinstrument.networking.packet.instrument.util.HeldSoundPhase;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.io.Reader;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static com.cstav.evenmoreinstruments.item.emirecord.EMIRecordItem.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks the records shipped in the mod's data, read the way {@link RecordRepository} loads them.
 */
class BurnedRecordsTest {
    private static final String RECORDS_DIR = "data/evenmoreinstruments/evenmoreinstruments/records";

    static Stream<Path> records() throws IOException, URISyntaxException {
        final URL dir = BurnedRecordsTest.class.getClassLoader().getResource(RECORDS_DIR);
        assertNotNull(dir, "The records folder is on the classpath");

        try (final Stream<Path> files = Files.list(Path.of(dir.toURI()))) {
            return files.filter((file) -> file.toString().endsWith(".json")).sorted().toList().stream();
        }
    }

    @ParameterizedTest
    @MethodSource("records")
    void recordIsPlayable(final Path file) throws IOException {
        final CompoundTag channel = load(file);

        assertDoesNotThrow(() -> ResourceLocation.parse(channel.getString(INSTRUMENT_ID_TAG)));
        assertTrue(channel.contains(INSTRUMENT_ID_TAG, Tag.TAG_STRING));
        assertFalse(channel.getBoolean(WRITABLE_TAG), "Burned records aren't writable");

        final ListTag notes = channel.getList(NOTES_TAG, Tag.TAG_COMPOUND);
        assertFalse(notes.isEmpty());

        int lastTimestamp = 0;
        for (int i = 0; i < notes.size(); i++) {
            final CompoundTag note = notes.getCompound(i);
            assertNoteIsValid(note);
            lastTimestamp = Math.max(lastTimestamp, note.getInt(TIMESTAMP_TAG));
        }

        assertTrue(channel.getInt(REPEAT_TICK_TAG) > lastTimestamp, "The record repeats after its last note");
    }

    private static void assertNoteIsValid(final CompoundTag note) {
        assertTrue(note.contains(SOUND_TYPE_TAG, Tag.TAG_STRING));
        assertDoesNotThrow(() -> ResourceLocation.parse(note.getString(SOUND_TYPE_TAG)));

        for (final String numeric : new String[] {SOUND_INDEX_TAG, PITCH_TAG, VOLUME_TAG, TIMESTAMP_TAG}) {
            assertTrue(note.contains(numeric, Tag.TAG_ANY_NUMERIC), numeric + " is a number");
        }
        assertTrue(note.getInt(SOUND_INDEX_TAG) >= 0);
        assertTrue(note.getInt(TIMESTAMP_TAG) >= 0);
        assertTrue(note.getFloat(VOLUME_TAG) > 0);

        if (note.contains(NOTE_TYPE)) {
            assertDoesNotThrow(() -> WritableNoteType.valueOf(note.getString(NOTE_TYPE)));
        }
        if (note.contains(HELD_PHASE)) {
            assertDoesNotThrow(() -> HeldSoundPhase.valueOf(note.getString(HELD_PHASE)));
        }
    }

    @Test
    void nbtReadsTheSameAfterAJsonRoundTrip() {
        final CompoundTag note = new CompoundTag();
        note.putInt(TIMESTAMP_TAG, 42);
        note.putInt(REPEAT_TICK_TAG, 100_000);
        note.putFloat(VOLUME_TAG, .7f);
        note.putBoolean(WRITABLE_TAG, true);
        note.putString(SOUND_TYPE_TAG, "evenmoreinstruments:records_test_sound");

        final CompoundTag converted = jsonRoundTrip(note);

        assertEquals(42, converted.getInt(TIMESTAMP_TAG));
        assertEquals(100_000, converted.getInt(REPEAT_TICK_TAG));
        assertEquals(.7f, converted.getFloat(VOLUME_TAG));
        assertTrue(converted.getBoolean(WRITABLE_TAG));
        assertEquals(note.getString(SOUND_TYPE_TAG), converted.getString(SOUND_TYPE_TAG));
    }

    @Test
    void jsonNumbersLoadAsTheSmallestFittingType() {
        final CompoundTag tag = new CompoundTag();
        tag.putInt("byte", 42);
        tag.putInt("short", 1000);
        tag.putInt("int", 100_000);
        tag.putFloat("whole", 1f);
        tag.putFloat("fraction", .7f);

        final CompoundTag converted = jsonRoundTrip(tag);

        assertEquals(Tag.TAG_BYTE, converted.getTagType("byte"));
        assertEquals(Tag.TAG_SHORT, converted.getTagType("short"));
        assertEquals(Tag.TAG_INT, converted.getTagType("int"));
        assertEquals(Tag.TAG_BYTE, converted.getTagType("whole"));
        assertEquals(Tag.TAG_DOUBLE, converted.getTagType("fraction"));
    }

    private static CompoundTag jsonRoundTrip(final CompoundTag tag) {
        final JsonElement json = NbtOps.INSTANCE.convertTo(JsonOps.INSTANCE, tag);
        return (CompoundTag) JsonOps.INSTANCE.convertTo(NbtOps.INSTANCE, json);
    }

    private static CompoundTag load(final Path file) throws IOException {
        try (final Reader reader = Files.newBufferedReader(file)) {
            return (CompoundTag) JsonOps.INSTANCE.convertTo(NbtOps.INSTANCE, JsonParser.parseReader(reader));
        }
    }
}
