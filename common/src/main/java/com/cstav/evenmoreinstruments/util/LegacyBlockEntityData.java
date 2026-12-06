package com.cstav.evenmoreinstruments.util;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.platform.Services;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.ValueInput;

import java.util.List;
import java.util.Optional;

/**
 * Where EMI saved block entity data before 6.2 typed it. Read once as a block entity loads; the next save
 * writes the current layout only.
 * <ul>
 *     <li>Fabric (1.20.1, the 1.21.1 donor and port): an {@code evenmoreinstruments} compound at the root,
 *     holding the looper's data or an instrument's {@code looper} tag</li>
 *     <li>NeoForge port: {@code NeoForgeData}, the looper's data at its root and an instrument's
 *     {@code looper} tag under {@code evenmoreinstruments}</li>
 *     <li>Forge 1.20.1 and the NeoForge donor: {@code ForgeData}, laid out as {@code NeoForgeData}</li>
 *     <li>The NeoForge donor: an instrument's {@code looper} tag in its {@code evenmoreinstruments:mod_tag}
 *     attachment</li>
 * </ul>
 * Block positions in them may be {@code {X, Y, Z}} compounds, from before 1.20.5.
 */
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
     * @return The old locations the block entity's data holds, as a compound of those keys alone.
     * The other methods here read from it.
     */
    public static CompoundTag readLegacyRoot(final ValueInput input) {
        final CompoundTag root = new CompoundTag();

        for (final String location : List.of(FABRIC_TAG, NEOFORGE_DATA_TAG, FORGE_DATA_TAG, ATTACHMENTS_TAG)) {
            input.read(location, CompoundTag.CODEC).ifPresent((data) -> root.put(location, data.copy()));
        }

        return root;
    }

    /**
     * @return The looper's own data an older version saved, merged from every old location.
     * Empty if there is none.
     */
    public static CompoundTag readLooperData(final CompoundTag tag) {
        final CompoundTag result = new CompoundTag();

        for (final String location : List.of(FABRIC_TAG, NEOFORGE_DATA_TAG, FORGE_DATA_TAG)) {
            final CompoundTag data = tag.getCompoundOrEmpty(location);

            for (final String key : data.keySet()) {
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
            tag.getCompoundOrEmpty(FABRIC_TAG),
            tag.getCompoundOrEmpty(NEOFORGE_DATA_TAG).getCompoundOrEmpty(EMIMain.MODID),
            tag.getCompoundOrEmpty(FORGE_DATA_TAG).getCompoundOrEmpty(EMIMain.MODID),
            tag.getCompoundOrEmpty(ATTACHMENTS_TAG).getCompoundOrEmpty(MOD_TAG_ATTACHMENT)
        );

        for (final CompoundTag modTag : modTags) {
            final Optional<LooperLink> link = modTag.getCompound(LOOPER_TAG)
                .flatMap((looperTag) -> LooperLink.CODEC.parse(NbtOps.INSTANCE, looperTag).result());
            if (link.isPresent())
                return link;
        }

        return Optional.empty();
    }

    /**
     * Moves a block instrument's old looper link into its {@code evenmoreinstruments:looper_link} attachment,
     * unless it holds one already. For block entities of other mods, which EMI reaches only through a mixin.
     * @param tag The old locations, see {@link #readLegacyRoot}
     */
    public static void migrateFabricLooperLink(final BlockEntity blockEntity, final CompoundTag tag) {
        if (!(tag.get(FABRIC_TAG) instanceof CompoundTag) || LooperUtil.hasLooperLink(blockEntity))
            return;

        readLooperLink(tag).ifPresent((link) -> LooperUtil.storeLooperLink(blockEntity, link));
    }

    /**
     * Drops the old keys the loader would otherwise keep saving
     * @param tag The old locations, see {@link #readLegacyRoot}
     */
    public static void dropLegacyData(final BlockEntity blockEntity, final CompoundTag tag, final List<String> keys) {
        Services.modData().dropLegacyData(blockEntity, tag, keys);
    }

}
