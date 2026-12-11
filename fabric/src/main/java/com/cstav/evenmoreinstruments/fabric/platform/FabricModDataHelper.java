package com.cstav.evenmoreinstruments.fabric.platform;

import com.cstav.evenmoreinstruments.mixins.util.IEntityModData;
import com.cstav.evenmoreinstruments.mixins.util.InjectedBlockEntity;
import com.cstav.evenmoreinstruments.platform.services.IModDataHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.ValueInput;

/**
 * Backed by {@code EntityNBTInjector} and {@code BlockEntityNBTInjector}. As in the Fabric donor,
 * a block entity's persistent data and its EMI tag are the same compound.
 */
public class FabricModDataHelper implements IModDataHelper {

    @Override
    public CompoundTag getModTag(final Entity entity) {
        return ((IEntityModData) entity).evenmoreinstruments$getPersistentData();
    }

    @Override
    public CompoundTag getPersistentData(final BlockEntity blockEntity) {
        return ((InjectedBlockEntity) blockEntity).evenmoreinstruments$getModTag();
    }

    @Override
    public CompoundTag getModTag(final BlockEntity blockEntity) {
        return ((InjectedBlockEntity) blockEntity).evenmoreinstruments$getModTag();
    }

    @Override
    public CompoundTag readModTag(final BlockEntity blockEntity) {
        return getModTag(blockEntity);
    }

    /**
     * The EMI tag is the persistent data itself, which is only saved when it holds something
     */
    @Override
    public void removeModTagIfEmpty(final BlockEntity blockEntity) {}

    @Override
    public void setModTag(final BlockEntity blockEntity, final CompoundTag tag) {
        ((InjectedBlockEntity) blockEntity).evenmoreinstruments$setModTag(tag);
    }

    /**
     * Fabric has saved under the same key since the Fabric donor
     */
    @Override
    public void loadLegacyData(final BlockEntity blockEntity, final ValueInput input) {}

}
