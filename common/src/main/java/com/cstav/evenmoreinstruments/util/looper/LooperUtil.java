package com.cstav.evenmoreinstruments.util.looper;

import com.cstav.evenmoreinstruments.block.LooperLink;
import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.util.LooperRecordEntityData;
import com.cstav.genshinstrument.event.InstrumentPlayedEvent.InstrumentPlayedEventArgs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;


public final class LooperUtil {
    private LooperUtil() {}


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
        return getFromInstrument(level, ItemLooperLinks.getLooperLink(instrument), () -> ItemLooperLinks.remLooperLink(instrument));
    }
    @Nullable
    public static LooperBlockEntity getFromBlockInstrument(final Level level, final BlockEntity instrument) {
        return getFromInstrument(level, BlockLooperLinks.getLooperLink(instrument), () -> BlockLooperLinks.remLooperLink(instrument));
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

}
