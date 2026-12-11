package com.cstav.evenmoreinstruments.item.partial.instrument;

import com.cstav.genshinstrument.item.WindInstrumentItem;
import com.cstav.genshinstrument.networking.OpenInstrumentPacketSender;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

public class CreditableWindInstrumentItem extends WindInstrumentItem implements CreditableInstrument {

    private final String credit;

    public CreditableWindInstrumentItem(OpenInstrumentPacketSender onOpenRequest, Properties properties, String credit) {
        super(onOpenRequest, properties);
        this.credit = credit;
    }

    @Override
    public @Nullable String getCredit() {
        return credit;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(@NotNull ItemStack pStack, @NotNull TooltipContext pContext, @NotNull TooltipDisplay pTooltipDisplay,
                                @NotNull Consumer<Component> pTooltipAdder, @NotNull TooltipFlag pIsAdvanced) {
        creditHoverText(pTooltipAdder);
        super.appendHoverText(pStack, pContext, pTooltipDisplay, pTooltipAdder, pIsAdvanced);
    }

}