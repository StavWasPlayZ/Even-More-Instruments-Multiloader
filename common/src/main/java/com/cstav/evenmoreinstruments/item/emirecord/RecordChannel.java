package com.cstav.evenmoreinstruments.item.emirecord;

import com.cstav.evenmoreinstruments.block.blockentity.LooperChannel;
import com.cstav.evenmoreinstruments.item.component.ModDataComponents;
import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static com.cstav.evenmoreinstruments.item.emirecord.EMIRecordItem.*;

/**
 * A record's channel (footage): the notes a looper plays. Held by a record in {@link ModDataComponents#CHANNEL},
 * by burned records' files in {@link RecordRepository}, and changed through a looper's {@link LooperChannel}.
 * <p>
 * {@link #CODEC} is the one format of all of them, NBT and JSON alike, and the untyped compound EMI saved before:
 * {@code {Writable: 0b, InstrumentId: "ns:id", RepeatTick: 236, Notes: [...]}}. {@code Writable} is a byte,
 * which JSON holds as {@code 0}/{@code 1}. Absent keys stay absent; {@code Notes} is left out when empty.
 * It reads leniently, as records sit in players' inventories: a note or value it can't read is skipped
 * with a warning, instead of losing the record.
 *
 * @param writable Whether a looper may still record into it
 * @param instrumentId The instrument it was recorded with; set by its first note
 * @param repeatTick The tick at which it ends a cycle; set when recording stops
 * @param notes The notes, in record order
 */
public record RecordChannel(boolean writable, Optional<ResourceLocation> instrumentId, Optional<Integer> repeatTick,
                            List<RecordedNote> notes) {
    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * A writable record's channel before anything was recorded into it
     */
    public static final RecordChannel EMPTY_WRITABLE = new RecordChannel(true, Optional.empty(), Optional.empty(), List.of());

    public RecordChannel {
        notes = List.copyOf(notes);
    }

    /**
     * {@code Writable} as EMI always saved it: a byte
     */
    private static final Codec<Boolean> BYTE_BOOL = Codec.BYTE.xmap((b) -> b != 0, (b) -> (byte) (b ? 1 : 0));

    @SuppressWarnings("DataFlowIssue")
    public static final Codec<RecordChannel> CODEC = RecordCodecBuilder.create((instance) -> instance.group(
        BYTE_BOOL.lenientOptionalFieldOf(WRITABLE_TAG)
            .xmap((writable) -> writable.orElse(false), Optional::of)
            .forGetter(RecordChannel::writable),
        ResourceLocation.CODEC.lenientOptionalFieldOf(INSTRUMENT_ID_TAG)
            .forGetter(RecordChannel::instrumentId),
        Codec.INT.lenientOptionalFieldOf(REPEAT_TICK_TAG)
            .forGetter(RecordChannel::repeatTick),
        lenientNotes()
            .lenientOptionalFieldOf(NOTES_TAG, List.of())
            .forGetter(RecordChannel::notes)
    ).apply(instance, RecordChannel::new));

    public static final StreamCodec<FriendlyByteBuf, RecordChannel> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL, RecordChannel::writable,
        ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), RecordChannel::instrumentId,
        ByteBufCodecs.optional(ByteBufCodecs.VAR_INT), RecordChannel::repeatTick,
        RecordedNote.STREAM_CODEC.apply(ByteBufCodecs.list()), RecordChannel::notes,
        RecordChannel::new
    );

    /**
     * A list of notes that skips the notes it can't read, logging them, and writes all of them
     */
    private static Codec<List<RecordedNote>> lenientNotes() {
        final Codec<List<RecordedNote>> strict = RecordedNote.CODEC.listOf();

        return new Codec<>() {
            @Override
            public <T> DataResult<Pair<List<RecordedNote>, T>> decode(final DynamicOps<T> ops, final T input) {
                return ops.getList(input).map((elements) -> {
                    final List<RecordedNote> result = new ArrayList<>();
                    elements.accept((element) -> RecordedNote.CODEC.parse(ops, element)
                        .resultOrPartial((error) -> LOGGER.warn("Skipped a record note EMI can't read: {}", error))
                        .ifPresent(result::add)
                    );
                    return Pair.of(result, ops.empty());
                });
            }

            @Override
            public <T> DataResult<T> encode(final List<RecordedNote> input, final DynamicOps<T> ops, final T prefix) {
                return strict.encode(input, ops, prefix);
            }
        };
    }


    public boolean hasFootage() {
        return !notes.isEmpty();
    }

    public RecordChannel withWritable(final boolean writable) {
        return new RecordChannel(writable, instrumentId, repeatTick, notes);
    }

}
