package com.cstav.evenmoreinstruments.block.blockentity;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.platform.Services;
import com.cstav.genshinstrument.block.partial.InstrumentBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

/**
 * Sends its EMI tag (the looper link) to clients with the chunk and on {@link #syncToClients()},
 * as the client reads it to show the Record button.
 */
public class ModInstrumentBlockEntity extends InstrumentBlockEntity {

    public ModInstrumentBlockEntity(BlockPos pPos, BlockState pBlockState) {
        super(ModBlockEntities.INSTRUMENT_BE.get(), pPos, pBlockState);
    }


    /**
     * Sends this block entity's EMI tag to every client tracking it
     */
    public void syncToClients() {
        final Level level = getLevel();
        if ((level == null) || level.isClientSide)
            return;

        level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /**
     * Holds only the EMI tag, under the key Fabric also saves it under. Always holds the key, even for an empty tag,
     * so clearing the link reaches the client: an empty update tag is not sent at all.
     */
    @Override
    public @NotNull CompoundTag getUpdateTag(@NotNull HolderLookup.Provider pRegistries) {
        final CompoundTag tag = new CompoundTag();
        tag.put(EMIMain.MODID, Services.modData().readModTag(this).copy());
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /**
     * Also reads the EMI tag of {@link #getUpdateTag(HolderLookup.Provider)}.
     * Fabric's mixin already reads that key, as it is where Fabric saves the tag;
     * NeoForge saves it under {@code NeoForgeData}, so there this key only comes from update tags.
     */
    @Override
    protected void loadAdditional(final @NotNull CompoundTag tag, final @NotNull HolderLookup.Provider pRegistries) {
        super.loadAdditional(tag, pRegistries);
        Services.modData().loadLegacyData(this, tag);

        if (tag.contains(EMIMain.MODID, Tag.TAG_COMPOUND)) {
            Services.modData().setModTag(this, tag.getCompound(EMIMain.MODID).copy());
        }
    }

}
