package com.cstav.evenmoreinstruments.util;

import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.block.blockentity.ModInstrumentBlockEntity;
import com.cstav.evenmoreinstruments.block.partial.IDoubleBlock;
import com.cstav.evenmoreinstruments.item.component.LegacyItemData;
import com.cstav.evenmoreinstruments.item.component.ModDataComponents;
import com.cstav.evenmoreinstruments.item.emirecord.EMIRecordItem;
import com.cstav.evenmoreinstruments.networking.EMIPacketHandler;
import com.cstav.evenmoreinstruments.networking.packet.SyncLooperLinkPacket;
import com.cstav.evenmoreinstruments.platform.Services;
import com.cstav.genshinstrument.event.InstrumentPlayedEvent.InstrumentPlayedEventArgs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static java.util.Map.entry;

public final class LooperUtil {
    private LooperUtil() {}


    //#region Item instruments

    /**
     * Reading doesn't change the item, as {@code instrument} may be any item, even {@link ItemStack#EMPTY}.
     * Reads a looper tag saved before 1.20.5 too, which instruments of any mod may carry.
     * @return The looper the instrument is paired to
     */
    public static Optional<LooperLink> getLooperLink(final ItemStack instrument) {
        final LooperLink link = instrument.get(ModDataComponents.LOOPER_LINK.get());
        if (link != null)
            return Optional.of(link);

        return LegacyItemData.readInstrumentLooperLink(instrument);
    }
    public static boolean hasLooperLink(final ItemStack instrument) {
        return getLooperLink(instrument).isPresent();
    }

    public static void createLooperLink(final ItemStack instrument, final BlockPos looperPos) {
        LegacyItemData.removeInstrumentLooperLink(instrument);
        instrument.set(ModDataComponents.LOOPER_LINK.get(), new LooperLink(looperPos));
    }
    /**
     * Unpairs the instrument, dropping a looper tag saved before 1.20.5 with it
     */
    public static void remLooperLink(final ItemStack instrument) {
        instrument.remove(ModDataComponents.LOOPER_LINK.get());
        LegacyItemData.removeInstrumentLooperLink(instrument);
    }

    //#endregion

    //#region Block instruments

    /**
     * @return The looper the block instrument is paired to. EMI's own instruments hold it in a field,
     * other mods' in a block entity attachment.
     */
    public static Optional<LooperLink> getLooperLink(final BlockEntity instrument) {
        return (instrument instanceof ModInstrumentBlockEntity mibe)
            ? mibe.getLooperLink()
            : Services.modData().getLooperLink(instrument);
    }
    public static boolean hasLooperLink(final @Nullable BlockEntity instrument) {
        return (instrument != null) && getLooperLink(instrument).isPresent();
    }

    /**
     * Pairs the instrument and, for an {@link IDoubleBlock}, its other half to the looper at {@code looperPos},
     * and tells the clients tracking them
     */
    public static void createLooperLink(final BlockEntity instrument, final BlockPos looperPos) {
        setLooperLink(instrument, new LooperLink(looperPos));
    }
    /**
     * Unpairs the instrument and, for an {@link IDoubleBlock}, its other half,
     * and tells the clients tracking them
     */
    public static void remLooperLink(final BlockEntity instrument) {
        setLooperLink(instrument, null);
    }
    private static void setLooperLink(final BlockEntity instrument, final @Nullable LooperLink link) {
        final List<BlockEntity> halves = withOtherHalf(instrument);

        for (final BlockEntity half : halves) {
            storeLooperLink(half, link);
            half.setChanged();
        }
        for (final BlockEntity half : halves) {
            sendLooperLink(half);
        }
    }

    /**
     * Sets the looper link of this block entity alone, without marking it changed or telling clients.
     * For loading it and for the client's copy.
     */
    public static void storeLooperLink(final BlockEntity instrument, final @Nullable LooperLink link) {
        if (instrument instanceof ModInstrumentBlockEntity mibe) {
            mibe.setLooperLink(link);
        } else {
            Services.modData().setLooperLink(instrument, link);
        }
    }

    /**
     * Sends the looper link of the block instrument - and its other half's - to the clients tracking them
     */
    public static void syncLooperLink(final BlockEntity instrument) {
        withOtherHalf(instrument).forEach(LooperUtil::sendLooperLink);
    }
    private static void sendLooperLink(final BlockEntity instrument) {
        if (!(instrument.getLevel() instanceof ServerLevel level))
            return;

        final BlockPos pos = instrument.getBlockPos();
        final SyncLooperLinkPacket packet = new SyncLooperLinkPacket(pos, getLooperLink(instrument).map(LooperLink::pos));

        for (final ServerPlayer player : level.getChunkSource().chunkMap.getPlayers(new ChunkPos(pos), false)) {
            EMIPacketHandler.sendToClient(packet, player);
        }
    }

    /**
     * @return The instrument together with its other half's block entity if it is an {@link IDoubleBlock}
     */
    private static List<BlockEntity> withOtherHalf(final BlockEntity instrument) {
        final IDoubleBlock doubleBlock = IDoubleBlock.of(instrument);
        if (doubleBlock == null)
            return List.of(instrument);

        final Level level = instrument.getLevel();
        final BlockPos otherPos = doubleBlock.getOtherBlock(instrument.getBlockState(), instrument.getBlockPos(), level);
        //noinspection DataFlowIssue
        final BlockEntity other = (otherPos == null) ? null : level.getBlockEntity(otherPos);

        return (other == null)
                ? List.of(instrument)
                : List.of(instrument, other);
    }

    //#endregion


    @Nullable
    @SuppressWarnings("OptionalGetWithoutIsPresent")
    public static LooperBlockEntity getFromEvent(final InstrumentPlayedEventArgs<?> args) {
        if (!args.isByPlayer())
            return null;

        final InstrumentPlayedEventArgs<?>.EntityInfo entityInfo = args.entityInfo().get();
        final Player player = (Player) entityInfo.entity;
        final Level level = args.level();

        if (entityInfo.isItemInstrument())
            return getFromItemInstrument(level, player.getItemInHand(entityInfo.hand.get()));
        else if (entityInfo.isBlockInstrument())
            return getFromBlockInstrument(level, level.getBlockEntity(args.soundMeta().pos()));

        return null;
    }

    @Nullable
    public static LooperBlockEntity getFromItemInstrument(final Level level, final ItemStack instrument) {
        return getFromInstrument(level, getLooperLink(instrument), () -> remLooperLink(instrument));
    }
    @Nullable
    public static LooperBlockEntity getFromBlockInstrument(final Level level, final BlockEntity instrument) {
        return getFromInstrument(level, getLooperLink(instrument), () -> remLooperLink(instrument));
    }
    /**
     * Attempts to get the looper {@code link} points to. Removes the link if not found.
     * @return The looper's block entity, or null if the instrument isn't paired or the looper is gone
     */
    @Nullable
    @SuppressWarnings("OptionalUsedAsFieldOrParameterType")
    private static LooperBlockEntity getFromInstrument(Level level, Optional<LooperLink> link, Runnable onInvalid) {
        if (link.isEmpty())
            return null;

        final LooperBlockEntity looperBE = getFromPos(level, link.get().pos());

        if (looperBE == null)
            onInvalid.run();

        return looperBE;
    }

    public static LooperBlockEntity getFromPos(final Level level, final BlockPos pos) {
        return (level.getBlockEntity(pos) instanceof LooperBlockEntity lbe) ? lbe : null;
    }


    public static boolean performPair(LooperBlockEntity lbe, Runnable pairPerformer, Player pairingPlayer) {
        if (!validateFootagePresence(lbe, pairingPlayer))
            return false;

        pairPerformer.run();

        pairingPlayer.displayClientMessage(
            Component.translatable("item.evenmoreinstruments.looper_adapter.instrument.success_pair").withStyle(ChatFormatting.GREEN)
            , true);

        return true;
    }
    public static boolean validateFootagePresence(final LooperBlockEntity lbe, final Player pairingPlayer) {
        if (!lbe.hasFootage())
            return true;

        pairingPlayer.displayClientMessage(
            Component.translatable("evenmoreinstruments.looper.pair_conflict").withStyle(ChatFormatting.GREEN)
            , true);

        return false;
    }


    public static void setRecording(final Player player, final BlockPos looperPos) {
        LooperRecordEntityData.setRecording(player, looperPos);
    }
    public static void setNotRecording(final Player player) {
        LooperRecordEntityData.setNotRecording(player);
    }
    public static boolean isRecording(final Player player) {
        return LooperRecordEntityData.isRecording(player);
    }


    //#region Legacy Looper Migration

    /**
     * Maps the old keys to the new ones
     */
    private static final Map<String, String> LOOPER_LEGACY_MAPPER = Map.ofEntries(
        // Record
        entry("instrumentId", EMIRecordItem.INSTRUMENT_ID_TAG),
        entry("notes", EMIRecordItem.NOTES_TAG),
        entry("volume", EMIRecordItem.VOLUME_TAG),
        entry("pitch", EMIRecordItem.PITCH_TAG),
        entry("soundIndex", EMIRecordItem.SOUND_INDEX_TAG),
        entry("soundType", EMIRecordItem.SOUND_TYPE_TAG),
        entry("timestamp", EMIRecordItem.TIMESTAMP_TAG),
        // Looper
        entry("recording", LooperBlockEntity.RECORDING_TAG),
        entry("ticks", LooperBlockEntity.TICKS_TAG),
        // Looper -> Record
        entry("channel", EMIRecordItem.CHANNEL_TAG),
        entry("repeatTick", EMIRecordItem.REPEAT_TICK_TAG)
    );

    /**
     * Migrates the data of a looper saved before records existed, which kept its footage on itself under the old keys.
     * @param looperData The looper's old data. Its old keys are replaced by the current ones,
     *                   and the footage is taken out of it.
     * @return The footage as a record channel, to be burned into a record. Empty if the looper isn't a legacy one.
     */
    public static Optional<CompoundTag> migrateLegacyLooper(final CompoundTag looperData) {
        if (!looperData.contains("channel", Tag.TAG_COMPOUND))
            return Optional.empty();

        final CompoundTag converted = CommonUtil.deepConvertCompound(looperData, LOOPER_LEGACY_MAPPER);
        final CompoundTag channel = converted.getCompound(EMIRecordItem.CHANNEL_TAG);
        // Writable is a new tag. This record will be burned:
        channel.putBoolean(EMIRecordItem.WRITABLE_TAG, false);
        // RepeatTick moved from looper to channel
        CommonUtil.moveTags(converted, channel, EMIRecordItem.REPEAT_TICK_TAG);

        // Replace all old looper tags with everything but the channel, which belongs to a record
        looperData.getAllKeys()
            .stream().toList() // Convert to list as to not mess with the internal map
            .forEach(looperData::remove);

        //noinspection DataFlowIssue
        converted.getAllKeys().stream()
            .filter((key) -> !key.equals(EMIRecordItem.CHANNEL_TAG))
            .forEach((key) -> looperData.put(key, converted.get(key)));

        return Optional.of(channel);
    }

    //#endregion

}
