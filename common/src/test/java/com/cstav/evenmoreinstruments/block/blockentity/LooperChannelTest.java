package com.cstav.evenmoreinstruments.block.blockentity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.OptionalInt;

import static com.cstav.evenmoreinstruments.item.emirecord.EMIRecordItem.*;
import static org.junit.jupiter.api.Assertions.*;

class LooperChannelTest {

    @Test
    void everyVolumeSurvivesItsRoundTrip() {
        for (int volume = 0; volume <= 100; volume++) {
            assertEquals(volume, LooperChannel.fromStoredVolume(LooperChannel.toStoredVolume(volume)));
        }
    }

    @Test
    void storedVolumeKeepsItsFormat() {
        assertEquals(.53f, LooperChannel.toStoredVolume(53));
        assertEquals(53, LooperChannel.fromStoredVolume(.53f));
    }


    @Test
    void notesAtGroupsByTimestampInRecordOrder() {
        final CompoundTag first = note(5, 1), second = note(5, 2), other = note(7, 3);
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
    void writesGoToTheBackingTag() {
        final CompoundTag tag = new CompoundTag();
        final LooperChannel channel = new LooperChannel(tag);

        channel.setWritable(true);
        channel.setRepeatTick(40);

        assertTrue(tag.getBooleanOr(WRITABLE_TAG, false));
        assertEquals(40, tag.getIntOr(REPEAT_TICK_TAG, 0));
        assertSame(tag, channel.tag());
    }

    @Test
    void repeatTickIsEmptyUntilSet() {
        final LooperChannel channel = new LooperChannel(new CompoundTag());
        assertEquals(OptionalInt.empty(), channel.repeatTick());

        channel.setRepeatTick(0);
        assertEquals(OptionalInt.of(0), channel.repeatTick());
    }

    @Test
    void everyChangeIsReported() {
        final int[] changes = {0};
        final LooperChannel channel = new LooperChannel(new CompoundTag(), () -> changes[0]++);

        channel.setWritable(true);
        channel.setRepeatTick(40);
        channel.setInstrumentId(Identifier.fromNamespaceAndPath("genshinstrument", "lyre"));
        channel.clearNotes();

        assertEquals(4, changes[0]);
    }


    private static LooperChannel channelWith(final CompoundTag... notes) {
        final ListTag list = new ListTag();
        list.addAll(List.of(notes));

        final CompoundTag tag = new CompoundTag();
        tag.put(NOTES_TAG, list);
        return new LooperChannel(tag);
    }

    private static CompoundTag note(final int timestamp, final int pitch) {
        final CompoundTag note = new CompoundTag();
        note.putInt(TIMESTAMP_TAG, timestamp);
        note.putInt(PITCH_TAG, pitch);
        return note;
    }
}
