package com.cstav.evenmoreinstruments.item;

import com.cstav.evenmoreinstruments.block.LooperBlock;
import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.item.component.LegacyItemData;
import com.cstav.evenmoreinstruments.item.component.ModDataComponents;
import com.cstav.evenmoreinstruments.item.partial.ILegacyDataItem;
import com.cstav.evenmoreinstruments.util.ClientBridge;
import com.cstav.evenmoreinstruments.util.LooperUtil;
import com.cstav.genshinstrument.block.partial.AbstractInstrumentBlock;
import com.cstav.genshinstrument.block.partial.InstrumentBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

@SuppressWarnings("resource")
public class LooperAdapterItem extends Item implements ILegacyDataItem {
    public LooperAdapterItem(Properties pProperties) {
        super(pProperties);
    }

    /**
     * Moves the selection of adapters saved before 1.20.5 into their components
     */
    @Override
    public void migrateLegacyData(final ItemStack stack) {
        LegacyItemData.migrateLooperAdapter(stack);
    }


    @Override
    public @NotNull InteractionResult useOn(UseOnContext pContext) {
        if (pContext.getLevel().isClientSide())
            return InteractionResult.CONSUME;

        // Null when used by a non-player, e.g. a dispenser
        final Player player = pContext.getPlayer();
        if (player == null)
            return InteractionResult.PASS;

        final BlockPos pos = pContext.getClickedPos();
        final Block block = pContext.getLevel().getBlockState(pContext.getClickedPos()).getBlock();

        final ItemStack adapter = pContext.getItemInHand();

        boolean pairSucceed;
        if (block instanceof AbstractInstrumentBlock) {
            pairSucceed = handleInstrumentBlock(pos, adapter, player);
        } else if (block instanceof LooperBlock) {
            pairSucceed = handleLooperBlock(pos, adapter, player);
        } else {
            return InteractionResult.FAIL;
        }

        return pairSucceed ? InteractionResult.SUCCESS_SERVER : InteractionResult.CONSUME;
    }

    private static boolean handleInstrumentBlock(BlockPos blockPos, ItemStack adapter, Player player) {
        final BlockPos looperPos = adapter.get(ModDataComponents.LOOPER_POS.get());
        if (looperPos != null)
            return pairLooperToInstrument(adapter, looperPos, blockPos, player);

        adapter.set(ModDataComponents.BLOCK_INSTRUMENT_POS.get(), blockPos);
        player.displayClientMessage(
            Component.translatable("item.evenmoreinstruments.looper_adapter.looper.select")
            , true);
        return true;
    }
    private static boolean handleLooperBlock(BlockPos blockPos, ItemStack adapter, Player player) {
        final BlockEntity be = player.level().getBlockEntity(blockPos);
        if (!(be instanceof LooperBlockEntity lbe))
            return false;

        if (!lbe.isRecordIn()) {
            player.displayClientMessage(
                Component.translatable("evenmoreinstruments.looper.no_record")
                    .withStyle(ChatFormatting.RED),
                true
            );
            return false;
        }

        final BlockPos instrumentPos = adapter.get(ModDataComponents.BLOCK_INSTRUMENT_POS.get());
        if (instrumentPos != null)
            return pairLooperToInstrument(adapter, blockPos, instrumentPos, player);
        final BlockPos looperPos = adapter.get(ModDataComponents.LOOPER_POS.get());
        if (looperPos != null)
            return syncLoopers(adapter, looperPos, blockPos, player);

        adapter.set(ModDataComponents.LOOPER_POS.get(), blockPos);
        player.displayClientMessage(
            Component.translatable("item.evenmoreinstruments.looper_adapter.instrument.select").withStyle(ChatFormatting.GREEN),
            true
        );
        return true;
    }


    private static boolean pairLooperToInstrument(ItemStack adapter, InstrumentBlockEntity ibe, LooperBlockEntity lbe, Player player) {
        clearSelection(adapter);

        return LooperUtil.performPair(lbe, () -> {
            LooperUtil.createLooperTag(ibe, lbe.getBlockPos());

            // Clients read the tag to show the Record button
            if (player instanceof ServerPlayer serverPlayer) {
                LooperUtil.syncModTag(serverPlayer, ibe);
            }
        }, player);
    }
    private static boolean pairLooperToInstrument(ItemStack adapter, BlockPos looperPos, BlockPos instrumentPos, Player player) {
        final Level level = player.level();

        final BlockEntity lbe = level.getBlockEntity(looperPos),
            ibe = level.getBlockEntity(instrumentPos);
        if (!(lbe instanceof LooperBlockEntity) || !(ibe instanceof InstrumentBlockEntity))
            return false;

        return pairLooperToInstrument(adapter, (InstrumentBlockEntity)ibe, (LooperBlockEntity)lbe, player);
    }

    /**
     * Syncs the 2 loopers by setting their repeat ticks to be of the lower looper.
     */
    private static boolean syncLoopers(ItemStack adapter, LooperBlockEntity lbe1, LooperBlockEntity lbe2, Player player) {
        if (lbe1.getBlockPos().equals(lbe2.getBlockPos()))
            return false;

        clearSelection(adapter);

        if (!lbe1.hasFootage() || !lbe2.hasFootage()) {
            player.displayClientMessage(
                Component.translatable("evenmoreinstruments.record.no_footage").withStyle(ChatFormatting.RED),
                true
            );
            return true;
        }

        lbe2.setRepeatTick(lbe1.getRepeatTick());
        lbe2.setTicks(lbe1.getTicks());

        player.displayClientMessage(
            Component.translatable("item.evenmoreinstruments.looper_adapter.instrument.success_pair").withStyle(ChatFormatting.GREEN),
            true
        );
        return true;
    }
    private static boolean syncLoopers(ItemStack adapter, BlockPos looper1Pos, BlockPos looper2Pos, Player player) {
        if (looper2Pos.equals(looper1Pos))
            return false;

        final Level level = player.level();

        BlockEntity lbe1 = level.getBlockEntity(looper1Pos),
            lbe2 = level.getBlockEntity(looper2Pos);

        if (!(lbe1 instanceof LooperBlockEntity) || !(lbe2 instanceof LooperBlockEntity))
            return false;

        return syncLoopers(adapter, (LooperBlockEntity)lbe1, (LooperBlockEntity)lbe2, player);
    }


    /**
     * Forgets the looper and instrument the adapter selected
     */
    private static void clearSelection(final ItemStack adapter) {
        adapter.remove(ModDataComponents.LOOPER_POS.get());
        adapter.remove(ModDataComponents.BLOCK_INSTRUMENT_POS.get());
    }


    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull TooltipDisplay tooltipDisplay,
                                @NotNull Consumer<Component> tooltipAdder, @NotNull TooltipFlag isAdvanced) {
        // Tooltips are only built on the client
        if (!ClientBridge.get().hasShiftDown()) {
            tooltipAdder.accept(
                Component.translatable("item.shift.hint.show")
                    .withStyle(ChatFormatting.YELLOW)
            );
            return;
        } else {
            tooltipAdder.accept(
                Component.translatable("item.shift.hint.hide")
                    .withStyle(ChatFormatting.YELLOW)
            );
        }

        tooltipAdder.accept(
            Component.translatable("item.evenmoreinstruments.looper_adapter.instrument.description")
                .withStyle(ChatFormatting.GRAY)
        );
        tooltipAdder.accept(
            Component.translatable("item.evenmoreinstruments.looper_adapter.looper.description")
                .withStyle(ChatFormatting.GRAY)
        );

        super.appendHoverText(stack, context, tooltipDisplay, tooltipAdder, isAdvanced);
    }

}
