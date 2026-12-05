package com.cstav.evenmoreinstruments.block.blockentity;

import com.cstav.evenmoreinstruments.block.util.WritableNoteType;
import com.cstav.evenmoreinstruments.item.emirecord.RecordRepository;
import com.cstav.evenmoreinstruments.util.CommonUtil;
import com.cstav.genshinstrument.networking.packet.instrument.NoteSoundMetadata;
import com.cstav.genshinstrument.networking.packet.instrument.util.HeldSoundPhase;
import com.cstav.genshinstrument.sound.NoteSound;
import com.cstav.genshinstrument.sound.held.HeldNoteSound;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

import static com.cstav.evenmoreinstruments.item.emirecord.BurnedRecordItem.BURNED_MEDIA_TAG;
import static com.cstav.evenmoreinstruments.item.emirecord.EMIRecordItem.*;

/**
 * A live view over a record's channel (footage) tag. Writes go straight to the tag,
 * so a channel read from a record stack writes into that stack.
 * <p>
 * Notes must only be changed through this class, as it indexes them by their timestamp.
 */
public final class LooperChannel {
    private final CompoundTag tag;
    /**
     * The notes grouped by their timestamp, in record order.
     * Built on the first lookup and dropped whenever the notes change.
     */
    private @Nullable Int2ObjectMap<List<CompoundTag>> notesByTick;

    public LooperChannel(final CompoundTag tag) {
        this.tag = tag;
    }

    /**
     * Resolves the channel of a record: its own channel tag, or a copy of its burned media.
     * @param recordData The record item's tag
     * @return The record's channel, if it has one
     */
    public static Optional<LooperChannel> fromRecordData(final CompoundTag recordData) {
        if (recordData.contains(CHANNEL_TAG, Tag.TAG_COMPOUND))
            return Optional.of(new LooperChannel(recordData.getCompound(CHANNEL_TAG)));

        if (recordData.contains(BURNED_MEDIA_TAG, Tag.TAG_STRING)) {
            return RecordRepository.getRecord(new ResourceLocation(recordData.getString(BURNED_MEDIA_TAG)))
                .map(LooperChannel::new);
        }

        return Optional.empty();
    }

    /**
     * @return The backing channel tag
     */
    public CompoundTag tag() {
        return tag;
    }


    public boolean hasFootage() {
        return tag.contains(NOTES_TAG, Tag.TAG_LIST) && !notes().isEmpty();
    }
    public int noteCount() {
        return notes().size();
    }

    public boolean isWritable() {
        return tag.getBoolean(WRITABLE_TAG);
    }
    public void setWritable(final boolean writable) {
        tag.putBoolean(WRITABLE_TAG, writable);
    }

    /**
     * @return The tick at which this channel ends a cycle, if it was set
     */
    public OptionalInt repeatTick() {
        return tag.contains(REPEAT_TICK_TAG)
            ? OptionalInt.of(tag.getInt(REPEAT_TICK_TAG))
            : OptionalInt.empty();
    }
    public void setRepeatTick(final int tick) {
        tag.putInt(REPEAT_TICK_TAG, tick);
    }

    public ResourceLocation instrumentId() {
        return new ResourceLocation(tag.getString(INSTRUMENT_ID_TAG));
    }
    public void setInstrumentId(final ResourceLocation instrumentId) {
        tag.putString(INSTRUMENT_ID_TAG, instrumentId.toString());
    }


    //#region Notes

    /**
     * @return The notes to play at the given tick, in record order
     */
    public List<CompoundTag> notesAt(final int tick) {
        if (notesByTick == null) {
            notesByTick = new Int2ObjectOpenHashMap<>();
            for (final Tag note : notes()) {
                final CompoundTag noteTag = (CompoundTag) note;
                notesByTick.computeIfAbsent(noteTag.getInt(TIMESTAMP_TAG), (t) -> new ArrayList<>()).add(noteTag);
            }
        }

        return notesByTick.getOrDefault(tick, List.of());
    }

    public void writeNote(final NoteSound sound, final NoteSoundMetadata soundMeta, final int timestamp) {
        final CompoundTag noteTag = serializeNoteMeta(WritableNoteType.REGULAR, soundMeta, timestamp);

        noteTag.putInt(SOUND_INDEX_TAG, sound.index);
        noteTag.putString(SOUND_TYPE_TAG, sound.baseSoundLocation.toString());

        appendNote(noteTag);
    }
    public void writeHeldNote(final HeldNoteSound sound, final HeldSoundPhase phase,
                              final NoteSoundMetadata soundMeta, final int timestamp) {
        final CompoundTag noteTag = serializeNoteMeta(WritableNoteType.HELD, soundMeta, timestamp);

        noteTag.putInt(SOUND_INDEX_TAG, sound.index());
        noteTag.putString(SOUND_TYPE_TAG, sound.baseSoundLocation().toString());
        noteTag.putString(HELD_PHASE, phase.name());

        appendNote(noteTag);
    }

    public void clearNotes() {
        tag.remove(NOTES_TAG);
        notesByTick = null;
    }

    private ListTag notes() {
        return tag.getList(NOTES_TAG, Tag.TAG_COMPOUND);
    }
    private void appendNote(final CompoundTag noteTag) {
        CommonUtil.getOrCreateListTag(tag, NOTES_TAG).add(noteTag);
        notesByTick = null;
    }

    private static CompoundTag serializeNoteMeta(final WritableNoteType type, final NoteSoundMetadata soundMeta,
                                                 final int timestamp) {
        final CompoundTag noteTag = new CompoundTag();

        noteTag.putInt(PITCH_TAG, soundMeta.pitch());
        noteTag.putFloat(VOLUME_TAG, toStoredVolume(soundMeta.volume()));
        noteTag.putInt(TIMESTAMP_TAG, timestamp);
        noteTag.putString(NOTE_TYPE, type.name());

        return noteTag;
    }

    //#endregion


    /**
     * Records store a note's volume (0-100) as a fraction of 1
     */
    static float toStoredVolume(final int volume) {
        return volume / 100f;
    }
    static int fromStoredVolume(final float storedVolume) {
        return Math.round(storedVolume * 100);
    }
}
