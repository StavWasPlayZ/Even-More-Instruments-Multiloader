package com.cstav.evenmoreinstruments.client.gui.instrument.trombone;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.sound.ModSounds;
import com.cstav.genshinstrument.client.gui.screen.instrument.nightwind_horn.NightwindHornScreen;
import com.cstav.genshinstrument.client.gui.screen.instrument.partial.InstrumentResources;
import com.cstav.genshinstrument.client.gui.screen.instrument.partial.InstrumentThemeLoader;
import com.cstav.genshinstrument.client.gui.screen.instrument.partial.NoteFactory;
import com.cstav.genshinstrument.client.gui.screen.instrument.partial.grid.GridInstrumentScreen;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.resources.ResourceLocation;

@Environment(EnvType.CLIENT)
public class TromboneScreen extends GridInstrumentScreen {
    public static final ResourceLocation INSTRUMENT_ID = new ResourceLocation(EMIMain.MODID, "trombone");

    public TromboneScreen() {
        super(INSTRUMENT_ID);
    }


    @Override
    protected void addNotes(final NoteFactory notes) {
        notes.grid(ModSounds.TROMBONE);
    }

    @Override
    public boolean isGenshinInstrument() {
        return false;
    }


    public static final InstrumentThemeLoader THEME_LOADER = InstrumentThemeLoader.fromOther(
        InstrumentThemeLoader.of(NightwindHornScreen.INSTRUMENT_ID),
        INSTRUMENT_ID
    );
    @Override
    protected InstrumentResources createResources() {
        return new InstrumentResources(INSTRUMENT_ID, THEME_LOADER);
    }
}
