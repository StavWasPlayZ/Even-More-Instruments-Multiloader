package com.cstav.evenmoreinstruments.util;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.block.blockentity.ModInstrumentBlockEntity;
import com.cstav.evenmoreinstruments.block.partial.IDoubleBlock;
import com.cstav.evenmoreinstruments.item.component.LegacyItemData;
import com.cstav.evenmoreinstruments.item.component.ModDataComponents;
import com.cstav.evenmoreinstruments.item.emirecord.EMIRecordItem;
import com.cstav.evenmoreinstruments.networking.EMIPacketHandler;
import com.cstav.evenmoreinstruments.networking.packet.SyncModTagPacket;
import com.cstav.evenmoreinstruments.platform.Services;
import com.cstav.genshinstrument.event.InstrumentPlayedEvent.InstrumentPlayedEventArgs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static java.util.Map.entry;

public final class LooperUtil {
    public static final String LOOPER_TAG = "looper", POS_TAG = "pos";

    private LooperUtil() {}


    // Handle instrument's looper tag
    public static boolean hasLooperTag(final ItemStack instrument) {
        return !looperTag(instrument).isEmpty();
    }
    public static boolean hasLooperTag(final BlockEntity instrument) {
        return !looperTag(instrument).isEmpty();
    }

    /**
     * Removes the looper tag, and a looper tag saved before 1.20.5 with it
     */
    public static void remLooperTag(final ItemStack instrument) {
        instrument.remove(ModDataComponents.LOOPER_TAG.get());
        LegacyItemData.removeInstrumentLooperTag(instrument);
    }
    /**
     * Removes the looper tag from the instrument and, for an {@link IDoubleBlock}, from its other half.
     * The mod tag goes with it if nothing else lives in it.
     * @see #syncModTag
     */
    public static void remLooperTag(final BlockEntity instrument) {
        for (final BlockEntity half : withOtherHalf(instrument)) {
            Services.modData().readModTag(half).remove(LOOPER_TAG);
            Services.modData().removeModTagIfEmpty(half);
            half.setChanged();
        }
    }

    /**
     * Sends the block instrument's mod tag - and its other half's - to clients.
     */
    public static void syncModTag(final ServerPlayer player, final BlockEntity instrument) {
        for (final BlockEntity half : withOtherHalf(instrument)) {
            if (half instanceof ModInstrumentBlockEntity mibe) {
                mibe.syncToClients();
            } else {
                EMIPacketHandler.sendToClient(
                    new SyncModTagPacket(Services.modData().readModTag(half), half.getBlockPos()), player
                );
            }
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

    public static void createLooperTag(final ItemStack instrument, final BlockPos looperPos) {
        final CompoundTag looperTag = new CompoundTag();
        constructLooperTag(looperTag, looperPos);

        LegacyItemData.removeInstrumentLooperTag(instrument);
        instrument.set(ModDataComponents.LOOPER_TAG.get(), CustomData.of(looperTag));
    }
    /**
     * Pairs the instrument and, for an {@link IDoubleBlock}, its other half to the looper at {@code looperPos}
     * @see #syncModTag
     */
    public static void createLooperTag(final BlockEntity instrument, final BlockPos looperPos) {
        for (final BlockEntity half : withOtherHalf(instrument)) {
            EMIMain.modTag(half).put(LOOPER_TAG, new CompoundTag());
            constructLooperTag(looperTag(half), looperPos);
            half.setChanged();
        }
    }
    private static void constructLooperTag(final CompoundTag looperTag, final BlockPos looperPos) {
        looperTag.put(POS_TAG, NbtUtils.writeBlockPos(looperPos));
    }

    /**
     * Reading doesn't change the item, as {@code instrument} may be any item, even {@link ItemStack#EMPTY}.
     * Reads a looper tag saved before 1.20.5 too, which instruments of any mod may carry.
     * @return A copy of the instrument's looper tag; empty if it has none
     */
    public static CompoundTag looperTag(final ItemStack instrument) {
        final CustomData looperTag = instrument.get(ModDataComponents.LOOPER_TAG.get());
        if (looperTag != null)
            return looperTag.copyTag();

        return LegacyItemData.readInstrumentLooperTag(instrument).orElseGet(CompoundTag::new);
    }
    public static CompoundTag looperTag(final BlockEntity instrument) {
        return looperTag(Services.modData().readModTag(instrument));
    }
    public static CompoundTag looperTag(final CompoundTag parentTag) {
        return parentTag.contains(LOOPER_TAG, CompoundTag.TAG_COMPOUND)
            ? parentTag.getCompound(LOOPER_TAG)
            : new CompoundTag();
    }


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
        return getFromInstrument(level, LooperUtil.looperTag(instrument), () -> LooperUtil.remLooperTag(instrument));
    }
    @Nullable
    public static LooperBlockEntity getFromBlockInstrument(final Level level, final BlockEntity instrument) {
        return getFromInstrument(level, LooperUtil.looperTag(instrument), () -> LooperUtil.remLooperTag(instrument));
    }
    /**
     * Attempts to get the looper pointed out by {@code looperData}. Removes its reference if not found.
     * @return The Looper's block entity as pointed in the {@code instrument}'s data.
     * Null if not found
     */
    @Nullable
    private static LooperBlockEntity getFromInstrument(Level level, CompoundTag looperData, Runnable onInvalid) {
        if (looperData.isEmpty())
            return null;

        final LooperBlockEntity looperBE = getFromPos(level, LooperUtil.getLooperPos(looperData));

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


    /**
     * @param pos The position of the block to check for
     * @return Whether {@code looperTag} contains any position, and if it's equal to {@code pos}
     */
    public static boolean isSameBlock(final CompoundTag looperTag, final BlockPos pos) {
        return CommonUtil.readBlockPos(looperTag, POS_TAG).filter(pos::equals).isPresent();
    }

    /**
     * Reads both the 1.20.5+ and the older position format, as block entity and player data
     * saved before 1.20.5 still hold the older one.
     * @return The looper position in {@code looperTag}; the origin if it holds none
     */
    public static BlockPos getLooperPos(final CompoundTag looperTag) {
        return CommonUtil.readBlockPos(looperTag, POS_TAG).orElse(BlockPos.ZERO);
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
     * Migrates all keys of a looper, if it is a legacy one.
     * @return A new record channel compound data containing the old looper's data.
     * To be burned into a record.
     */
    public static Optional<CompoundTag> migrateLegacyLooper(final LooperBlockEntity lbe) {
        final CompoundTag lbed = lbe.getLooperData();

        if (!lbed.contains("channel", Tag.TAG_COMPOUND))
            return Optional.empty();

        final CompoundTag looperData = CommonUtil.deepConvertCompound(lbed, LOOPER_LEGACY_MAPPER);
        final CompoundTag channel = looperData.getCompound(EMIRecordItem.CHANNEL_TAG);
        // Writable is a new tag. This record will be burned:
        channel.putBoolean(EMIRecordItem.WRITABLE_TAG, false);
        // RepeatTick moved from looper to channel
        CommonUtil.moveTags(looperData, channel, EMIRecordItem.REPEAT_TICK_TAG);

        // Remove all old looper tags
        lbed.getAllKeys()
            .stream().toList() // Convert to list as to not mess with the internal map
            .forEach(lbed::remove);

        // Add everything back except for the channel; which belongs to a record
        //noinspection DataFlowIssue
        looperData.getAllKeys().stream()
            .filter((key) -> !key.equals(EMIRecordItem.CHANNEL_TAG))
            .forEach((key) -> lbed.put(key, looperData.get(key)));

        return Optional.of(channel);
    }

    //#endregion

}
