package com.cstav.evenmoreinstruments.item.emirecord;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.io.Reader;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks the records shipped in the mod's data, read the way {@link RecordRepository} loads them,
 * and record files as older EMI versions saved them in a world's {@code generated} folder.
 */
class BurnedRecordsTest {
    private static final String RECORDS_DIR = "data/evenmoreinstruments/evenmoreinstruments/records";
    /**
     * Files {@code /emirecord save} wrote before the channel was typed (NBT converted to JSON):
     * recorded notes carry {@code NoteType}, held ones {@code HeldPhase}
     */
    private static final String GENERATED_FIXTURES_DIR = "records-fixtures";

    static Stream<Path> records() throws IOException, URISyntaxException {
        return jsonFiles(RECORDS_DIR);
    }
    static Stream<Path> generatedRecords() throws IOException, URISyntaxException {
        return jsonFiles(GENERATED_FIXTURES_DIR);
    }
    static Stream<Path> allRecords() throws IOException, URISyntaxException {
        return Stream.concat(records(), generatedRecords());
    }

    private static Stream<Path> jsonFiles(final String dirName) throws IOException, URISyntaxException {
        final URL dir = BurnedRecordsTest.class.getClassLoader().getResource(dirName);
        assertNotNull(dir, dirName + " is on the classpath");

        try (final Stream<Path> files = Files.list(Path.of(dir.toURI()))) {
            return files.filter((file) -> file.toString().endsWith(".json")).sorted().toList().stream();
        }
    }

    @ParameterizedTest
    @MethodSource("records")
    void recordIsPlayable(final Path file) throws IOException {
        final RecordChannel channel = decode(file);

        assertTrue(channel.instrumentId().isPresent());
        assertFalse(channel.writable(), "Burned records aren't writable");
        assertTrue(channel.hasFootage());

        int lastTimestamp = 0;
        for (final RecordedNote note : channel.notes()) {
            assertTrue(note.soundIndex() >= 0);
            assertTrue(note.timestamp() >= 0);
            assertTrue(note.volume() > 0);
            lastTimestamp = Math.max(lastTimestamp, note.timestamp());
        }

        assertTrue(channel.repeatTick().orElseThrow() > lastTimestamp, "The record repeats after its last note");
    }

    /**
     * The file format must not change: same keys, nesting and value types, and optional keys left out exactly
     * where they were. {@code Writable} is written as a boolean and tapped notes as {@code TAPPED};
     * files holding {@code 0}/{@code 1} or {@code REGULAR} still read.
     */
    @ParameterizedTest
    @MethodSource("allRecords")
    void recordFileReencodesToTheSameJson(final Path file) throws IOException {
        final JsonElement original = asWrittenNow(read(file));
        final JsonElement reencoded = RecordChannel.CODEC.encodeStart(JsonOps.INSTANCE, decode(file)).getOrThrow();

        // Through text, as the file is written
        JsonAssertions.assertSameJson(original, JsonParser.parseString(reencoded.toString()));
    }

    @Test
    void writableReadsFromNumbersAndBooleans() {
        for (final String json : List.of("{\"Writable\": 1}", "{\"Writable\": true}")) {
            assertTrue(RecordChannel.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow().writable(), json);
        }
        for (final String json : List.of("{\"Writable\": 0}", "{\"Writable\": false}", "{}")) {
            assertFalse(RecordChannel.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow().writable(), json);
        }
    }

    /**
     * @return The file's JSON as it's written now: a numeric {@code Writable} as a boolean,
     * {@code REGULAR} note types as {@code TAPPED}
     */
    private static JsonElement asWrittenNow(final JsonElement json) {
        if (!(json instanceof JsonObject object))
            return json;

        if (object.get(EMIRecordItem.WRITABLE_TAG) instanceof JsonPrimitive writable && writable.isNumber()) {
            object.addProperty(EMIRecordItem.WRITABLE_TAG, writable.getAsInt() != 0);
        }
        if (object.get(EMIRecordItem.NOTES_TAG) instanceof JsonArray notes) {
            for (final JsonElement note : notes) {
                if (note instanceof JsonObject noteObject
                    && noteObject.get(EMIRecordItem.NOTE_TYPE) instanceof JsonPrimitive type
                    && type.getAsString().equals("REGULAR")
                ) {
                    noteObject.addProperty(EMIRecordItem.NOTE_TYPE, "TAPPED");
                }
            }
        }
        return json;
    }

    private static JsonElement read(final Path file) throws IOException {
        try (final Reader reader = Files.newBufferedReader(file)) {
            return JsonParser.parseReader(reader);
        }
    }
    private static RecordChannel decode(final Path file) throws IOException {
        return RecordChannel.CODEC.parse(JsonOps.INSTANCE, read(file)).getOrThrow();
    }
}
