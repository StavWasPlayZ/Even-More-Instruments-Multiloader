package com.cstav.evenmoreinstruments.client.gui.instrument.pipa;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.client.gui.instrument.partial.CyclableInstrumentScreen;
import com.cstav.evenmoreinstruments.client.gui.options.PipaOptionsScreen;
import com.cstav.genshinstrument.client.gui.screen.options.instrument.partial.SoundTypeOptionsScreen;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.resources.ResourceLocation;

@Environment(EnvType.CLIENT)
public class PipaScreen extends CyclableInstrumentScreen<PipaSoundType> {
    public static final ResourceLocation INSTRUMENT_ID = new ResourceLocation(EMIMain.MODID, "pipa");

    public PipaScreen() {
        super(INSTRUMENT_ID);
    }


    @Override
    protected SoundTypeOptionsScreen<PipaSoundType> createOptionsScreen() {
        return new PipaOptionsScreen(this);
    }

    @Override
    public boolean isGenshinInstrument() {
        return false;
    }
}
