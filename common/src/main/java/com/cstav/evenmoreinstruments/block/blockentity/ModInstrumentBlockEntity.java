package com.cstav.evenmoreinstruments.block.blockentity;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.block.LooperLink;
import com.cstav.evenmoreinstruments.util.looper.BlockLooperLinks;
import com.cstav.evenmoreinstruments.util.migration.LegacyBlockEntityData;
import com.cstav.genshinstrument.block.partial.InstrumentBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * EMI's block instruments. Holds the looper it is paired to, saved as {@code LooperPos}, and sends it
 * to clients with the chunk, as the client reads it to show the Record button. Changes to it reach clients
 * through {@link BlockLooperLinks#syncLooperLink}.
 */
public class ModInstrumentBlockEntity extends InstrumentBlockEntity {
    public static final String LOOPER_POS_TAG = "LooperPos";

    private @Nullable LooperLink looperLink;

    public ModInstrumentBlockEntity(BlockPos pPos, BlockState pBlockState) {
        super(ModBlockEntities.INSTRUMENT_BE.get(), pPos, pBlockState);
    }


    /**
     * @see BlockLooperLinks#getLooperLink(BlockEntity)
     */
    public Optional<LooperLink> getLooperLink() {
        return Optional.ofNullable(looperLink);
    }
    /**
     * Doesn't mark this block entity changed or tell clients: pair through {@link BlockLooperLinks} instead
     */
    public void setLooperLink(final @Nullable LooperLink looperLink) {
        this.looperLink = looperLink;
    }


    @Override
    protected void saveAdditional(@NotNull CompoundTag tag, @NotNull HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);

        if (looperLink != null) {
            tag.put(LOOPER_POS_TAG, NbtUtils.writeBlockPos(looperLink.pos()));
        }
    }

    /**
     * Also reads the looper link from where EMI saved it before 6.2, see {@link LegacyBlockEntityData}
     */
    @Override
    protected void loadAdditional(@NotNull CompoundTag tag, @NotNull HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);

        looperLink = NbtUtils.readBlockPos(tag, LOOPER_POS_TAG).map(LooperLink::new)
            .or(() -> LegacyBlockEntityData.readLooperLink(tag))
            .orElse(null);

        LegacyBlockEntityData.dropLegacyData(this, tag, List.of(EMIMain.MODID));
    }

    /**
     * Holds the looper link, if there is one. Unpairing reaches clients through {@link BlockLooperLinks#syncLooperLink},
     * as an empty update tag isn't sent.
     */
    @Override
    public @NotNull CompoundTag getUpdateTag(@NotNull HolderLookup.Provider registries) {
        final CompoundTag tag = new CompoundTag();

        if (looperLink != null) {
            tag.put(LOOPER_POS_TAG, NbtUtils.writeBlockPos(looperLink.pos()));
        }

        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

}
