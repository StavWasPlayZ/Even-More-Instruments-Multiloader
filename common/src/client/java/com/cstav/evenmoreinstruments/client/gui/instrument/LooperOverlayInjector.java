package com.cstav.evenmoreinstruments.client.gui.instrument;

import com.cstav.evenmoreinstruments.client.KeyMappings;
import com.cstav.evenmoreinstruments.networking.EMIPacketHandler;
import com.cstav.evenmoreinstruments.networking.packet.DoesLooperExistPacket;
import com.cstav.evenmoreinstruments.networking.packet.LooperRecordStatePacket;
import com.cstav.evenmoreinstruments.util.LooperUtil;
import com.cstav.genshinstrument.client.gui.screen.instrument.partial.InstrumentScreen;
import com.cstav.genshinstrument.util.InstrumentEntityData;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import dev.architectury.event.CompoundEventResult;
import dev.architectury.event.EventResult;
import dev.architectury.event.events.client.ClientGuiEvent;
import dev.architectury.event.events.client.ClientScreenInputEvent;
import dev.architectury.hooks.client.screen.ScreenAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

@Environment(EnvType.CLIENT)
public class LooperOverlayInjector {
    public static void load() {
        ClientGuiEvent.INIT_POST.register(LooperOverlayInjector::afterScreenInit);
        ClientGuiEvent.SET_SCREEN.register(LooperOverlayInjector::onSetScreen);
        ClientScreenInputEvent.KEY_PRESSED_PRE.register(LooperOverlayInjector::onKeyboardPress);
    }

    private static final int REC_BTN_WIDTH = 120;

    private static InstrumentScreen screen = null;
    private static boolean isRecording = false;
    private static Button recordBtn;

    @SuppressWarnings("resource")
    public static void afterScreenInit(final Screen screen, final ScreenAccess access) {
        if (!(screen instanceof InstrumentScreen instrumentScreen))
            return;

        final Player player = Minecraft.getInstance().player;
        if (player == null)
            return;

        if (InstrumentEntityData.isItem(player)) {
            final InteractionHand hand = InstrumentEntityData.getHand(player);
            if (hand == null)
                return;

            final ItemStack instrumentItem = player.getItemInHand(hand);

            if (!LooperUtil.hasLooperTag(instrumentItem))
                return;

            EMIPacketHandler.sendToServer(new DoesLooperExistPacket(hand));
        } else {
            final BlockPos instrumentBlockPos = InstrumentEntityData.getBlockPos(player);
            if (instrumentBlockPos == null)
                return;

            final BlockEntity instrumentBE = player.level().getBlockEntity(instrumentBlockPos);

            if (!LooperUtil.hasLooperTag(instrumentBE))
                return;

            EMIPacketHandler.sendToServer(new DoesLooperExistPacket());
        }

        LooperOverlayInjector.screen = instrumentScreen;

        access.addRenderableWidget(
            recordBtn = Button.builder(
                    appendRecordKeyHint(Component.translatable("button.evenmoreinstruments.record")),
                    LooperOverlayInjector::onRecordPress
                )
                .width(REC_BTN_WIDTH)
                .pos((instrumentScreen.width - REC_BTN_WIDTH) / 2, 5)
                .build()
        );
    }

    public static void handleLooperRemoved() {
        removeRecordButton();
        screen = null;
    }

    private static MutableComponent appendRecordKeyHint(final MutableComponent component) {
        return component
            .append(" (")
            .append(KeyMappings.RECORD.getTranslatedKeyMessage())
            .append(")");
    }

    private static EventResult onKeyboardPress(Minecraft minecraft, Screen screen, int key, int scancode, int modifiers) {
        if ((screen instanceof InstrumentScreen) && KeyMappings.RECORD.matches(key, scancode) && (recordBtn != null)) {
            recordBtn.playDownSound(minecraft.getSoundManager());
            recordBtn.onPress();
        }

        return EventResult.pass();
    }

    /**
     * Fires before a screen replaces the current one - including the instrument's own
     * options screen, as the Fabric donor's removal hook did.
     */
    private static CompoundEventResult<Screen> onSetScreen(final Screen newScreen) {
        if ((screen != null) && (Minecraft.getInstance().screen == screen) && (newScreen != screen)) {
            isRecording = false;
            screen = null;
        }

        return CompoundEventResult.pass();
    }

    private static void onRecordPress(final Button btn) {
        final LocalPlayer player = Minecraft.getInstance().player;

        if (player == null)
            return;

        final boolean isItem = InstrumentEntityData.isItem(player);
        final InteractionHand hand = isItem ?
            InstrumentEntityData.getHand(player)
            : null;


        if (isRecording) {
            removeRecordButton();
            screen = null;
        } else {
            btn.setMessage(appendRecordKeyHint(Component.translatable("button.evenmoreinstruments.stop")));
        }

        isRecording = !isRecording;
        EMIPacketHandler.sendToServer(new LooperRecordStatePacket(isRecording, hand));
    }

//    private static BlockEntity getIBE(final Player player) {
//        final BlockPos instrumentPos = InstrumentEntityData.getBlockPos(player);
//
//        return (instrumentPos == null) ? null
//            : player.level().getBlockEntity(instrumentPos);
//    }


    public static void removeRecordButton() {
        if (screen == null)
            return;

        screen.removeWidget(recordBtn);
        recordBtn = null;
    }
}
