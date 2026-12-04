package com.cstav.evenmoreinstruments.networking.packet;

import com.cstav.evenmoreinstruments.util.ClientBridge;
import com.cstav.genshinstrument.networking.IModPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;

/**
 * A packet telling the client, who just attempted
 * to record into a looper - that they cannot.
 */
public class LooperUnplayablePacket implements IModPacket {

    public LooperUnplayablePacket() {}

    @SuppressWarnings("unused") // Called reflectively by IModPacket#decode
    public LooperUnplayablePacket(final FriendlyByteBuf buf) {}

    @Override
    public void handle(final Player player) {
        ClientBridge.get().onLooperRemoved();
    }

}
