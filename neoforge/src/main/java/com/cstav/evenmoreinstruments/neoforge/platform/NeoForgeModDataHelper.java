package com.cstav.evenmoreinstruments.neoforge.platform;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.platform.services.IModDataHelper;
import com.cstav.evenmoreinstruments.util.CommonUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.ValueInput;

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
        return blockEntity.getPersistentData().getCompoundOrEmpty(EMIMain.MODID);
    }

    @Override
    public void removeModTagIfEmpty(final BlockEntity blockEntity) {
        final CompoundTag persistentData = blockEntity.getPersistentData();

        if (persistentData.getCompoundOrEmpty(EMIMain.MODID).isEmpty()) {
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
    public void loadLegacyData(final BlockEntity blockEntity, final ValueInput input) {
        final CompoundTag persistentData = blockEntity.getPersistentData();

        input.read(LEGACY_FORGE_DATA_TAG, CompoundTag.CODEC).ifPresent((forgeData) ->
            forgeData.forEach((key, value) -> {
                if (!persistentData.contains(key)) {
                    persistentData.put(key, value.copy());
                }
            })
        );

        if (!persistentData.contains(EMIMain.MODID)) {
            input.childOrEmpty(ATTACHMENTS_TAG).read(LEGACY_MOD_TAG_ATTACHMENT, CompoundTag.CODEC).ifPresent((modTag) ->
                persistentData.put(EMIMain.MODID, modTag.copy())
            );
        }
    }

}
