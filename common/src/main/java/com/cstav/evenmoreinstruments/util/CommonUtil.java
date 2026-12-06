package com.cstav.evenmoreinstruments.util;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

public class CommonUtil {
    public static CompoundTag getOrCreateElementTag(final CompoundTag parent, final String key) {
        return getOrCreateTag(parent, key, CompoundTag.TAG_COMPOUND, CompoundTag::new);
    }

    public static ListTag getOrCreateListTag(final CompoundTag parent, final String key) {
        return getOrCreateTag(parent, key, CompoundTag.TAG_LIST, ListTag::new);
    }

    @SuppressWarnings("unchecked")
    public static <T extends Tag> T getOrCreateTag(CompoundTag parent, String key, int type, Supplier<T> orElse) {
        final Tag existing = parent.get(key);
        if ((existing != null) && (existing.getId() == type))
            return (T) existing;

        final T tag = orElse.get();
        parent.put(key, tag);
        return tag;
    }

    /**
     * The {@code {X, Y, Z}} block position compound saved before 1.20.5
     */
    public static final Codec<BlockPos> LEGACY_BLOCK_POS_CODEC = RecordCodecBuilder.create((instance) -> instance.group(
        Codec.INT.fieldOf("X").forGetter(BlockPos::getX),
        Codec.INT.fieldOf("Y").forGetter(BlockPos::getY),
        Codec.INT.fieldOf("Z").forGetter(BlockPos::getZ)
    ).apply(instance, BlockPos::new));
    /**
     * Writes a block position as 1.20.5+ does, an int array. Reads that and {@link #LEGACY_BLOCK_POS_CODEC}.
     */
    public static final Codec<BlockPos> LENIENT_BLOCK_POS_CODEC = Codec.withAlternative(BlockPos.CODEC, LEGACY_BLOCK_POS_CODEC);

    /**
     * Reads a block position in either old or new format.
     * @return The position under {@code key} if there is one.
     */
    public static Optional<BlockPos> readBlockPos(final CompoundTag parent, final String key) {
        if (parent.get(key) instanceof CompoundTag legacy) {
            return Optional.of(new BlockPos(legacy.getIntOr("X", 0),
                legacy.getIntOr("Y", 0),
                legacy.getIntOr("Z", 0))
            );
        }

        return parent.read(key, BlockPos.CODEC);
    }
    /**
     * Writes a block position in the int array format of 1.20.5+
     */
    public static void writeBlockPos(final CompoundTag parent, final String key, final BlockPos pos) {
        parent.store(key, BlockPos.CODEC, pos);
    }

    public static InteractionHand getOffhand(final InteractionHand hand) {
        return (hand == InteractionHand.MAIN_HAND) ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
    }


    public static CompoundTag deepConvertCompound(final CompoundTag compound, final Map<String, String> oldToNewMapper) {
        final CompoundTag result = new CompoundTag();

        compound.forEach((key, value) -> {
            final String newKey = oldToNewMapper.get(key);
            if (newKey == null)
                return; // idk why this is even a case..

            if (value instanceof CompoundTag ct) {
                result.put(newKey, deepConvertCompound(ct, oldToNewMapper));
            } else if (value instanceof ListTag lt) {
                result.put(newKey, deepConvertList(lt, oldToNewMapper));
            } else {
                result.put(newKey, value.copy());
            }
        });

        return result;
    }
    /**
     * Converts all compound keys within this list
     */
    public static ListTag deepConvertList(final ListTag list, final Map<String, String> oldToNewMapper) {
        final ListTag result = new ListTag();

        list.forEach((tag) -> {
            if (tag instanceof ListTag lt)
                result.add(deepConvertList(lt, oldToNewMapper));
            else if (tag instanceof CompoundTag ct)
                result.add(deepConvertCompound(ct, oldToNewMapper));
            else
                result.add(tag.copy());
        });

        return result;
    }

    public static void moveTags(final CompoundTag source, final CompoundTag dest, final String key) {
        final Tag value = source.get(key);
        if (value == null)
            return;

        dest.put(key, value);
        source.remove(key);
    }

    public static Optional<ItemStack> getItemInBothHands(final Player player, final Item item) {
        ItemStack result = player.getItemInHand(InteractionHand.MAIN_HAND);
        if (result.is(item))
            return Optional.of(result);

        result = player.getItemInHand(InteractionHand.OFF_HAND);
        if (result.is(item))
            return Optional.of(result);

        return Optional.empty();
    }

}
