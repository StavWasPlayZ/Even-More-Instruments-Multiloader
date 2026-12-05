package com.cstav.evenmoreinstruments.item;

import com.cstav.evenmoreinstruments.item.partial.instrument.CreditableInstrumentItem;
import com.cstav.evenmoreinstruments.util.CommonUtil;
import com.cstav.genshinstrument.event.InstrumentPlayedEvent;
import dev.architectury.event.EventResult;
import com.cstav.genshinstrument.event.InstrumentPlayedEvent.InstrumentPlayedEventArgs;
import com.cstav.genshinstrument.networking.OpenInstrumentPacketSender;
import com.cstav.genshinstrument.networking.packet.instrument.util.InstrumentPacketUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

/**
 * An instrument that requires the usage of a {@link InstrumentAccessoryItem}
 */
public class AccessoryInstrumentItem extends CreditableInstrumentItem {
    private final InstrumentAccessoryItem accessorySupplier;

    public AccessoryInstrumentItem(OpenInstrumentPacketSender onOpenRequest, InstrumentAccessoryItem accessorySupplier, String credit) {
        super(onOpenRequest, credit);
        this.accessorySupplier = accessorySupplier;
    }
    public AccessoryInstrumentItem(OpenInstrumentPacketSender onOpenRequest, Properties properties, InstrumentAccessoryItem accessorySupplier,
                                   String credit) {
        super(onOpenRequest, properties, credit);
        this.accessorySupplier = accessorySupplier;
    }

    public InstrumentAccessoryItem getAccessoryItem() {
        return accessorySupplier;
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level pLevel, Player pPlayer, @NotNull InteractionHand pUsedHand) {
        final ItemStack handItem = pPlayer.getItemInHand(pUsedHand);

        if (!pPlayer.getItemInHand(CommonUtil.getOffhand(pUsedHand)).is(getAccessoryItem())) {
            if (!pLevel.isClientSide) {
                pPlayer.displayClientMessage(
                    Component.translatable(
                        "item.evenmoreinstruments.instrument.accessory.not_present",
                        getAccessoryItem().getName(new ItemStack(getAccessoryItem()))
                    ),
                    true
                );
            }

            return InteractionResultHolder.fail(handItem);
        }

        return super.use(pLevel, pPlayer, pUsedHand);
    }

    @SuppressWarnings("resource")
    public void onAccessoryUsed(final InstrumentPlayedEventArgs<?> args, final ItemStack accessory) {
        if (!accessory.isDamageableItem())
            return;
        // Shouldn't be the case, but always best to check:
        if (args.level().isClientSide)
            return;

        //TODO entities in general (fix following)
        if (!args.isByPlayer())
            return;
        //noinspection OptionalGetWithoutIsPresent
        final Player player = (Player) args.entityInfo().get().entity;

        final EquipmentSlot slot = (player.getMainHandItem() == accessory)
            ? EquipmentSlot.MAINHAND
            : EquipmentSlot.OFFHAND;

        accessory.hurtAndBreak(hurtAccessoryBy(args, accessory), player, slot);

        // Broken
        if (accessory.isEmpty()) {
            InstrumentPacketUtil.setInstrumentClosed((ServerPlayer) player);
        }
    }

    public int hurtAccessoryBy(final InstrumentPlayedEventArgs<?> args, final ItemStack accessory) {
        return 1;
    }


    // Call AccessoryInstrumentItem#onAccessoryUsed
    public static void register() {
        InstrumentPlayedEvent.EVENT.register((args) -> {
            onInstrumentPlayedEvent(args);
            return EventResult.pass();
        });
    }

    @SuppressWarnings({"resource", "OptionalGetWithoutIsPresent"})
    public static void onInstrumentPlayedEvent(final InstrumentPlayedEventArgs<?> args) {
        if (args.level().isClientSide)
            return;

        //TODO make for entities in general.
        // Use getSlot.
        if (!args.isByPlayer())
            return;

        final InstrumentPlayedEventArgs<?>.EntityInfo entityInfo = args.entityInfo().get();
        final Player player = (Player) entityInfo.entity;

        if (!entityInfo.isItemInstrument())
            return;

        final Item instruemntItem = player.getItemInHand(entityInfo.hand.get()).getItem();
        if (!(instruemntItem instanceof AccessoryInstrumentItem aiItem))
            return;

        final ItemStack offhandStack = player.getItemInHand(CommonUtil.getOffhand(entityInfo.hand.get()));
        if (!(offhandStack.getItem() instanceof InstrumentAccessoryItem))
            return;

        if (offhandStack.is(aiItem.getAccessoryItem())) {
            aiItem.onAccessoryUsed(args, offhandStack);
        }
    }
}