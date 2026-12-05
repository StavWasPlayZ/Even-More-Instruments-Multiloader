package com.cstav.evenmoreinstruments.networking.packet;

import com.cstav.evenmoreinstruments.platform.Services;
import com.cstav.evenmoreinstruments.util.LooperUtil;
import com.cstav.genshinstrument.networking.IModPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Syncs the given mod tag on the client to the block position.
 * Primarily used to update block instruments for looper record states.
 *
 * @implNote This now only exists to serve potential plugin mods who may implement double blocks.
 * See {@link LooperUtil#syncModTag}
 */
public class SyncModTagPacket implements IModPacket {
    private final CompoundTag modTag;
    private final BlockPos pos;

    public SyncModTagPacket(final CompoundTag modTag, final BlockPos pos) {
        this.modTag = modTag;
        this.pos = pos;
    }

    public SyncModTagPacket(final FriendlyByteBuf buf) {
        // We don't need to read over 0x20000 or however many zeroes.
        modTag = buf.readNbt();
        pos = buf.readBlockPos();
    }

    @Override
    public void write(final FriendlyByteBuf buf) {
        buf.writeNbt(modTag);
        buf.writeBlockPos(pos);
    }

    @SuppressWarnings("resource")
    @Override
    public void handle(final Player player) {
        final BlockEntity be = player.level().getBlockEntity(pos);

        if (be != null) {
            Services.modData().setModTag(be, modTag);
        }
    }
}
