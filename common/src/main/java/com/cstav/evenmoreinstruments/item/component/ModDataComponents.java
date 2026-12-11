package com.cstav.evenmoreinstruments.item.component;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.block.LooperLink;
import com.cstav.evenmoreinstruments.item.emirecord.RecordRepository;
import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.component.CustomData;

import java.util.function.UnaryOperator;

/**
 * EMI's item data. Up to 1.20.4 these lived in the item's NBT; {@link LegacyItemData} moves them over.
 * The ids are the ones the 1.21.1 donors used, so their items keep their data.
 */
public final class ModDataComponents {
    private ModDataComponents() {}

    private static final DeferredRegister<DataComponentType<?>> DATA_COMPONENTS =
        DeferredRegister.create(EMIMain.MODID, Registries.DATA_COMPONENT_TYPE);

    public static void load() {
        DATA_COMPONENTS.register();
    }


    /**
     * A burned record's location in the {@link RecordRepository}
     */
    public static final RegistrySupplier<DataComponentType<ResourceLocation>> BURNED_MEDIA = register(
        "burned_media",
        (builder) -> builder.persistent(ResourceLocation.CODEC).networkSynchronized(ResourceLocation.STREAM_CODEC)
    );
    /**
     * A record's channel (footage): the notes a looper plays.
     * Synced, as clients need it to tell burned records apart (their glint and stack size).
     */
    @SuppressWarnings("deprecation") // CustomData's stream codec is deprecated only to discourage syncing NBT
    public static final RegistrySupplier<DataComponentType<CustomData>> CHANNEL = register(
        "channel",
        (builder) -> builder.persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC)
    );

    /**
     * The looper a looper adapter selected
     */
    public static final RegistrySupplier<DataComponentType<BlockPos>> LOOPER_POS = register(
        "looper_pos",
        (builder) -> builder.persistent(BlockPos.CODEC).networkSynchronized(BlockPos.STREAM_CODEC)
    );
    /**
     * The instrument block a looper adapter selected
     */
    public static final RegistrySupplier<DataComponentType<BlockPos>> BLOCK_INSTRUMENT_POS = register(
        "block_instrument_pos",
        (builder) -> builder.persistent(BlockPos.CODEC).networkSynchronized(BlockPos.STREAM_CODEC)
    );

    /**
     * The looper an instrument item is paired to. Any mod's instrument item may carry it.
     * Synced, as clients show the Record button only for paired instruments.
     * <p>
     * Keeps the id and saved shape ({@code {pos: [I; x, y, z]}}) of the untyped custom data it replaces.
     */
    public static final RegistrySupplier<DataComponentType<LooperLink>> LOOPER_LINK = register(
        "looper_tag",
        (builder) -> builder.persistent(LooperLink.CODEC).networkSynchronized(LooperLink.STREAM_CODEC)
    );


    private static <T> RegistrySupplier<DataComponentType<T>> register(final String name,
                                                                       final UnaryOperator<DataComponentType.Builder<T>> builder) {
        return DATA_COMPONENTS.register(name, () -> builder.apply(DataComponentType.builder()).build());
    }

}
