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
import dev.architectury.event.EventResult;
import dev.architectury.event.events.client.ClientGuiEvent;
import dev.architectury.event.events.client.ClientScreenInputEvent;
import dev.architectury.hooks.client.screen.ScreenAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

@Environment(EnvType.CLIENT)
public class LooperOverlayInjector {
    public static void load() {
        ClientGuiEvent.INIT_POST.register(LooperOverlayInjector::afterScreenInit);
        ClientScreenInputEvent.KEY_PRESSED_PRE.register(LooperOverlayInjector::onKeyboardPress);
    }

    private static final int REC_BTN_WIDTH = 120;

    /**
     * The instrument screen the button was last added to
     */
    private static InstrumentScreen lastScreen = null;
    /**
     * Whether {@link #lastScreen} records. Survives the screen re-initializing, as it does when returning from its
     * options screen or on a resize.
     */
    private static boolean isRecording = false;
    private static Button recordBtn;

    public static void afterScreenInit(final Screen screen, final ScreenAccess access) {
        if (!(screen instanceof InstrumentScreen instrumentScreen))
            return;

        resetStateFor(instrumentScreen);

        final Player player = Minecraft.getInstance().player;
        if (player == null)
            return;

        if (!isPairedToLooper(player))
            return;

        // Calling this method will not help in this method run: we'll still add the button.
        // However, if a LooperUnplayablePacket does come back, it will be responsible to remove it.
        requestLooperCheck(player);

        LooperOverlayInjector.lastScreen = instrumentScreen;
        addRecordButton(instrumentScreen, access);
    }

    /**
     * Re-initializing cleared the old button. The recording state only carries over
     * when it is the same screen re-initializing.
     */
    private static void resetStateFor(final InstrumentScreen screen) {
        recordBtn = null;
        if (screen != LooperOverlayInjector.lastScreen) {
            LooperOverlayInjector.lastScreen = null;
            isRecording = false;
        }
    }

    /**
     * @return Whether the instrument the player is playing holds a looper tag
     */
    private static boolean isPairedToLooper(final Player player) {
        return InstrumentEntityData.isItem(player)
            ? isItemPaired(player)
            : isBlockPaired(player);
    }
    private static boolean isItemPaired(final Player player) {
        final InteractionHand hand = InstrumentEntityData.getHand(player);
        return (hand != null) && LooperUtil.hasLooperTag(player.getItemInHand(hand));
    }
    @SuppressWarnings("resource")
    private static boolean isBlockPaired(final Player player) {
        final BlockPos instrumentBlockPos = InstrumentEntityData.getBlockPos(player);
        if (instrumentBlockPos == null)
            return false;

        final BlockEntity instrumentBE = player.level().getBlockEntity(instrumentBlockPos);
        return LooperUtil.hasLooperTag(instrumentBE);
    }

    /**
     * Asks the server whether the paired instrument's looper still exists
     * @see #isPairedToLooper
     */
    private static void requestLooperCheck(final Player player) {
        EMIPacketHandler.sendToServer(InstrumentEntityData.isItem(player)
            ? new DoesLooperExistPacket(InstrumentEntityData.getHand(player))
            : new DoesLooperExistPacket()
        );
    }

    private static void addRecordButton(final InstrumentScreen screen, final ScreenAccess access) {
        access.addRenderableWidget(
            recordBtn = Button.builder(
                    recordButtonMessage(),
                    LooperOverlayInjector::onRecordPress
                )
                .width(REC_BTN_WIDTH)
                .pos((screen.width - REC_BTN_WIDTH) / 2, 5)
                .build()
        );
    }

    public static void handleLooperRemoved() {
        removeRecordButton();
        lastScreen = null;
        // The server refused, or the looper is gone: the player doesn't record
        isRecording = false;
    }

    private static MutableComponent recordButtonMessage() {
        return appendRecordKeyHint(Component.translatable(
            isRecording ? "button.evenmoreinstruments.stop" : "button.evenmoreinstruments.record"
        ));
    }

    private static MutableComponent appendRecordKeyHint(final MutableComponent component) {
        return component
            .append(" (")
            .append(KeyMappings.RECORD.getTranslatedKeyMessage())
            .append(")");
    }

    private static EventResult onKeyboardPress(Minecraft minecraft, Screen screen, KeyEvent event) {
        if ((screen instanceof InstrumentScreen) && KeyMappings.RECORD.matches(event) && (recordBtn != null)) {
            recordBtn.playDownSound(minecraft.getSoundManager());
            recordBtn.onPress(event);
        }

        return EventResult.pass();
    }

    private static void onRecordPress(final Button btn) {
        final LocalPlayer player = Minecraft.getInstance().player;

        if (player == null)
            return;

        final boolean isItem = InstrumentEntityData.isItem(player);
        final InteractionHand hand = isItem ?
            InstrumentEntityData.getHand(player)
            : null;


        isRecording = !isRecording;

        if (isRecording) {
            btn.setMessage(recordButtonMessage());
        } else {
            removeRecordButton();
            lastScreen = null;
        }

        EMIPacketHandler.sendToServer(new LooperRecordStatePacket(isRecording, hand));
    }


    public static void removeRecordButton() {
        if (lastScreen == null)
            return;

        lastScreen.removeWidget(recordBtn);
        recordBtn = null;
    }
}
