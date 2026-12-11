package com.cstav.evenmoreinstruments.util.migration;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.block.LooperLink;
import com.cstav.evenmoreinstruments.platform.Services;
import com.cstav.evenmoreinstruments.util.looper.BlockLooperLinks;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.List;
import java.util.Optional;

public final class LegacyBlockEntityData {
    private LegacyBlockEntityData() {}

    public static final String
        FABRIC_TAG = EMIMain.MODID,
        NEOFORGE_DATA_TAG = "NeoForgeData",
        FORGE_DATA_TAG = "ForgeData",
        ATTACHMENTS_TAG = "neoforge:attachments",
        MOD_TAG_ATTACHMENT = EMIMain.MODID + ":mod_tag",
        LOOPER_TAG = "looper"
    ;


    /**
     * @return The looper's own data an older version saved, merged from every old location.
     * Empty if there is none.
     */
    public static CompoundTag readLooperData(final CompoundTag tag) {
        final CompoundTag result = new CompoundTag();

        for (final String location : List.of(FABRIC_TAG, NEOFORGE_DATA_TAG, FORGE_DATA_TAG)) {
            final CompoundTag data = tag.getCompound(location);

            for (final String key : data.getAllKeys()) {
                if (!key.equals(EMIMain.MODID) && !result.contains(key)) {
                    //noinspection DataFlowIssue
                    result.put(key, data.get(key).copy());
                }
            }
        }

        return result;
    }

    /**
     * @return The looper link of a block instrument an older version saved
     */
    public static Optional<LooperLink> readLooperLink(final CompoundTag tag) {
        final List<CompoundTag> modTags = List.of(
            tag.getCompound(FABRIC_TAG),
            tag.getCompound(NEOFORGE_DATA_TAG).getCompound(EMIMain.MODID),
            tag.getCompound(FORGE_DATA_TAG).getCompound(EMIMain.MODID),
            tag.getCompound(ATTACHMENTS_TAG).getCompound(MOD_TAG_ATTACHMENT)
        );

        for (final CompoundTag modTag : modTags) {
            if (!modTag.contains(LOOPER_TAG, Tag.TAG_COMPOUND))
                continue;

            final Optional<LooperLink> link = LooperLink.CODEC.parse(NbtOps.INSTANCE, modTag.getCompound(LOOPER_TAG)).result();
            if (link.isPresent())
                return link;
        }

        return Optional.empty();
    }

    /**
     * Moves a block instrument's old looper link into its {@code evenmoreinstruments:looper_link} attachment,
     * unless it holds one already.
     * <p>
     * Made for block entities of other mods.
     *
     * @param tag The tag the block entity loaded from
     */
    public static void migrateFabricLooperLink(final BlockEntity blockEntity, final CompoundTag tag) {
        if (!tag.contains(FABRIC_TAG, Tag.TAG_COMPOUND) || BlockLooperLinks.hasLooperLink(blockEntity))
            return;

        readLooperLink(tag).ifPresent((link) -> BlockLooperLinks.storeLooperLink(blockEntity, link));
    }

    /**
     * Drops the old keys the loader would otherwise keep saving
     * @param tag The tag the block entity loaded from
     */
    public static void dropLegacyData(final BlockEntity blockEntity, final CompoundTag tag, final List<String> keys) {
        Services.modData().dropLegacyData(blockEntity, tag, keys);
    }

}
