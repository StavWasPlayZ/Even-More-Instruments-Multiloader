package com.cstav.evenmoreinstruments.gametest;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.block.LooperLink;
import com.cstav.evenmoreinstruments.block.ModBlocks;
import com.cstav.evenmoreinstruments.block.blockentity.LegacyLooperData;
import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.block.blockentity.ModInstrumentBlockEntity;
import com.cstav.evenmoreinstruments.gamerule.ModGameRules;
import com.cstav.evenmoreinstruments.item.ModItems;
import com.cstav.evenmoreinstruments.item.component.LegacyItemData;
import com.cstav.evenmoreinstruments.item.component.ModDataComponents;
import com.cstav.evenmoreinstruments.block.util.WritableNoteType;
import com.cstav.evenmoreinstruments.item.emirecord.EMIRecordItem;
import com.cstav.evenmoreinstruments.item.emirecord.RecordChannel;
import com.cstav.evenmoreinstruments.item.emirecord.RecordedNote;
import com.cstav.evenmoreinstruments.platform.services.IModDataHelper;
import com.cstav.evenmoreinstruments.util.looper.BlockLooperLinks;
import com.cstav.evenmoreinstruments.util.looper.ItemLooperLinks;
import com.cstav.evenmoreinstruments.util.migration.LegacyBlockEntityData;
import com.cstav.genshinstrument.networking.packet.instrument.util.HeldSoundPhase;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.filefix.fixes.LevelDatToSavedDataFileFix;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.gamerules.GameRuleMap;
import net.minecraft.world.level.storage.SavedDataStorage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import java.util.List;
import java.util.Optional;

import static com.cstav.evenmoreinstruments.gametest.EMIGameTestUtil.*;

/**
 * Data saved by older EMI versions, read now. On 1.20.1 items kept EMI's data in their NBT, which 1.20.5's
 * data fixer moves into {@code minecraft:custom_data}, and block positions were {@code {X, Y, Z}} compounds.
 * Before 6.2, block entities kept EMI's data in each loader's own storage, see {@link LegacyBlockEntityData}.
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

        return ItemStack.OPTIONAL_CODEC.parse(helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE), stack).getOrThrow();
    }

    //#endregion


    @GameTest
    public void legacyRecordMovesIntoComponents(final GameTestHelper helper) {
        final CompoundTag nbt = new CompoundTag();
        nbt.put(EMIRecordItem.CHANNEL_TAG, recordedChannel());
        nbt.putString("Other", "kept");

        final ItemStack record = fixedLegacyStack(helper, ModItems.RECORD_WRITABLE.get(), nbt);

        final RecordChannel channel = record.get(ModDataComponents.CHANNEL.get());
        check(channel != null && channel.repeatTick().equals(Optional.of(REPEAT_TICK)),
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
        looperTag.put(LooperLink.POS_KEY, legacyPos(looperPos));
        final CompoundTag modTag = new CompoundTag();
        modTag.put(LegacyItemData.LOOPER_TAG, looperTag);
        final CompoundTag nbt = new CompoundTag();
        nbt.put(EMIMain.MODID, modTag);

        final ItemStack guitar = fixedLegacyStack(helper, ModItems.GUITAR.get(), nbt);

        check(ItemLooperLinks.getLooperLink(guitar).equals(Optional.of(new LooperLink(looperPos))), "legacy looper link not read");

        ItemLooperLinks.remLooperLink(guitar);
        check(!ItemLooperLinks.hasLooperLink(guitar), "legacy looper link not removed");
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

    //#region Saved by the 1.21.1 port and donors

    @GameTest
    public void portItemLooperTagIsRead(final GameTestHelper helper) {
        final BlockPos looperPos = new BlockPos(5, -60, -7);
        // The 1.21.1 port and donors: the looper_tag component held custom data
        final ItemStack guitar = stack(helper,
            "{id: \"evenmoreinstruments:guitar\", count: 1, components: {\"evenmoreinstruments:looper_tag\": {pos: [I; 5, -60, -7]}}}");

        check(ItemLooperLinks.getLooperLink(guitar).equals(Optional.of(new LooperLink(looperPos))), "1.21.1 looper tag not read");
        check(saved(helper, guitar).getCompoundOrEmpty("components").getCompoundOrEmpty("evenmoreinstruments:looper_tag")
            .equals(parse("{pos: [I; 5, -60, -7]}")), "looper link not saved in the 1.21.1 shape: " + saved(helper, guitar));
        helper.succeed();
    }

    @GameTest
    public void portRecordItemIsRead(final GameTestHelper helper) {
        final ItemStack record = stack(helper, PORT_RECORD);

        check(PORT_NOTES.equals(notesOf(record)), "1.21.1 record's notes not read: " + record);
        final RecordChannel channel = record.get(ModDataComponents.CHANNEL.get());
        check(channel != null && channel.repeatTick().equals(Optional.of(REPEAT_TICK)), "1.21.1 record's RepeatTick not read");
        helper.succeed();
    }

    //#endregion


    //#region Block entities, in each loader's old layout

    /**
     * {@code {pos: [I; x, y, z]}} inside the old mod tag, as 1.21.1 saved it
     */
    private static String linkTag(final BlockPos pos) {
        return String.format("{looper: {pos: [I; %d, %d, %d]}}", pos.getX(), pos.getY(), pos.getZ());
    }
    /**
     * {@code {pos: {X, Y, Z}}} inside the old mod tag, as 1.20.1 saved it
     */
    private static String legacyLinkTag(final BlockPos pos) {
        return String.format("{looper: {pos: {X: %d, Y: %d, Z: %d}}}", pos.getX(), pos.getY(), pos.getZ());
    }

    /**
     * Loads a block instrument at a fresh keyboard stand from its saved data with {@code oldData} merged in
     */
    private static BlockEntity loadInstrument(final GameTestHelper helper, final Block block, final String oldData) {
        final BlockPos instrument = new BlockPos(1, 1, 1);
        helper.setBlock(instrument, block);

        final BlockEntity be = helper.getBlockEntity(instrument, BlockEntity.class);
        final HolderLookup.Provider registries = helper.getLevel().registryAccess();
        final CompoundTag saved = be.saveWithFullMetadata(registries).merge(parse(oldData));

        final BlockEntity loaded = BlockEntity.loadStatic(be.getBlockPos(), be.getBlockState(), saved, registries);
        check(loaded != null, "block entity did not load");
        return loaded;
    }

    private static void checkMovedInstrumentLink(final GameTestHelper helper, final BlockEntity loaded, final BlockPos looperPos) {
        check(BlockLooperLinks.getLooperLink(loaded).equals(Optional.of(new LooperLink(looperPos))),
            "old looper link not read: " + BlockLooperLinks.getLooperLink(loaded));

        final CompoundTag resaved = loaded.saveWithFullMetadata(helper.getLevel().registryAccess());
        check(resaved.read(ModInstrumentBlockEntity.LOOPER_POS_TAG, BlockPos.CODEC).equals(Optional.of(looperPos)),
            "looper link not saved as LooperPos: " + resaved);
        check(!resaved.contains(EMIMain.MODID), "old mod tag saved again: " + resaved);
    }

    @GameTest
    public void fabricInstrumentLooperLinkIsRead(final GameTestHelper helper) {
        final BlockPos looperPos = helper.absolutePos(LOOPER);
        final BlockEntity loaded = loadInstrument(helper, ModBlocks.KEYBOARD_STAND.get(),
            "{evenmoreinstruments: " + linkTag(looperPos) + "}");

        checkMovedInstrumentLink(helper, loaded, looperPos);
        helper.succeed();
    }

    @GameTest
    public void fabric1_20_1InstrumentLooperLinkIsRead(final GameTestHelper helper) {
        final BlockPos looperPos = helper.absolutePos(LOOPER);
        final BlockEntity loaded = loadInstrument(helper, ModBlocks.KEYBOARD_STAND.get(),
            "{evenmoreinstruments: " + legacyLinkTag(looperPos) + "}");

        checkMovedInstrumentLink(helper, loaded, looperPos);
        helper.succeed();
    }

    @GameTest
    public void neoForgePortInstrumentLooperLinkIsRead(final GameTestHelper helper) {
        final BlockPos looperPos = helper.absolutePos(LOOPER);
        final BlockEntity loaded = loadInstrument(helper, ModBlocks.KEYBOARD_STAND.get(),
            "{NeoForgeData: {evenmoreinstruments: " + linkTag(looperPos) + "}}");

        checkMovedInstrumentLink(helper, loaded, looperPos);
        helper.succeed();
    }

    @GameTest
    public void forgeInstrumentLooperLinkIsRead(final GameTestHelper helper) {
        final BlockPos looperPos = helper.absolutePos(LOOPER);
        final BlockEntity loaded = loadInstrument(helper, ModBlocks.KEYBOARD_STAND.get(),
            "{ForgeData: {evenmoreinstruments: " + legacyLinkTag(looperPos) + "}}");

        checkMovedInstrumentLink(helper, loaded, looperPos);
        helper.succeed();
    }

    @GameTest
    public void neoForgeDonorInstrumentLooperLinkIsRead(final GameTestHelper helper) {
        final BlockPos looperPos = helper.absolutePos(LOOPER);
        final BlockEntity loaded = loadInstrument(helper, ModBlocks.KEYBOARD_STAND.get(),
            "{\"neoforge:attachments\": {\"evenmoreinstruments:mod_tag\": " + linkTag(looperPos) + "}}");

        checkMovedInstrumentLink(helper, loaded, looperPos);
        helper.succeed();
    }

    /**
     * Loads a barrel, standing in for another mod's block instrument, with {@code oldData} merged in,
     * and checks the old looper link moved into its attachment and the old data isn't saved again
     * @param oldLocation The root key {@code oldData} keeps the link under
     */
    private static void checkOtherModsLinkMoved(GameTestHelper helper, String oldLocation, String oldData) {
        final BlockPos looperPos = helper.absolutePos(LOOPER);
        final BlockEntity loaded = loadInstrument(helper, Blocks.BARREL, oldData);

        check(BlockLooperLinks.getLooperLink(loaded).equals(Optional.of(new LooperLink(looperPos))),
            "old looper link not moved into the attachment: " + BlockLooperLinks.getLooperLink(loaded));

        final CompoundTag resaved = loaded.saveWithFullMetadata(helper.getLevel().registryAccess());
        check(!resaved.contains(oldLocation), "old data saved again: " + resaved);
        check(resaved.getCompoundOrEmpty("fabric:attachments").contains(IModDataHelper.LOOPER_LINK_ID.toString()),
            "looper link not saved in its attachment: " + resaved);
        helper.succeed();
    }

    @GameTest
    public void fabricOtherModsInstrumentLooperLinkIsRead(final GameTestHelper helper) {
        checkOtherModsLinkMoved(helper, LegacyBlockEntityData.FABRIC_TAG,
            "{evenmoreinstruments: " + legacyLinkTag(helper.absolutePos(LOOPER)) + "}");
    }

    @GameTest
    public void neoForgePortOtherModsInstrumentLooperLinkIsRead(final GameTestHelper helper) {
        checkOtherModsLinkMoved(helper, LegacyBlockEntityData.NEOFORGE_DATA_TAG,
            "{NeoForgeData: {evenmoreinstruments: " + linkTag(helper.absolutePos(LOOPER)) + "}}");
    }

    @GameTest
    public void forgeOtherModsInstrumentLooperLinkIsRead(final GameTestHelper helper) {
        checkOtherModsLinkMoved(helper, LegacyBlockEntityData.FORGE_DATA_TAG,
            "{ForgeData: {evenmoreinstruments: " + legacyLinkTag(helper.absolutePos(LOOPER)) + "}}");
    }

    @GameTest
    public void neoForgeDonorOtherModsInstrumentLooperLinkIsRead(final GameTestHelper helper) {
        checkOtherModsLinkMoved(helper, LegacyBlockEntityData.ATTACHMENTS_TAG,
            "{\"neoforge:attachments\": {\"evenmoreinstruments:mod_tag\": " + linkTag(helper.absolutePos(LOOPER)) + "}}");
    }

    @GameTest
    public void otherModsInstrumentLooperLinkIsNotOverwritten(final GameTestHelper helper) {
        final BlockPos looperPos = helper.absolutePos(LOOPER);
        final BlockPos oldLooperPos = looperPos.east();
        final BlockEntity loaded = loadInstrument(helper, Blocks.BARREL, String.format(
            "{\"fabric:attachments\": {\"%s\": {pos: [I; %d, %d, %d]}}, ForgeData: {evenmoreinstruments: %s}}",
            IModDataHelper.LOOPER_LINK_ID, looperPos.getX(), looperPos.getY(), looperPos.getZ(), legacyLinkTag(oldLooperPos)
        ));

        check(BlockLooperLinks.getLooperLink(loaded).equals(Optional.of(new LooperLink(looperPos))),
            "current looper link replaced by an old one: " + BlockLooperLinks.getLooperLink(loaded));
        helper.succeed();
    }

    /**
     * A record as the 1.21.1 port and donors saved it, with a regular and a held note
     */
    private static final String PORT_RECORD = """
        {id: "evenmoreinstruments:record_writable", count: 1, components: {"evenmoreinstruments:channel": {
            InstrumentId: "evenmoreinstruments:keyboard", Writable: 0b, RepeatTick: 20, Notes: [
                {Pitch: 2, Volume: 0.5f, Timestamp: 0, NoteType: "REGULAR", SoundIndex: 0, SoundType: "evenmoreinstruments:keyboard"},
                {Pitch: -1, Volume: 1.0f, Timestamp: 3, NoteType: "HELD", SoundIndex: 0, SoundType: "evenmoreinstruments:keyboard", HeldPhase: "ATTACK"}
            ]
        }}}""";
    /**
     * The notes of {@link #PORT_RECORD} and {@link #LEGACY_RECORD}, typed
     */
    private static final List<RecordedNote> PORT_NOTES = List.of(
        new RecordedNote(2, .5f, 0, Optional.of(WritableNoteType.TAPPED), 0, EMIMain.loc("keyboard"), Optional.empty()),
        new RecordedNote(-1, 1, 3, Optional.of(WritableNoteType.HELD), 0, EMIMain.loc("keyboard"), Optional.of(HeldSoundPhase.ATTACK))
    );

    private static List<RecordedNote> notesOf(final ItemStack record) {
        final RecordChannel channel = record.get(ModDataComponents.CHANNEL.get());
        return (channel == null) ? List.of() : channel.notes();
    }

    /**
     * The same record in 1.20.1's item format
     */
    private static final String LEGACY_RECORD = """
        {id: "evenmoreinstruments:record_writable", Count: 1b, tag: {Channel: {
            InstrumentId: "evenmoreinstruments:keyboard", Writable: 0b, RepeatTick: 20, Notes: [
                {Pitch: 2, Volume: 0.5f, Timestamp: 0, NoteType: "REGULAR", SoundIndex: 0, SoundType: "evenmoreinstruments:keyboard"},
                {Pitch: -1, Volume: 1.0f, Timestamp: 3, NoteType: "HELD", SoundIndex: 0, SoundType: "evenmoreinstruments:keyboard", HeldPhase: "ATTACK"}
            ]
        }}}""";

    /**
     * Loads the looper at {@link #LOOPER} from its saved data with {@code oldData} merged in
     */
    private static LooperBlockEntity loadLooper(final GameTestHelper helper, final String oldData) {
        final LooperBlockEntity lbe = placeLooper(helper, LOOPER);
        final HolderLookup.Provider registries = helper.getLevel().registryAccess();

        final CompoundTag saved = lbe.saveWithFullMetadata(registries);
        saved.remove(LooperBlockEntity.TICKS_TAG);
        saved.remove(LooperBlockEntity.RECORDING_TAG);
        saved.merge(parse(oldData));

        final BlockEntity loaded = BlockEntity.loadStatic(lbe.getBlockPos(), lbe.getBlockState(), saved, registries);
        check(loaded instanceof LooperBlockEntity, "looper did not load");
        return (LooperBlockEntity) loaded;
    }

    private static void checkMovedLooper(final GameTestHelper helper, final LooperBlockEntity loaded) {
        check(loaded.getItem(0).is(ModItems.RECORD_WRITABLE.get()), "old record not read: " + loaded.getItem(0));
        check(loaded.getTicks() == 7, "old ticks not read: " + loaded.getTicks());
        check(!loaded.isWritable() && loaded.getRepeatTick() == REPEAT_TICK, "old record's channel not loaded");
        check(PORT_NOTES.equals(loaded.getChannel().orElseThrow().snapshot().notes()), "old record's notes not loaded");

        final CompoundTag resaved = loaded.saveWithFullMetadata(helper.getLevel().registryAccess());
        check(resaved.getIntOr(LooperBlockEntity.TICKS_TAG, 0) == 7 && resaved.getCompound(LooperBlockEntity.RECORD_TAG).isPresent(),
            "looper not saved at its root: " + resaved);
        check(!resaved.contains(EMIMain.MODID), "old mod tag saved again: " + resaved);
    }

    @GameTest
    public void fabricPortLooperIsRead(final GameTestHelper helper) {
        checkMovedLooper(helper, loadLooper(helper, "{evenmoreinstruments: {Ticks: 7, Recording: 0b, Record: " + PORT_RECORD + "}}"));
        helper.succeed();
    }

    @GameTest
    public void neoForgePortLooperIsRead(final GameTestHelper helper) {
        checkMovedLooper(helper, loadLooper(helper, "{NeoForgeData: {Ticks: 7, Recording: 0b, Record: " + PORT_RECORD + "}}"));
        helper.succeed();
    }

    @GameTest
    public void forgeLooperIsRead(final GameTestHelper helper) {
        checkMovedLooper(helper, loadLooper(helper, "{ForgeData: {Ticks: 7, Recording: 0b, Record: " + LEGACY_RECORD + "}}"));
        helper.succeed();
    }

    @GameTest
    public void fabric1_20_1LooperIsRead(final GameTestHelper helper) {
        checkMovedLooper(helper, loadLooper(helper, "{evenmoreinstruments: {Ticks: 7, Recording: 0b, Record: " + LEGACY_RECORD + "}}"));
        helper.succeed();
    }

    //#endregion


    private static CompoundTag parse(final String snbt) {
        try {
            return TagParser.parseCompoundFully(snbt);
        } catch (CommandSyntaxException e) {
            throw new IllegalArgumentException("Bad fixture: " + snbt, e);
        }
    }
    private static ItemStack stack(final GameTestHelper helper, final String snbt) {
        return ItemStack.OPTIONAL_CODEC.parse(helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE), parse(snbt)).getOrThrow();
    }
    private static CompoundTag saved(final GameTestHelper helper, final ItemStack stack) {
        return (CompoundTag) ItemStack.CODEC.encodeStart(helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE), stack).getOrThrow();
    }


    /**
     * The 1.21.11 port saved the record's data version beside it, in its old locations
     */
    @GameTest
    public void portFabricLooperWithDataVersionMovesToRoot(final GameTestHelper helper) {
        checkMovedLooper(helper, loadLooper(helper, "{evenmoreinstruments: {Ticks: 7, Recording: 0b, RecordDataVersion: "
            + currentDataVersion() + ", Record: " + PORT_RECORD + "}}"));
        helper.succeed();
    }

    @GameTest
    public void portNeoForgeLooperWithDataVersionMovesToRoot(final GameTestHelper helper) {
        final String oldData = "{NeoForgeData: {Ticks: 7, Recording: 0b, RecordDataVersion: "
            + currentDataVersion() + ", Record: " + PORT_RECORD + "}}";
        checkMovedLooper(helper, loadLooper(helper, oldData));
        checkNeoForgeDataDropped(oldData);
        helper.succeed();
    }

    /**
     * NeoForge drops {@link LegacyLooperData#LEGACY_KEYS} from the looper's persistent data,
     * which a Fabric GameTest can't load: check that they cover all of {@code oldData}'s
     */
    private static void checkNeoForgeDataDropped(final String oldData) {
        final CompoundTag neoForgeData = parse(oldData).getCompoundOrEmpty(LegacyBlockEntityData.NEOFORGE_DATA_TAG);
        LegacyLooperData.LEGACY_KEYS.forEach(neoForgeData::remove);
        check(neoForgeData.isEmpty(), "old looper data left in NeoForge's persistent data: " + neoForgeData);
    }

    /**
     * 1.21.1's item format: a name as a JSON string, which 1.21.5 made a text component
     */
    private static final String UNVERSIONED_NAMED_RECORD = """
        {id: "evenmoreinstruments:record_writable", count: 1, components: {
            "minecraft:custom_name": '"Old name"',
            "evenmoreinstruments:channel": {InstrumentId: "evenmoreinstruments:keyboard", Writable: 0b, RepeatTick: 20}
        }}""";

    private static void checkFixedNamedRecord(final GameTestHelper helper, final LooperBlockEntity loaded) {
        final ItemStack recordIn = loaded.getItem(0);
        check(recordIn.is(ModItems.RECORD_WRITABLE.get()), "1.21.1 record not read: " + recordIn);
        check("Old name".equals(recordIn.getHoverName().getString()), "1.21.1 record's name not fixed: " + recordIn.getHoverName());
        check(loaded.getRepeatTick() == REPEAT_TICK, "1.21.1 record's channel not loaded");

        // Saving needs the level
        helper.getLevel().setBlockEntity(loaded);
        final CompoundTag resaved = loaded.saveWithFullMetadata(helper.getLevel().registryAccess());
        check(resaved.getIntOr(LooperBlockEntity.RECORD_DATA_VERSION_TAG, 0) == currentDataVersion(),
            "record saved without the current data version: " + resaved);
    }

    /**
     * Saved on 1.21.1, so without a record data version
     */
    @GameTest
    public void unversionedLooperRecordIsFixed(final GameTestHelper helper) {
        checkFixedNamedRecord(helper, loadLooper(helper, "{evenmoreinstruments: {Record: " + UNVERSIONED_NAMED_RECORD + "}}"));
        helper.succeed();
    }

    @GameTest
    public void rootRecordIsFixedFromItsDataVersion(final GameTestHelper helper) {
        checkFixedNamedRecord(helper, loadLooper(helper, "{RecordDataVersion: 3955, Record: " + UNVERSIONED_NAMED_RECORD + "}"));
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

    private static int currentDataVersion() {
        return SharedConstants.getCurrentVersion().dataVersion().version();
    }

}
