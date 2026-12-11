package com.cstav.evenmoreinstruments.platform.services;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.block.LooperLink;
import com.cstav.evenmoreinstruments.block.blockentity.ModInstrumentBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Optional;

/**
 * EMI's typed data on block entities and entities it doesn't own, held in each loader's data attachments.
 * EMI's own block entities keep their data in plain fields instead.
 */
public interface IModDataHelper {

    /**
     * The id of the attachment holding the looper a block instrument of another mod is paired to
     */
    ResourceLocation LOOPER_LINK_ID = EMIMain.loc("looper_link");
    /**
     * The id of the attachment holding the looper an entity records to
     */
    ResourceLocation RECORDING_LOOPER_ID = EMIMain.loc("recording_looper");

    /**
     * @return The looper a block instrument is paired to, from its {@link #LOOPER_LINK_ID}
     * attachment. Not for a {@link ModInstrumentBlockEntity}, which holds its own.
     */
    Optional<LooperLink> getLooperLink(BlockEntity blockEntity);
    /**
     * Sets or, for {@code null}, removes the block entity's {@link #LOOPER_LINK_ID} attachment.
     * Doesn't mark the block entity changed.
     */
    void setLooperLink(BlockEntity blockEntity, @Nullable LooperLink link);

    /**
     * @return The looper the entity records to, from its {@link #RECORDING_LOOPER_ID}
     * attachment. Session state: never saved, and dropped when a player respawns.
     */
    Optional<BlockPos> getRecordingLooper(Entity entity);
    /**
     * Sets or, for {@code null}, removes the entity's {@link #RECORDING_LOOPER_ID} attachment
     */
    void setRecordingLooper(Entity entity, @Nullable BlockPos looperPos);

    /**
     * Removes keys EMI saved before 6.2 from data the loader itself keeps saving: NeoForge's persistent data.
     * Called as a block entity loads, after reading them.
     * @param tag The tag the block entity loads from
     */
    void dropLegacyData(BlockEntity blockEntity, CompoundTag tag, Collection<String> keys);
    /**
     * Removes the player data EMI saved before 6.2 under NeoForge's persistent data. Called as a player joins.
     */
    void dropLegacyData(Entity entity);

}
