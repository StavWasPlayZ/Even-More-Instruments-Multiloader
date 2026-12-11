package com.cstav.evenmoreinstruments.neoforge.attachment;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.block.LooperLink;
import com.cstav.evenmoreinstruments.mixins.required.LegacyLooperLinkInjector;
import com.cstav.evenmoreinstruments.platform.services.IModDataHelper;
import net.minecraft.core.BlockPos;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/**
 * NeoForge's backing for {@link IModDataHelper}. EMI only ever reads attachments that exist,
 * so their default values are never made.
 * <p>
 * Before 6.2, EMI kept this data in NeoForge's persistent data ({@code NeoForgeData}), and the NeoForge donor
 * an instrument's looper link in its {@code evenmoreinstruments:mod_tag} attachment. EMI's own block entities
 * move it over as they load, and {@link LegacyLooperLinkInjector} does it for other mods' block instruments; the
 * player's recording state was session state and is dropped.
 * <p>
 * {@code mod_tag} isn't registered: NeoForge logs an error for it as such a block entity loads, skips it
 * and doesn't save it again. The link is read from the raw tag first.
 */
public final class ModAttachments {
    private ModAttachments() {}

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
        DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, EMIMain.MODID);

    /**
     * The looper a block instrument of another mod is paired to
     */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<LooperLink>> LOOPER_LINK =
        ATTACHMENT_TYPES.register(IModDataHelper.LOOPER_LINK_ID.getPath(), () ->
            AttachmentType.builder(noDefault(LooperLink.class))
                .serialize(LooperLink.MAP_CODEC)
                .build()
        );

    /**
     * The looper a player records to. Not saved, and not copied when the player respawns.
     */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<BlockPos>> RECORDING_LOOPER =
        ATTACHMENT_TYPES.register(IModDataHelper.RECORDING_LOOPER_ID.getPath(), () ->
            AttachmentType.builder(noDefault(BlockPos.class)).build()
        );

    public static void register(final IEventBus modBus) {
        ATTACHMENT_TYPES.register(modBus);
    }


    private static <T> Supplier<T> noDefault(final Class<T> type) {
        return () -> {
            throw new IllegalStateException("EMI's " + type.getSimpleName() + " attachment has no default value");
        };
    }

}
