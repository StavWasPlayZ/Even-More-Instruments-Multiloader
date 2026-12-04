package com.cstav.evenmoreinstruments.util;

import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;

/**
 * Client-only behavior that server-side code reaches through a signature free of client types.
 * The client installs its implementation on startup; on a dedicated server none exists,
 * so these must only be called where a client is guaranteed.
 */
public abstract class ClientBridge {

    private static ClientBridge instance;

    public static void install(final ClientBridge bridge) {
        instance = bridge;
    }

    public static ClientBridge get() {
        if (instance == null)
            throw new IllegalStateException("Client-only code was called without a client");

        return instance;
    }


    /**
     * Handles the server reporting that the looper an instrument recorded to is gone
     */
    public abstract void onLooperRemoved();

    public abstract void openNoteBlockInstrumentScreen(NoteBlockInstrument instrument);

    public abstract boolean hasShiftDown();

}
