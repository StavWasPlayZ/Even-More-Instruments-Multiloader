package com.cstav.evenmoreinstruments.client.gui.instrument.partial;

import com.cstav.evenmoreinstruments.client.KeyMappings;
import com.cstav.genshinstrument.client.gui.screen.instrument.partial.NoteFactory;
import com.cstav.genshinstrument.client.gui.screen.instrument.partial.grid.GridInstrumentScreen;
import com.cstav.genshinstrument.client.gui.screen.options.instrument.partial.SoundTypeOptionsScreen;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;

/**
 * A class defining the usage of cyclable sounds within this instrument.
 * The implementation allows the player to cycle the provided sounds using
 * their keybinds.
 */
@Environment(EnvType.CLIENT)
public abstract class CyclableInstrumentScreen<T extends CyclableSoundType<T>> extends GridInstrumentScreen {

    protected CyclableInstrumentScreen(final Identifier instrumentId) {
        super(instrumentId);
    }


    private T soundType = null;
    public T getSoundType() {
        return (soundType == null)
            ? (soundType = defSoundType())
            : soundType;
    }
    public void setSoundType(T soundType) {
        this.soundType = soundType;
    }

    @SuppressWarnings("unchecked")
    public T defSoundType() {
        return ((SoundTypeOptionsScreen<T>)optionsScreen).getPreferredSoundType();
    }

    @Override
    protected void addNotes(final NoteFactory notes) {
        notes.grid(defSoundType().getSoundArr().get());
    }
    

    @Override
    public boolean keyPressed(@NotNull KeyEvent event) {
        return changeSoundType(event, true) || super.keyPressed(event);
    }
    @Override
    public boolean keyReleased(@NotNull KeyEvent event) {
        return changeSoundType(event, false) || super.keyReleased(event);
    }

    @Override
    public boolean isKeyConsumed(final KeyEvent event) {
        return super.isKeyConsumed(event) || checkSoundTypeKey(event);
    }


    private boolean soundTypeChanged = false;
    private boolean changeSoundType(final KeyEvent event, final boolean pressed) {
        if (!checkSoundTypeKey(event))
            return false;

        if (pressed) {
            // Key repeat while held: consume it so GI's transposition
            // (which shares Right Alt by default) never fires here
            if (soundTypeChanged)
                return true;
        } else if (!soundTypeChanged)
            return false;

        updateSoundType(getSoundType().getNext());
        soundTypeChanged = pressed;

        return true;
    }
    private boolean checkSoundTypeKey(final KeyEvent event) {
        return KeyMappings.INSTRUMENT_TYPE_MODIFIER.matches(event);
    }


    private void updateSoundType(final T sound) {
        noteGrid.setNoteSounds((soundType = sound).getSoundArr().get());
    }

    @Override
    public void onOptionsOpen() {
        updateSoundType(defSoundType());
        super.onOptionsOpen();
    }


    @Override
    protected abstract SoundTypeOptionsScreen<T> createOptionsScreen();
}
