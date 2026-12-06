package com.cstav.evenmoreinstruments.item.emirecord;

import com.cstav.evenmoreinstruments.block.util.WritableNoteType;
import com.cstav.genshinstrument.networking.packet.instrument.util.HeldSoundPhase;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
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

        assertDoesNotThrow(() -> Identifier.parse(channel.getStringOr(INSTRUMENT_ID_TAG, "")));
        assertTrue(channel.get(INSTRUMENT_ID_TAG) instanceof StringTag);
        assertFalse(channel.getBooleanOr(WRITABLE_TAG, false), "Burned records aren't writable");

        final ListTag notes = channel.getListOrEmpty(NOTES_TAG);
        assertFalse(notes.isEmpty());

        int lastTimestamp = 0;
        for (int i = 0; i < notes.size(); i++) {
            final CompoundTag note = notes.getCompoundOrEmpty(i);
            assertNoteIsValid(note);
            lastTimestamp = Math.max(lastTimestamp, note.getIntOr(TIMESTAMP_TAG, 0));
        }

        assertTrue(channel.getIntOr(REPEAT_TICK_TAG, 0) > lastTimestamp, "The record repeats after its last note");
    }

    private static void assertNoteIsValid(final CompoundTag note) {
        assertTrue(note.get(SOUND_TYPE_TAG) instanceof StringTag);
        assertDoesNotThrow(() -> Identifier.parse(note.getStringOr(SOUND_TYPE_TAG, "")));

        for (final String numeric : new String[] {SOUND_INDEX_TAG, PITCH_TAG, VOLUME_TAG, TIMESTAMP_TAG}) {
            assertTrue(note.get(numeric) instanceof NumericTag, numeric + " is a number");
        }
        assertTrue(note.getIntOr(SOUND_INDEX_TAG, 0) >= 0);
        assertTrue(note.getIntOr(TIMESTAMP_TAG, 0) >= 0);
        assertTrue(note.getFloatOr(VOLUME_TAG, 0) > 0);

        if (note.contains(NOTE_TYPE)) {
            assertDoesNotThrow(() -> WritableNoteType.valueOf(note.getStringOr(NOTE_TYPE, "")));
        }
        if (note.contains(HELD_PHASE)) {
            assertDoesNotThrow(() -> HeldSoundPhase.valueOf(note.getStringOr(HELD_PHASE, "")));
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

        assertEquals(42, converted.getIntOr(TIMESTAMP_TAG, 0));
        assertEquals(100_000, converted.getIntOr(REPEAT_TICK_TAG, 0));
        assertEquals(.7f, converted.getFloatOr(VOLUME_TAG, 0));
        assertTrue(converted.getBooleanOr(WRITABLE_TAG, false));
        assertEquals(note.getStringOr(SOUND_TYPE_TAG, ""), converted.getStringOr(SOUND_TYPE_TAG, ""));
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

        assertEquals(Tag.TAG_BYTE, converted.get("byte").getId());
        assertEquals(Tag.TAG_SHORT, converted.get("short").getId());
        assertEquals(Tag.TAG_INT, converted.get("int").getId());
        assertEquals(Tag.TAG_BYTE, converted.get("whole").getId());
        assertEquals(Tag.TAG_DOUBLE, converted.get("fraction").getId());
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
