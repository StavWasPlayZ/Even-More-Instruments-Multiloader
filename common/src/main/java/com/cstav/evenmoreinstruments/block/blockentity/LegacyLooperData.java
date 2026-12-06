package com.cstav.evenmoreinstruments.block.blockentity;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.item.emirecord.RecordChannel;
import com.cstav.evenmoreinstruments.util.migration.LegacyBlockEntityData;
import com.cstav.evenmoreinstruments.util.migration.LegacyLooperMigration;
import com.mojang.serialization.Dynamic;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

import static com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity.*;

/**
 * Reads a looper's save in every format EMI wrote it in: the current one, the keys EMI kept elsewhere
 * before 6.2 (see {@link LegacyBlockEntityData}), records in the item format from before 1.20.5,
 * and {@link LegacyFootage} from before records existed.
 */
final class LegacyLooperData {
    private LegacyLooperData() {}

    /**
     * The keys EMI saved the looper's data under before 6.2, in NeoForge's persistent data among others
     */
    private static final List<String> LEGACY_KEYS = List.of(
        RECORD_TAG, RECORDING_TAG, TICKS_TAG,
        "channel", "recording", "ticks", "repeatTick",
        EMIMain.MODID
    );

    /**
     * The item format of loopers saved before 1.20.5, see {@link #readRecord}
     */
    private static final String LEGACY_COUNT_TAG = "Count";
    /**
     * Minecraft 1.20.1's data version, the oldest EMI's records are read from
     */
    private static final int LEGACY_DATA_VERSION = 3465;

    /**
     * A looper's saved state, from whichever format it was saved in
     * @param footage The looper's {@link LegacyFootage}, if it has any
     */
    record Read(int ticks, boolean recording, ItemStack record, @Nullable RecordChannel footage) {}

    /**
     * Reads the looper's state, then drops the data EMI kept for it before 6.2
     */
    static Read read(final BlockEntity looper, final CompoundTag tag, final HolderLookup.Provider registries) {
        final CompoundTag legacyData = LegacyBlockEntityData.readLooperData(tag);
        // Migrating renames the old looper's keys in legacyData, so it goes first
        final RecordChannel footage = LegacyLooperMigration.migrate(legacyData)
            .or(() -> tag.contains(LegacyFootage.TAG, Tag.TAG_COMPOUND)
                ? RecordChannel.CODEC.parse(NbtOps.INSTANCE, tag.getCompound(LegacyFootage.TAG)).result()
                : Optional.empty()
            )
            .orElse(null);

        final Read read = new Read(
            currentOrLegacy(tag, legacyData, TICKS_TAG).getInt(TICKS_TAG),
            currentOrLegacy(tag, legacyData, RECORDING_TAG).getBoolean(RECORDING_TAG),
            readRecord(currentOrLegacy(tag, legacyData, RECORD_TAG).getCompound(RECORD_TAG), registries),
            footage
        );

        LegacyBlockEntityData.dropLegacyData(looper, tag, LEGACY_KEYS);
        return read;
    }

    /**
     * @return {@code tag} if it holds {@code key}, {@code legacyData} otherwise
     */
    private static CompoundTag currentOrLegacy(final CompoundTag tag, final CompoundTag legacyData, final String key) {
        return tag.contains(key) ? tag : legacyData;
    }

    /**
     * Reads the record the looper saved. Loopers saved before 1.20.5 hold it in the old item format,
     * which the game's data fixers never see here, so it is fixed up from 1.20.1's data version.
     * The record then moves its own pre-1.20.5 data into its components as it loads.
     */
    private static ItemStack readRecord(final CompoundTag recordTag, final HolderLookup.Provider registries) {
        if (recordTag.isEmpty())
            return ItemStack.EMPTY;

        CompoundTag tag = recordTag;
        // "Count" (byte) became "count" (int) in 1.20.5: rely on that.
        if (tag.contains(LEGACY_COUNT_TAG, Tag.TAG_BYTE)) {
            tag = updateLegacyTagFormat(tag);
        }

        return ItemStack.parseOptional(registries, tag);
    }

    private static CompoundTag updateLegacyTagFormat(CompoundTag tag) {
        return (CompoundTag) DataFixers.getDataFixer().update(
            References.ITEM_STACK,
            new Dynamic<>(NbtOps.INSTANCE, tag),
            LEGACY_DATA_VERSION,
            SharedConstants.getCurrentVersion().getDataVersion().getVersion()
        ).getValue();
    }
}
