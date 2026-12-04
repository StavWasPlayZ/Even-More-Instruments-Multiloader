package com.cstav.evenmoreinstruments.util;

import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.item.emirecord.EMIRecordItem;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.Map;

import static java.util.Map.entry;
import static org.junit.jupiter.api.Assertions.*;

class LooperUtilTest {

    @Test
    void looperTagReturnsTheStoredCompound() {
        final CompoundTag looperTag = new CompoundTag();
        final CompoundTag parent = new CompoundTag();
        parent.put(LooperUtil.LOOPER_TAG, looperTag);

        assertSame(looperTag, LooperUtil.looperTag(parent));
    }

    @Test
    void looperTagIsEmptyWhenMissing() {
        final CompoundTag parent = new CompoundTag();

        assertTrue(LooperUtil.looperTag(parent).isEmpty());
        assertFalse(parent.contains(LooperUtil.LOOPER_TAG), "Reading doesn't create the tag");
    }

    @Test
    void looperTagIsEmptyWhenOfAnotherType() {
        final CompoundTag parent = new CompoundTag();
        parent.putString(LooperUtil.LOOPER_TAG, "not a compound");

        assertTrue(LooperUtil.looperTag(parent).isEmpty());
    }

    @Test
    void readsTheLooperPosition() {
        final BlockPos pos = new BlockPos(12, -40, 300);

        assertEquals(pos, LooperUtil.getLooperPos(looperTagAt(pos)));
    }

    @Test
    void looperPositionDefaultsToTheOrigin() {
        assertEquals(BlockPos.ZERO, LooperUtil.getLooperPos(new CompoundTag()));
    }

    @Test
    void isSameBlockComparesThePosition() {
        final BlockPos pos = new BlockPos(1, 2, 3);
        final CompoundTag looperTag = looperTagAt(pos);

        assertTrue(LooperUtil.isSameBlock(looperTag, pos));
        assertFalse(LooperUtil.isSameBlock(looperTag, pos.above()));
    }

    @Test
    void isSameBlockNeedsAPosition() {
        final CompoundTag looperTag = new CompoundTag();
        assertFalse(LooperUtil.isSameBlock(looperTag, BlockPos.ZERO));

        looperTag.putInt(LooperUtil.POS_TAG, 0);
        assertFalse(LooperUtil.isSameBlock(looperTag, BlockPos.ZERO));
    }

    @Test
    void legacyMapperCoversTheOldLooperKeys() throws ReflectiveOperationException {
        final Field field = LooperUtil.class.getDeclaredField("LOOPER_LEGACY_MAPPER");
        field.setAccessible(true);

        assertEquals(Map.ofEntries(
            entry("instrumentId", EMIRecordItem.INSTRUMENT_ID_TAG),
            entry("notes", EMIRecordItem.NOTES_TAG),
            entry("volume", EMIRecordItem.VOLUME_TAG),
            entry("pitch", EMIRecordItem.PITCH_TAG),
            entry("soundIndex", EMIRecordItem.SOUND_INDEX_TAG),
            entry("soundType", EMIRecordItem.SOUND_TYPE_TAG),
            entry("timestamp", EMIRecordItem.TIMESTAMP_TAG),
            entry("recording", LooperBlockEntity.RECORDING_TAG),
            entry("ticks", LooperBlockEntity.TICKS_TAG),
            entry("channel", EMIRecordItem.CHANNEL_TAG),
            entry("repeatTick", EMIRecordItem.REPEAT_TICK_TAG)
        ), field.get(null));
    }

    private static CompoundTag looperTagAt(final BlockPos pos) {
        final CompoundTag looperTag = new CompoundTag();
        looperTag.put(LooperUtil.POS_TAG, NbtUtils.writeBlockPos(pos));
        return looperTag;
    }
}
