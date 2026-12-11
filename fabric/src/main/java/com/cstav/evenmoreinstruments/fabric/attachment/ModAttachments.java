package com.cstav.evenmoreinstruments.fabric.attachment;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.block.LooperLink;
import com.cstav.evenmoreinstruments.platform.services.IModDataHelper;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;

/**
 * Fabric's backing for {@link IModDataHelper}.
 * <p>
 * Before 6.2, EMI kept this data in NBT its mixins added to every block entity and entity, under
 * {@code evenmoreinstruments} and {@code evenmoreinstruments:instrument_caps}. Block entities move it over
 * as they load; the player's recording state was session state and is dropped.
 */
@SuppressWarnings("UnstableApiUsage")
public final class ModAttachments {
    private ModAttachments() {}

    /**
     * The looper a block instrument of another mod is paired to
     */
    public static final AttachmentType<LooperLink> LOOPER_LINK =
        AttachmentRegistry.createPersistent(EMIMain.loc("looper_link"), LooperLink.CODEC);

    /**
     * The looper a player records to. Not saved, and not copied when the player respawns.
     */
    public static final AttachmentType<BlockPos> RECORDING_LOOPER =
        AttachmentRegistry.create(EMIMain.loc("recording_looper"));

    /**
     * Registers the attachment types, by loading this class
     */
    public static void register() {}

}
