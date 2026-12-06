package com.cstav.evenmoreinstruments.block.blockentity;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.item.emirecord.RecordChannel;
import com.cstav.evenmoreinstruments.util.migration.LegacyBlockEntityData;
import com.cstav.evenmoreinstruments.util.migration.LegacyLooperMigration;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.List;
import java.util.Optional;

import static com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity.*;

/**
 * Reads a looper's save in every format EMI wrote it in: the current one, the keys EMI kept elsewhere
 * before 6.2 (see {@link LegacyBlockEntityData}), records saved on older versions (in the item format from
 * before 1.20.5 among them), and {@link LegacyFootage} from before records existed.
 */
public final class LegacyLooperData {
    private LegacyLooperData() {}

    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * The keys EMI saved the looper's data under before 6.2, in NeoForge's persistent data among others
     */
    public static final List<String> LEGACY_KEYS = List.of(
        RECORD_TAG, RECORD_DATA_VERSION_TAG, RECORDING_TAG, TICKS_TAG,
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
     * Minecraft 1.21.1's data version: loopers saved on it hold their record without {@link LooperBlockEntity#RECORD_DATA_VERSION_TAG}
     */
    private static final int UNVERSIONED_DATA_VERSION = 3955;

    /**
     * A looper's saved state, from whichever format it was saved in
     * @param footage The looper's {@link LegacyFootage}, if it has any
     */
    record Read(int ticks, boolean recording, ItemStack record, @Nullable RecordChannel footage) {}

    /**
     * Reads the looper's state, then drops the data EMI kept for it before 6.2
     */
    static Read read(final BlockEntity looper, final ValueInput input) {
        final CompoundTag legacyRoot = LegacyBlockEntityData.readLegacyRoot(input);
        final CompoundTag legacyData = LegacyBlockEntityData.readLooperData(legacyRoot);
        // Migrating renames the old looper's keys in legacyData, so it goes first
        final RecordChannel footage = LegacyLooperMigration.migrate(legacyData)
            .or(() -> input.read(LegacyFootage.TAG, RecordChannel.CODEC))
            .orElse(null);

        final Read read = new Read(
            input.getInt(TICKS_TAG).orElseGet(() -> legacyData.getIntOr(TICKS_TAG, 0)),
            input.read(RECORDING_TAG, Codec.BOOL).orElseGet(() -> legacyData.getBooleanOr(RECORDING_TAG, false)),
            //noinspection deprecation
            readRecord(currentRecordData(input).orElse(legacyData), input.lookup()),
            footage
        );

        LegacyBlockEntityData.dropLegacyData(looper, legacyRoot, LEGACY_KEYS);
        return read;
    }

    /**
     * @return The record and its data version as this version saves them, if the looper holds a record there
     */
    private static Optional<CompoundTag> currentRecordData(final ValueInput input) {
        return input.read(RECORD_TAG, CompoundTag.CODEC).map((record) -> {
            final CompoundTag recordData = new CompoundTag();
            recordData.put(RECORD_TAG, record.copy());
            input.getInt(RECORD_DATA_VERSION_TAG).ifPresent((version) -> recordData.putInt(RECORD_DATA_VERSION_TAG, version));
            return recordData;
        });
    }

    /**
     * Reads the record the looper saved. The game's data fixers never see it there, so a record saved on an
     * older version is fixed up here: from {@link LooperBlockEntity#RECORD_DATA_VERSION_TAG}, from 1.21.1's data
     * version for a looper saved on 1.21.1, or from 1.20.1's for a looper holding the pre-1.20.5 item format.
     * The record then moves its own pre-1.20.5 data into its components as it loads.
     * @param looperData Holds {@link LooperBlockEntity#RECORD_TAG} and, if saved,
     *                   {@link LooperBlockEntity#RECORD_DATA_VERSION_TAG}
     */
    private static ItemStack readRecord(final CompoundTag looperData, final HolderLookup.Provider registries) {
        CompoundTag tag = looperData.getCompoundOrEmpty(RECORD_TAG);
        if (tag.isEmpty())
            return ItemStack.EMPTY;

        // "Count" (byte) became "count" (int) in 1.20.5: rely on that.
        final int dataVersion = (tag.get(LEGACY_COUNT_TAG) instanceof ByteTag)
            ? LEGACY_DATA_VERSION
            : looperData.getIntOr(RECORD_DATA_VERSION_TAG, UNVERSIONED_DATA_VERSION);

        if (dataVersion < currentDataVersion()) {
            tag = updateTagFormat(tag, dataVersion);
        }

        return ItemStack.OPTIONAL_CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag)
            .resultOrPartial((error) -> LOGGER.error("Looper failed to read its record: {}", error))
            .orElse(ItemStack.EMPTY);
    }

    private static CompoundTag updateTagFormat(CompoundTag tag, int fromDataVersion) {
        return (CompoundTag) DataFixers.getDataFixer().update(
            References.ITEM_STACK,
            new Dynamic<>(NbtOps.INSTANCE, tag),
            fromDataVersion,
            currentDataVersion()
        ).getValue();
    }
}
