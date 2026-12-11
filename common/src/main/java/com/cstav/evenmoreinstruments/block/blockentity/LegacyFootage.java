package com.cstav.evenmoreinstruments.block.blockentity;

import com.cstav.evenmoreinstruments.util.migration.LegacyLooperMigration;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.storage.ValueOutput;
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

    private @Nullable CompoundTag channel;

    void set(final @Nullable CompoundTag channel) {
        this.channel = channel;
    }

    void save(final ValueOutput output) {
        if (channel != null) {
            output.store(TAG, CompoundTag.CODEC, channel);
        }
    }

    /**
     * @return The footage as a record channel, if there is any; the looper no longer holds it after
     */
    Optional<CompoundTag> take() {
        final Optional<CompoundTag> taken = Optional.ofNullable(channel);
        channel = null;
        return taken;
    }
}
