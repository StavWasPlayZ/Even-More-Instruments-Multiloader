package com.cstav.evenmoreinstruments.block.blockentity;
import com.cstav.evenmoreinstruments.block.util.WritableNoteType;
import com.cstav.evenmoreinstruments.item.component.ModDataComponents;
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
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

import static com.cstav.evenmoreinstruments.item.emirecord.EMIRecordItem.*;

/**
 * A live view over a record's channel (footage) tag. Writes go straight to the tag and are then
 * reported, so a channel read from a record stack writes back into that stack's
 * {@link ModDataComponents#CHANNEL}.
 * <p>
 * Notes must only be changed through this class, as it indexes them by their timestamp.
 */
public final class LooperChannel {
    private final CompoundTag tag;
    /**
     * Runs after every change to the tag
     */
    private final Runnable onChange;
    /**
     * The notes grouped by their timestamp, in record order.
     * Built on the first lookup and dropped whenever the notes change.
     */
    private @Nullable Int2ObjectMap<List<CompoundTag>> notesByTick;

    public LooperChannel(final CompoundTag tag) {
        this(tag, () -> {});
    }
    /**
     * @param onChange Runs after every change to {@code tag}
     */
    public LooperChannel(final CompoundTag tag, final Runnable onChange) {
        this.tag = tag;
        this.onChange = onChange;
    }

    /**
     * Resolves the channel of a record: its own channel, or a copy of its burned media.
     * Changes to the record's own channel are written back to the record.
     * @param record The record item
     * @return The record's channel, if it has one
     */
    public static Optional<LooperChannel> fromRecord(final ItemStack record) {
        final CustomData channel = record.get(ModDataComponents.CHANNEL.get());
        if (channel != null) {
            final CompoundTag tag = channel.copyTag();
            return Optional.of(new LooperChannel(tag, () ->
                record.set(ModDataComponents.CHANNEL.get(), CustomData.of(tag))
            ));
        }

        final Identifier burnedMedia = record.get(ModDataComponents.BURNED_MEDIA.get());
        if (burnedMedia != null)
            return RecordRepository.getRecord(burnedMedia).map(LooperChannel::new);

        return Optional.empty();
    }

    /**
     * @return The backing channel tag
     */
    public CompoundTag tag() {
        return tag;
    }


    public boolean hasFootage() {
        return !notes().isEmpty();
    }
    public int noteCount() {
        return notes().size();
    }

    public boolean isWritable() {
        return tag.getBooleanOr(WRITABLE_TAG, false);
    }
    public void setWritable(final boolean writable) {
        tag.putBoolean(WRITABLE_TAG, writable);
        onChange.run();
    }

    /**
     * @return The tick at which this channel ends a cycle, if it was set
     */
    public OptionalInt repeatTick() {
        return tag.getInt(REPEAT_TICK_TAG)
            .map(OptionalInt::of)
            .orElseGet(OptionalInt::empty);
    }
    public void setRepeatTick(final int tick) {
        tag.putInt(REPEAT_TICK_TAG, tick);
        onChange.run();
    }

    public Identifier instrumentId() {
        return Identifier.parse(tag.getStringOr(INSTRUMENT_ID_TAG, ""));
    }
    public void setInstrumentId(final Identifier instrumentId) {
        tag.putString(INSTRUMENT_ID_TAG, instrumentId.toString());
        onChange.run();
    }


    //#region Notes

    /**
     * @return The notes to play at the given tick, in record order
     */
    public List<CompoundTag> notesAt(final int tick) {
        if (notesByTick == null) {
            notesByTick = new Int2ObjectOpenHashMap<>();
            notes().compoundStream().forEach((noteTag) ->
                notesByTick.computeIfAbsent(noteTag.getIntOr(TIMESTAMP_TAG, 0), (t) -> new ArrayList<>()).add(noteTag)
            );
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
        onChange.run();
    }

    private ListTag notes() {
        return tag.getListOrEmpty(NOTES_TAG);
    }
    private void appendNote(final CompoundTag noteTag) {
        CommonUtil.getOrCreateListTag(tag, NOTES_TAG).add(noteTag);
        notesByTick = null;
        onChange.run();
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
