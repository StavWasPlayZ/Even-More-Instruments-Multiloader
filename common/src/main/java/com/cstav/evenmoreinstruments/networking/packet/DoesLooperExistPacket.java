package com.cstav.evenmoreinstruments.networking.packet;

import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.networking.EMIPacketHandler;
import com.cstav.evenmoreinstruments.util.LooperUtil;
import com.cstav.genshinstrument.networking.IModPacket;
import com.cstav.genshinstrument.util.InstrumentEntityData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Optional;


public class DoesLooperExistPacket implements IModPacket {
    public static final int MAX_RECORD_DIST = 8;

    final Optional<InteractionHand> hand;

    public DoesLooperExistPacket(final InteractionHand hand) {
        this.hand = Optional.of(hand);
    }

    /**
     * Counts this update request as a request for a block instrument
     */
    public DoesLooperExistPacket() {
        this.hand = Optional.empty();
    }

    @SuppressWarnings("unused") // Called reflectively by IModPacket#decode
    public DoesLooperExistPacket(FriendlyByteBuf buf) {
        hand = buf.readOptional((fbb) -> fbb.readEnum(InteractionHand.class));
    }

    @Override
    public void write(final FriendlyByteBuf buf) {
        buf.writeOptional(hand, FriendlyByteBuf::writeEnum);
    }

    @Override
    public void handle(final Player lPlayer) {
        final ServerPlayer player = (ServerPlayer) lPlayer;

        final boolean looperMissing = hand
            .map(interactionHand -> isItemLooperMissing(player, interactionHand))
            .orElseGet(() -> isBlockLooperMissing(player));

        if (looperMissing) {
            EMIPacketHandler.sendToClient(new LooperUnplayablePacket(), player);
        }
    }

    /**
     * @return Whether the item instrument's looper is gone or too far away. The instrument is unpaired if so.
     */
    private static boolean isItemLooperMissing(final ServerPlayer player, final InteractionHand hand) {
        final ItemStack instrumentItem = player.getItemInHand(hand);
        final LooperBlockEntity looperBE = LooperUtil.getFromItemInstrument(player.level(), instrumentItem);
        if (looperBE == null)
            return true;

        // For items, also check if we are too far away
        if (looperBE.getBlockPos().closerToCenterThan(player.position(), MAX_RECORD_DIST))
            return false;

        LooperUtil.remLooperTag(instrumentItem);
        return true;
    }

    /**
     * @return Whether the block instrument's looper is gone. The instrument is unpaired if so.
     */
    private static boolean isBlockLooperMissing(final ServerPlayer player) {
        final BlockPos instrumentBlockPos = InstrumentEntityData.getBlockPos(player);
        if (instrumentBlockPos == null)
            return false;

        final Level level = player.level();
        final BlockEntity instrumentBlockEntity = level.getBlockEntity(instrumentBlockPos);
        if (instrumentBlockEntity == null)
            return false;

        if (LooperUtil.getFromBlockInstrument(level, instrumentBlockEntity) != null)
            return false;

        // Manually update the tag removal for the client
        LooperUtil.syncModTag(player, instrumentBlockEntity);
        return true;
    }

}
