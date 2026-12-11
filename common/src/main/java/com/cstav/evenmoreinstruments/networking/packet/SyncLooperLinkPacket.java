package com.cstav.evenmoreinstruments.networking.packet;

import com.cstav.evenmoreinstruments.block.LooperLink;
import com.cstav.evenmoreinstruments.util.looper.BlockLooperLinks;
import com.cstav.genshinstrument.networking.IModPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Optional;

/**
 * Tells a client which looper a block instrument is paired to, as the client reads it to show the Record button.
 * Sent for every block instrument, EMI's and other mods'. NeoForge 21.1 can't sync attachments by itself.
 *
 * @see BlockLooperLinks#syncLooperLink
 */
@SuppressWarnings("OptionalUsedAsFieldOrParameterType")
public class SyncLooperLinkPacket implements IModPacket {
    private final BlockPos pos;
    private final Optional<BlockPos> looperPos;

    /**
     * @param pos The block instrument's position
     * @param looperPos The looper it is paired to; empty if it isn't
     */
    public SyncLooperLinkPacket(final BlockPos pos, final Optional<BlockPos> looperPos) {
        this.pos = pos;
        this.looperPos = looperPos;
    }

    @SuppressWarnings("unused") // Called reflectively by IModPacket#decode
    public SyncLooperLinkPacket(final FriendlyByteBuf buf) {
        pos = buf.readBlockPos();
        looperPos = buf.readOptional((b) -> b.readBlockPos());
    }

    @Override
    public void write(final FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeOptional(looperPos, (b, looper) -> b.writeBlockPos(looper));
    }

    @SuppressWarnings("resource")
    @Override
    public void handle(final Player player) {
        final BlockEntity be = player.level().getBlockEntity(pos);

        if (be != null) {
            BlockLooperLinks.storeLooperLink(be, looperPos.map(LooperLink::new).orElse(null));
        }
    }
}
