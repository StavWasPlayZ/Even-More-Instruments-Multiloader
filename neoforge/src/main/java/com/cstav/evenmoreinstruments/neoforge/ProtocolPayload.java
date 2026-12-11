package com.cstav.evenmoreinstruments.neoforge;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.networking.EMIPacketHandler;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jetbrains.annotations.NotNull;

/**
 * A payload that is never sent.
 * <p>
 * EMI's packets travel over Architectury, whose channels carry no version. This one is
 * registered as required, under {@link EMIPacketHandler#PROTOCOL_VERSION}, so NeoForge's
 * negotiation refuses to connect a client and server with mismatched EMI versions,
 * or with EMI on only one side. It replaces 1.20.1 Forge's empty {@code evenmoreinstruments:main} channel.
 */
public enum ProtocolPayload implements CustomPacketPayload {
    INSTANCE;

    private static final Type<ProtocolPayload> TYPE = new Type<>(EMIMain.loc("protocol"));

    @Override
    public @NotNull Type<ProtocolPayload> type() {
        return TYPE;
    }

    static void register(final RegisterPayloadHandlersEvent event) {
        event.registrar(EMIPacketHandler.PROTOCOL_VERSION)
            // Never sent, so neither side handles it. A null client handler would have to be
            // registered separately on the client, or NeoForge refuses to load.
            .playBidirectional(TYPE, StreamCodec.unit(INSTANCE), (payload, context) -> {}, (payload, context) -> {});
    }

}
