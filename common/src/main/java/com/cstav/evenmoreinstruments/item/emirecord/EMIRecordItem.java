package com.cstav.evenmoreinstruments.item.emirecord;

import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.item.component.LegacyItemData;
import com.cstav.evenmoreinstruments.item.component.ModDataComponents;
import com.cstav.evenmoreinstruments.item.partial.ILegacyDataItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public abstract class EMIRecordItem extends Item implements ILegacyDataItem {
    public static final String
        // Where records saved before 1.20.5 kept their channel, now {@link ModDataComponents#CHANNEL}
        CHANNEL_TAG = "Channel",

        INSTRUMENT_ID_TAG = "InstrumentId",
        NOTES_TAG = "Notes",
        NOTE_TYPE = "NoteType",

        SOUND_INDEX_TAG = "SoundIndex",
        SOUND_TYPE_TAG = "SoundType",
        PITCH_TAG = "Pitch",
        VOLUME_TAG = "Volume",
        TIMESTAMP_TAG = "Timestamp",
        REPEAT_TICK_TAG = "RepeatTick",

        // Held-exclusive
        HELD_PHASE = "HeldPhase",

        WRITABLE_TAG = "Writable"
    ;


    public EMIRecordItem(final Properties properties) {
        super(properties.stacksTo(1));
    }

    /**
     * Moves the data of records saved before 1.20.5 into their components
     */
    @Override
    public void migrateLegacyData(final ItemStack stack) {
        LegacyItemData.migrateRecord(stack);
    }

    public abstract void onInsert(final ItemStack stack, final LooperBlockEntity lbe);
}
