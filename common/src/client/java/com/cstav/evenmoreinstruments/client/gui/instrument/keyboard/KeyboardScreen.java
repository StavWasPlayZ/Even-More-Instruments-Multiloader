package com.cstav.evenmoreinstruments.client.gui.instrument.keyboard;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.sound.ModSounds;
import com.cstav.genshinstrument.client.gui.screen.instrument.partial.NoteFactory;
import com.cstav.genshinstrument.client.gui.screen.instrument.partial.grid.GridInstrumentScreen;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.resources.ResourceLocation;

@Environment(EnvType.CLIENT)
public class KeyboardScreen extends GridInstrumentScreen {
    public static final ResourceLocation INSTRUMENT_ID = new ResourceLocation(EMIMain.MODID, "keyboard");

    public KeyboardScreen() {
        super(INSTRUMENT_ID);
    }

    @Override
    public boolean isGenshinInstrument() {
        return false;
    }


    @Override
    protected void addNotes(final NoteFactory notes) {
        notes.grid(ModSounds.KEYBOARD);
    }
}
