package com.cstav.evenmoreinstruments.networking.packet;

import com.cstav.genshinstrument.networking.IModPacket;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Decodes each packet from its own wire format and checks that it writes back the same bytes,
 * then reads the fields off the wire.
 */
class PacketWireTest {

    @Test
    void looperRecordStateWithHand() {
        final FriendlyByteBuf buf = roundTrip(new LooperRecordStatePacket(true, InteractionHand.OFF_HAND));

        assertTrue(buf.readBoolean());
        assertEquals(Optional.of(InteractionHand.OFF_HAND), readHand(buf));
        assertFullyRead(buf);
    }

    @Test
    void looperRecordStateWithoutHand() {
        final FriendlyByteBuf buf = roundTrip(new LooperRecordStatePacket(false, null));

        assertFalse(buf.readBoolean());
        assertEquals(Optional.empty(), readHand(buf));
        assertFullyRead(buf);
    }

    @Test
    void doesLooperExistForAnItem() {
        final FriendlyByteBuf buf = roundTrip(new DoesLooperExistPacket(InteractionHand.MAIN_HAND));

        assertEquals(Optional.of(InteractionHand.MAIN_HAND), readHand(buf));
        assertFullyRead(buf);
    }

    @Test
    void doesLooperExistForABlock() {
        final FriendlyByteBuf buf = roundTrip(new DoesLooperExistPacket());

        assertEquals(Optional.empty(), readHand(buf));
        assertFullyRead(buf);
    }

    @Test
    void looperPlayState() {
        final BlockPos pos = new BlockPos(-5, 64, 1_000_000);
        final FriendlyByteBuf buf = roundTrip(new LooperPlayStatePacket(true, pos));

        assertTrue(buf.readBoolean());
        assertEquals(pos, buf.readBlockPos());
        assertFullyRead(buf);
    }

    @Test
    void syncLooperLinkToALooper() {
        final BlockPos pos = new BlockPos(7, -64, 7), looperPos = new BlockPos(-30_000_000, 319, 12);
        final FriendlyByteBuf buf = roundTrip(new SyncLooperLinkPacket(pos, Optional.of(looperPos)));

        assertEquals(pos, buf.readBlockPos());
        assertEquals(Optional.of(looperPos), buf.readOptional((fbb) -> fbb.readBlockPos()));
        assertFullyRead(buf);
    }

    @Test
    void syncLooperLinkWithoutALooper() {
        final BlockPos pos = new BlockPos(7, -64, 7);
        final FriendlyByteBuf buf = roundTrip(new SyncLooperLinkPacket(pos, Optional.empty()));

        assertEquals(pos, buf.readBlockPos());
        assertEquals(Optional.empty(), buf.readOptional((fbb) -> fbb.readBlockPos()));
        assertFullyRead(buf);
    }

    /**
     * @return The wire of the packet decoded from {@code packet}'s wire
     */
    private static FriendlyByteBuf roundTrip(final IModPacket packet) {
        final FriendlyByteBuf sent = write(packet);
        final byte[] sentBytes = ByteBufUtil.getBytes(sent);

        final IModPacket decoded = IModPacket.decode(packet.getClass(), sent);
        assertNotNull(decoded);
        assertFullyRead(sent);

        final FriendlyByteBuf resent = write(decoded);
        assertArrayEquals(sentBytes, ByteBufUtil.getBytes(resent));
        return resent;
    }

    private static FriendlyByteBuf write(final IModPacket packet) {
        final FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        packet.write(buf);
        return buf;
    }

    private static Optional<InteractionHand> readHand(final FriendlyByteBuf buf) {
        return buf.readOptional((fbb) -> fbb.readEnum(InteractionHand.class));
    }

    private static void assertFullyRead(final FriendlyByteBuf buf) {
        assertEquals(0, buf.readableBytes());
    }
}
