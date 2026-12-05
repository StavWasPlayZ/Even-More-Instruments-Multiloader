package com.cstav.evenmoreinstruments.neoforge.platform;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.platform.services.IModDataHelper;
import com.cstav.evenmoreinstruments.util.CommonUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Backed by NeoForge's own persistent data, saved under {@code NeoForgeData}. Player recording state
 * lives there too; it is cleared on logout, so nothing of older layouts needs carrying over.
 * <p>
 * Block entities saved by older versions are read by {@link #loadLegacyData}: 1.20.1 Forge and the
 * 1.21.1 NeoForge donor saved the looper's data under {@code ForgeData}, and Forge an instrument's
 * looper link there too; the NeoForge donor kept that link in its {@code evenmoreinstruments:mod_tag}
 * attachment.
 */
public class NeoForgeModDataHelper implements IModDataHelper {
    private static final String
        LEGACY_FORGE_DATA_TAG = "ForgeData",
        ATTACHMENTS_TAG = "neoforge:attachments",
        LEGACY_MOD_TAG_ATTACHMENT = EMIMain.MODID + ":mod_tag";

    @Override
    public CompoundTag getModTag(final Entity entity) {
        return CommonUtil.getOrCreateElementTag(entity.getPersistentData(), EMIMain.MODID);
    }

    @Override
    public CompoundTag getPersistentData(final BlockEntity blockEntity) {
        return blockEntity.getPersistentData();
    }

    @Override
    public CompoundTag getModTag(final BlockEntity blockEntity) {
        return CommonUtil.getOrCreateElementTag(blockEntity.getPersistentData(), EMIMain.MODID);
    }

    /**
     * May create NeoForge's (empty) persistent data, which NeoForge then saves as is
     */
    @Override
    public CompoundTag readModTag(final BlockEntity blockEntity) {
        return blockEntity.getPersistentData().getCompound(EMIMain.MODID);
    }

    @Override
    public void removeModTagIfEmpty(final BlockEntity blockEntity) {
        final CompoundTag persistentData = blockEntity.getPersistentData();

        if (persistentData.getCompound(EMIMain.MODID).isEmpty()) {
            persistentData.remove(EMIMain.MODID);
        }
    }

    @Override
    public void setModTag(final BlockEntity blockEntity, final CompoundTag tag) {
        blockEntity.getPersistentData().put(EMIMain.MODID, tag);
    }

    /**
     * Copies what the block entity doesn't hold yet. The old keys aren't saved again,
     * so the next save completes the move.
     */
    @Override
    public void loadLegacyData(final BlockEntity blockEntity, final CompoundTag tag) {
        final CompoundTag persistentData = blockEntity.getPersistentData();

        if (tag.contains(LEGACY_FORGE_DATA_TAG, Tag.TAG_COMPOUND)) {
            final CompoundTag forgeData = tag.getCompound(LEGACY_FORGE_DATA_TAG);

            for (final String key : forgeData.getAllKeys()) {
                if (!persistentData.contains(key)) {
                    //noinspection DataFlowIssue
                    persistentData.put(key, forgeData.get(key).copy());
                }
            }
        }

        final CompoundTag attachments = tag.getCompound(ATTACHMENTS_TAG);
        if (attachments.contains(LEGACY_MOD_TAG_ATTACHMENT, Tag.TAG_COMPOUND) && !persistentData.contains(EMIMain.MODID)) {
            persistentData.put(EMIMain.MODID, attachments.getCompound(LEGACY_MOD_TAG_ATTACHMENT).copy());
        }
    }

}
