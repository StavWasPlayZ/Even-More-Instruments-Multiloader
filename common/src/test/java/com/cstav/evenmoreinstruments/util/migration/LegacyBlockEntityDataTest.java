package com.cstav.evenmoreinstruments.util.migration;

import com.cstav.evenmoreinstruments.block.LooperLink;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Block entity data saved before 6.2, in each loader's old layout
 */
class LegacyBlockEntityDataTest {
    private static final BlockPos LOOPER = new BlockPos(1, -2, 3);

    private static CompoundTag modTagWithLink(final Tag pos) {
        final CompoundTag looper = new CompoundTag();
        looper.put("pos", pos);
        final CompoundTag modTag = new CompoundTag();
        modTag.put("looper", looper);
        return modTag;
    }
    private static CompoundTag modTagWithLink() {
        return modTagWithLink(BlockPos.CODEC.encodeStart(NbtOps.INSTANCE, LOOPER).getOrThrow());
    }
    private static CompoundTag nested(final String key, final CompoundTag value) {
        final CompoundTag tag = new CompoundTag();
        tag.put(key, value);
        return tag;
    }

    @Test
    void readsFabricsLooperLink() {
        assertEquals(Optional.of(new LooperLink(LOOPER)),
            LegacyBlockEntityData.readLooperLink(nested("evenmoreinstruments", modTagWithLink())));
    }

    @Test
    void readsNeoForgesPersistentDataLooperLink() {
        final CompoundTag tag = nested("NeoForgeData", nested("evenmoreinstruments", modTagWithLink()));
        assertEquals(Optional.of(new LooperLink(LOOPER)), LegacyBlockEntityData.readLooperLink(tag));
    }

    @Test
    void readsForgesLooperLinkInItsOldPositionFormat() {
        final CompoundTag legacyPos = new CompoundTag();
        legacyPos.putInt("X", 1);
        legacyPos.putInt("Y", -2);
        legacyPos.putInt("Z", 3);

        final CompoundTag tag = nested("ForgeData", nested("evenmoreinstruments", modTagWithLink(legacyPos)));
        assertEquals(Optional.of(new LooperLink(LOOPER)), LegacyBlockEntityData.readLooperLink(tag));
    }

    @Test
    void readsTheNeoForgeDonorsAttachment() {
        final CompoundTag tag = nested("neoforge:attachments", nested("evenmoreinstruments:mod_tag", modTagWithLink()));
        assertEquals(Optional.of(new LooperLink(LOOPER)), LegacyBlockEntityData.readLooperLink(tag));
    }

    @Test
    void noLooperLinkWithoutOne() {
        assertTrue(LegacyBlockEntityData.readLooperLink(new CompoundTag()).isEmpty());
        assertTrue(LegacyBlockEntityData.readLooperLink(nested("evenmoreinstruments", new CompoundTag())).isEmpty());
    }

    @Test
    void mergesTheLooperDataOfEveryLayout() {
        final CompoundTag fabric = new CompoundTag();
        fabric.putInt("Ticks", 4);
        final CompoundTag neoForge = new CompoundTag();
        neoForge.putInt("Ticks", 5);
        neoForge.putBoolean("Recording", true);
        neoForge.put("evenmoreinstruments", new CompoundTag());
        final CompoundTag forge = new CompoundTag();
        forge.putInt("repeatTick", 6);

        final CompoundTag tag = new CompoundTag();
        tag.put("evenmoreinstruments", fabric);
        tag.put("NeoForgeData", neoForge);
        tag.put("ForgeData", forge);

        final CompoundTag expected = new CompoundTag();
        expected.putInt("Ticks", 4);
        expected.putBoolean("Recording", true);
        expected.putInt("repeatTick", 6);
        assertEquals(expected, LegacyBlockEntityData.readLooperData(tag));
    }
}
