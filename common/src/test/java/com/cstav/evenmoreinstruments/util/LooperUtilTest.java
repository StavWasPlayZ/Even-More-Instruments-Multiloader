package com.cstav.evenmoreinstruments.util;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import org.junit.jupiter.api.Test;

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

    private static CompoundTag looperTagAt(final BlockPos pos) {
        final CompoundTag looperTag = new CompoundTag();
        looperTag.put(LooperUtil.POS_TAG, NbtUtils.writeBlockPos(pos));
        return looperTag;
    }
}
