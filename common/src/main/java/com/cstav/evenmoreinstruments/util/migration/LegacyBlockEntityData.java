package com.cstav.evenmoreinstruments.util.migration;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.block.LooperLink;
import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.block.blockentity.ModInstrumentBlockEntity;
import com.cstav.evenmoreinstruments.platform.Services;
import com.cstav.evenmoreinstruments.util.looper.BlockLooperLinks;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.ValueInput;

import java.util.List;
import java.util.Optional;

public final class LegacyBlockEntityData {
    private LegacyBlockEntityData() {}

    /**
     * A root key EMI's mixin wrote on Fabric: EMI 1.20.1, the Fabric donor and the port before typed data
     */
    public static final String FABRIC_TAG = EMIMain.MODID;
    /**
     * NeoForge's persistent data, where EMI's 1.21.1 port kept its data before typed data
     */
    public static final String NEOFORGE_DATA_TAG = "NeoForgeData";
    /**
     * Forge's persistent data, where EMI 1.20.1 kept its data on Forge
     */
    public static final String FORGE_DATA_TAG = "ForgeData";
    /**
     * Where NeoForge saves attachments, see {@link #MOD_TAG_ATTACHMENT}
     */
    public static final String ATTACHMENTS_TAG = "neoforge:attachments";
    /**
     * The NeoForge donor's untyped attachment, holding an instrument's {@link #LOOPER_TAG}
     */
    public static final String MOD_TAG_ATTACHMENT = EMIMain.MODID + ":mod_tag";
    /**
     * The looper link's key inside an old mod tag
     */
    public static final String LOOPER_TAG = "looper";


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
     * Moves a block instrument's old looper link from any old location into its
     * {@code evenmoreinstruments:looper_link} attachment, unless it holds one already, and drops EMI's old key from
     * NeoForge's persistent data.
     * <p>
     * Made for block entities of other mods. EMI's own read their old data themselves as they load,
     * so they are skipped.
     *
     * @param tag The old locations, see {@link #readLegacyRoot}
     */
    public static void migrateLooperLink(final BlockEntity blockEntity, final CompoundTag tag) {
        if (blockEntity instanceof ModInstrumentBlockEntity || blockEntity instanceof LooperBlockEntity)
            return;

        if (!BlockLooperLinks.hasLooperLink(blockEntity)) {
            readLooperLink(tag).ifPresent((link) -> BlockLooperLinks.storeLooperLink(blockEntity, link));
        }
        dropLegacyData(blockEntity, tag, List.of(EMIMain.MODID));
    }

    /**
     * Drops the old keys the loader would otherwise keep saving
     * @param tag The old locations, see {@link #readLegacyRoot}
     */
    public static void dropLegacyData(final BlockEntity blockEntity, final CompoundTag tag, final List<String> keys) {
        Services.modData().dropLegacyData(blockEntity, tag, keys);
    }

}
