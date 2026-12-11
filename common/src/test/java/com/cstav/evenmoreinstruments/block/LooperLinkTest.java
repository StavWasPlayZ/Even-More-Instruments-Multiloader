package com.cstav.evenmoreinstruments.block;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LooperLinkTest {
    private static final BlockPos POS = new BlockPos(12, -40, 300);

    @Test
    void savesTheShapeOfTheUntypedLooperTag() {
        final Tag encoded = LooperLink.CODEC.encodeStart(NbtOps.INSTANCE, new LooperLink(POS)).getOrThrow();

        final CompoundTag expected = new CompoundTag();
        expected.put("pos", NbtUtils.writeBlockPos(POS));
        assertEquals(expected, encoded);
    }

    @Test
    void readsTheUntypedLooperTag() {
        final CompoundTag looperTag = new CompoundTag();
        looperTag.putIntArray("pos", new int[] {12, -40, 300});

        assertEquals(new LooperLink(POS), decode(looperTag));
    }

    @Test
    void readsThePositionSavedBefore1_20_5() {
        final CompoundTag legacyPos = new CompoundTag();
        legacyPos.putInt("X", 12);
        legacyPos.putInt("Y", -40);
        legacyPos.putInt("Z", 300);
        final CompoundTag looperTag = new CompoundTag();
        looperTag.put("pos", legacyPos);

        assertEquals(new LooperLink(POS), decode(looperTag));
    }

    @Test
    void needsAPosition() {
        final CompoundTag looperTag = new CompoundTag();
        assertTrue(LooperLink.CODEC.parse(NbtOps.INSTANCE, looperTag).result().isEmpty());

        looperTag.putInt("pos", 0);
        assertTrue(LooperLink.CODEC.parse(NbtOps.INSTANCE, looperTag).result().isEmpty());
    }

    @Test
    void streamCodecRoundTrips() {
        final FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        LooperLink.STREAM_CODEC.encode(buf, new LooperLink(POS));

        assertEquals(new LooperLink(POS), LooperLink.STREAM_CODEC.decode(buf));
        assertEquals(0, buf.readableBytes());
    }

    @Test
    void isAtComparesThePosition() {
        final LooperLink link = new LooperLink(POS.mutable());

        assertTrue(link.isAt(POS));
        assertFalse(link.isAt(POS.above()));
    }

    private static LooperLink decode(final Tag tag) {
        return LooperLink.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
    }
}
