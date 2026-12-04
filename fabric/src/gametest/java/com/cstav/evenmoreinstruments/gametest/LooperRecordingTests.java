package com.cstav.evenmoreinstruments.gametest;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.block.LooperBlock;
import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.gamerule.ModGameRules;
import com.cstav.evenmoreinstruments.item.ModItems;
import com.cstav.evenmoreinstruments.item.emirecord.EMIRecordItem;
import com.cstav.evenmoreinstruments.item.emirecord.WritableRecordItem;
import com.cstav.evenmoreinstruments.networking.packet.LooperRecordStatePacket;
import com.cstav.evenmoreinstruments.networking.packet.LooperUnplayablePacket;
import com.cstav.evenmoreinstruments.sound.ModSounds;
import com.cstav.evenmoreinstruments.util.LooperRecordEntityData;
import com.cstav.evenmoreinstruments.util.LooperUtil;
import com.cstav.genshinstrument.networking.packet.instrument.util.NoteSoundPacketUtil;
import com.cstav.genshinstrument.util.InstrumentEntityData;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;

import static com.cstav.evenmoreinstruments.gametest.EMIGameTestUtil.*;

/**
 * Recording to a looper end to end: a writable record, a paired guitar, the record-state packet,
 * and notes played through Genshin Instruments' real note events.
 */
@SuppressWarnings("unused")
public class LooperRecordingTests implements FabricGameTest {
    private static final BlockPos LOOPER = new BlockPos(3, 1, 3);
    private static final ResourceLocation GUITAR_ID = new ResourceLocation(EMIMain.MODID, "guitar");


    //#region Helpers

    /**
     * Places a looper with an empty writable record in it
     */
    private static LooperBlockEntity looperWithWritableRecord(final GameTestHelper helper, final ServerPlayer player) {
        final LooperBlockEntity lbe = placeLooper(helper, LOOPER);
        check(useBlockWith(helper, LOOPER, player, new ItemStack(ModItems.RECORD_WRITABLE.get())) == InteractionResult.SUCCESS,
            "inserting the writable record failed");
        check(lbe.isRecordIn() && lbe.isWritable(), "the inserted record is not writable");
        return lbe;
    }

    /**
     * Pairs a guitar to the looper by using the looper while holding it, then opens it
     */
    private static ItemStack pairAndOpenGuitar(final GameTestHelper helper, final ServerPlayer player) {
        final ItemStack guitar = new ItemStack(ModItems.GUITAR.get());
        check(useBlockWith(helper, LOOPER, player, guitar) == InteractionResult.SUCCESS, "pairing the guitar failed");
        check(LooperUtil.isSameBlock(LooperUtil.looperTag(guitar), helper.absolutePos(LOOPER)), "guitar not paired to the looper");

        guitar.getItem().use(player.level(), player, InteractionHand.MAIN_HAND);
        check(InstrumentEntityData.isOpen(player) && InstrumentEntityData.isItem(player), "guitar not open");
        return guitar;
    }

    private static void setRecording(final ServerPlayer player, final boolean recording) {
        new LooperRecordStatePacket(recording, InteractionHand.MAIN_HAND).handle(player);
    }

    private static void playNotes(final ServerPlayer player, final int count) {
        for (int i = 0; i < count; i++) {
            NoteSoundPacketUtil.sendPlayerPlayNotePackets(player, ModSounds.GUITAR[i % ModSounds.GUITAR.length], GUITAR_ID, 0, 100);
        }
    }

    private static int noteCount(final LooperBlockEntity lbe) {
        return lbe.getChannel().getList(EMIRecordItem.NOTES_TAG, Tag.TAG_COMPOUND).size();
    }

    /**
     * Records {@code played} notes in one go with the looper note cap set to {@code cap}
     * @return The amount of notes the record ended up with
     */
    private static int recordWithCap(final GameTestHelper helper, final int cap, final int played) {
        final GameRules.IntegerValue rule = helper.getLevel().getGameRules().getRule(ModGameRules.RULE_LOOPER_MAX_NOTES);
        final int prevCap = rule.get();
        final ServerPlayer player = player(helper, 1, 1);

        try {
            rule.set(cap, helper.getLevel().getServer());

            final LooperBlockEntity lbe = looperWithWritableRecord(helper, player);
            pairAndOpenGuitar(helper, player);
            setRecording(player, true);
            playNotes(player, played);
            setRecording(player, false);

            return noteCount(lbe);
        } finally {
            rule.set(prevCap, helper.getLevel().getServer());
            logout(player);
        }
    }

    //#endregion


    @GameTest(template = EMPTY_STRUCTURE)
    public void recordEndToEnd(final GameTestHelper helper) {
        final ServerPlayer player = player(helper, 1, 1);
        final LooperBlockEntity lbe = looperWithWritableRecord(helper, player);
        final ItemStack guitar = pairAndOpenGuitar(helper, player);

        setRecording(player, true);
        check(LooperRecordEntityData.isRecording(player), "player not marked as recording");
        check(helper.absolutePos(LOOPER).equals(LooperRecordEntityData.getLooperPos(player)), "player recording to the wrong looper");

        playNotes(player, 3);
        check(lbe.isRecording() && lbe.isLockedBy(player), "looper not recording for the player after the first notes");

        helper.runAfterDelay(5, () -> {
            playNotes(player, 2);
            check(lbe.getTicks() > 0, "looper ticks did not advance while recording");

            setRecording(player, false);

            final CompoundTag channel = lbe.getChannel();
            check(noteCount(lbe) == 5, "expected 5 recorded notes, got " + noteCount(lbe));
            check(GUITAR_ID.toString().equals(channel.getString(EMIRecordItem.INSTRUMENT_ID_TAG)), "wrong InstrumentId");
            check(!channel.getBoolean(EMIRecordItem.WRITABLE_TAG), "record still writable");
            check(channel.contains(EMIRecordItem.REPEAT_TICK_TAG, Tag.TAG_INT) && lbe.getRepeatTick() > 0, "RepeatTick not set");

            final ItemStack record = lbe.getItem(0);
            check(((WritableRecordItem) record.getItem()).isBurned(record), "record not burned");

            check(helper.getBlockState(LOOPER).getValue(LooperBlock.PLAYING), "looper not playing after recording");
            check(!lbe.isRecording(), "looper still recording");
            check(!lbe.lockedByAnyone(), "looper still locked by a player");

            check(!LooperRecordEntityData.isRecording(player), "player still marked as recording");
            check(LooperRecordEntityData.getLooperPos(player) == null, "player still holds the looper position");
            check(!LooperUtil.hasLooperTag(guitar), "guitar still paired after recording");

            logout(player);
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void lockedLooperIgnoresOtherPlayers(final GameTestHelper helper) {
        final ServerPlayer a = player(helper, 1, 1);
        final ServerPlayer b = player(helper, 1, 5);
        final LooperBlockEntity lbe = looperWithWritableRecord(helper, a);

        // Both pair while the record is still empty
        pairAndOpenGuitar(helper, a);
        pairAndOpenGuitar(helper, b);

        setRecording(a, true);
        setRecording(b, true);

        playNotes(a, 2);
        check(lbe.isLockedBy(a), "looper not locked by its first player");

        playNotes(b, 3);
        check(noteCount(lbe) == 2, "notes of a player the looper isn't locked by were recorded");

        // Pressing record once locked by someone else is refused
        drainSentPackets(b);
        setRecording(b, true);
        check(drainPayloads(b, LooperUnplayablePacket.class).size() == 1, "B was not told the looper is unplayable");

        // Leave while A still holds the lock (leaving after it was released hits a known NPE)
        logout(b);

        setRecording(a, false);
        check(noteCount(lbe) == 2, "expected only A's 2 notes, got " + noteCount(lbe));
        logout(a);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "emi_looper_max_notes_capped")
    public void maxNotesCapsRecording(final GameTestHelper helper) {
        final int recorded = recordWithCap(helper, 3, 5);
        check(recorded == 3, "expected the cap of 3 notes, got " + recorded);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "emi_looper_max_notes_uncapped")
    public void negativeMaxNotesIsUncapped(final GameTestHelper helper) {
        final int recorded = recordWithCap(helper, -1, 300);
        check(recorded == 300, "expected all 300 notes uncapped, got " + recorded);
        helper.succeed();
    }

}
