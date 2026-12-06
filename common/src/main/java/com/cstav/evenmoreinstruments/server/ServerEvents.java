package com.cstav.evenmoreinstruments.server;

import com.cstav.evenmoreinstruments.platform.Services;
import com.cstav.evenmoreinstruments.util.LooperRecordStateUtil;
import com.cstav.genshinstrument.event.InstrumentOpenStateChangedEvent;
import com.cstav.genshinstrument.event.InstrumentOpenStateChangedEvent.InstrumentOpenStateChangedEventArgs;
import dev.architectury.event.events.common.PlayerEvent;
import net.minecraft.server.level.ServerPlayer;

public class ServerEvents {

    public static void register() {
        InstrumentOpenStateChangedEvent.EVENT.register(ServerEvents::onInstrumentOpenStateChanged);
        PlayerEvent.PLAYER_JOIN.register((player) -> Services.modData().dropLegacyData(player));
    }

    /**
     * Stops recording to a looper once the instrument closes
     */
    @SuppressWarnings("resource")
    public static void onInstrumentOpenStateChanged(final InstrumentOpenStateChangedEventArgs args) {
        if (args.player().level().isClientSide())
            return;

        if (!args.isOpen()) {
            LooperRecordStateUtil.handle((ServerPlayer) args.player(), args.hand(), false);
        }
    }

}
