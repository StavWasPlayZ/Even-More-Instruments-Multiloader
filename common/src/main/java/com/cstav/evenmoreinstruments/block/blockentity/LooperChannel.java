package com.cstav.evenmoreinstruments.block.blockentity;
import com.cstav.evenmoreinstruments.item.component.ModDataComponents;
import com.cstav.evenmoreinstruments.item.emirecord.RecordChannel;
import com.cstav.evenmoreinstruments.item.emirecord.RecordRepository;
import com.cstav.evenmoreinstruments.item.emirecord.RecordedNote;
import com.cstav.genshinstrument.networking.packet.instrument.NoteSoundMetadata;
import com.cstav.genshinstrument.networking.packet.instrument.util.HeldSoundPhase;
import com.cstav.genshinstrument.sound.NoteSound;
import com.cstav.genshinstrument.sound.held.HeldNoteSound;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Consumer;

/**
 * A looper's working copy of a record's {@link RecordChannel}: a mutable buffer, so recording a note only appends
 * to it. {@link #flush()} writes the changes back as one immutable channel, for a record stack into its
 * {@link ModDataComponents#CHANNEL}; the looper flushes when recording stops, when it saves and before the record
 * leaves it.
 * <p>
 * Notes must only be changed through this class, as it indexes them by their timestamp.
 */
public final class LooperChannel {
    private boolean writable;
    private @Nullable ResourceLocation instrumentId;
    private @Nullable Integer repeatTick;
    private final List<RecordedNote> notes;

    /**
     * Receives the channel on every {@link #flush()} with changes
     */
    private final Consumer<RecordChannel> writeBack;
    private boolean dirty = false;

    /**
     * The notes grouped by their timestamp, in record order.
     * Built on the first lookup, extended by new notes and dropped when the notes are cleared.
     */
    private @Nullable Int2ObjectMap<List<RecordedNote>> notesByTick;

    public LooperChannel(final RecordChannel channel) {
        this(channel, (changed) -> {});
    }
    /**
     * @param writeBack Receives the channel on every {@link #flush()} with changes
     */
    public LooperChannel(final RecordChannel channel, final Consumer<RecordChannel> writeBack) {
        this.writable = channel.writable();
        this.instrumentId = channel.instrumentId().orElse(null);
        this.repeatTick = channel.repeatTick().orElse(null);
        this.notes = new ArrayList<>(channel.notes());
        this.writeBack = writeBack;
    }

    /**
     * Resolves the channel of a record: its own channel, or its burned media's.
     * Flushed changes to the record's own channel are written back to the record.
     * @param record The record item
     * @return The record's channel, if it has one
     */
    public static Optional<LooperChannel> fromRecord(final ItemStack record) {
        final RecordChannel channel = record.get(ModDataComponents.CHANNEL.get());
        if (channel != null)
            return Optional.of(new LooperChannel(channel, (changed) -> record.set(ModDataComponents.CHANNEL.get(), changed)));

        final ResourceLocation burnedMedia = record.get(ModDataComponents.BURNED_MEDIA.get());
        if (burnedMedia != null)
            return RecordRepository.getRecord(burnedMedia).map(LooperChannel::new);

        return Optional.empty();
    }

    /**
     * @return The channel as it is now, flushed or not
     */
    public RecordChannel snapshot() {
        return new RecordChannel(writable, Optional.ofNullable(instrumentId), Optional.ofNullable(repeatTick), notes);
    }

    /**
     * Writes the changes since the last flush back, if there are any
     */
    public void flush() {
        if (!dirty)
            return;

        dirty = false;
        writeBack.accept(snapshot());
    }


    public boolean hasFootage() {
        return !notes.isEmpty();
    }
    public int noteCount() {
        return notes.size();
    }

    public boolean isWritable() {
        return writable;
    }
    public void setWritable(final boolean writable) {
        this.writable = writable;
        dirty = true;
    }

    /**
     * @return The tick at which this channel ends a cycle, if it was set
     */
    public OptionalInt repeatTick() {
        return (repeatTick == null) ? OptionalInt.empty() : OptionalInt.of(repeatTick);
    }
    public void setRepeatTick(final int tick) {
        repeatTick = tick;
        dirty = true;
    }

    /**
     * @return The instrument the channel was recorded with; empty until something is recorded into it
     */
    public Optional<ResourceLocation> instrumentId() {
        return Optional.ofNullable(instrumentId);
    }
    public void setInstrumentId(final ResourceLocation instrumentId) {
        this.instrumentId = instrumentId;
        dirty = true;
    }


    //#region Notes

    /**
     * @return The notes to play at the given tick, in record order
     */
    public List<RecordedNote> notesAt(final int tick) {
        if (notesByTick == null) {
            notesByTick = new Int2ObjectOpenHashMap<>();
            for (final RecordedNote note : notes) {
                cacheNoteByTick(notesByTick, note);
            }
        }

        return notesByTick.getOrDefault(tick, List.of());
    }

    public void writeNote(final NoteSound sound, final NoteSoundMetadata soundMeta, final int timestamp) {
        appendNote(RecordedNote.tapped(sound, soundMeta, timestamp));
    }
    public void writeHeldNote(final HeldNoteSound sound, final HeldSoundPhase phase,
                              final NoteSoundMetadata soundMeta, final int timestamp) {
        appendNote(RecordedNote.held(sound, phase, soundMeta, timestamp));
    }

    public void clearNotes() {
        notes.clear();
        notesByTick = null;
        dirty = true;
    }

    private void appendNote(final RecordedNote note) {
        notes.add(note);

        if (notesByTick != null) {
            cacheNoteByTick(notesByTick, note);
        }

        dirty = true;
    }

    /**
     * Adds the note to its tick's list
     */
    private static void cacheNoteByTick(final Int2ObjectMap<List<RecordedNote>> notesByTick, final RecordedNote note) {
        notesByTick.computeIfAbsent(note.timestamp(), (t) -> new ArrayList<>()).add(note);
    }

    //#endregion

}
