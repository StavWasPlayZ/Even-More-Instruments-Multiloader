package com.cstav.evenmoreinstruments.neoforge.platform;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.block.LooperLink;
import com.cstav.evenmoreinstruments.neoforge.attachment.ModAttachments;
import com.cstav.evenmoreinstruments.platform.services.IModDataHelper;
import com.cstav.evenmoreinstruments.util.migration.LegacyBlockEntityData;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Optional;

/**
 * Backed by NeoForge's data attachments, see {@link ModAttachments}
 */
public class NeoForgeModDataHelper implements IModDataHelper {

    @Override
    public Optional<LooperLink> getLooperLink(final BlockEntity blockEntity) {
        return blockEntity.getExistingData(ModAttachments.LOOPER_LINK);
    }

    @Override
    public void setLooperLink(final BlockEntity blockEntity, final @Nullable LooperLink link) {
        set(blockEntity, ModAttachments.LOOPER_LINK.get(), link);
    }

    @Override
    public Optional<BlockPos> getRecordingLooper(final Entity entity) {
        return entity.getExistingData(ModAttachments.RECORDING_LOOPER);
    }

    @Override
    public void setRecordingLooper(final Entity entity, final @Nullable BlockPos looperPos) {
        set(entity, ModAttachments.RECORDING_LOOPER.get(), looperPos);
    }

    private static <T> void set(final IAttachmentHolder holder, final AttachmentType<T> type, final @Nullable T value) {
        if (value == null) {
            holder.removeData(type);
        } else {
            holder.setData(type, value);
        }
    }

    /**
     * Only touches the persistent data if the block entity loaded some, as asking for it creates it
     */
    @Override
    public void dropLegacyData(final BlockEntity blockEntity, final CompoundTag tag, final Collection<String> keys) {
        if (!tag.contains(LegacyBlockEntityData.NEOFORGE_DATA_TAG, Tag.TAG_COMPOUND))
            return;

        final CompoundTag persistentData = blockEntity.getPersistentData();
        keys.forEach(persistentData::remove);
    }

    @Override
    public void dropLegacyData(final Entity entity) {
        entity.getPersistentData().remove(EMIMain.MODID);
    }

}
