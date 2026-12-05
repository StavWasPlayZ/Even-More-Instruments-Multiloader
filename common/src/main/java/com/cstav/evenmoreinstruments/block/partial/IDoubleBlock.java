package com.cstav.evenmoreinstruments.block.partial;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public interface IDoubleBlock {
    BlockPos getOtherBlock(final BlockState state, final BlockPos blockPos, final Level level);

    /**
     * @return The block entity's block as an {@link IDoubleBlock}, or {@code null} if it is not one
     */
    @Nullable
    static IDoubleBlock of(final BlockEntity blockEntity) {
        return (blockEntity.getBlockState().getBlock() instanceof IDoubleBlock doubleBlock)
            ? doubleBlock
            : null;
    }
}
