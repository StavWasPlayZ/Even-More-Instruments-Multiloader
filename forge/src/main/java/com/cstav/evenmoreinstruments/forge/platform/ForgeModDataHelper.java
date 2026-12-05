package com.cstav.evenmoreinstruments.forge.platform;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.platform.services.IModDataHelper;
import com.cstav.evenmoreinstruments.util.CommonUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Backed by Forge's own persistent data, as the Forge donor stored block-entity data.
 * Player recording state moved here from the donor's capability; it is cleared on logout,
 * so nothing of it needs carrying over.
 */
public class ForgeModDataHelper implements IModDataHelper {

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

    //NOTE: Forge leaves customPersistentData null until needed.

    @Override
    @SuppressWarnings({"ConstantValue", "DataFlowIssue"})
    public CompoundTag readModTag(final BlockEntity blockEntity) {
        final CompoundTag persistentData = blockEntity.customPersistentData;

        return (persistentData == null)
            ? new CompoundTag()
            : persistentData.getCompound(EMIMain.MODID);
    }

    @Override
    @SuppressWarnings({"ConstantValue", "DataFlowIssue"})
    public void removeModTagIfEmpty(final BlockEntity blockEntity) {
        final CompoundTag persistentData = blockEntity.customPersistentData;
        if (persistentData == null)
            return;

        if (persistentData.getCompound(EMIMain.MODID).isEmpty()) {
            persistentData.remove(EMIMain.MODID);
        }
        if (persistentData.isEmpty()) {
            blockEntity.customPersistentData = null;
        }
    }

    @Override
    public void setModTag(final BlockEntity blockEntity, final CompoundTag tag) {
        blockEntity.getPersistentData().put(EMIMain.MODID, tag);
    }

}
