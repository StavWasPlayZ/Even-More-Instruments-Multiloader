package com.cstav.evenmoreinstruments.util.looper;

import com.cstav.evenmoreinstruments.block.LooperLink;
import com.cstav.evenmoreinstruments.block.blockentity.ModInstrumentBlockEntity;
import com.cstav.evenmoreinstruments.block.partial.IDoubleBlock;
import com.cstav.evenmoreinstruments.networking.EMIPacketHandler;
import com.cstav.evenmoreinstruments.networking.packet.SyncLooperLinkPacket;
import com.cstav.evenmoreinstruments.platform.Services;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * The looper links of block instruments
 */
public final class BlockLooperLinks {
    private BlockLooperLinks() {}

    /**
     * @return The looper the block instrument is paired to. EMI's own instruments hold it in a field,
     * other mods' in a block entity attachment.
     */
    public static Optional<LooperLink> getLooperLink(final BlockEntity instrument) {
        return (instrument instanceof ModInstrumentBlockEntity mibe)
            ? mibe.getLooperLink()
            : Services.modData().getLooperLink(instrument);
    }
    public static boolean hasLooperLink(final @Nullable BlockEntity instrument) {
        return (instrument != null) && getLooperLink(instrument).isPresent();
    }

    /**
     * Pairs the instrument and, for an {@link IDoubleBlock}, its other half to the looper at {@code looperPos},
     * and tells the clients tracking them
     */
    public static void createLooperLink(final BlockEntity instrument, final BlockPos looperPos) {
        setLooperLink(instrument, new LooperLink(looperPos));
    }
    /**
     * Unpairs the instrument and, for an {@link IDoubleBlock}, its other half,
     * and tells the clients tracking them
     */
    public static void remLooperLink(final BlockEntity instrument) {
        setLooperLink(instrument, null);
    }
    private static void setLooperLink(final BlockEntity instrument, final @Nullable LooperLink link) {
        final List<BlockEntity> halves = withOtherHalf(instrument);

        for (final BlockEntity half : halves) {
            storeLooperLink(half, link);
            half.setChanged();
        }
        for (final BlockEntity half : halves) {
            sendLooperLink(half);
        }
    }

    /**
     * Sets the looper link of this block entity alone, without marking it changed or telling clients.
     * For loading it and for the client's copy.
     */
    public static void storeLooperLink(final BlockEntity instrument, final @Nullable LooperLink link) {
        if (instrument instanceof ModInstrumentBlockEntity mibe) {
            mibe.setLooperLink(link);
        } else {
            Services.modData().setLooperLink(instrument, link);
        }
    }

    /**
     * Sends the looper link of the block instrument - and its other half's - to the clients tracking them
     */
    public static void syncLooperLink(final BlockEntity instrument) {
        withOtherHalf(instrument).forEach(BlockLooperLinks::sendLooperLink);
    }
    private static void sendLooperLink(final BlockEntity instrument) {
        if (!(instrument.getLevel() instanceof ServerLevel level))
            return;

        final BlockPos pos = instrument.getBlockPos();
        final SyncLooperLinkPacket packet = new SyncLooperLinkPacket(pos, getLooperLink(instrument).map(LooperLink::pos));

        for (final ServerPlayer player : level.getChunkSource().chunkMap.getPlayers(ChunkPos.containing(pos), false)) {
            EMIPacketHandler.sendToClient(packet, player);
        }
    }

    /**
     * @return The instrument together with its other half's block entity if it is an {@link IDoubleBlock}
     */
    private static List<BlockEntity> withOtherHalf(final BlockEntity instrument) {
        final IDoubleBlock doubleBlock = IDoubleBlock.of(instrument);
        if (doubleBlock == null)
            return List.of(instrument);

        final Level level = instrument.getLevel();
        final BlockPos otherPos = doubleBlock.getOtherBlock(instrument.getBlockState(), instrument.getBlockPos(), level);
        //noinspection DataFlowIssue
        final BlockEntity other = (otherPos == null) ? null : level.getBlockEntity(otherPos);

        return (other == null)
                ? List.of(instrument)
                : List.of(instrument, other);
    }

}
