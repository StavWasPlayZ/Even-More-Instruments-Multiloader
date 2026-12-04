package com.cstav.evenmoreinstruments.client.gui.instrument.violin;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.client.gui.instrument.partial.CyclableInstrumentScreen;
import com.cstav.evenmoreinstruments.client.gui.options.ViolinOptionsScreen;
import com.cstav.genshinstrument.client.gui.screen.options.instrument.partial.SoundTypeOptionsScreen;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.resources.ResourceLocation;

@Environment(EnvType.CLIENT)
public class ViolinScreen extends CyclableInstrumentScreen<ViolinSoundType> {
    public static final ResourceLocation INSTRUMENT_ID = new ResourceLocation(EMIMain.MODID, "violin");

    public ViolinScreen() {
        super(INSTRUMENT_ID);
    }


    @Override
    public boolean isGenshinInstrument() {
        return false;
    }


    @Override
    protected SoundTypeOptionsScreen<ViolinSoundType> createOptionsScreen() {
        return new ViolinOptionsScreen(this);
    }
}
