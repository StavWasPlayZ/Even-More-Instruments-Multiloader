package com.cstav.evenmoreinstruments.block.blockentity;

import com.cstav.evenmoreinstruments.block.util.WritableNoteType;
import com.cstav.evenmoreinstruments.item.emirecord.RecordChannel;
import com.cstav.evenmoreinstruments.item.emirecord.RecordedNote;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

import static org.junit.jupiter.api.Assertions.*;

class LooperChannelTest {
    private static final ResourceLocation LYRE = ResourceLocation.fromNamespaceAndPath("genshinstrument", "windsong_lyre");

    @Test
    void notesAtGroupsByTimestampInRecordOrder() {
        final RecordedNote first = note(5, 1), second = note(5, 2), other = note(7, 3);
        final LooperChannel channel = channelWith(first, other, second);

        assertEquals(List.of(first, second), channel.notesAt(5));
        assertEquals(List.of(other), channel.notesAt(7));
        assertTrue(channel.notesAt(6).isEmpty());
    }

    @Test
    void notesAtSeesNotesChangedThroughTheChannel() {
        final LooperChannel channel = channelWith(note(5, 1));
        assertEquals(1, channel.notesAt(5).size());

        channel.clearNotes();
        assertTrue(channel.notesAt(5).isEmpty());
        assertFalse(channel.hasFootage());
        assertEquals(0, channel.noteCount());
    }

    @Test
    void changesWaitForAFlush() {
        final List<RecordChannel> written = new ArrayList<>();
        final LooperChannel channel = new LooperChannel(RecordChannel.EMPTY_WRITABLE, written::add);

        channel.setInstrumentId(LYRE);
        channel.setRepeatTick(40);
        channel.setWritable(false);
        assertTrue(written.isEmpty(), "Changes are buffered until flushed");

        channel.flush();
        assertEquals(List.of(new RecordChannel(false, Optional.of(LYRE), Optional.of(40), List.of())), written);

        channel.flush();
        assertEquals(1, written.size(), "A flush without changes writes nothing");
    }

    @Test
    void snapshotHoldsTheBufferedChanges() {
        final LooperChannel channel = channelWith(note(0, 1));
        channel.clearNotes();
        channel.setRepeatTick(8);

        assertEquals(new RecordChannel(true, Optional.empty(), Optional.of(8), List.of()), channel.snapshot());
    }

    @Test
    void repeatTickAndInstrumentAreEmptyUntilSet() {
        final LooperChannel channel = new LooperChannel(RecordChannel.EMPTY_WRITABLE);
        assertEquals(OptionalInt.empty(), channel.repeatTick());
        assertEquals(Optional.empty(), channel.instrumentId());

        channel.setRepeatTick(0);
        channel.setInstrumentId(LYRE);
        assertEquals(OptionalInt.of(0), channel.repeatTick());
        assertEquals(Optional.of(LYRE), channel.instrumentId());
    }


    private static LooperChannel channelWith(final RecordedNote... notes) {
        return new LooperChannel(new RecordChannel(true, Optional.empty(), Optional.empty(), List.of(notes)));
    }

    private static RecordedNote note(final int timestamp, final int pitch) {
        return new RecordedNote(pitch, 1, timestamp, Optional.of(WritableNoteType.REGULAR), 0, LYRE, Optional.empty());
    }
}
