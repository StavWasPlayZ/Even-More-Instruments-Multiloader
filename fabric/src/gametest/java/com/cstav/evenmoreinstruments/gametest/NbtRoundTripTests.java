package com.cstav.evenmoreinstruments.gametest;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.block.LooperBlock;
import com.cstav.evenmoreinstruments.block.LooperLink;
import com.cstav.evenmoreinstruments.block.ModBlocks;
import com.cstav.evenmoreinstruments.block.blockentity.LegacyFootage;
import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.block.blockentity.LooperChannel;
import com.cstav.evenmoreinstruments.block.blockentity.ModInstrumentBlockEntity;
import com.cstav.evenmoreinstruments.item.ModItems;
import com.cstav.evenmoreinstruments.item.emirecord.EMIRecordItem;
import com.cstav.evenmoreinstruments.platform.services.IModDataHelper;
import com.cstav.evenmoreinstruments.sound.ModSounds;
import com.cstav.evenmoreinstruments.util.LooperRecordEntityData;
import com.cstav.evenmoreinstruments.util.looper.BlockLooperLinks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.List;
import java.util.Optional;

import static com.cstav.evenmoreinstruments.gametest.EMIGameTestUtil.*;

/**
 * EMI's data surviving a save and load: on the looper and on block instruments, EMI's own and other mods'.
 * The player's recording state is not saved. Also the migration of loopers saved before records existed.
 */
@SuppressWarnings("unused")
public class NbtRoundTripTests {
    private static final BlockPos LOOPER = new BlockPos(3, 1, 3);
    private static final int LEGACY_REPEAT_TICK = 10;


    @GameTest
    public void looperRoundTrip(final GameTestHelper helper) {
        final LooperBlockEntity lbe = placeLooper(helper, LOOPER);
        lbe.setItem(0, new ItemStack(ModItems.RECORD_JOHNNY.get()));

        helper.runAfterDelay(3, () -> {
            final int ticks = lbe.getTicks();
            check(ticks > 0, "looper not ticking");

            final CompoundTag saved = lbe.saveWithFullMetadata(helper.getLevel().registryAccess());
            check(saved.getIntOr(LooperBlockEntity.TICKS_TAG, 0) == ticks && (saved.get(LooperBlockEntity.RECORDING_TAG) instanceof ByteTag)
                && saved.getCompound(LooperBlockEntity.RECORD_TAG).isPresent(), "looper not saved at its root: " + saved);
            check(!saved.contains(EMIMain.MODID), "looper saved under the old mod tag: " + saved);

            final LooperBlockEntity loaded = (LooperBlockEntity) reload(lbe);

            check(ItemStack.matches(loaded.getItem(0), lbe.getItem(0)), "record not restored: " + loaded.getItem(0));
            check(loaded.getTicks() == ticks, "ticks not restored: " + loaded.getTicks() + " != " + ticks);
            check(loaded.getChannel().isPresent()
                && loaded.getChannel().map(LooperChannel::snapshot).equals(lbe.getChannel().map(LooperChannel::snapshot)), "channel not restored");
            check(loaded.hasFootage(), "restored looper has no footage");
            helper.succeed();
        });
    }

    @GameTest
    public void writableLooperRoundTrip(final GameTestHelper helper) {
        final LooperBlockEntity lbe = placeLooper(helper, LOOPER);
        lbe.setItem(0, new ItemStack(ModItems.RECORD_WRITABLE.get()));

        final LooperBlockEntity loaded = (LooperBlockEntity) reload(lbe);
        check(loaded.isRecordIn() && loaded.isWritable(), "writable record not restored as writable");
        check(!loaded.isRecording(), "restored looper is recording");
        helper.succeed();
    }

    @GameTest
    public void emptyLooperRoundTrip(final GameTestHelper helper) {
        final LooperBlockEntity lbe = placeLooper(helper, LOOPER);
        lbe.setTicks(7);

        final CompoundTag saved = lbe.saveWithFullMetadata(helper.getLevel().registryAccess());
        check(!saved.contains(LooperBlockEntity.RECORD_TAG) && !saved.contains(LegacyFootage.TAG),
            "empty looper saved a record: " + saved);

        final LooperBlockEntity loaded = (LooperBlockEntity) reload(lbe);
        check(!loaded.isRecordIn() && (loaded.getTicks() == 7), "empty looper not restored");
        helper.succeed();
    }

    /**
     * Loads the looper at {@link #LOOPER} as a looper saved before records existed: its footage on itself,
     * under the old keys, in Fabric's old mod tag
     */
    private static LooperBlockEntity legacyLooper(final GameTestHelper helper) {
        final LooperBlockEntity lbe = placeLooper(helper, LOOPER);
        final HolderLookup.Provider registries = helper.getLevel().registryAccess();
        final CompoundTag saved = lbe.saveWithFullMetadata(registries);
        for (final String key : List.of(LooperBlockEntity.TICKS_TAG, LooperBlockEntity.RECORDING_TAG)) {
            saved.remove(key);
        }

        final CompoundTag note = new CompoundTag();
        note.putInt("pitch", 0);
        note.putFloat("volume", 1);
        note.putInt("soundIndex", 0);
        note.putString("soundType", ModSounds.GUITAR[0].baseSoundLocation.toString());
        note.putInt("timestamp", 0);

        final ListTag notes = new ListTag();
        notes.add(note);

        final CompoundTag channel = new CompoundTag();
        channel.putString("instrumentId", EMIMain.loc("guitar").toString());
        channel.put("notes", notes);

        final CompoundTag data = new CompoundTag();
        data.put("channel", channel);
        data.putInt("repeatTick", LEGACY_REPEAT_TICK);
        data.putBoolean("recording", false);
        data.putInt("ticks", 4);
        saved.put(EMIMain.MODID, data);

        lbe.loadWithComponents(input(saved, registries));
        return lbe;
    }

    @GameTest
    public void legacyLooperKeepsItsFootageForARecord(final GameTestHelper helper) {
        final LooperBlockEntity lbe = legacyLooper(helper);
        check(lbe.getTicks() == 4, "looper ticks not migrated");

        // Kept through saves until a record takes it
        final CompoundTag saved = reload(lbe).saveWithFullMetadata(helper.getLevel().registryAccess());
        final CompoundTag channel = saved.getCompoundOrEmpty(LegacyFootage.TAG);

        check((channel.get(EMIRecordItem.WRITABLE_TAG) instanceof ByteTag) && !channel.getBooleanOr(EMIRecordItem.WRITABLE_TAG, false),
            "migrated channel not marked unwritable: " + channel);
        check(channel.getIntOr(EMIRecordItem.REPEAT_TICK_TAG, 0) == LEGACY_REPEAT_TICK, "RepeatTick not moved to the channel");
        check(channel.getListOrEmpty(EMIRecordItem.NOTES_TAG).size() == 1, "notes not migrated");
        check(!saved.contains(EMIMain.MODID) && !saved.contains("channel"), "looper kept its old data: " + saved);
        check(saved.getIntOr(LooperBlockEntity.TICKS_TAG, 0) == 4, "looper ticks not saved");
        helper.succeed();
    }

    @GameTest
    public void legacyLooperBurnsItsFootageIntoAWritableRecord(final GameTestHelper helper) {
        final LooperBlockEntity lbe = legacyLooper(helper);

        lbe.setItem(0, new ItemStack(ModItems.RECORD_WRITABLE.get()));

        check(lbe.hasFootage() && !lbe.isWritable(), "legacy footage not burned into the record");
        check(lbe.getRepeatTick() == LEGACY_REPEAT_TICK, "legacy RepeatTick lost");
        check(helper.getBlockState(LOOPER).getValue(LooperBlock.PLAYING), "looper not playing the migrated footage");
        check(lbe.takeLegacyChannel().isEmpty(), "looper still legacy after the migration");
        check(!lbe.saveWithFullMetadata(helper.getLevel().registryAccess()).contains(LegacyFootage.TAG),
            "looper still saves its legacy footage");
        helper.succeed();
    }

    @GameTest
    public void instrumentLooperLinkRoundTrip(final GameTestHelper helper) {
        final BlockPos instrument = new BlockPos(1, 1, 1);
        helper.setBlock(instrument, ModBlocks.KEYBOARD_STAND.get());

        final BlockPos looperPos = helper.absolutePos(LOOPER);
        final BlockEntity be = helper.getBlockEntity(instrument, BlockEntity.class);
        BlockLooperLinks.createLooperLink(be, looperPos);

        final CompoundTag saved = be.saveWithFullMetadata(helper.getLevel().registryAccess());
        check(saved.read(ModInstrumentBlockEntity.LOOPER_POS_TAG, BlockPos.CODEC).equals(Optional.of(looperPos)),
            "looper link not saved as LooperPos: " + saved);
        check(!saved.contains(EMIMain.MODID), "looper link saved under the old mod tag: " + saved);

        check(BlockLooperLinks.getLooperLink(reload(be)).equals(Optional.of(new LooperLink(looperPos))), "instrument's looper link not restored");

        BlockLooperLinks.remLooperLink(be);
        check(!be.saveWithFullMetadata(helper.getLevel().registryAccess()).contains(ModInstrumentBlockEntity.LOOPER_POS_TAG),
            "unpaired instrument still saves a looper link");
        helper.succeed();
    }

    @GameTest
    public void instrumentUpdateTagCarriesTheLooperLink(final GameTestHelper helper) {
        final BlockPos instrument = new BlockPos(1, 1, 1);
        helper.setBlock(instrument, ModBlocks.KEYBOARD_STAND.get());

        final BlockPos looperPos = helper.absolutePos(LOOPER);
        final ModInstrumentBlockEntity be = (ModInstrumentBlockEntity) helper.getBlockEntity(instrument, BlockEntity.class);
        //noinspection DataFlowIssue
        BlockLooperLinks.createLooperLink(be, looperPos);

        // A client's copy loads the tag the chunk carries
        final HolderLookup.Provider registries = helper.getLevel().registryAccess();
        final ModInstrumentBlockEntity client = new ModInstrumentBlockEntity(be.getBlockPos(), be.getBlockState());
        client.loadWithComponents(input(be.getUpdateTag(registries), registries));
        check(client.getLooperLink().equals(Optional.of(new LooperLink(looperPos))), "client copy did not get the looper link");
        helper.succeed();
    }

    @GameTest
    public void otherModsInstrumentLooperLinkRoundTrip(final GameTestHelper helper) {
        // Any block entity stands in for another mod's block instrument
        final BlockPos instrument = new BlockPos(1, 1, 1);
        helper.setBlock(instrument, Blocks.BARREL);

        final BlockPos looperPos = helper.absolutePos(LOOPER);
        final BlockEntity be = helper.getBlockEntity(instrument, BlockEntity.class);
        BlockLooperLinks.createLooperLink(be, looperPos);

        final CompoundTag saved = be.saveWithFullMetadata(helper.getLevel().registryAccess());
        final CompoundTag attachment = saved.getCompoundOrEmpty("fabric:attachments").getCompoundOrEmpty(IModDataHelper.LOOPER_LINK_ID.toString());
        check(attachment.read(LooperLink.POS_KEY, BlockPos.CODEC).equals(Optional.of(looperPos)),
            "looper link not saved in its attachment: " + saved);

        check(BlockLooperLinks.getLooperLink(reload(be)).equals(Optional.of(new LooperLink(looperPos))), "barrel's looper link not restored");

        BlockLooperLinks.remLooperLink(be);
        check(!BlockLooperLinks.hasLooperLink(reload(be)), "barrel's looper link not removed");
        helper.succeed();
    }

    @GameTest
    public void playerRecordingStateIsNotSaved(final GameTestHelper helper) {
        final ServerPlayer player = player(helper, 1, 1);
        final BlockPos looperPos = helper.absolutePos(LOOPER);

        LooperRecordEntityData.setRecording(player, looperPos);
        //noinspection DataFlowIssue
        check(looperPos.equals(LooperRecordEntityData.getLooperPos(player)), "recording looper position not set");

        final CompoundTag saved = save(player);
        check(!saved.getCompoundOrEmpty("fabric:attachments").contains(IModDataHelper.RECORDING_LOOPER_ID.toString())
            && !saved.contains(EMIMain.MODID + ":instrument_caps"),
            "player's recording state saved: " + saved);

        LooperRecordEntityData.setNotRecording(player);
        load(player, saved);
        check(!LooperRecordEntityData.isRecording(player), "recording state restored");

        logout(player);
        helper.succeed();
    }

}
