package com.cstav.evenmoreinstruments.platform.services;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Persistent NBT that EMI attaches to vanilla entities and block entities.
 * NeoForge backs it with NeoForge's own persistent data; Fabric with NBT mixins.
 * Fabric keeps its donor's storage layout, so existing worlds load as before;
 * NeoForge reads the older layouts through {@link #loadLegacyData}.
 */
public interface IModDataHelper {

    /**
     * @return The entity's EMI tag; modifications persist
     */
    CompoundTag getModTag(Entity entity);

    /**
     * @return The block entity's persistent data, holding e.g. the looper's own state
     */
    CompoundTag getPersistentData(BlockEntity blockEntity);

    /**
     * @return The block entity's EMI tag, holding e.g. an instrument's looper link
     */
    CompoundTag getModTag(BlockEntity blockEntity);
    /**
     * @return The block entity's EMI tag without creating it. If it has none, an empty compound
     * whose modifications don't persist
     */
    CompoundTag readModTag(BlockEntity blockEntity);
    /**
     * Drops the block entity's EMI tag if nothing lives in it
     */
    void removeModTagIfEmpty(BlockEntity blockEntity);

    void setModTag(BlockEntity blockEntity, CompoundTag tag);

    /**
     * Moves data an EMI block entity saved in an older layout into its current place.
     * Called as the block entity loads, after its own data.
     * @param tag The tag the block entity loads from
     */
    void loadLegacyData(BlockEntity blockEntity, CompoundTag tag);

}
