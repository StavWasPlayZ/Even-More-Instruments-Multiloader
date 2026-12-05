package com.cstav.evenmoreinstruments.gametest;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.block.ModBlocks;
import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.item.ModItems;
import com.cstav.evenmoreinstruments.util.LooperRecordEntityData;
import com.cstav.evenmoreinstruments.util.LooperUtil;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import static com.cstav.evenmoreinstruments.gametest.EMIGameTestUtil.*;

/**
 * EMI's data surviving a save and load: on the looper, on block instruments and on players.
 * Block entities and players carry it through Fabric mixins.
 */
@SuppressWarnings("unused")
public class NbtRoundTripTests implements FabricGameTest {
    private static final BlockPos LOOPER = new BlockPos(3, 1, 3);


    /**
     * @return A new block entity loaded from a copy of {@code be}'s saved data, as if written to disk and read back
     */
    private static BlockEntity reload(final BlockEntity be) {
        final BlockEntity loaded = BlockEntity.loadStatic(be.getBlockPos(), be.getBlockState(), be.saveWithFullMetadata().copy());
        check(loaded != null, "block entity at " + be.getBlockPos() + " did not load");
        return loaded;
    }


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
            check(loaded.getChannel() != null && loaded.getChannel().equals(lbe.getChannel()), "channel not restored");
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

        //noinspection DataFlowIssue
        final CompoundTag saved = be.saveWithFullMetadata();
        EMIMain.modTag(be).putBoolean("AfterSave", true);
        check(!saved.getCompound(EMIMain.MODID).contains("AfterSave"), "the saved data follows the live mod tag");

        final BlockEntity loaded = BlockEntity.loadStatic(be.getBlockPos(), be.getBlockState(), saved);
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
