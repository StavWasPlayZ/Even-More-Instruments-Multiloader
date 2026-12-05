package com.cstav.evenmoreinstruments.gametest;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.block.ModBlocks;
import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.genshinstrument.networking.IModPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Queue;

/**
 * Helpers shared by EMI's GameTests: mock players, their sent packets, and block interactions.
 */
public final class EMIGameTestUtil {

    private EMIGameTestUtil() {}


    //#region Players

    /**
     * @return A mock player standing at the given test-relative position. Mock players are always in creative.
     */
    public static ServerPlayer player(final GameTestHelper helper, final double x, final double z) {
        final ServerPlayer player = helper.makeMockServerPlayerInLevel();
        moveTo(helper, player, x, z);
        return player;
    }

    public static void moveTo(final GameTestHelper helper, final ServerPlayer player, final double x, final double z) {
        final Vec3 pos = helper.absoluteVec(new Vec3(x, 2, z));
        player.teleportTo(helper.getLevel(), pos.x, pos.y, pos.z, 0, 0);
    }

    public static void logout(final ServerPlayer player) {
        player.connection.onDisconnect(Component.literal("gametest done"));
    }

    public static void check(final boolean condition, final String message) {
        if (!condition) {
            throw new GameTestAssertException(message);
        }
    }

    //#endregion


    //#region Sent packets

    /**
     * 1.20.1's mock players have a {@link Connection} without a channel, so everything sent to
     * them waits in its packet queue. Drains and returns that queue's packets.
     */
    public static List<Packet<?>> drainSentPackets(final ServerPlayer player) {
        final Connection connection = fieldOfType(ServerGamePacketListenerImpl.class, Connection.class, player.connection);
        final Queue<?> queue = fieldOfType(Connection.class, Queue.class, connection);

        final List<Packet<?>> packets = new ArrayList<>();
        Object holder;
        while ((holder = queue.poll()) != null) {
            packets.add(fieldOfType(holder.getClass(), Packet.class, holder));
        }
        return packets;
    }

    private static <T> T fieldOfType(final Class<?> owner, final Class<T> type, final Object instance) {
        try {
            for (final Field field : owner.getDeclaredFields()) {
                if (type.isAssignableFrom(field.getType())) {
                    field.setAccessible(true);
                    return type.cast(field.get(instance));
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
        throw new IllegalStateException("No " + type.getSimpleName() + " field in " + owner.getSimpleName());
    }

    /**
     * @return The channel EMI's packet handler sends {@code packetType} on:
     * {@code evenmoreinstruments:<packet class simple name, lowercased>}
     */
    public static ResourceLocation channelOf(final Class<? extends IModPacket> packetType) {
        return new ResourceLocation(EMIMain.MODID, packetType.getSimpleName().toLowerCase(Locale.ENGLISH));
    }

    /**
     * @return The payloads in {@code packets} sent on {@code channel}, in order, each ready to be read
     */
    public static List<FriendlyByteBuf> payloadsOn(final List<Packet<?>> packets, final ResourceLocation channel) {
        final List<FriendlyByteBuf> payloads = new ArrayList<>();
        for (final Packet<?> packet : packets) {
            if (packet instanceof ClientboundCustomPayloadPacket payload && payload.getIdentifier().equals(channel)) {
                payloads.add(new FriendlyByteBuf(payload.getData().copy()));
            }
        }
        return payloads;
    }

    /**
     * @return The payloads sent to {@code player} for {@code packetType}. Consumes the player's sent packets.
     */
    public static List<FriendlyByteBuf> drainPayloads(final ServerPlayer player, final Class<? extends IModPacket> packetType) {
        return payloadsOn(drainSentPackets(player), channelOf(packetType));
    }

    //#endregion


    //#region Blocks

    /**
     * @return A hit on the {@code face} of the block at the test-relative {@code pos}
     */
    public static BlockHitResult hit(final GameTestHelper helper, final BlockPos pos, final Direction face) {
        final BlockPos absolutePos = helper.absolutePos(pos);
        return new BlockHitResult(Vec3.atCenterOf(absolutePos), face, absolutePos, false);
    }

    /**
     * Right-clicks the top of the block at the test-relative {@code pos} with the main hand, without
     * falling back to the held item like {@link GameTestHelper#useBlock} does.
     */
    public static InteractionResult useBlock(final GameTestHelper helper, final BlockPos pos, final Player player) {
        return helper.getBlockState(pos).use(
            helper.getLevel(), player, InteractionHand.MAIN_HAND, hit(helper, pos, Direction.UP)
        );
    }

    /**
     * Right-clicks the top of the block at the test-relative {@code pos} while holding {@code stack}
     */
    public static InteractionResult useBlockWith(final GameTestHelper helper, final BlockPos pos, final Player player,
                                                 final ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return useBlock(helper, pos, player);
    }

    public static LooperBlockEntity placeLooper(final GameTestHelper helper, final BlockPos pos) {
        helper.setBlock(pos, ModBlocks.LOOPER.get());
        return looperAt(helper, pos);
    }

    /**
     * @return A new block entity loaded from a copy of {@code be}'s saved data, as if written to disk and read back
     */
    public static BlockEntity reload(final BlockEntity be) {
        final BlockEntity loaded = BlockEntity.loadStatic(
            be.getBlockPos(),
            be.getBlockState(),
            be.saveWithFullMetadata().copy()
        );

        check(loaded != null, "block entity at " + be.getBlockPos() + " did not load");
        return loaded;
    }

    public static LooperBlockEntity looperAt(final GameTestHelper helper, final BlockPos pos) {
        if (helper.getBlockEntity(pos) instanceof LooperBlockEntity lbe)
            return lbe;
        throw new GameTestAssertException("No looper at " + pos);
    }

    //#endregion

}
