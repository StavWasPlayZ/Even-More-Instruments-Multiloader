package com.cstav.evenmoreinstruments.gametest;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.block.ModBlocks;
import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.block.blockentity.ModInstrumentBlockEntity;
import com.cstav.evenmoreinstruments.block.partial.DoubleInstrumentBlock;
import com.cstav.evenmoreinstruments.block.partial.DoubleInstrumentBlock.BlockPart;
import com.cstav.evenmoreinstruments.item.ModItems;
import com.cstav.evenmoreinstruments.item.component.ModDataComponents;
import com.cstav.evenmoreinstruments.item.emirecord.EMIRecordItem;
import com.cstav.evenmoreinstruments.networking.packet.LooperRecordStatePacket;
import com.cstav.evenmoreinstruments.networking.packet.SyncLooperLinkPacket;
import com.cstav.evenmoreinstruments.sound.ModSounds;
import com.cstav.evenmoreinstruments.util.looper.BlockLooperLinks;
import com.cstav.evenmoreinstruments.util.looper.LooperUtil;
import com.cstav.genshinstrument.networking.packet.instrument.NoteSoundMetadata;
import com.cstav.genshinstrument.networking.packet.instrument.util.NoteSoundPacketUtil;
import com.cstav.genshinstrument.util.InstrumentEntityData;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

import static com.cstav.evenmoreinstruments.gametest.EMIGameTestUtil.*;

/**
 * Pairing block instruments to loopers with the looper adapter.
 */
@SuppressWarnings("unused")
public class LooperAdapterTests implements FabricGameTest {
    private static final BlockPos LOOPER = new BlockPos(5, 1, 5);
    private static final BlockPos KOTO_LEFT = new BlockPos(2, 1, 2);
    /** Right of a north-facing left half: its counter-clockwise side */
    private static final BlockPos KOTO_RIGHT = KOTO_LEFT.west();
    private static final ResourceLocation KOTO_ID = EMIMain.loc("koto");


    //#region Helpers

    private static void placeKoto(final GameTestHelper helper) {
        helper.setBlock(KOTO_LEFT, ModBlocks.KOTO.get().defaultBlockState()
            .setValue(DoubleInstrumentBlock.FACING, Direction.NORTH)
            .setValue(DoubleInstrumentBlock.PART, BlockPart.LEFT));
        helper.setBlock(KOTO_RIGHT, ModBlocks.KOTO.get().defaultBlockState()
            .setValue(DoubleInstrumentBlock.FACING, Direction.NORTH)
            .setValue(DoubleInstrumentBlock.PART, BlockPart.RIGHT));
    }

    private static InteractionResult useAdapterOn(final GameTestHelper helper, final ServerPlayer player,
                                                  final ItemStack adapter, final BlockPos pos) {
        player.setItemInHand(InteractionHand.MAIN_HAND, adapter);
        return adapter.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit(helper, pos, Direction.UP)));
    }

    /**
     * Pairs the koto, through its {@code clickedHalf}, to a looper holding an empty writable record
     */
    private static void pairKotoThrough(final GameTestHelper helper, final BlockPos clickedHalf) {
        final ServerPlayer player = trackingPlayer(helper, 4, 2);
        final BlockPos looperPos = helper.absolutePos(LOOPER);

        helper.startSequence()
            // Let the player get the chunks first, so only an update can carry the new tag
            .thenIdle(5)
            .thenExecute(() -> pairKoto(helper, player, clickedHalf))
            .thenWaitUntil(awaitKotoUpdates(helper, player,
                (link) -> link.equals(Optional.of(looperPos)), "the looper link"))
            .thenExecute(() -> logout(player))
            .thenSucceed();
    }

    /**
     * A mock player tracking the chunks around it, as a moving client does
     */
    private static ServerPlayer trackingPlayer(final GameTestHelper helper, final int x, final int z) {
        final ServerPlayer player = player(helper, x, z);
        helper.getLevel().getChunkSource().move(player);
        return player;
    }

    /**
     * Drains the player's packets until it got looper links for both koto halves that pass {@code linkCheck}
     */
    private static Runnable awaitKotoUpdates(final GameTestHelper helper, final ServerPlayer player,
                                             final Predicate<Optional<BlockPos>> linkCheck, final String what) {
        final Set<BlockPos> expected = Set.of(helper.absolutePos(KOTO_LEFT), helper.absolutePos(KOTO_RIGHT));
        final Set<BlockPos> synced = new HashSet<>();

        return () -> {
            for (final FriendlyByteBuf payload : drainPayloads(player, SyncLooperLinkPacket.class)) {
                final BlockPos pos = payload.readBlockPos();
                if (linkCheck.test(payload.readOptional((buf) -> buf.readBlockPos()))) {
                    synced.add(pos);
                }
            }
            check(synced.equals(expected), "expected " + what + " sent for both koto halves, got " + synced);
        };
    }

    /**
     * Places a koto and a looper holding an empty writable record, then pairs them with the adapter
     * through the koto's {@code clickedHalf}
     * @return The looper
     */
    private static LooperBlockEntity pairKoto(final GameTestHelper helper, final ServerPlayer player,
                                              final BlockPos clickedHalf) {
        placeKoto(helper);
        final LooperBlockEntity lbe = placeLooper(helper, LOOPER);
        lbe.setItem(0, new ItemStack(ModItems.RECORD_WRITABLE.get()));

        final ItemStack adapter = new ItemStack(ModItems.LOOPER_ADAPTER.get());
        check(useAdapterOn(helper, player, adapter, clickedHalf) == InteractionResult.SUCCESS, "selecting the koto failed");

        check(useAdapterOn(helper, player, adapter, LOOPER) == InteractionResult.SUCCESS, "selecting the looper failed");

        final BlockPos looperPos = helper.absolutePos(LOOPER);
        for (final BlockPos half : List.of(KOTO_LEFT, KOTO_RIGHT)) {
            check(BlockLooperLinks.getLooperLink(helper.getBlockEntity(half)).filter((link) -> link.isAt(looperPos)).isPresent(),
                "koto half at " + half + " not paired to the looper");
        }

        return lbe;
    }

    //#endregion


    @GameTest(template = EMPTY_STRUCTURE)
    public void nullPlayerPasses(final GameTestHelper helper) {
        placeLooper(helper, LOOPER);
        final ItemStack adapter = new ItemStack(ModItems.LOOPER_ADAPTER.get());

        // What a dispenser passes: no player
        final UseOnContext context = new UseOnContext(
            helper.getLevel(), null, InteractionHand.MAIN_HAND, adapter, hit(helper, LOOPER, Direction.UP)
        ) {};

        check(adapter.useOn(context) == InteractionResult.PASS, "adapter use without a player did not pass");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void pairsDoubleBlockThroughLeft(final GameTestHelper helper) {
        pairKotoThrough(helper, KOTO_LEFT);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void pairsDoubleBlockThroughRight(final GameTestHelper helper) {
        pairKotoThrough(helper, KOTO_RIGHT);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void pairingSendsBothHalvesToOtherPlayers(final GameTestHelper helper) {
        final ServerPlayer player = player(helper, 4, 2);
        final ServerPlayer bystander = trackingPlayer(helper, 1, 4);
        final BlockPos looperPos = helper.absolutePos(LOOPER);

        helper.startSequence()
            // Let the bystander get the chunks first, so only an update can carry the new tag
            .thenIdle(5)
            .thenExecute(() -> pairKoto(helper, player, KOTO_LEFT))
            .thenWaitUntil(awaitKotoUpdates(helper, bystander,
                (link) -> link.equals(Optional.of(looperPos)), "the looper link"))
            .thenExecute(() -> {
                logout(player);
                logout(bystander);
            })
            .thenSucceed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void syncNeedsFootageInBothLoopers(final GameTestHelper helper) {
        final ServerPlayer player = player(helper, 4, 2);
        final BlockPos emptyLooper = LOOPER.north(3);

        placeLooper(helper, LOOPER).setItem(0, new ItemStack(ModItems.RECORD_JOHNNY.get()));
        final LooperBlockEntity empty = placeLooper(helper, emptyLooper);
        empty.setItem(0, new ItemStack(ModItems.RECORD_WRITABLE.get()));

        final ItemStack adapter = new ItemStack(ModItems.LOOPER_ADAPTER.get());
        check(useAdapterOn(helper, player, adapter, LOOPER) == InteractionResult.SUCCESS, "selecting the first looper failed");
        useAdapterOn(helper, player, adapter, emptyLooper);

        check(!empty.getChannel().orElseThrow().tag().contains(EMIRecordItem.REPEAT_TICK_TAG), "synced a looper without footage");
        check(empty.isWritable(), "the empty record is no longer writable");

        logout(player);
        helper.succeed();
    }

    /**
     * @return A writable record burned with one note and the given {@code RepeatTick}
     */
    private static ItemStack recordedRecord(final int repeatTick) {
        final CompoundTag note = new CompoundTag();
        note.putInt(EMIRecordItem.PITCH_TAG, 0);
        note.putFloat(EMIRecordItem.VOLUME_TAG, 1);
        note.putInt(EMIRecordItem.SOUND_INDEX_TAG, 0);
        note.putString(EMIRecordItem.SOUND_TYPE_TAG, ModSounds.KOTO[0].baseSoundLocation.toString());
        note.putInt(EMIRecordItem.TIMESTAMP_TAG, 0);

        final ListTag notes = new ListTag();
        notes.add(note);

        final CompoundTag channel = new CompoundTag();
        channel.putString(EMIRecordItem.INSTRUMENT_ID_TAG, KOTO_ID.toString());
        channel.put(EMIRecordItem.NOTES_TAG, notes);
        channel.putBoolean(EMIRecordItem.WRITABLE_TAG, false);
        channel.putInt(EMIRecordItem.REPEAT_TICK_TAG, repeatTick);

        final ItemStack record = new ItemStack(ModItems.RECORD_WRITABLE.get());
        record.set(ModDataComponents.CHANNEL.get(), CustomData.of(channel));
        return record;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void syncedRepeatTickIsSaved(final GameTestHelper helper) {
        final ServerPlayer player = player(helper, 4, 2);
        final BlockPos secondLooper = LOOPER.north(3);

        placeLooper(helper, LOOPER).setItem(0, recordedRecord(20));
        final LooperBlockEntity second = placeLooper(helper, secondLooper);
        second.setItem(0, recordedRecord(60));

        final LevelChunk chunk = helper.getLevel().getChunkAt(second.getBlockPos());
        chunk.setUnsaved(false);

        final ItemStack adapter = new ItemStack(ModItems.LOOPER_ADAPTER.get());
        check(useAdapterOn(helper, player, adapter, LOOPER) == InteractionResult.SUCCESS, "selecting the first looper failed");
        check(useAdapterOn(helper, player, adapter, secondLooper) == InteractionResult.SUCCESS, "syncing the loopers failed");
        check(second.getRepeatTick() == 20, "second looper not synced: RepeatTick " + second.getRepeatTick());

        final int saved = ((LooperBlockEntity) reload(second)).getRepeatTick();
        check(saved == 20, "synced RepeatTick lost on reload: " + saved);
        check(chunk.isUnsaved(), "the synced looper's chunk is not marked for saving");

        logout(player);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void stoppingARecordingUnpairsBothHalves(final GameTestHelper helper) {
        final ServerPlayer player = trackingPlayer(helper, 4, 2);
        final BlockPos looperPos = helper.absolutePos(LOOPER);
        // Open the koto through its other half
        final BlockPos openedHalf = helper.absolutePos(KOTO_RIGHT);
        final LooperBlockEntity[] lbe = new LooperBlockEntity[1];

        helper.startSequence()
            .thenIdle(5)
            .thenExecute(() -> lbe[0] = pairKoto(helper, player, KOTO_LEFT))
            .thenWaitUntil(awaitKotoUpdates(helper, player,
                (link) -> link.equals(Optional.of(looperPos)), "the looper link"))
            .thenExecute(() -> {
                InstrumentEntityData.setOpen(player, openedHalf);

                new LooperRecordStatePacket(true, null).handle(player);
                NoteSoundPacketUtil.sendPlayerPlayNotePackets(player, ModSounds.KOTO[0],
                    new NoteSoundMetadata(openedHalf, 0, 100, KOTO_ID, Optional.empty()));
                check(lbe[0].isLockedBy(player), "the koto's note did not reach the looper");

                drainSentPackets(player);
                new LooperRecordStatePacket(false, null).handle(player);
                check(lbe[0].getChannel().orElseThrow().noteCount() == 1, "the koto's note was not recorded");

                for (final BlockPos half : List.of(KOTO_LEFT, KOTO_RIGHT)) {
                    final BlockEntity koto = helper.getBlockEntity(half);
                    check(!BlockLooperLinks.hasLooperLink(koto), "koto half at " + half + " still paired after recording");
                    check(!koto.saveWithoutMetadata(helper.getLevel().registryAccess()).contains(ModInstrumentBlockEntity.LOOPER_POS_TAG),
                        "koto half at " + half + " still saves a looper link");
                }
            })
            .thenWaitUntil(awaitKotoUpdates(helper, player, Optional::isEmpty, "the removal"))
            .thenExecute(() -> logout(player))
            .thenSucceed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void loneDoubleBlockHalfDropsItsStaleLooperLink(final GameTestHelper helper) {
        helper.setBlock(KOTO_LEFT, ModBlocks.KOTO.get().defaultBlockState()
            .setValue(DoubleInstrumentBlock.FACING, Direction.NORTH)
            .setValue(DoubleInstrumentBlock.PART, BlockPart.LEFT));

        // Paired to a looper that is gone
        final BlockEntity koto = helper.getBlockEntity(KOTO_LEFT);
        BlockLooperLinks.createLooperLink(koto, helper.absolutePos(LOOPER));

        check(LooperUtil.getFromBlockInstrument(helper.getLevel(), koto) == null, "found a looper that is gone");
        check(!BlockLooperLinks.hasLooperLink(koto), "stale looper link kept");
        helper.succeed();
    }

}
