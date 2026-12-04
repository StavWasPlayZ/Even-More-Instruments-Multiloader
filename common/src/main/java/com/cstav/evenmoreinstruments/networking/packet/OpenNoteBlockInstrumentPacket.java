package com.cstav.evenmoreinstruments.networking.packet;

import com.cstav.evenmoreinstruments.util.ClientBridge;
import com.cstav.genshinstrument.networking.IModPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;

public class OpenNoteBlockInstrumentPacket implements IModPacket {
    
    private final NoteBlockInstrument instrument;

    public OpenNoteBlockInstrumentPacket(final NoteBlockInstrument instrument) {
        this.instrument = instrument;
    }

    @SuppressWarnings("unused") // Called reflectively by IModPacket#decode
    public OpenNoteBlockInstrumentPacket(final FriendlyByteBuf buf) {
        instrument = buf.readEnum(NoteBlockInstrument.class);
    }
    @Override
    public void write(final FriendlyByteBuf buf) {
        buf.writeEnum(instrument);
    }


    @Override
    public void handle(final Player player) {
        ClientBridge.get().openNoteBlockInstrumentScreen(instrument);
    }

}
