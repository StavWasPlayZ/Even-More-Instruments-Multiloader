package com.cstav.evenmoreinstruments.util;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class CommonUtilTest {
    private static final Map<String, String> MAPPER = Map.of(
        "old", "New",
        "child", "Child",
        "list", "List",
        "value", "Value"
    );

    @Test
    void deepConvertRenamesTopLevelKeys() {
        final CompoundTag source = new CompoundTag();
        source.putInt("old", 4);
        source.putString("value", "text");

        final CompoundTag result = CommonUtil.deepConvertCompound(source, MAPPER);

        assertEquals(2, result.size());
        assertEquals(4, result.getIntOr("New", 0));
        assertEquals("text", result.getStringOr("Value", ""));
    }

    @Test
    void deepConvertRenamesNestedCompounds() {
        final CompoundTag grandchild = new CompoundTag();
        grandchild.putInt("old", 2);

        final CompoundTag child = new CompoundTag();
        child.putInt("old", 1);
        child.put("child", grandchild);

        final CompoundTag source = new CompoundTag();
        source.put("child", child);

        final CompoundTag result = CommonUtil.deepConvertCompound(source, MAPPER);

        final CompoundTag convertedChild = result.getCompoundOrEmpty("Child");
        assertEquals(1, convertedChild.getIntOr("New", 0));
        assertEquals(2, convertedChild.getCompoundOrEmpty("Child").getIntOr("New", 0));
        assertFalse(convertedChild.contains("old"));
    }

    @Test
    void deepConvertRenamesCompoundsInLists() {
        final ListTag list = new ListTag();
        for (int i = 0; i < 3; i++) {
            final CompoundTag element = new CompoundTag();
            element.putInt("old", i);
            list.add(element);
        }

        final CompoundTag source = new CompoundTag();
        source.put("list", list);

        final ListTag result = CommonUtil.deepConvertCompound(source, MAPPER).getListOrEmpty("List");

        assertEquals(3, result.size());
        for (int i = 0; i < 3; i++) {
            assertEquals(i, result.getCompoundOrEmpty(i).getIntOr("New", 0));
            assertFalse(result.getCompoundOrEmpty(i).contains("old"));
        }
    }

    @Test
    void deepConvertRenamesCompoundsInNestedLists() {
        final CompoundTag element = new CompoundTag();
        element.putInt("old", 7);

        final ListTag inner = new ListTag();
        inner.add(element);
        final ListTag outer = new ListTag();
        outer.add(inner);

        final ListTag result = CommonUtil.deepConvertList(outer, MAPPER);

        final ListTag convertedInner = (ListTag) result.get(0);
        assertEquals(7, convertedInner.getCompoundOrEmpty(0).getIntOr("New", 0));
    }

    @Test
    void deepConvertKeepsPrimitiveListElements() {
        final ListTag list = new ListTag();
        list.add(StringTag.valueOf("a"));
        list.add(StringTag.valueOf("b"));

        final ListTag result = CommonUtil.deepConvertList(list, MAPPER);

        assertEquals(list, result);
        assertNotSame(list, result);
    }

    @Test
    void deepConvertDropsUnmappedKeys() {
        final CompoundTag nested = new CompoundTag();
        nested.putInt("unmapped", 1);
        nested.putInt("old", 2);

        final CompoundTag source = new CompoundTag();
        source.putInt("unmapped", 0);
        source.put("child", nested);

        final CompoundTag result = CommonUtil.deepConvertCompound(source, MAPPER);

        assertEquals(1, result.size());
        assertEquals(1, result.getCompoundOrEmpty("Child").size());
        assertEquals(2, result.getCompoundOrEmpty("Child").getIntOr("New", 0));
    }

    @Test
    void deepConvertCopiesValues() {
        final CompoundTag child = new CompoundTag();
        final ListTag list = new ListTag();
        final IntArrayTag array = new IntArrayTag(new int[] {1, 2});

        final CompoundTag source = new CompoundTag();
        source.put("child", child);
        source.put("list", list);
        source.put("value", array);

        final CompoundTag result = CommonUtil.deepConvertCompound(source, MAPPER);

        child.putInt("old", 1);
        list.add(IntTag.valueOf(1));
        array.getAsIntArray()[0] = 5;

        assertTrue(result.getCompoundOrEmpty("Child").isEmpty());
        assertTrue(assertInstanceOf(ListTag.class, result.get("List")).isEmpty());
        assertArrayEquals(new int[] {1, 2}, result.getIntArray("Value").orElseThrow());
        assertTrue(source.contains("child"), "The source is left as it was");
    }

    @Test
    void moveTagsMovesTheValue() {
        final CompoundTag value = new CompoundTag();
        final CompoundTag source = new CompoundTag();
        source.put("key", value);
        final CompoundTag dest = new CompoundTag();

        CommonUtil.moveTags(source, dest, "key");

        assertFalse(source.contains("key"));
        assertSame(value, dest.get("key"));
    }

    @Test
    void moveTagsReplacesTheDestinationValue() {
        final CompoundTag source = new CompoundTag();
        source.putInt("key", 2);
        final CompoundTag dest = new CompoundTag();
        dest.putInt("key", 1);

        CommonUtil.moveTags(source, dest, "key");

        assertEquals(2, dest.getIntOr("key", 0));
    }

    @Test
    void moveTagsIgnoresMissingKeys() {
        final CompoundTag source = new CompoundTag();
        source.putInt("other", 1);
        final CompoundTag dest = new CompoundTag();
        dest.putInt("key", 3);

        CommonUtil.moveTags(source, dest, "key");

        assertEquals(1, source.size());
        assertEquals(1, dest.size());
        assertEquals(3, dest.getIntOr("key", 0));
    }

    @Test
    void getOrCreateTagReturnsTheExistingTag() {
        final CompoundTag existing = new CompoundTag();
        final CompoundTag parent = new CompoundTag();
        parent.put("key", existing);

        assertSame(existing, CommonUtil.getOrCreateElementTag(parent, "key"));
    }

    @Test
    void getOrCreateTagCreatesAndInsertsMissingTags() {
        final CompoundTag parent = new CompoundTag();

        final ListTag created = CommonUtil.getOrCreateListTag(parent, "key");

        assertTrue(created.isEmpty());
        assertSame(created, parent.get("key"));
    }

    @Test
    void getOrCreateTagReplacesTagsOfAnotherType() {
        final CompoundTag parent = new CompoundTag();
        parent.putString("key", "not a compound");

        final CompoundTag created = CommonUtil.getOrCreateElementTag(parent, "key");

        assertTrue(created.isEmpty());
        assertSame(created, parent.get("key"));
    }

    @Test
    void getOrCreateTagUsesTheSupplier() {
        final CompoundTag parent = new CompoundTag();

        final StringTag created = CommonUtil.getOrCreateTag(parent, "key", Tag.TAG_STRING, () -> StringTag.valueOf("default"));

        assertEquals("default", created.value());
        assertEquals("default", parent.getStringOr("key", ""));
    }

    @Test
    void readBlockPosReadsTheIntArrayFormat() {
        final BlockPos pos = new BlockPos(12, -40, 300);
        final CompoundTag parent = new CompoundTag();
        parent.putIntArray("pos", new int[] {pos.getX(), pos.getY(), pos.getZ()});

        assertEquals(Optional.of(pos), CommonUtil.readBlockPos(parent, "pos"));
    }

    @Test
    void readBlockPosReadsTheLegacyCompoundFormat() {
        final CompoundTag legacy = new CompoundTag();
        legacy.putInt("X", 12);
        legacy.putInt("Y", -40);
        legacy.putInt("Z", 300);
        final CompoundTag parent = new CompoundTag();
        parent.put("pos", legacy);

        assertEquals(Optional.of(new BlockPos(12, -40, 300)), CommonUtil.readBlockPos(parent, "pos"));
    }

    @Test
    void readBlockPosIsEmptyWhenMissingOrMalformed() {
        final CompoundTag parent = new CompoundTag();
        assertEquals(Optional.empty(), CommonUtil.readBlockPos(parent, "pos"));

        parent.putInt("pos", 0);
        assertEquals(Optional.empty(), CommonUtil.readBlockPos(parent, "pos"));
    }
}
