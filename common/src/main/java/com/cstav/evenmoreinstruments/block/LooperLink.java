package com.cstav.evenmoreinstruments.block;

import com.cstav.evenmoreinstruments.item.component.ModDataComponents;
import com.cstav.evenmoreinstruments.util.CommonUtil;
import com.cstav.evenmoreinstruments.util.looper.BlockLooperLinks;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * The looper an instrument is paired to. An instrument item carries it in {@link ModDataComponents#LOOPER_LINK};
 * a block instrument in its block entity, see {@link BlockLooperLinks#getLooperLink(BlockEntity)}.
 *
 * @param pos The looper's position
 */
public record LooperLink(BlockPos pos) {
    public static final String POS_KEY = "pos";

    public LooperLink {
        pos = pos.immutable();
    }

    /**
     * {@code {pos: [I; x, y, z]}}, the shape of the untyped looper tag it replaces. Also reads the
     * {@code {X, Y, Z}} position compound saved before 1.20.5.
     */
    public static final MapCodec<LooperLink> MAP_CODEC = RecordCodecBuilder.mapCodec((instance) -> instance.group(
        CommonUtil.LENIENT_BLOCK_POS_CODEC
            .fieldOf(POS_KEY)
            .forGetter(LooperLink::pos)
    ).apply(instance, LooperLink::new));
    public static final Codec<LooperLink> CODEC = MAP_CODEC.codec();

    public static final StreamCodec<ByteBuf, LooperLink> STREAM_CODEC =
        BlockPos.STREAM_CODEC.map(LooperLink::new, LooperLink::pos);


    /**
     * @return Whether this link points to the block at {@code pos}
     */
    public boolean isAt(final BlockPos pos) {
        return this.pos.equals(pos);
    }

}
