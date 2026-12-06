package com.cstav.evenmoreinstruments.item.emirecord;

import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.item.component.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

public class BurnedRecordItem extends EMIRecordItem {
    private final Identifier burnedMedia;
    private final Component title;
    private final @Nullable String info, arranger;

    public BurnedRecordItem(Properties properties, Identifier burnedMedia,
                            @Nullable String info,
                            @Nullable String arranger,
                            Component title) {
        super(properties);
        this.burnedMedia = burnedMedia;
        this.info = info;
        this.arranger = arranger;
        this.title = title;
    }
    public BurnedRecordItem(Properties properties, Identifier burnedMedia, @Nullable String info, @Nullable String arranger) {
        this(properties, burnedMedia, info, arranger, Component.translatable("item.evenmoreinstruments.burned_record"));
    }

    @Override
    public void onInsert(final ItemStack stack, final LooperBlockEntity lbe) {
        stack.set(ModDataComponents.BURNED_MEDIA.get(), burnedMedia);
    }


    @Override
    public @NotNull Component getName(@NotNull ItemStack pStack) {
        return title;
    }
    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(@NotNull ItemStack pStack, @NotNull TooltipContext pContext, @NotNull TooltipDisplay pTooltipDisplay,
                                @NotNull Consumer<Component> pTooltipAdder, @NotNull TooltipFlag pIsAdvanced) {
        if (info != null) {
            pTooltipAdder.accept(
                Component.literal(info)
                    .withStyle(ChatFormatting.GRAY)
            );
        }
        if (arranger != null) {
            pTooltipAdder.accept(
                Component.translatable("item.evenmoreinstruments.record.arranger", arranger)
                    .withStyle(ChatFormatting.GRAY)
                    .withStyle(ChatFormatting.ITALIC)
            );
        }

        super.appendHoverText(pStack, pContext, pTooltipDisplay, pTooltipAdder, pIsAdvanced);
    }
}
