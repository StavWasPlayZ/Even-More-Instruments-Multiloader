package com.cstav.evenmoreinstruments.gametest;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.block.LooperBlock;
import com.cstav.evenmoreinstruments.block.LooperLink;
import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.gamerule.ModGameRules;
import com.cstav.evenmoreinstruments.item.ModItems;
import com.cstav.evenmoreinstruments.item.component.ModDataComponents;
import com.cstav.evenmoreinstruments.item.emirecord.EMIRecordItem;
import com.cstav.evenmoreinstruments.item.emirecord.WritableRecordItem;
import com.cstav.evenmoreinstruments.networking.packet.LooperRecordStatePacket;
import com.cstav.evenmoreinstruments.networking.packet.LooperUnplayablePacket;
import com.cstav.evenmoreinstruments.sound.ModSounds;
import com.cstav.evenmoreinstruments.util.LooperRecordEntityData;
import com.cstav.evenmoreinstruments.util.looper.ItemLooperLinks;
import com.cstav.genshinstrument.networking.packet.instrument.util.NoteSoundPacketUtil;
import com.cstav.genshinstrument.util.InstrumentEntityData;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameRules;

import java.util.Optional;

import static com.cstav.evenmoreinstruments.gametest.EMIGameTestUtil.*;

/**
 * Recording to a looper end to end: a writable record, a paired guitar, the record-state packet,
 * and notes played through Genshin Instruments' real note events.
 */
@SuppressWarnings("unused")
public class LooperRecordingTests implements FabricGameTest {
    private static final BlockPos LOOPER = new BlockPos(3, 1, 3);
    private static final ResourceLocation GUITAR_ID = EMIMain.loc("guitar");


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
        check(ItemLooperLinks.getLooperLink(guitar).equals(Optional.of(new LooperLink(helper.absolutePos(LOOPER)))), "guitar not paired to the looper");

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
        return lbe.getChannel().orElseThrow().noteCount();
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

            final CompoundTag channel = lbe.getChannel().orElseThrow().tag();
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
            check(!ItemLooperLinks.hasLooperLink(guitar), "guitar still paired after recording");
            check(guitar.getComponentsPatch().isEmpty(), "guitar kept data: " + guitar.getComponentsPatch());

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

        logout(b);

        setRecording(a, false);
        check(noteCount(lbe) == 2, "expected only A's 2 notes, got " + noteCount(lbe));
        logout(a);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void ejectingMidRecordingDiscardsTheNotes(final GameTestHelper helper) {
        final ServerPlayer player = player(helper, 1, 1);
        final LooperBlockEntity lbe = looperWithWritableRecord(helper, player);
        pairAndOpenGuitar(helper, player);

        setRecording(player, true);
        playNotes(player, 3);

        final ItemStack record = lbe.getItem(0);
        lbe.popRecord();

        check(!record.has(ModDataComponents.CHANNEL.get()), "ejected record kept its partial footage: " + record.getComponentsPatch());

        logout(player);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void unpairingKeepsOtherModData(final GameTestHelper helper) {
        final ItemStack guitar = new ItemStack(ModItems.GUITAR.get());
        check(!ItemLooperLinks.hasLooperLink(guitar), "a fresh guitar is paired");
        check(guitar.getComponentsPatch().isEmpty(), "checking for a looper tag added data: " + guitar.getComponentsPatch());

        ItemLooperLinks.createLooperLink(guitar, helper.absolutePos(LOOPER));
        CustomData.update(DataComponents.CUSTOM_DATA, guitar, (data) -> data.putBoolean("Other", true));
        ItemLooperLinks.remLooperLink(guitar);

        check(!ItemLooperLinks.hasLooperLink(guitar), "looper link not removed");
        check(guitar.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBoolean("Other"),
            "removing the looper tag dropped other item data");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void ejectedRecordIsLeftAlone(final GameTestHelper helper) {
        final ServerPlayer player = player(helper, 1, 1);
        final LooperBlockEntity lbe = looperWithWritableRecord(helper, player);
        pairAndOpenGuitar(helper, player);

        setRecording(player, true);
        playNotes(player, 3);
        lbe.popRecord();

        check(lbe.getChannel().isEmpty() && !lbe.isWritable() && !lbe.hasFootage(), "looper still holds the ejected record's channel");
        check(!lbe.isRecording(), "empty looper still recording");

        // Further notes go nowhere
        playNotes(player, 2);
        check(lbe.getChannel().isEmpty(), "notes written to an empty looper");

        check(!((LooperBlockEntity) reload(lbe)).isRecording(), "empty looper recording after a reload");

        // Loopers saved like that before are healed on load
        lbe.setRecording(true);
        final boolean healed = !((LooperBlockEntity) reload(lbe)).isRecording();
        lbe.setRecording(false);
        check(healed, "a saved recording empty looper still records once loaded");

        logout(player);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void leavingBeforeTheFirstNote(final GameTestHelper helper) {
        final ServerPlayer player = player(helper, 1, 1);
        final LooperBlockEntity lbe = looperWithWritableRecord(helper, player);

        // Pair without opening, so leaving doesn't close an instrument first
        final ItemStack guitar = new ItemStack(ModItems.GUITAR.get());
        check(useBlockWith(helper, LOOPER, player, guitar) == InteractionResult.SUCCESS, "pairing the guitar failed");

        setRecording(player, true);
        check(LooperRecordEntityData.isRecording(player) && !lbe.lockedByAnyone(), "expected a recording player and an unlocked looper");

        logout(player);
        check(!LooperRecordEntityData.isRecording(player), "player still marked as recording after leaving");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void stoppingBeforeTheFirstNote(final GameTestHelper helper) {
        final ServerPlayer player = player(helper, 1, 1);
        final LooperBlockEntity lbe = looperWithWritableRecord(helper, player);
        final ItemStack guitar = pairAndOpenGuitar(helper, player);

        setRecording(player, true);
        setRecording(player, false);

        check(!LooperRecordEntityData.isRecording(player), "player still marked as recording");
        check(LooperRecordEntityData.getLooperPos(player) == null, "player still holds the looper position");
        check(ItemLooperLinks.hasLooperLink(guitar), "guitar unpaired though nothing was recorded");

        // The next note doesn't start a recording
        playNotes(player, 1);
        check(!lbe.isRecording() && !lbe.hasFootage(), "a note after stopping started a recording");

        logout(player);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void instrumentLeavingTheHandStopsRecording(final GameTestHelper helper) {
        final ServerPlayer player = player(helper, 1, 1);
        final LooperBlockEntity lbe = looperWithWritableRecord(helper, player);
        pairAndOpenGuitar(helper, player);

        setRecording(player, true);
        playNotes(player, 3);

        // Genshin Instruments closes the guitar on its next tick
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

        helper.succeedWhen(() -> {
            check(!InstrumentEntityData.isOpen(player), "guitar not closed");
            check(!lbe.isRecording() && !lbe.lockedByAnyone(), "looper still recording for the player");
            check(lbe.hasFootage() && !lbe.isWritable(), "recording not finished");
            check(helper.getBlockState(LOOPER).getValue(LooperBlock.PLAYING), "looper not playing after recording");
            check(!LooperRecordEntityData.isRecording(player), "player still marked as recording");
            logout(player);
        });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void respawningReleasesTheLooper(final GameTestHelper helper) {
        final ServerPlayer player = player(helper, 1, 1);
        final LooperBlockEntity lbe = looperWithWritableRecord(helper, player);
        pairAndOpenGuitar(helper, player);

        setRecording(player, true);
        playNotes(player, 3);
        check(lbe.isLockedBy(player), "looper not locked by the player");

        final ServerPlayer respawned = helper.getLevel().getServer().getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);

        check(!lbe.lockedByAnyone() && !lbe.isRecording(), "looper still locked after its player respawned");
        check(!LooperRecordEntityData.isRecording(respawned), "respawned player marked as recording");

        logout(respawned);
        helper.succeed();
    }

    /**
     * Replaces the looper at {@link #LOOPER} with one loaded from its saved data, as a chunk reload does
     */
    private static LooperBlockEntity reloadInPlace(final GameTestHelper helper, final LooperBlockEntity lbe) {
        final LooperBlockEntity loaded = (LooperBlockEntity) reload(lbe);
        helper.getLevel().setBlockEntity(loaded);
        check(looperAt(helper, LOOPER) == loaded, "reloaded looper not in the level");
        return loaded;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void notesSurviveAReloadMidRecording(final GameTestHelper helper) {
        final ServerPlayer player = player(helper, 1, 1);
        final LooperBlockEntity lbe = looperWithWritableRecord(helper, player);
        pairAndOpenGuitar(helper, player);

        setRecording(player, true);
        playNotes(player, 3);

        final LooperBlockEntity loaded = reloadInPlace(helper, lbe);
        check(loaded.isWritable() && loaded.isRecording(), "reloaded looper is no longer recording");
        check(noteCount(loaded) == 3, "expected the 3 notes recorded before the reload, got " + noteCount(loaded));

        playNotes(player, 2);
        setRecording(player, false);
        check(noteCount(loaded) == 5, "expected 5 notes after finishing the recording, got " + noteCount(loaded));

        logout(player);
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
