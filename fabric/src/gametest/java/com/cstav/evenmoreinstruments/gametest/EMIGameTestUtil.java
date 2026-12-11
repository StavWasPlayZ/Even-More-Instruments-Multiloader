package com.cstav.evenmoreinstruments.gametest;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.block.ModBlocks;
import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.genshinstrument.networking.IModPacket;
import dev.architectury.impl.NetworkAggregator.BufCustomPacketPayload;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.entity.Entity;
import net.minecraft.util.ProblemReporter;
import net.minecraft.nbt.CompoundTag;

import java.lang.reflect.Field;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Helpers shared by EMI's GameTests: mock players, their sent packets, and block interactions.
 */
public final class EMIGameTestUtil {

    private EMIGameTestUtil() {}


    //#region Players

    /**
     * @return A mock player standing at the given test-relative position. Mock players are always in creative.
     */
    @SuppressWarnings("removal") // Vanilla offers no replacement that spawns the player in the level
    public static ServerPlayer player(final GameTestHelper helper, final double x, final double z) {
        final ServerPlayer player = helper.makeMockServerPlayerInLevel();
        moveTo(helper, player, x, z);
        return player;
    }

    public static void moveTo(final GameTestHelper helper, final ServerPlayer player, final double x, final double z) {
        final Vec3 pos = helper.absoluteVec(new Vec3(x, 2, z));
        player.teleportTo(helper.getLevel(), pos.x, pos.y, pos.z, Set.of(), 0, 0, true);
    }

    public static void logout(final ServerPlayer player) {
        player.connection.onDisconnect(new DisconnectionDetails(Component.literal("gametest done")));
    }

    public static void check(final boolean condition, final String message) {
        if (!condition) {
            throw new CheckFailedException(message);
        }
    }

    /**
     * A failed {@link #check}. A {@link GameTestAssertException}, so that {@link GameTestHelper#succeedWhen}
     * retries it. Vanilla's needs the test's tick, which only a {@link GameTestHelper} knows, and the checks
     * run without one, so the description leaves the tick out.
     */
    public static final class CheckFailedException extends GameTestAssertException {
        public CheckFailedException(final String message) {
            super(Component.literal(message), 0);
        }

        @Override
        public @NotNull Component getDescription() {
            return message;
        }
    }

    //#endregion


    //#region Sent packets

    /**
     * Mock players' {@link Connection} sits on an {@link EmbeddedChannel} with no encoder,
     * so everything sent to them waits, unencoded, in its outbound buffer.
     * Drains and returns that buffer's packets.
     */
    public static List<Packet<?>> drainSentPackets(final ServerPlayer player) {
        final Connection connection = fieldOfType(ServerCommonPacketListenerImpl.class, Connection.class, player.connection);
        final EmbeddedChannel channel = (EmbeddedChannel) fieldOfType(Connection.class, Channel.class, connection);

        final List<Packet<?>> packets = new ArrayList<>();
        Object message;
        while ((message = channel.readOutbound()) != null) {
            if (message instanceof Packet<?> packet) {
                packets.add(packet);
            }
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
    public static Identifier channelOf(final Class<? extends IModPacket> packetType) {
        return EMIMain.loc(packetType.getSimpleName().toLowerCase(Locale.ENGLISH));
    }

    /**
     * @return The payloads in {@code packets} sent on {@code channel}, in order, each ready to be read
     */
    public static List<FriendlyByteBuf> payloadsOn(final List<Packet<?>> packets, final Identifier channel) {
        final List<FriendlyByteBuf> payloads = new ArrayList<>();
        for (final Packet<?> packet : packets) {
            // Architectury sends payloads already encoded, in its own wrapper
            if (packet instanceof ClientboundCustomPayloadPacket(BufCustomPacketPayload payload)
                    && payload.type().id().equals(channel)) {
                payloads.add(new FriendlyByteBuf(Unpooled.wrappedBuffer(payload.payload())));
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
        final BlockState state = helper.getBlockState(pos);
        final BlockHitResult hit = hit(helper, pos, Direction.UP);
        final ItemStack stack = player.getItemInHand(InteractionHand.MAIN_HAND);

        // ServerPlayerGameMode#useItemOn's order, without its fallback to the item
        final InteractionResult itemResult = state.useItemOn(
            stack, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit
        );
        if (itemResult instanceof InteractionResult.TryEmptyHandInteraction)
            return state.useWithoutItem(helper.getLevel(), player, hit);

        return itemResult;
    }

    /**
     * @return Whether {@code result} is {@link InteractionResult#SUCCESS}. Since 26.1, {@link ItemStack#useOn} hands
     * back a copy of the item's result that carries the used stack, so it is matched by its swing.
     */
    public static boolean succeeded(final InteractionResult result) {
        return (result instanceof InteractionResult.Success success)
            && (success.swingSource() == InteractionResult.SUCCESS.swingSource());
    }

    /**
     * @return Whether {@code result} is {@link InteractionResult#SUCCESS_SERVER}, matched by its swing like
     * {@link #succeeded}
     */
    public static boolean succeededOnServer(final InteractionResult result) {
        return (result instanceof InteractionResult.Success success)
            && (success.swingSource() == InteractionResult.SUCCESS_SERVER.swingSource());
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
     * @return {@code tag} as the input a block entity or entity loads from
     */
    public static ValueInput input(final CompoundTag tag, final HolderLookup.Provider registries) {
        return TagValueInput.create(ProblemReporter.DISCARDING, registries, tag);
    }

    /**
     * @return The data {@code entity} saves, as written to disk
     */
    public static CompoundTag save(final Entity entity) {
        final TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, entity.registryAccess());
        entity.saveWithoutId(output);
        return output.buildResult();
    }

    /**
     * Loads {@code entity} from {@code tag}, as read from disk
     */
    public static void load(final Entity entity, final CompoundTag tag) {
        entity.load(input(tag, entity.registryAccess()));
    }

    /**
     * @return A new block entity loaded from a copy of {@code be}'s saved data, as if written to disk and read back
     */
    public static BlockEntity reload(final BlockEntity be) {
        final HolderLookup.Provider registries = be.getLevel().registryAccess();
        final BlockEntity loaded = BlockEntity.loadStatic(
            be.getBlockPos(),
            be.getBlockState(),
            be.saveWithFullMetadata(registries).copy(),
            registries
        );

        check(loaded != null, "block entity at " + be.getBlockPos() + " did not load");
        return loaded;
    }

    public static LooperBlockEntity looperAt(final GameTestHelper helper, final BlockPos pos) {
        return helper.getBlockEntity(pos, LooperBlockEntity.class);
    }

    //#endregion

}
