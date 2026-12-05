package com.cstav.evenmoreinstruments.gametest;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.block.LooperBlock;
import com.cstav.evenmoreinstruments.block.ModBlocks;
import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.block.blockentity.LooperChannel;
import com.cstav.evenmoreinstruments.block.blockentity.ModInstrumentBlockEntity;
import com.cstav.evenmoreinstruments.item.ModItems;
import com.cstav.evenmoreinstruments.item.emirecord.EMIRecordItem;
import com.cstav.evenmoreinstruments.sound.ModSounds;
import com.cstav.evenmoreinstruments.util.LooperRecordEntityData;
import com.cstav.evenmoreinstruments.util.LooperUtil;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import static com.cstav.evenmoreinstruments.gametest.EMIGameTestUtil.*;

/**
 * EMI's data surviving a save and load: on the looper, on block instruments and on players.
 * Block entities and players carry it through Fabric mixins. Also the migration of legacy loopers.
 */
@SuppressWarnings("unused")
public class NbtRoundTripTests implements FabricGameTest {
    private static final BlockPos LOOPER = new BlockPos(3, 1, 3);
    private static final int LEGACY_REPEAT_TICK = 10;


    @GameTest(template = EMPTY_STRUCTURE)
    public void looperRoundTrip(final GameTestHelper helper) {
        final LooperBlockEntity lbe = placeLooper(helper, LOOPER);
        lbe.setItem(0, new ItemStack(ModItems.RECORD_JOHNNY.get()));

        helper.runAfterDelay(3, () -> {
            final int ticks = lbe.getTicks();
            check(ticks > 0, "looper not ticking");

            final LooperBlockEntity loaded = (LooperBlockEntity) reload(lbe);

            check(ItemStack.matches(loaded.getItem(0), lbe.getItem(0)), "record not restored: " + loaded.getItem(0));
            check(loaded.getTicks() == ticks, "ticks not restored: " + loaded.getTicks() + " != " + ticks);
            check(loaded.getChannel().isPresent()
                && loaded.getChannel().map(LooperChannel::tag).equals(lbe.getChannel().map(LooperChannel::tag)), "channel not restored");
            check(loaded.hasFootage(), "restored looper has no footage");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void writableLooperRoundTrip(final GameTestHelper helper) {
        final LooperBlockEntity lbe = placeLooper(helper, LOOPER);
        lbe.setItem(0, new ItemStack(ModItems.RECORD_WRITABLE.get()));

        final LooperBlockEntity loaded = (LooperBlockEntity) reload(lbe);
        check(loaded.isRecordIn() && loaded.isWritable(), "writable record not restored as writable");
        check(!loaded.isRecording(), "restored looper is recording");
        helper.succeed();
    }

    /**
     * Turns the looper at {@link #LOOPER} into a legacy looper: its footage on itself, under the old keys
     */
    private static LooperBlockEntity legacyLooper(final GameTestHelper helper) {
        final LooperBlockEntity lbe = placeLooper(helper, LOOPER);
        final CompoundTag data = lbe.getLooperData();
        data.getAllKeys().stream().toList().forEach(data::remove);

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

        data.put("channel", channel);
        data.putInt("repeatTick", LEGACY_REPEAT_TICK);
        data.putBoolean("recording", false);
        data.putInt("ticks", 0);
        return lbe;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void legacyLooperMigratesWithAnUnwritableChannel(final GameTestHelper helper) {
        final LooperBlockEntity lbe = legacyLooper(helper);

        final CompoundTag channel = LooperUtil.migrateLegacyLooper(lbe).orElseThrow();

        check(channel.contains(EMIRecordItem.WRITABLE_TAG, Tag.TAG_BYTE) && !channel.getBoolean(EMIRecordItem.WRITABLE_TAG),
            "migrated channel not marked unwritable: " + channel);
        check(channel.getInt(EMIRecordItem.REPEAT_TICK_TAG) == LEGACY_REPEAT_TICK, "RepeatTick not moved to the channel");
        check(channel.getList(EMIRecordItem.NOTES_TAG, Tag.TAG_COMPOUND).size() == 1, "notes not migrated");

        final CompoundTag data = lbe.getLooperData();
        check(!data.contains(EMIRecordItem.WRITABLE_TAG) && !data.contains(EMIRecordItem.CHANNEL_TAG) && !data.contains("channel"),
            "looper kept record data: " + data);
        check(data.contains(LooperBlockEntity.TICKS_TAG, Tag.TAG_INT), "looper ticks not migrated");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void legacyLooperBurnsItsFootageIntoAWritableRecord(final GameTestHelper helper) {
        final LooperBlockEntity lbe = legacyLooper(helper);

        lbe.setItem(0, new ItemStack(ModItems.RECORD_WRITABLE.get()));

        check(lbe.hasFootage() && !lbe.isWritable(), "legacy footage not burned into the record");
        check(lbe.getRepeatTick() == LEGACY_REPEAT_TICK, "legacy RepeatTick lost");
        check(helper.getBlockState(LOOPER).getValue(LooperBlock.PLAYING), "looper not playing the migrated footage");
        check(LooperUtil.migrateLegacyLooper(lbe).isEmpty(), "looper still legacy after the migration");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void instrumentLooperTagRoundTrip(final GameTestHelper helper) {
        final BlockPos instrument = new BlockPos(1, 1, 1);
        helper.setBlock(instrument, ModBlocks.KEYBOARD_STAND.get());

        final BlockPos looperPos = helper.absolutePos(LOOPER);
        final BlockEntity be = helper.getBlockEntity(instrument);
        LooperUtil.createLooperTag(be, looperPos);

        //noinspection DataFlowIssue
        check(LooperUtil.isSameBlock(LooperUtil.looperTag(reload(be)), looperPos), "instrument's looper tag not restored");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void instrumentUpdateTagCarriesTheLooperTag(final GameTestHelper helper) {
        final BlockPos instrument = new BlockPos(1, 1, 1);
        helper.setBlock(instrument, ModBlocks.KEYBOARD_STAND.get());

        final BlockPos looperPos = helper.absolutePos(LOOPER);
        final ModInstrumentBlockEntity be = (ModInstrumentBlockEntity) helper.getBlockEntity(instrument);
        //noinspection DataFlowIssue
        LooperUtil.createLooperTag(be, looperPos);

        // A client's copy loads the tag the chunk and the update packet carry
        final HolderLookup.Provider registries = helper.getLevel().registryAccess();
        final ModInstrumentBlockEntity client = new ModInstrumentBlockEntity(be.getBlockPos(), be.getBlockState());
        client.loadWithComponents(be.getUpdateTag(registries), registries);
        check(LooperUtil.isSameBlock(LooperUtil.looperTag(client), looperPos), "client copy did not get the looper tag");

        LooperUtil.remLooperTag(be);
        final CompoundTag cleared = be.getUpdatePacket().getTag();
        // An empty update tag isn't sent: the client would keep the stale link
        check(cleared != null, "unpaired instrument sends no update tag");
        client.loadWithComponents(cleared, registries);
        check(!LooperUtil.hasLooperTag(client), "client copy kept the removed looper tag");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void playerRecordingFlagRoundTrip(final GameTestHelper helper) {
        final ServerPlayer player = player(helper, 1, 1);
        final BlockPos looperPos = helper.absolutePos(LOOPER);

        LooperRecordEntityData.setRecording(player, looperPos);
        // Copied as if written to disk
        final CompoundTag saved = player.saveWithoutId(new CompoundTag()).copy();

        LooperRecordEntityData.setNotRecording(player);
        player.load(saved);

        check(LooperRecordEntityData.isRecording(player), "recording flag not restored");
        check(looperPos.equals(LooperRecordEntityData.getLooperPos(player)), "recording looper position not restored");

        LooperRecordEntityData.setNotRecording(player);
        logout(player);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void blockEntityModTagDetachedFromSavedData(final GameTestHelper helper) {
        final BlockPos instrument = new BlockPos(1, 1, 1);
        helper.setBlock(instrument, ModBlocks.KEYBOARD_STAND.get());
        final BlockEntity be = helper.getBlockEntity(instrument);
        EMIMain.modTag(be).putBoolean("Before", true);

        final HolderLookup.Provider registries = helper.getLevel().registryAccess();
        //noinspection DataFlowIssue
        final CompoundTag saved = be.saveWithFullMetadata(registries);
        EMIMain.modTag(be).putBoolean("AfterSave", true);
        check(!saved.getCompound(EMIMain.MODID).contains("AfterSave"), "the saved data follows the live mod tag");

        final BlockEntity loaded = BlockEntity.loadStatic(be.getBlockPos(), be.getBlockState(), saved, registries);
        check(loaded != null && EMIMain.modTag(loaded).getBoolean("Before"), "mod tag not restored");
        saved.getCompound(EMIMain.MODID).putBoolean("AfterLoad", true);
        check(!EMIMain.modTag(loaded).contains("AfterLoad"), "the loaded mod tag follows the data it was loaded from");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void playerModTagDetachedFromSavedData(final GameTestHelper helper) {
        final ServerPlayer player = player(helper, 1, 1);
        final BlockPos looperPos = helper.absolutePos(LOOPER);

        LooperRecordEntityData.setRecording(player, looperPos);
        final CompoundTag saved = player.saveWithoutId(new CompoundTag());

        LooperRecordEntityData.setNotRecording(player);
        player.load(saved);
        check(LooperRecordEntityData.isRecording(player), "the saved data follows the live mod tag");

        LooperRecordEntityData.setNotRecording(player);
        player.load(saved);
        check(LooperRecordEntityData.isRecording(player), "the loaded mod tag follows the data it was loaded from");

        LooperRecordEntityData.setNotRecording(player);
        logout(player);
        helper.succeed();
    }

}
