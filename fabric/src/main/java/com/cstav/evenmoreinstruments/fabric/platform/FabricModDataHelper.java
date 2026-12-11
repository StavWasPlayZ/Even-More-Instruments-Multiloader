package com.cstav.evenmoreinstruments.fabric.platform;

import com.cstav.evenmoreinstruments.block.LooperLink;
import com.cstav.evenmoreinstruments.fabric.attachment.ModAttachments;
import com.cstav.evenmoreinstruments.platform.services.IModDataHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Optional;

/**
 * Backed by Fabric's data attachments, see {@link ModAttachments}
 */
@SuppressWarnings("UnstableApiUsage")
public class FabricModDataHelper implements IModDataHelper {

    @Override
    public Optional<LooperLink> getLooperLink(final BlockEntity blockEntity) {
        return Optional.ofNullable(blockEntity.getAttached(ModAttachments.LOOPER_LINK));
    }

    @Override
    public void setLooperLink(final BlockEntity blockEntity, final @Nullable LooperLink link) {
        blockEntity.setAttached(ModAttachments.LOOPER_LINK, link);
    }

    @Override
    public Optional<BlockPos> getRecordingLooper(final Entity entity) {
        return Optional.ofNullable(entity.getAttached(ModAttachments.RECORDING_LOOPER));
    }

    @Override
    public void setRecordingLooper(final Entity entity, final @Nullable BlockPos looperPos) {
        entity.setAttached(ModAttachments.RECORDING_LOOPER, looperPos);
    }

    /**
     * Fabric saved EMI's data under a root key only EMI's mixin wrote, which is not saved again
     */
    @Override
    public void dropLegacyData(final BlockEntity blockEntity, final CompoundTag tag, final Collection<String> keys) {}

    /**
     * Fabric saved the player's data under a root key only EMI's mixin wrote, which is not saved again
     */
    @Override
    public void dropLegacyData(final Entity entity) {}

}
