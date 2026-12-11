package com.cstav.evenmoreinstruments.block.blockentity;

import com.cstav.evenmoreinstruments.item.emirecord.RecordChannel;
import com.cstav.evenmoreinstruments.util.migration.LegacyLooperMigration;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * The footage of a looper saved before records existed, waiting for a record to be burned into.
 * See {@link LegacyLooperMigration#migrate}
 */
public final class LegacyFootage {
    /**
     * Where a looper keeps its {@link LegacyFootage} until it is burned
     */
    public static final String TAG = "LegacyChannel";

    private @Nullable RecordChannel channel;

    void set(final @Nullable RecordChannel channel) {
        this.channel = channel;
    }

    void save(final CompoundTag tag) {
        if (channel != null) {
            RecordChannel.CODEC.encodeStart(NbtOps.INSTANCE, channel)
                .ifSuccess((channelTag) -> tag.put(TAG, channelTag));
        }
    }

    /**
     * @return The footage as a record channel, if there is any; the looper no longer holds it after
     */
    Optional<RecordChannel> take() {
        final Optional<RecordChannel> taken = Optional.ofNullable(channel);
        channel = null;
        return taken;
    }
}
