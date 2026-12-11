package com.cstav.evenmoreinstruments.util;

import com.cstav.evenmoreinstruments.block.LooperLink;
import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.networking.EMIPacketHandler;
import com.cstav.evenmoreinstruments.networking.packet.LooperUnplayablePacket;
import com.cstav.evenmoreinstruments.util.looper.BlockLooperLinks;
import com.cstav.evenmoreinstruments.util.looper.ItemLooperLinks;
import com.cstav.evenmoreinstruments.util.looper.LooperUtil;
import com.cstav.genshinstrument.util.InstrumentEntityData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Optional;

public class LooperRecordStateUtil {

    /**
     * Handles as item if {@code hand} is present,
     * as block otherwise
     */
    public static void handle(ServerPlayer player, Optional<InteractionHand> hand, boolean recording) {
        if (hand.isPresent()) {
            LooperRecordStateUtil.handleItem(player, hand.get(), recording);
        } else {
            LooperRecordStateUtil.handleBlock(player, recording);
        }
    }

    @SuppressWarnings("resource")
    public static void handleBlock(ServerPlayer player, boolean recording) {
        final BlockPos instrumentBlockPos = InstrumentEntityData.getBlockPos(player);
        final BlockEntity instrumentBlock = (instrumentBlockPos == null)
            ? null
            : player.level().getBlockEntity(instrumentBlockPos);
        final Optional<LooperLink> link = (instrumentBlock == null)
            ? Optional.empty()
            : BlockLooperLinks.getLooperLink(instrumentBlock);

        if (!recording && recordsToOtherLooper(player, link)) {
            stopFromPlayerData(player);
            return;
        }
        if (link.isEmpty())
            return;
        if (ServerUtil.isMaliciousPos(player, link.get().pos()))
            return;

        final LooperBlockEntity lbe = LooperUtil.getFromBlockInstrument(player.level(), instrumentBlock);
        if (lbe == null) {
            notifyLooperUnplayable(player);
            return;
        }

        changeRecordingState(player, lbe, () -> BlockLooperLinks.remLooperLink(instrumentBlock), recording);
    }

    public static void handleItem(ServerPlayer player, InteractionHand hand, boolean recording) {
        final ItemStack instrumentItem = player.getItemInHand(hand);
        final Optional<LooperLink> link = ItemLooperLinks.getLooperLink(instrumentItem);

        if (!recording && recordsToOtherLooper(player, link)) {
            stopFromPlayerData(player);
            return;
        }
        if (link.isEmpty())
            return;
        if (ServerUtil.isMaliciousPos(player, link.get().pos()))
            return;


        final LooperBlockEntity lbe = LooperUtil.getFromItemInstrument(player.level(), instrumentItem);
        if (lbe == null) {
            notifyLooperUnplayable(player);
            return;
        }

        changeRecordingState(player, lbe, () -> ItemLooperLinks.remLooperLink(instrumentItem), recording);
    }

    @SuppressWarnings("resource")
    public static void changeRecordingState(ServerPlayer player, LooperBlockEntity lbe,
                                            Runnable looperLinkRemover,
                                            boolean recording) {

        if (recording) {
            if (lbe.isLocked() && !lbe.isLockedBy(player)) {
                notifyLooperUnplayable(player);
                return;
            }

            LooperUtil.setRecording(player, lbe.getBlockPos());
        } else {
            // Recording only starts with the first note
            if (!lbe.isLockedBy(player)) {
                LooperUtil.setNotRecording(player);
                return;
            }

            lbe.lock();

            player.level().setBlockAndUpdate(
                lbe.getBlockPos(),
                lbe.setPlaying(true, lbe.getBlockState())
            );

            looperLinkRemover.run();

            LooperUtil.setNotRecording(player);
        }
    }

    /**
     * @return Whether the player records to a looper that the instrument of {@code link} isn't paired to
     */
    @SuppressWarnings("OptionalUsedAsFieldOrParameterType")
    private static boolean recordsToOtherLooper(final ServerPlayer player, final Optional<LooperLink> link) {
        final BlockPos looperPos = LooperRecordEntityData.getLooperPos(player);
        return (looperPos != null) && link.filter((l) -> l.isAt(looperPos)).isEmpty();
    }

    /**
     * Stops the player's recording through the looper position stored on them,
     * for when their instrument can't be reached, e.g. once it left their hand
     */
    private static void stopFromPlayerData(final ServerPlayer player) {
        final LooperBlockEntity lbe = LooperUtil.getFromPos(player.level(), LooperRecordEntityData.getLooperPos(player));
        if (lbe == null) {
            // Looper gone: set player not recording
            LooperUtil.setNotRecording(player);
        } else {
            // Looper still exists: burn the final record
            changeRecordingState(player, lbe, () -> {}, false);
        }
    }

    private static void notifyLooperUnplayable(final ServerPlayer player) {
        EMIPacketHandler.sendToClient(new LooperUnplayablePacket(), player);
    }

}