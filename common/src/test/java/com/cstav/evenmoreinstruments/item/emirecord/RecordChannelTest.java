package com.cstav.evenmoreinstruments.item.emirecord;

import com.cstav.evenmoreinstruments.block.util.WritableNoteType;
import com.cstav.genshinstrument.networking.packet.instrument.util.HeldSoundPhase;
import io.netty.buffer.Unpooled;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static com.cstav.evenmoreinstruments.item.emirecord.EMIRecordItem.*;
import static org.junit.jupiter.api.Assertions.*;

class RecordChannelTest {
    private static final ResourceLocation KEYBOARD = ResourceLocation.fromNamespaceAndPath("evenmoreinstruments", "keyboard");

    private static final RecordChannel RECORDED = new RecordChannel(false, Optional.of(KEYBOARD), Optional.of(30), List.of(
        new RecordedNote(2, .53f, 0, Optional.of(WritableNoteType.REGULAR), 4, KEYBOARD, Optional.empty()),
        new RecordedNote(-1, 1, 3, Optional.of(WritableNoteType.HELD), 0, KEYBOARD, Optional.of(HeldSoundPhase.ATTACK)),
        new RecordedNote(0, 1, 5, Optional.empty(), 1, KEYBOARD, Optional.empty())
    ));

    /**
     * The untyped compound EMI wrote for {@link #RECORDED} before, with the same NBT types
     */
    private static CompoundTag untypedRecorded() {
        final CompoundTag regular = new CompoundTag();
        regular.putInt(PITCH_TAG, 2);
        regular.putFloat(VOLUME_TAG, .53f);
        regular.putInt(TIMESTAMP_TAG, 0);
        regular.putString(NOTE_TYPE, "REGULAR");
        regular.putInt(SOUND_INDEX_TAG, 4);
        regular.putString(SOUND_TYPE_TAG, KEYBOARD.toString());

        final CompoundTag held = new CompoundTag();
        held.putInt(PITCH_TAG, -1);
        held.putFloat(VOLUME_TAG, 1);
        held.putInt(TIMESTAMP_TAG, 3);
        held.putString(NOTE_TYPE, "HELD");
        held.putInt(SOUND_INDEX_TAG, 0);
        held.putString(SOUND_TYPE_TAG, KEYBOARD.toString());
        held.putString(HELD_PHASE, "ATTACK");

        // Recorded before held notes existed
        final CompoundTag old = new CompoundTag();
        old.putInt(PITCH_TAG, 0);
        old.putFloat(VOLUME_TAG, 1);
        old.putInt(TIMESTAMP_TAG, 5);
        old.putInt(SOUND_INDEX_TAG, 1);
        old.putString(SOUND_TYPE_TAG, KEYBOARD.toString());

        final ListTag notes = new ListTag();
        notes.add(regular);
        notes.add(held);
        notes.add(old);

        final CompoundTag channel = new CompoundTag();
        channel.putBoolean(WRITABLE_TAG, false);
        channel.putString(INSTRUMENT_ID_TAG, KEYBOARD.toString());
        channel.putInt(REPEAT_TICK_TAG, 30);
        channel.put(NOTES_TAG, notes);
        return channel;
    }

    @Test
    void savesTheUntypedShape() {
        assertEquals(untypedRecorded(), RecordChannel.CODEC.encodeStart(NbtOps.INSTANCE, RECORDED).getOrThrow());
    }

    @Test
    void readsTheUntypedShape() {
        assertEquals(RECORDED, decode(untypedRecorded()));
    }

    @Test
    void emptyWritableRecordSavesOnlyWritable() {
        final CompoundTag expected = new CompoundTag();
        expected.putBoolean(WRITABLE_TAG, true);

        assertEquals(expected, RecordChannel.CODEC.encodeStart(NbtOps.INSTANCE, RecordChannel.EMPTY_WRITABLE).getOrThrow());
        assertEquals(RecordChannel.EMPTY_WRITABLE, decode(expected));
    }

    @Test
    void missingWritableReadsAsUnwritable() {
        final CompoundTag tag = untypedRecorded();
        tag.remove(WRITABLE_TAG);

        assertFalse(decode(tag).writable());
    }

    @Test
    void unreadableNotesAreSkipped() {
        final CompoundTag tag = untypedRecorded();
        final ListTag notes = tag.getList(NOTES_TAG, Tag.TAG_COMPOUND);
        notes.getCompound(0).remove(SOUND_TYPE_TAG);
        notes.getCompound(1).putString(SOUND_TYPE_TAG, "Not A Location");

        assertEquals(List.of(RECORDED.notes().get(2)), decode(tag).notes());
    }

    @Test
    void unknownNoteTypeReadsAsAbsent() {
        final CompoundTag tag = untypedRecorded();
        tag.getList(NOTES_TAG, Tag.TAG_COMPOUND).getCompound(0).putString(NOTE_TYPE, "WHISTLED");

        final RecordedNote note = decode(tag).notes().getFirst();
        assertEquals(Optional.empty(), note.noteType());
        assertEquals(WritableNoteType.REGULAR, note.type());
    }

    @Test
    void streamCodecRoundTrips() {
        final FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        RecordChannel.STREAM_CODEC.encode(buf, RECORDED);

        assertEquals(RECORDED, RecordChannel.STREAM_CODEC.decode(buf));
        assertEquals(0, buf.readableBytes());
    }

    @Test
    void everyVolumeSurvivesItsRoundTrip() {
        for (int volume = 0; volume <= 100; volume++) {
            assertEquals(volume, RecordedNote.fromStoredVolume(RecordedNote.toStoredVolume(volume)));
        }
    }

    @Test
    void storedVolumeKeepsItsFormat() {
        assertEquals(.53f, RecordedNote.toStoredVolume(53));
        assertEquals(53, RecordedNote.fromStoredVolume(.53f));
    }


    private static RecordChannel decode(final Tag tag) {
        return RecordChannel.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
    }
}
