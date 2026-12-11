package com.cstav.evenmoreinstruments.item.emirecord;

import com.cstav.evenmoreinstruments.block.util.WritableNoteType;
import com.cstav.genshinstrument.networking.packet.instrument.NoteSoundMetadata;
import com.cstav.genshinstrument.networking.packet.instrument.util.HeldSoundPhase;
import com.cstav.genshinstrument.sound.NoteSound;
import com.cstav.genshinstrument.sound.held.HeldNoteSound;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

import java.util.Optional;

import static com.cstav.evenmoreinstruments.item.emirecord.EMIRecordItem.*;

/**
 * A note in a {@link RecordChannel}.
 * <p>
 * {@link #noteType} and {@link #heldPhase} stay absent where they were: notes recorded before held notes existed,
 * and the built-in records, have no {@code NoteType}; only held notes have a {@code HeldPhase}.
 *
 * @param pitch The note's pitch
 * @param volume The volume as a fraction of 1, see {@link #toStoredVolume}
 * @param timestamp The looper tick the note plays at
 * @param noteType Regular or held; {@link WritableNoteType#REGULAR} when absent
 * @param soundIndex The note's index in its sound type
 * @param soundType The base location of the note's {@link NoteSound}s or {@link HeldNoteSound}s
 * @param heldPhase A held note's phase
 */
public record RecordedNote(int pitch, float volume, int timestamp, Optional<WritableNoteType> noteType,
                           int soundIndex, Identifier soundType, Optional<HeldSoundPhase> heldPhase) {

    public static final Codec<RecordedNote> CODEC = RecordCodecBuilder.create((instance) -> instance.group(
        Codec.INT.fieldOf(PITCH_TAG).forGetter(RecordedNote::pitch),
        Codec.FLOAT.fieldOf(VOLUME_TAG).forGetter(RecordedNote::volume),
        Codec.INT.fieldOf(TIMESTAMP_TAG).forGetter(RecordedNote::timestamp),
        enumCodec(WritableNoteType.class).lenientOptionalFieldOf(NOTE_TYPE).forGetter(RecordedNote::noteType),
        Codec.INT.fieldOf(SOUND_INDEX_TAG).forGetter(RecordedNote::soundIndex),
        Identifier.CODEC.fieldOf(SOUND_TYPE_TAG).forGetter(RecordedNote::soundType),
        enumCodec(HeldSoundPhase.class).lenientOptionalFieldOf(HELD_PHASE).forGetter(RecordedNote::heldPhase)
    ).apply(instance, RecordedNote::new));

    @SuppressWarnings("deprecation")
    public static final StreamCodec<FriendlyByteBuf, RecordedNote> STREAM_CODEC = StreamCodec.of(
        (buf, note) -> {
            buf.writeVarInt(note.pitch);
            buf.writeFloat(note.volume);
            buf.writeVarInt(note.timestamp);
            buf.writeOptional(note.noteType, FriendlyByteBuf::writeEnum);
            buf.writeVarInt(note.soundIndex);
            buf.writeIdentifier(note.soundType);
            buf.writeOptional(note.heldPhase, FriendlyByteBuf::writeEnum);
        },
        (buf) -> new RecordedNote(
            buf.readVarInt(),
            buf.readFloat(),
            buf.readVarInt(),
            buf.readOptional((b) -> b.readEnum(WritableNoteType.class)),
            buf.readVarInt(),
            buf.readIdentifier(),
            buf.readOptional((b) -> b.readEnum(HeldSoundPhase.class))
        )
    );

    /**
     * Enum constants by name, as {@link Enum#valueOf} reads them
     */
    private static <E extends Enum<E>> Codec<E> enumCodec(final Class<E> type) {
        return Codec.STRING.comapFlatMap(
            (name) -> {
                try {
                    return DataResult.success(Enum.valueOf(type, name));
                } catch (IllegalArgumentException e) {
                    return DataResult.error(() -> "Unknown " + type.getSimpleName() + ": " + name);
                }
            },
            Enum::name
        );
    }


    public static RecordedNote regular(final NoteSound sound, final NoteSoundMetadata soundMeta, final int timestamp) {
        return new RecordedNote(
            soundMeta.pitch(), toStoredVolume(soundMeta.volume()), timestamp, Optional.of(WritableNoteType.REGULAR),
            sound.index, sound.baseSoundLocation, Optional.empty()
        );
    }
    public static RecordedNote held(final HeldNoteSound sound, final HeldSoundPhase phase,
                                    final NoteSoundMetadata soundMeta, final int timestamp) {
        return new RecordedNote(
            soundMeta.pitch(), toStoredVolume(soundMeta.volume()), timestamp, Optional.of(WritableNoteType.HELD),
            sound.index(), sound.baseSoundLocation(), Optional.of(phase)
        );
    }


    /**
     * @return The note's type; regular for notes recorded before held notes existed
     */
    public WritableNoteType type() {
        return noteType.orElse(WritableNoteType.REGULAR);
    }

    /**
     * @return The volume as GI's notes take it, 0-100
     */
    public int noteVolume() {
        return fromStoredVolume(volume);
    }

    /**
     * Records store a note's volume (0-100) as a fraction of 1
     */
    public static float toStoredVolume(final int volume) {
        return volume / 100f;
    }
    public static int fromStoredVolume(final float storedVolume) {
        return Math.round(storedVolume * 100);
    }

}
