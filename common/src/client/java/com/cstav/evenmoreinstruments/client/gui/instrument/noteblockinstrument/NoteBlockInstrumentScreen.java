package com.cstav.evenmoreinstruments.client.gui.instrument.noteblockinstrument;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.item.NoteBlockInstrumentItem;
import com.cstav.evenmoreinstruments.sound.ModSounds;
import com.cstav.genshinstrument.client.gui.screen.instrument.floralzither.FloralZitherScreen;
import com.cstav.genshinstrument.client.gui.screen.instrument.partial.InstrumentResources;
import com.cstav.genshinstrument.client.gui.screen.instrument.partial.InstrumentThemeLoader;
import com.cstav.genshinstrument.client.gui.screen.instrument.partial.NoteFactory;
import com.cstav.genshinstrument.client.gui.screen.instrument.partial.grid.GridInstrumentScreen;
import com.cstav.genshinstrument.client.gui.screen.instrument.partial.note.grid.NoteGridButton;
import com.cstav.genshinstrument.client.midi.InstrumentMidiReceiver;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;

@Environment(EnvType.CLIENT)
public class NoteBlockInstrumentScreen extends GridInstrumentScreen {
    public static final String[] NOTES_LAYOUT = {"F#", "G", "G#", "A", "A#", "B", "C", "C#", "D", "D#", "E", "F"};

    public final NoteBlockInstrument instrumentType;
    
    public NoteBlockInstrumentScreen(final NoteBlockInstrument instrumentType) {
        super(new ResourceLocation(EMIMain.MODID, NoteBlockInstrumentItem.getId(instrumentType)));
        this.instrumentType = instrumentType;
    }

    @Override
    public boolean isGenshinInstrument() {
        return false;
    }


    @Override
    public int rows() {
        return 8;
    }

    public int getNoteSize() {
        return (int)(super.getNoteSize() * .85f);
    }
    @Override
    public NoteGridButton createNote(int row, int column, int pitch) {
        return new NoteBlockInstrumentNote(row, column, this, pitch);
    }


    @Override
    protected void addNotes(final NoteFactory notes) {
        // Match the sound to the noteblock's
        notes.grid(ModSounds.getNoteblockSounds(instrumentType));
    }

    @Override
    public String[] noteLayout() {
        return NOTES_LAYOUT;
    }

    @Override
    public boolean isSSTI() {
        return true;
    }


    @Override
    protected InstrumentMidiReceiver createMidiReceiver() {
        return new NoteBlockInstrumentMIDIReceiver(this);
    }


    public static final InstrumentThemeLoader THEME_LOADER = InstrumentThemeLoader.fromOther(
        InstrumentThemeLoader.of(FloralZitherScreen.INSTRUMENT_ID),
        new ResourceLocation(EMIMain.MODID, "note_block_instrument")
    );
        
    @Override
    protected InstrumentResources createResources() {
        return new InstrumentResources(getInstrumentId(), FloralZitherScreen.INSTRUMENT_ID, THEME_LOADER);
    }
}
