package com.cstav.evenmoreinstruments.gametest;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.block.ModBlocks;
import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.gamerule.ModGameRules;
import com.cstav.evenmoreinstruments.item.ModItems;
import com.cstav.evenmoreinstruments.item.component.ModDataComponents;
import com.cstav.evenmoreinstruments.item.emirecord.EMIRecordItem;
import com.cstav.evenmoreinstruments.util.LooperUtil;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.filefix.fixes.LevelDatToSavedDataFileFix;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.gamerules.GameRuleMap;
import net.minecraft.world.level.storage.SavedDataStorage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static com.cstav.evenmoreinstruments.gametest.EMIGameTestUtil.*;

/**
 * Data saved by EMI on 1.20.1, read on 1.21.1. Items kept EMI's data in their NBT, which 1.20.5's
 * data fixer moves into {@code minecraft:custom_data}; block positions were {@code {X, Y, Z}} compounds.
 */
@SuppressWarnings("unused")
public class LegacyDataTests {
    private static final BlockPos LOOPER = new BlockPos(3, 1, 3);
    private static final int REPEAT_TICK = 20;
    /**
     * The data version vanilla's {@link LevelDatToSavedDataFileFix} writes the game rules it moves out of {@code level.dat} at
     */
    private static final int GAME_RULES_FILE_FIX_DATA_VERSION = 4772;


    //#region Helpers

    private static CompoundTag legacyPos(final BlockPos pos) {
        final CompoundTag tag = new CompoundTag();
        tag.putInt("X", pos.getX());
        tag.putInt("Y", pos.getY());
        tag.putInt("Z", pos.getZ());
        return tag;
    }

    private static CompoundTag recordedChannel() {
        final CompoundTag channel = new CompoundTag();
        channel.putString(EMIRecordItem.INSTRUMENT_ID_TAG, EMIMain.loc("guitar").toString());
        channel.putBoolean(EMIRecordItem.WRITABLE_TAG, false);
        channel.putInt(EMIRecordItem.REPEAT_TICK_TAG, REPEAT_TICK);
        return channel;
    }

    /**
     * @return A stack as 1.20.5's data fixer leaves a 1.20.1 one: its NBT in {@code custom_data}
     */
    private static ItemStack fixedLegacyStack(final GameTestHelper helper, final Item item, final CompoundTag nbt) {
        final CompoundTag components = new CompoundTag();
        components.put("minecraft:custom_data", nbt);

        final CompoundTag stack = new CompoundTag();
        stack.putString("id", BuiltInRegistries.ITEM.getKey(item).toString());
        stack.putInt("count", 1);
        stack.put("components", components);

        final RegistryOps<Tag> ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        return ItemStack.OPTIONAL_CODEC.parse(ops, stack).getOrThrow();
    }

    //#endregion


    @GameTest
    public void legacyRecordMovesIntoComponents(final GameTestHelper helper) {
        final CompoundTag nbt = new CompoundTag();
        nbt.put(EMIRecordItem.CHANNEL_TAG, recordedChannel());
        nbt.putString("Other", "kept");

        final ItemStack record = fixedLegacyStack(helper, ModItems.RECORD_WRITABLE.get(), nbt);

        final CustomData channel = record.get(ModDataComponents.CHANNEL.get());
        check(channel != null && channel.copyTag().getIntOr(EMIRecordItem.REPEAT_TICK_TAG, 0) == REPEAT_TICK,
            "channel not moved into its component: " + record.getComponentsPatch());

        final CustomData customData = record.get(DataComponents.CUSTOM_DATA);
        check(customData != null && !customData.copyTag().contains(EMIRecordItem.CHANNEL_TAG), "channel left in custom_data");
        check(customData.copyTag().getStringOr("Other", "").equals("kept"), "other custom data dropped");
        helper.succeed();
    }

    @GameTest
    public void legacyBurnedRecordMovesIntoComponents(final GameTestHelper helper) {
        final CompoundTag nbt = new CompoundTag();
        nbt.putString("BurnedMedia", EMIMain.loc("johnny").toString());

        final ItemStack record = fixedLegacyStack(helper, ModItems.RECORD_WRITABLE.get(), nbt);

        check(EMIMain.loc("johnny").equals(record.get(ModDataComponents.BURNED_MEDIA.get())), "BurnedMedia not moved");
        check(!record.has(DataComponents.CUSTOM_DATA), "empty custom_data left behind");
        check(record.getMaxStackSize() == 1, "migrated burned record stacks");
        helper.succeed();
    }

    @GameTest
    public void legacyAdapterSelectionMovesIntoComponents(final GameTestHelper helper) {
        final BlockPos looper = new BlockPos(10, -20, 30), instrument = new BlockPos(-1, 2, -3);

        final CompoundTag adapterTag = new CompoundTag();
        adapterTag.put("looper", legacyPos(looper));
        adapterTag.put("instrument_block", legacyPos(instrument));
        final CompoundTag modTag = new CompoundTag();
        modTag.put("looperAdapter", adapterTag);
        final CompoundTag nbt = new CompoundTag();
        nbt.put(EMIMain.MODID, modTag);

        final ItemStack adapter = fixedLegacyStack(helper, ModItems.LOOPER_ADAPTER.get(), nbt);

        check(looper.equals(adapter.get(ModDataComponents.LOOPER_POS.get())), "looper position not moved");
        check(instrument.equals(adapter.get(ModDataComponents.BLOCK_INSTRUMENT_POS.get())), "instrument position not moved");
        check(!adapter.has(DataComponents.CUSTOM_DATA), "empty custom_data left behind");
        helper.succeed();
    }

    @GameTest
    public void legacyInstrumentLooperTagIsRead(final GameTestHelper helper) {
        final BlockPos looperPos = helper.absolutePos(LOOPER);

        final CompoundTag looperTag = new CompoundTag();
        looperTag.put(LooperUtil.POS_TAG, legacyPos(looperPos));
        final CompoundTag modTag = new CompoundTag();
        modTag.put(LooperUtil.LOOPER_TAG, looperTag);
        final CompoundTag nbt = new CompoundTag();
        nbt.put(EMIMain.MODID, modTag);

        final ItemStack guitar = fixedLegacyStack(helper, ModItems.GUITAR.get(), nbt);

        check(LooperUtil.hasLooperTag(guitar), "legacy looper tag not found");
        check(LooperUtil.isSameBlock(LooperUtil.looperTag(guitar), looperPos), "legacy looper position not read");

        LooperUtil.remLooperTag(guitar);
        check(!LooperUtil.hasLooperTag(guitar), "legacy looper tag not removed");
        check(!guitar.has(DataComponents.CUSTOM_DATA), "empty custom_data left behind");
        helper.succeed();
    }

    @GameTest
    public void legacyLooperRecordIsFixed(final GameTestHelper helper) {
        final LooperBlockEntity lbe = placeLooper(helper, LOOPER);
        final HolderLookup.Provider registries = helper.getLevel().registryAccess();
        final CompoundTag saved = lbe.saveWithFullMetadata(registries);

        // The 1.20.1 item format: a byte Count and the NBT in tag
        final CompoundTag itemNbt = new CompoundTag();
        itemNbt.put(EMIRecordItem.CHANNEL_TAG, recordedChannel());
        final CompoundTag record = new CompoundTag();
        record.putString("id", BuiltInRegistries.ITEM.getKey(ModItems.RECORD_WRITABLE.get()).toString());
        record.putByte("Count", (byte) 1);
        record.put("tag", itemNbt);

        final CompoundTag looperData = new CompoundTag();
        looperData.put(LooperBlockEntity.RECORD_TAG, record);
        // Fabric's mod tag key, unchanged since 1.20.1
        saved.put(EMIMain.MODID, looperData);

        final BlockEntity loaded = BlockEntity.loadStatic(lbe.getBlockPos(), lbe.getBlockState(), saved, registries);
        check(loaded instanceof LooperBlockEntity, "looper did not load");

        final LooperBlockEntity loadedLooper = (LooperBlockEntity) loaded;
        final ItemStack recordIn = loadedLooper.getItem(0);
        check(recordIn.is(ModItems.RECORD_WRITABLE.get()), "legacy record not read: " + recordIn);
        check(recordIn.has(ModDataComponents.CHANNEL.get()), "legacy record's channel not migrated");
        check(!loadedLooper.isWritable() && loadedLooper.getRepeatTick() == REPEAT_TICK, "legacy record's channel not loaded");
        helper.succeed();
    }

    @GameTest
    public void unversionedLooperRecordIsFixed(final GameTestHelper helper) {
        final LooperBlockEntity lbe = placeLooper(helper, LOOPER);
        final HolderLookup.Provider registries = helper.getLevel().registryAccess();
        final CompoundTag saved = lbe.saveWithFullMetadata(registries);

        // The 1.21.1 item format: a name as a JSON string
        final CompoundTag components = new CompoundTag();
        components.putString("minecraft:custom_name", "\"Old name\"");
        components.put(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(ModDataComponents.CHANNEL.get()).toString(), recordedChannel());
        final CompoundTag record = new CompoundTag();
        record.putString("id", BuiltInRegistries.ITEM.getKey(ModItems.RECORD_WRITABLE.get()).toString());
        record.putInt("count", 1);
        record.put("components", components);

        // Saved on 1.21.1, so without a record data version
        final CompoundTag looperData = new CompoundTag();
        looperData.put(LooperBlockEntity.RECORD_TAG, record);
        saved.put(EMIMain.MODID, looperData);

        final LooperBlockEntity loaded = (LooperBlockEntity) BlockEntity.loadStatic(
            lbe.getBlockPos(), lbe.getBlockState(), saved, registries
        );
        check(loaded != null, "looper did not load");

        final ItemStack recordIn = loaded.getItem(0);
        check(recordIn.is(ModItems.RECORD_WRITABLE.get()), "1.21.1 record not read: " + recordIn);
        check("Old name".equals(recordIn.getHoverName().getString()), "1.21.1 record's name not fixed: " + recordIn.getHoverName());
        check(loaded.getRepeatTick() == REPEAT_TICK, "1.21.1 record's channel not loaded");

        // Saving needs the level
        helper.getLevel().setBlockEntity(loaded);
        final CompoundTag resaved = loaded.saveWithFullMetadata(registries).getCompoundOrEmpty(EMIMain.MODID);
        check(resaved.getIntOr(LooperBlockEntity.RECORD_DATA_VERSION_TAG, 0) == SharedConstants.getCurrentVersion().dataVersion().version(),
            "record saved without the current data version: " + resaved);
        helper.succeed();
    }

    @GameTest
    public void legacyInstrumentBlockLooperTagIsRead(final GameTestHelper helper) {
        final BlockPos instrument = new BlockPos(1, 1, 1);
        helper.setBlock(instrument, ModBlocks.KEYBOARD_STAND.get());
        final BlockPos looperPos = helper.absolutePos(LOOPER);

        final BlockEntity be = helper.getBlockEntity(instrument, BlockEntity.class);
        final CompoundTag looperTag = new CompoundTag();
        looperTag.put(LooperUtil.POS_TAG, legacyPos(looperPos));
        //noinspection DataFlowIssue
        EMIMain.modTag(be).put(LooperUtil.LOOPER_TAG, looperTag);

        check(LooperUtil.isSameBlock(LooperUtil.looperTag(reload(be)), looperPos), "legacy instrument looper position not read");
        helper.succeed();
    }


    /**
     * A 1.21.1 world's game rules, as vanilla's file fixer moves them out of its {@code level.dat} into
     * their own saved data since 26.1, read back through {@link SavedDataStorage}
     */
    @GameTest
    public void legacyGameRuleIsRenamed(final GameTestHelper helper) {
        final CompoundTag gameRules = new CompoundTag();
        gameRules.putString("evenmoreinstruments_looperMaxNotes", "42");
        final CompoundTag file = new CompoundTag();
        file.put("data", gameRules);
        file.putInt("DataVersion", GAME_RULES_FILE_FIX_DATA_VERSION);

        final CompoundTag read;
        try {
            final Path dir = Files.createTempDirectory("emi-gamerules");
            final Path path = dir.resolve("game_rules.dat");
            NbtIo.writeCompressed(file, path);

            final HolderLookup.Provider registries = helper.getLevel().registryAccess();
            try (SavedDataStorage storage = new SavedDataStorage(dir, DataFixers.getDataFixer(), registries)) {
                read = storage.readTagFromDisk(
                    path, DataFixTypes.SAVED_DATA_GAME_RULES, SharedConstants.getCurrentVersion().dataVersion().version()
                );
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        final RegistryOps<Tag> ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        final GameRuleMap rules = GameRuleMap.CODEC.parse(ops, read.get("data")).getOrThrow();
        check(Integer.valueOf(42).equals(rules.get(ModGameRules.RULE_LOOPER_MAX_NOTES.get())),
            "legacy looper max notes rule not carried over: " + read);
        helper.succeed();
    }

}
