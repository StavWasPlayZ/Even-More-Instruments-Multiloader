package com.cstav.evenmoreinstruments.item.emirecord;

import com.cstav.evenmoreinstruments.block.blockentity.LooperChannel;
import com.cstav.evenmoreinstruments.item.component.ModDataComponents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;

import static com.cstav.evenmoreinstruments.item.emirecord.EMIRecordItem.*;

/**
 * A record's channel (footage): the notes a looper plays. Held by a record in {@link ModDataComponents#CHANNEL},
 * by burned records' files in {@link RecordRepository}, and changed through a looper's {@link LooperChannel}.
 * <p>
 * {@link #CODEC} is the one format of all of them, NBT and JSON alike:
 * {@code {Writable: false, InstrumentId: "ns:id", RepeatTick: 236, Notes: [...]}}. Absent keys stay absent; {@code Notes} is left out when empty.
 * A value it can't read counts as absent, so the rest of the record still loads.
 *
 * @param writable Whether a looper may still record into it
 * @param instrumentId The instrument it was recorded with; set by its first note
 * @param repeatTick The tick at which it ends a cycle; set when recording stops
 * @param notes The notes, in record order
 */
public record RecordChannel(boolean writable, Optional<ResourceLocation> instrumentId, Optional<Integer> repeatTick,
                            List<RecordedNote> notes) {

    /**
     * A writable record's channel before anything was recorded into it
     */
    public static final RecordChannel EMPTY_WRITABLE = new RecordChannel(true, Optional.empty(), Optional.empty(), List.of());

    public RecordChannel {
        notes = List.copyOf(notes);
    }

    // Writes a boolean; also reads 0/1, as JSON record files may hold it
    private static final Codec<Boolean> WRITABLE_CODEC = Codec.withAlternative(
        Codec.BOOL, Codec.INT.xmap((value) -> value != 0, (value) -> value ? 1 : 0)
    );

    @SuppressWarnings("DataFlowIssue")
    public static final Codec<RecordChannel> CODEC = RecordCodecBuilder.create((instance) -> instance.group(
        // Writable: absent or unreadable means not writable
        WRITABLE_CODEC.lenientOptionalFieldOf(WRITABLE_TAG)
            .xmap((writable) -> writable.orElse(false), Optional::of)
            .forGetter(RecordChannel::writable),
        // InstrumentId: absent until the first note is recorded
        ResourceLocation.CODEC.lenientOptionalFieldOf(INSTRUMENT_ID_TAG)
            .forGetter(RecordChannel::instrumentId),
        // RepeatTick: absent until recording stops
        Codec.INT.lenientOptionalFieldOf(REPEAT_TICK_TAG)
            .forGetter(RecordChannel::repeatTick),
        // Notes: left out when empty
        RecordedNote.CODEC.listOf()
            .lenientOptionalFieldOf(NOTES_TAG, List.of())
            .forGetter(RecordChannel::notes)
    ).apply(instance, RecordChannel::new));

    // The same fields over the network
    public static final StreamCodec<FriendlyByteBuf, RecordChannel> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL, RecordChannel::writable,
        ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), RecordChannel::instrumentId,
        ByteBufCodecs.optional(ByteBufCodecs.VAR_INT), RecordChannel::repeatTick,
        RecordedNote.STREAM_CODEC.apply(ByteBufCodecs.list()), RecordChannel::notes,
        RecordChannel::new
    );


    public boolean hasFootage() {
        return !notes.isEmpty();
    }

    public RecordChannel withWritable(final boolean writable) {
        return new RecordChannel(writable, instrumentId, repeatTick, notes);
    }

}
