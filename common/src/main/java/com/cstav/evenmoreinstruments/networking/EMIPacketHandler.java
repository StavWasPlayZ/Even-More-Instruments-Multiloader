package com.cstav.evenmoreinstruments.networking;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.networking.packet.*;
import com.cstav.genshinstrument.networking.IModPacket;
import com.cstav.genshinstrument.networking.ModPacketHandler;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

public class EMIPacketHandler {

    /**
     * Network protocol version. Architectury negotiates none, so the NeoForge module registers
     * a required payload carrying it, which refuses mismatched EMI versions at login.
     * <p>
     * Bump this whenever a packet's wire format, or the packet list itself, changes.
     *
     * @apiNote Set to {@code 2.0} for the move to Multiloader; the Forge donor was on {@code 1.1}.
     */
    public static final String PROTOCOL_VERSION = "2.0";

    private static final ModPacketHandler HANDLER = new ModPacketHandler(EMIMain.MODID,
        List.of(
            OpenNoteBlockInstrumentPacket.class,
            LooperPlayStatePacket.class, LooperUnplayablePacket.class,
            SyncLooperLinkPacket.class
        ),
        List.of(
            LooperRecordStatePacket.class, DoesLooperExistPacket.class
        )
    );


    /**
     * @see ModPacketHandler#register()
     */
    public static void register() {
        HANDLER.register();
    }

    public static void sendToServer(final IModPacket packet) {
        HANDLER.sendToServer(packet);
    }
    public static void sendToClient(final IModPacket packet, final ServerPlayer player) {
        HANDLER.sendToClient(packet, player);
    }

}
