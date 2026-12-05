package com.cstav.evenmoreinstruments.gametest;

import com.cstav.evenmoreinstruments.block.ModBlocks;
import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.block.partial.DoubleInstrumentBlock;
import com.cstav.evenmoreinstruments.block.partial.DoubleInstrumentBlock.BlockPart;
import com.cstav.evenmoreinstruments.item.ModItems;
import com.cstav.evenmoreinstruments.item.emirecord.EMIRecordItem;
import com.cstav.evenmoreinstruments.networking.packet.SyncModTagPacket;
import com.cstav.evenmoreinstruments.util.LooperUtil;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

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
        final ServerPlayer player = player(helper, 4, 2);
        placeKoto(helper);
        placeLooper(helper, LOOPER).setItem(0, new ItemStack(ModItems.RECORD_WRITABLE.get()));

        final ItemStack adapter = new ItemStack(ModItems.LOOPER_ADAPTER.get());
        check(useAdapterOn(helper, player, adapter, clickedHalf) == InteractionResult.SUCCESS, "selecting the koto failed");

        drainSentPackets(player);
        check(useAdapterOn(helper, player, adapter, LOOPER) == InteractionResult.SUCCESS, "selecting the looper failed");

        final BlockPos looperPos = helper.absolutePos(LOOPER);
        for (final BlockPos half : List.of(KOTO_LEFT, KOTO_RIGHT)) {
            check(LooperUtil.isSameBlock(LooperUtil.looperTag(helper.getBlockEntity(half)), looperPos),
                "koto half at " + half + " not paired to the looper");
        }

        final Set<BlockPos> synced = new HashSet<>();
        for (final FriendlyByteBuf payload : drainPayloads(player, SyncModTagPacket.class)) {
            payload.readNbt();
            synced.add(payload.readBlockPos());
        }
        check(synced.equals(Set.of(helper.absolutePos(KOTO_LEFT), helper.absolutePos(KOTO_RIGHT))),
            "expected the mod tag of both koto halves synced, got " + synced);

        logout(player);
        helper.succeed();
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

    @GameTest(template = EMPTY_STRUCTURE)
    public void loneDoubleBlockHalfDropsItsStaleLooperTag(final GameTestHelper helper) {
        helper.setBlock(KOTO_LEFT, ModBlocks.KOTO.get().defaultBlockState()
            .setValue(DoubleInstrumentBlock.FACING, Direction.NORTH)
            .setValue(DoubleInstrumentBlock.PART, BlockPart.LEFT));

        // Paired to a looper that is gone
        final BlockEntity koto = helper.getBlockEntity(KOTO_LEFT);
        LooperUtil.createLooperTag(koto, helper.absolutePos(LOOPER));

        check(LooperUtil.getFromBlockInstrument(helper.getLevel(), koto) == null, "found a looper that is gone");
        check(!LooperUtil.hasLooperTag(koto), "stale looper tag kept");
        helper.succeed();
    }

}
