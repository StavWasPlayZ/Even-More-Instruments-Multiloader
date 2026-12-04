package com.cstav.evenmoreinstruments.client;

import com.cstav.evenmoreinstruments.client.gui.instrument.LooperOverlayInjector;
import com.cstav.evenmoreinstruments.client.gui.instrument.noteblockinstrument.NoteBlockInstrumentScreen;
import com.cstav.evenmoreinstruments.util.ClientBridge;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;

/**
 * The client half of {@link ClientBridge}. Replaces the donors' {@code ClientBulgaria}
 * (named so for tuwo06 aka ign leorio's memes).
 */
@Environment(EnvType.CLIENT)
public class ClientBridgeImpl extends ClientBridge {

    @Override
    public void onLooperRemoved() {
        LooperOverlayInjector.handleLooperRemoved();
    }

    @Override
    public void openNoteBlockInstrumentScreen(final NoteBlockInstrument instrument) {
        Minecraft.getInstance().setScreen(new NoteBlockInstrumentScreen(instrument));
    }

    @Override
    public boolean hasShiftDown() {
        return Screen.hasShiftDown();
    }

}
